package com.yunx.app.data.preview

import com.yunx.app.AppContext
import org.json.JSONObject
import java.util.prefs.Preferences

/**
 * 网盘在线视频播放进度记忆与播放器偏好存储。
 *
 * - 记录每个 `(shareId, fid)` 的观看进度（毫秒）与总时长，支持「断点续播」与选集面板「已看到 XX%」标签；
 * - 进度小于 5 秒不记录，距离结尾不足 15 秒视为已看完（下次重开从头播放）；
 * - 最多保留最近 [MAX_ENTRIES] 条记录，按最近观看时间 LRU 裁剪；
 * - 同时记住用户的播放偏好（倍速、连播模式、音量、画面比例），打开下一集或重开播放器自动延续。
 */
class VideoPlaybackHistory(
    private val prefsProvider: () -> Preferences = { AppContext.miscPrefs }
) {
    data class Record(
        val positionMs: Long,
        val durationMs: Long,
        val updatedAt: Long,
        val completed: Boolean = false
    ) {
        val progressFraction: Float
            get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    }

    private val lock = Any()
    private var cache: MutableMap<String, Record>? = null

    /** 生成稳定键：同一分享下同文件共享同一条观看进度 */
    fun keyOf(shareId: String, fid: String): String = "$shareId|$fid"

    /** 读取续播起点（毫秒）；未看过或已看完则返回 0 */
    fun resumePositionMs(shareId: String, fid: String): Long = synchronized(lock) {
        val rec = loadUnlocked()[keyOf(shareId, fid)] ?: return 0L
        if (rec.completed || rec.positionMs < MIN_RESUME_MS) 0L else rec.positionMs
    }

    /** 读取单条记录（供选集面板显示「已看完」或进度百分比） */
    fun recordFor(shareId: String, fid: String): Record? = synchronized(lock) {
        loadUnlocked()[keyOf(shareId, fid)]
    }

    /** 返回当前所有记忆快照（供 UI 快速渲染进度） */
    fun snapshot(): Map<String, Record> = synchronized(lock) {
        loadUnlocked().toMap()
    }

    /**
     * 更新播放进度：
     * - [positionMs] < [MIN_RESUME_MS] 且未完成：忽略，不覆盖旧记录；
     * - 距离结尾不足 [END_THRESHOLD_MS]（或占比 >= 96%）：标记为 [Record.completed] = true；
     * - 其余情况保存当前位置用于续播。
     */
    fun saveProgress(shareId: String, fid: String, positionMs: Long, durationMs: Long) {
        if (shareId.isBlank() || fid.isBlank()) return
        val pos = positionMs.coerceAtLeast(0L)
        val dur = durationMs.coerceAtLeast(0L)
        val nearEnd = dur > 0L && (dur - pos <= END_THRESHOLD_MS || pos.toDouble() / dur.toDouble() >= 0.96)
        if (!nearEnd && pos < MIN_RESUME_MS) return

        synchronized(lock) {
            val map = loadUnlocked()
            map[keyOf(shareId, fid)] = Record(
                positionMs = if (nearEnd && dur > 0L) dur else pos,
                durationMs = dur,
                updatedAt = System.currentTimeMillis(),
                completed = nearEnd
            )
            trimUnlocked(map)
            persistUnlocked(map)
        }
    }

    /** 显式标记为已播完（播完连播触发时调用） */
    fun markCompleted(shareId: String, fid: String, durationMs: Long) {
        if (shareId.isBlank() || fid.isBlank()) return
        synchronized(lock) {
            val map = loadUnlocked()
            val dur = durationMs.coerceAtLeast(0L)
            map[keyOf(shareId, fid)] = Record(
                positionMs = dur,
                durationMs = dur,
                updatedAt = System.currentTimeMillis(),
                completed = true
            )
            trimUnlocked(map)
            persistUnlocked(map)
        }
    }

    /** 清除某条续播记录（用户点「从头播放」时重置） */
    fun clearRecord(shareId: String, fid: String) {
        synchronized(lock) {
            val map = loadUnlocked()
            if (map.remove(keyOf(shareId, fid)) != null) {
                persistUnlocked(map)
            }
        }
    }

    // ---- 播放器全局偏好 ----

    var preferredPlayMode: VideoPlayMode
        get() = VideoPlayMode.fromId(runCatching { prefsProvider().get(KEY_PLAY_MODE, null) }.getOrNull())
        set(value) {
            runCatching { prefsProvider().put(KEY_PLAY_MODE, value.id) }
        }

    var preferredRate: Double
        get() = runCatching { prefsProvider().getDouble(KEY_RATE, 1.0) }
            .getOrDefault(1.0)
            .coerceIn(0.5, 3.0)
        set(value) {
            runCatching { prefsProvider().putDouble(KEY_RATE, value.coerceIn(0.5, 3.0)) }
        }

    var preferredVolume: Float
        get() = runCatching { prefsProvider().getFloat(KEY_VOLUME, 1.0f) }
            .getOrDefault(1.0f)
            .coerceIn(0f, 1f)
        set(value) {
            runCatching { prefsProvider().putFloat(KEY_VOLUME, value.coerceIn(0f, 1f)) }
        }

    var preferredAspectMode: VideoAspectMode
        get() = VideoAspectMode.fromId(runCatching { prefsProvider().get(KEY_ASPECT, null) }.getOrNull())
        set(value) {
            runCatching { prefsProvider().put(KEY_ASPECT, value.id) }
        }

    private fun loadUnlocked(): MutableMap<String, Record> {
        cache?.let { return it }
        val map = LinkedHashMap<String, Record>()
        runCatching {
            val raw = prefsProvider().get(KEY_HISTORY_JSON, null)?.trim().orEmpty()
            if (raw.isNotEmpty()) {
                val root = JSONObject(raw)
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val obj = root.optJSONObject(k) ?: continue
                    map[k] = Record(
                        positionMs = obj.optLong("p", 0L).coerceAtLeast(0L),
                        durationMs = obj.optLong("d", 0L).coerceAtLeast(0L),
                        updatedAt = obj.optLong("t", 0L),
                        completed = obj.optBoolean("c", false)
                    )
                }
            }
        }
        cache = map
        return map
    }

    private fun trimUnlocked(map: MutableMap<String, Record>) {
        if (map.size <= MAX_ENTRIES) return
        val toRemove = map.entries
            .sortedBy { it.value.updatedAt }
            .take(map.size - MAX_ENTRIES)
            .map { it.key }
        toRemove.forEach { map.remove(it) }
    }

    private fun persistUnlocked(map: Map<String, Record>) {
        runCatching {
            val root = JSONObject()
            map.forEach { (k, rec) ->
                root.put(
                    k,
                    JSONObject()
                        .put("p", rec.positionMs)
                        .put("d", rec.durationMs)
                        .put("t", rec.updatedAt)
                        .put("c", rec.completed)
                )
            }
            prefsProvider().put(KEY_HISTORY_JSON, root.toString())
        }
    }

    companion object {
        val shared: VideoPlaybackHistory by lazy { VideoPlaybackHistory() }

        private const val MAX_ENTRIES = 160
        private const val MIN_RESUME_MS = 5_000L
        private const val END_THRESHOLD_MS = 15_000L

        private const val KEY_HISTORY_JSON = "netdisk_video_history_v1"
        private const val KEY_PLAY_MODE = "netdisk_video_play_mode"
        private const val KEY_RATE = "netdisk_video_rate"
        private const val KEY_VOLUME = "netdisk_video_volume"
        private const val KEY_ASPECT = "netdisk_video_aspect"
    }
}
