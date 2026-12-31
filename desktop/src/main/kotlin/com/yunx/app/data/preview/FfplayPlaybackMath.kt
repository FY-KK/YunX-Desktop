package com.yunx.app.data.preview

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 腾讯视频风格连播模式。
 */
enum class VideoPlayMode(val id: String, val label: String, val shortLabel: String) {
    /** 自动连播下一集（默认，播完后倒计时 3 秒切下一集） */
    AUTO_NEXT("auto_next", "自动连播", "连播"),

    /** 单集循环（播完自动重播本集） */
    REPEAT_ONE("repeat_one", "单集循环", "单循"),

    /** 列表循环（播完最后一集自动回到第 1 集） */
    REPEAT_ALL("repeat_all", "列表循环", "循播"),

    /** 播完暂停（仅播完当前集） */
    STOP_AFTER_ONE("stop_one", "播完暂停", "单集");

    fun next(): VideoPlayMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromId(id: String?): VideoPlayMode =
            entries.firstOrNull { it.id == id } ?: AUTO_NEXT
    }
}

/**
 * 视频画面显示比例模式。
 */
enum class VideoAspectMode(val id: String, val label: String) {
    /** 保持原始比例自适应窗口 */
    FIT("fit", "适应"),

    /** 强制 16:9 宽屏 */
    RATIO_16_9("16_9", "16:9"),

    /** 强制 4:3 经典屏 */
    RATIO_4_3("4_3", "4:3"),

    /** 铺满视口（JavaFX 关闭保比例，FFplay 按当前视口宽高设 DAR） */
    FILL("fill", "铺满");

    companion object {
        fun fromId(id: String?): VideoAspectMode =
            entries.firstOrNull { it.id == id } ?: FIT
    }
}

/**
 * FFplay 倍速滤镜、音量步进与变速时间轴换算（纯算法，可单测验证）。
 */
object FfplayPlaybackMath {

    /** 腾讯视频风格常用倍速档位 */
    val SUPPORTED_RATES: List<Double> = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0)

    /** SDL2 音量最大值（与 FFmpeg fftools/ffplay.c `SDL_MIX_MAXVOLUME` 一致） */
    private const val SDL_MIX_MAXVOLUME = 128

    /** ffplay 按 `9`/`0` 键每次调节的音量步进（dB，与 ffplay.c `SDL_VOLUME_STEP` 一致） */
    private const val SDL_VOLUME_STEP_DB = 0.75

    /**
     * 构造 FFplay 视频滤镜 `-vf` 字符串；无需滤镜时返回 null。
     *
     * 关键点：倍速必须用 `setpts=STARTPTS+(PTS-STARTPTS)/rate` 而不是 `setpts=PTS/rate`！
     * 因为输入定位 `-ss 30` 后，第一帧 PTS 约为 30s，音频 `atempo` 滤镜会从 `origin = 30s`
     * 起按墙钟推进输出 PTS；若视频用 `PTS/2.0`，首帧视频 PTS 会变成 15s 导致 15s 音画不同步。
     * 锚定 `STARTPTS` 后，音视频首帧 PTS 完全一致、同步精度极高。
     */
    fun buildVideoFilter(
        rate: Double,
        aspectMode: VideoAspectMode,
        viewportWidth: Int = 0,
        viewportHeight: Int = 0
    ): String? {
        val filters = mutableListOf<String>()
        val clampedRate = rate.coerceIn(0.5, 4.0)
        if (abs(clampedRate - 1.0) > 0.005) {
            val formatted = formatFilterNumber(clampedRate)
            filters += "setpts=STARTPTS+(PTS-STARTPTS)/$formatted"
        }
        when (aspectMode) {
            VideoAspectMode.FIT -> Unit
            VideoAspectMode.RATIO_16_9 -> filters += "setdar=16/9"
            VideoAspectMode.RATIO_4_3 -> filters += "setdar=4/3"
            VideoAspectMode.FILL -> {
                if (viewportWidth > 0 && viewportHeight > 0) {
                    filters += "setdar=$viewportWidth/$viewportHeight"
                }
            }
        }
        return filters.takeIf { it.isNotEmpty() }?.joinToString(",")
    }

    /**
     * 构造 FFplay 音频变速滤镜 `-af` 字符串（将倍率拆分为全部落在 `[0.5, 2.0]` 的 `atempo` 级联，
     * 兼容新老所有 FFmpeg 版本；1.0x 返回 null）。
     */
    fun buildAudioFilter(rate: Double): String? {
        val clamped = rate.coerceIn(0.5, 4.0)
        if (abs(clamped - 1.0) <= 0.005) return null
        val stages = mutableListOf<Double>()
        var remaining = clamped
        while (remaining > 2.0 + 1e-6) {
            stages += 2.0
            remaining /= 2.0
        }
        while (remaining < 0.5 - 1e-6) {
            stages += 0.5
            remaining /= 0.5
        }
        stages += remaining
        return stages.joinToString(",") { "atempo=${formatFilterNumber(it)}" }
    }

    /** 0.0..1.0 音量转 FFplay `-volume`（0..100） */
    fun toFfplayVolumePercent(volume: Float): Int =
        (volume.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)

    /** FFplay 启动时的内部 SDL 音量（0..128） */
    fun toSdlVolume(volume: Float): Int =
        ((SDL_MIX_MAXVOLUME * toFfplayVolumePercent(volume)) / 100).coerceIn(0, SDL_MIX_MAXVOLUME)

    /**
     * 精确复现 `ffplay.c` 的 `update_volume(sign, 0.75)` 单步结果。
     */
    internal fun stepSdlVolume(current: Int, sign: Int): Int {
        val clamped = current.coerceIn(0, SDL_MIX_MAXVOLUME)
        val levelDb = if (clamped > 0) {
            20.0 * ln(clamped / SDL_MIX_MAXVOLUME.toDouble()) / ln(10.0)
        } else {
            -1000.0
        }
        val next = (SDL_MIX_MAXVOLUME * 10.0.pow((levelDb + sign * SDL_VOLUME_STEP_DB) / 20.0)).roundToInt()
        val stepped = if (clamped == next) clamped + sign else next
        return stepped.coerceIn(0, SDL_MIX_MAXVOLUME)
    }

    /**
     * 计算将 ffplay 运行时音量从 [currentSdlVolume] 调至 [targetSdlVolume] 所需的按键序列：
     * 返回 `Pair(steps, resultingSdlVolume)`，正数表示按 `0`（音量+）次数，负数表示按 `9`（音量-）次数。
     */
    fun planVolumeKeySteps(currentSdlVolume: Int, targetSdlVolume: Int): Pair<Int, Int> {
        val target = targetSdlVolume.coerceIn(0, SDL_MIX_MAXVOLUME)
        var cur = currentSdlVolume.coerceIn(0, SDL_MIX_MAXVOLUME)
        if (cur == target) return 0 to cur
        val sign = if (target > cur) 1 else -1
        var steps = 0
        // 最多 64 步足以跨越 0..128 整个动态范围
        while (steps < 64) {
            val next = stepSdlVolume(cur, sign)
            if (abs(next - target) >= abs(cur - target)) break
            cur = next
            steps++
            if (cur == target) break
        }
        return (steps * sign) to cur
    }

    private fun formatFilterNumber(v: Double): String {
        val s = String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
        return if (s.isEmpty() || s == "-0") "0" else s
    }
}

/**
 * FFplay 倍速播放时的真实媒体时间轴追踪器。
 *
 * - 当倍速为 1.0x 且 ffplay 汇报的时间与起始 `-ss` 接近时，直接沿用 ffplay 汇报的绝对媒体时间；
 * - 当启用倍速滤镜（`setpts` + `atempo`）或容器在 `-ss` 后将 PTS 归零时，记录首帧汇报点
 *   `baseReportedMs`，用 `startMs + (reportedMs - baseReportedMs) * rate` 还原真实媒体进度。
 */
internal class FfplayTimelineTracker(
    private val startMs: Long,
    private val rate: Double
) {
    private var baseReportedMs: Long? = null
    private var lastPositionMs: Long = startMs.coerceAtLeast(0L)

    fun onReportedSeconds(seconds: Double, durationMs: Long): Long {
        if (!seconds.isFinite() || seconds < 0.0) return lastPositionMs
        val reportedMs = (seconds * 1000.0).toLong()
        val base = baseReportedMs ?: reportedMs.also { baseReportedMs = it }
        val isNormalSpeed = abs(rate - 1.0) <= 0.005
        val computed = if (isNormalSpeed && abs(base - startMs) <= 5_000L) {
            reportedMs
        } else {
            val elapsed = (reportedMs - base).coerceAtLeast(0L)
            startMs + (elapsed * rate).toLong()
        }
        val clamped = if (durationMs > 0L) computed.coerceIn(0L, durationMs) else computed.coerceAtLeast(0L)
        lastPositionMs = clamped
        return clamped
    }
}
