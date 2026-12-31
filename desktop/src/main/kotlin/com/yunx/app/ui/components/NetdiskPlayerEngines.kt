package com.yunx.app.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.sun.jna.platform.win32.WinDef
import com.yunx.app.data.preview.FfplayManager
import com.yunx.app.data.preview.FfplayPlaybackMath
import com.yunx.app.data.preview.FfplayTimelineTracker
import com.yunx.app.data.preview.FfplayWindowFx
import com.yunx.app.data.preview.HlsPreviewSession
import com.yunx.app.data.preview.NetdiskMp4PreviewSession
import com.yunx.app.data.preview.NetdiskResolvedVideoStream
import com.yunx.app.data.preview.NetdiskStreamProxy
import com.yunx.app.data.preview.NetdiskVideoCatalog
import com.yunx.app.data.preview.VideoAspectMode
import com.yunx.app.util.Log
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.layout.Background
import javafx.scene.layout.BackgroundFill
import javafx.scene.layout.StackPane
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.MediaView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import javax.swing.SwingUtilities
import kotlin.math.abs

/**
 * 网盘在线播放器的统一内核控制接口（FFplay 流式引擎与 JavaFX 内置兜底引擎共用）。
 */
internal interface NetdiskPlaybackEngine {
    val playing: Boolean
    val positionMs: Long
    val durationMs: Long
    val volume: Float
    val muted: Boolean
    val rate: Double
    val aspectMode: VideoAspectMode
    val error: String?
    val statusText: String
    val bufferSpeedBps: Long
    val bufferedFraction: Float
    val finished: Boolean
    val requiresFfplayInstall: Boolean

    fun togglePlay()
    fun seekTo(ms: Long)
    fun seekRelative(deltaMs: Long)
    fun updateVolume(value: Float)
    fun toggleMute()
    fun updateRate(newRate: Double)
    fun updateAspectMode(mode: VideoAspectMode)
    fun restart()
    fun dispose()
}

// =========================================================================
// 1. FFplay 引擎（推荐）：本地 HTTP Range 代理 + 边下边播 + 倍速 + 音量 + 画面比例 + 连播
// =========================================================================

internal class NetdiskFfplayEngine(
    private val exe: File,
    private val stream: NetdiskResolvedVideoStream,
    private val initialStartMs: Long,
    initialRate: Double,
    initialVolume: Float,
    initialAspectMode: VideoAspectMode,
    private val onRefreshStream: suspend () -> NetdiskResolvedVideoStream?,
    private val onNaturalEnd: (Long) -> Unit,
    private val onNotice: (String) -> Unit
) : NetdiskPlaybackEngine {

    override var playing by mutableStateOf(true)
        private set
    override var positionMs by mutableStateOf(initialStartMs.coerceAtLeast(0L))
        private set
    override var durationMs by mutableStateOf(0L)
        private set
    override var volume by mutableStateOf(initialVolume.coerceIn(0f, 1f))
        private set
    override var muted by mutableStateOf(initialVolume <= 0.001f)
        private set
    override var rate by mutableStateOf(initialRate.coerceIn(0.5, 3.0))
        private set
    override var aspectMode by mutableStateOf(initialAspectMode)
        private set
    override var error by mutableStateOf<String?>(null)
        private set
    override var statusText by mutableStateOf("正在连接网盘视频流…")
        private set
    override var bufferSpeedBps by mutableStateOf(0L)
        private set
    override val bufferedFraction: Float = 0f
    override var finished by mutableStateOf(false)
        private set
    override val requiresFfplayInstall: Boolean = false

    /** 是否已成功嵌入应用窗口：null = 加载中，true = 已嵌入，false = 独立窗口 */
    var embedded by mutableStateOf<Boolean?>(null)
        private set

    /** seek / 倍速切换期间保留的最后一帧，防止黑屏闪烁 */
    var frozenFrame by mutableStateOf<ImageBitmap?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var proxyReg: NetdiskStreamProxy.Registration? = null
    private var playbackUrl: String = stream.url
    private var useProxy: Boolean = false

    private var process: Process? = null
    private var window: WinDef.HWND? = null
    private var bounds: IntArray? = null
    private var startMs: Long = initialStartMs.coerceAtLeast(0L)
    private var tracker = FfplayTimelineTracker(startMs, rate)
    private var currentSdlVolume: Int = FfplayPlaybackMath.toSdlVolume(volume)
    private var seenPlayback = false
    private var lastFailure: String? = null
    private var fallbackAttempted = false
    private var pendingSeekJob: Job? = null
    private var pendingSeekTargetMs: Long? = null
    private var disposed = false

    fun start() {
        setupProxy()
        startSpeedMonitor()
        startAt(startMs)
    }

    private fun setupProxy() {
        if (stream.isHls) {
            // HLS（m3u8）的分片路径由 ffplay 自己按原始域名解析，直接走直链
            useProxy = false
            playbackUrl = stream.url
            return
        }
        runCatching {
            val reg = NetdiskStreamProxy.shared.register(
                source = NetdiskStreamProxy.UpstreamSource(
                    url = stream.url,
                    headers = stream.headers,
                    fileName = stream.file.fname,
                    contentLengthHint = stream.size
                ),
                onRefresh = {
                    val refreshed = onRefreshStream() ?: return@register null
                    NetdiskStreamProxy.UpstreamSource(
                        url = refreshed.url,
                        headers = refreshed.headers,
                        fileName = refreshed.file.fname,
                        contentLengthHint = refreshed.size
                    )
                }
            )
            proxyReg = reg
            playbackUrl = reg.localUrl
            useProxy = true
        }.onFailure {
            Log.w(TAG, "本地代理注册失败，回退直连 ffplay: ${it.message}")
            useProxy = false
            playbackUrl = stream.url
        }
    }

    private fun startSpeedMonitor() {
        scope.launch {
            while (!disposed) {
                delay(600)
                val reg = proxyReg
                bufferSpeedBps = reg?.currentBytesPerSecond() ?: 0L
            }
        }
    }

    override fun restart() {
        finished = false
        fallbackAttempted = false
        startAt(if (durationMs > 0 && positionMs >= durationMs - 1000L) 0L else positionMs)
    }

    override fun togglePlay() {
        if (finished) {
            finished = false
            startAt(0L)
            return
        }
        playing = !playing
        sendKey(VK_P)
    }

    override fun seekTo(ms: Long) {
        if (disposed) return
        pendingSeekJob?.cancel()
        pendingSeekTargetMs = null
        finished = false
        val target = if (durationMs > 0L) ms.coerceIn(0L, durationMs) else ms.coerceAtLeast(0L)
        captureCurrentFrame()
        startAt(target)
    }

    override fun seekRelative(deltaMs: Long) {
        if (disposed) return
        finished = false
        val base = pendingSeekTargetMs ?: positionMs
        val target = (base + deltaMs).let {
            if (durationMs > 0L) it.coerceIn(0L, durationMs) else it.coerceAtLeast(0L)
        }
        pendingSeekTargetMs = target
        positionMs = target
        // 防抖合并连续按键（如连按 3 次 → = 一次定位 +30s）
        pendingSeekJob?.cancel()
        pendingSeekJob = scope.launch {
            delay(220)
            val finalTarget = pendingSeekTargetMs ?: return@launch
            pendingSeekTargetMs = null
            captureCurrentFrame()
            startAt(finalTarget)
        }
    }

    override fun updateVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        volume = clamped
        val wantMuted = clamped <= 0.001f
        if (wantMuted && !muted) {
            muted = true
            sendKey(VK_M)
            return
        }
        if (!wantMuted && muted) {
            muted = false
            sendKey(VK_M)
        }
        val targetSdl = FfplayPlaybackMath.toSdlVolume(clamped)
        val (steps, resulting) = FfplayPlaybackMath.planVolumeKeySteps(currentSdlVolume, targetSdl)
        currentSdlVolume = resulting
        if (steps != 0) {
            val vk = if (steps > 0) VK_0 else VK_9
            repeat(abs(steps)) { sendKey(vk) }
        }
    }

    override fun toggleMute() {
        muted = !muted
        sendKey(VK_M)
    }

    override fun updateRate(newRate: Double) {
        val clamped = newRate.coerceIn(0.5, 3.0)
        if (abs(clamped - rate) < 0.005) return
        rate = clamped
        if (disposed || finished) return
        captureCurrentFrame()
        startAt(positionMs)
    }

    override fun updateAspectMode(mode: VideoAspectMode) {
        if (mode == aspectMode) return
        aspectMode = mode
        if (disposed || finished) return
        captureCurrentFrame()
        startAt(positionMs)
    }

    /**
     * 全屏切换后按宿主实际客户区尺寸二次校准子窗口（保障 100% 铺满屏幕，杜绝边缘留黑与缩放滞后）。
     */
    fun syncFullClientBounds() {
        if (disposed || embedded != true) return
        val child = window ?: return
        val parent = FfplayManager.hostWindowHandle(PreviewFullscreen.window) ?: return
        val (cw, ch) = FfplayWindowFx.getClientSize(parent) ?: return
        bounds = intArrayOf(0, 0, cw, ch)
        FfplayWindowFx.moveWindow(child, 0, 0, cw, ch)
    }

    fun updateBounds(x: Int, y: Int, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val prev = bounds
        if (prev != null && prev[0] == x && prev[1] == y && prev[2] == w && prev[3] == h) return
        bounds = intArrayOf(x, y, w, h)
        if (embedded == true) {
            window?.let { FfplayWindowFx.moveWindow(it, x, y, w, h) }
        }
    }

    private fun captureCurrentFrame() {
        window?.let { FfplayWindowFx.captureWindow(it) }
            ?.let { frozenFrame = it.toComposeImageBitmap() }
    }

    private fun startAt(ms: Long) {
        if (disposed) return
        stopProcess()
        startMs = ms.coerceAtLeast(0L)
        tracker = FfplayTimelineTracker(startMs, rate)
        embedded = null
        positionMs = startMs
        playing = true
        finished = false
        error = null
        seenPlayback = false
        lastFailure = null
        statusText = if (startMs > 0L) "正在定位到 ${formatTime(startMs)}…" else "正在缓冲网盘视频…"

        val volPercent = if (muted) 0 else FfplayPlaybackMath.toFfplayVolumePercent(volume)
        currentSdlVolume = FfplayPlaybackMath.toSdlVolume(if (muted) 0f else volume)
        val b = bounds
        val cmd = FfplayManager.buildCommand(
            exe = exe,
            url = playbackUrl,
            headers = if (useProxy) emptyMap() else stream.headers,
            title = NetdiskVideoCatalog.displayTitle(stream.file.fname),
            startMs = startMs,
            rate = rate,
            volumePercent = volPercent,
            aspectMode = aspectMode,
            viewportWidth = b?.getOrNull(2) ?: 0,
            viewportHeight = b?.getOrNull(3) ?: 0,
            skipHeaders = useProxy
        )
        val p = try {
            val pb = ProcessBuilder(cmd)
            // 强制使用 SDL2 Direct3D11 渲染后端：
            // 默认 direct3d (D3D9) 在父窗口切换全屏或大跨度缩放时极易触发 D3DERR_DEVICELOST 导致画面定格仅剩声音；
            // direct3d11 使用 DXGI 交换链，全屏/窗口无缝缩放不卡帧、不定格。
            if (FfplayManager.isWindows()) {
                pb.environment()["SDL_RENDER_DRIVER"] = "direct3d11"
            }
            pb.start()
        } catch (t: Throwable) {
            Log.e(TAG, "ffplay 启动失败: ${t.message}")
            error = "无法启动 FFplay：${t.message ?: "未知错误"}"
            return
        }
        process = p
        FfplayManager.registerProcess(p)
        Thread({ readLog(p) }, "yunx-nd-ffplay-log").apply { isDaemon = true }.start()
        scope.launch { watchExit(p) }
        scope.launch { embedWindow(p) }
    }

    private fun readLog(p: Process) {
        try {
            BufferedReader(InputStreamReader(p.errorStream, StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    val raw = reader.readLine() ?: break
                    if (disposed || process !== p) return
                    val line = ANSI.replace(raw, "")
                    DURATION.find(line)?.let { m ->
                        val h = m.groupValues[1].toLongOrNull() ?: 0L
                        val min = m.groupValues[2].toLongOrNull() ?: 0L
                        val sec = m.groupValues[3].toDoubleOrNull() ?: 0.0
                        val dur = (h * 3600 + min * 60) * 1000 + (sec * 1000).toLong()
                        if (dur > 0L) durationMs = dur
                    }
                    POSITION.find(line)?.let { m ->
                        m.groupValues[1].toDoubleOrNull()?.let { seconds ->
                            positionMs = tracker.onReportedSeconds(seconds, durationMs)
                            if (!seenPlayback) {
                                seenPlayback = true
                                statusText = ""
                            }
                        }
                    }
                    if (FAILURE.containsMatchIn(line)) lastFailure = line.trim()
                }
            }
        } catch (_: Throwable) {
            // 进程退出或关闭流时自然结束
        }
    }

    private suspend fun embedWindow(p: Process) {
        if (!FfplayManager.isWindows()) {
            if (process === p && !disposed) {
                embedded = false
                frozenFrame = null
                statusText = "FFplay 已在独立窗口播放"
            }
            return
        }
        val startedAt = System.currentTimeMillis()
        var hinted = false
        while (!disposed && process === p) {
            val child = FfplayWindowFx.findWindowForProcess(p.pid())
            val parent = FfplayManager.hostWindowHandle(PreviewFullscreen.window)
            val b = bounds
            if (child != null && parent != null && b != null && b[2] > 0 && b[3] > 0) {
                window = child
                val ok = FfplayWindowFx.embed(
                    child, parent, b[0], b[1], b[2], b[3],
                    disableChildInput = true
                )
                if (disposed || process !== p) return
                embedded = ok
                frozenFrame = null
                if (ok) {
                    statusText = ""
                } else {
                    FfplayWindowFx.revealWindow(child)
                    statusText = "FFplay 已在独立窗口播放"
                }
                return
            }
            val waited = System.currentTimeMillis() - startedAt
            if (!hinted && waited >= EMBED_HINT_MS) {
                hinted = true
                statusText = "正在缓冲首帧画面…"
            }
            if (embedded == null && waited >= EMBED_GIVE_UP_MS) {
                embedded = false
                frozenFrame = null
                statusText = "网盘缓冲较慢，仍在后台等待起播…"
            }
            if (!p.isAlive && child == null) break
            delay(50)
        }
        if (disposed || process !== p) return
        if (embedded == true) return
        embedded = false
        frozenFrame = null
        FfplayWindowFx.findWindowForProcess(p.pid())?.let { FfplayWindowFx.revealWindow(it) }
    }

    private suspend fun watchExit(p: Process) {
        val code = try {
            p.waitFor()
        } catch (_: Throwable) {
            return
        }
        if (process !== p) return
        process = null
        window = null
        FfplayManager.unregisterProcess(p)
        playing = false
        if (disposed) return

        when {
            code == 0 && seenPlayback -> {
                if (durationMs > 0L) positionMs = durationMs
                finished = true
                embedded = false
                frozenFrame = null
                statusText = "本集已播放完毕"
                val finalDur = durationMs
                withContext(Dispatchers.Main) { onNaturalEnd(finalDur) }
            }
            !seenPlayback && !fallbackAttempted &&
                (abs(rate - 1.0) > 0.005 || aspectMode != VideoAspectMode.FIT) -> {
                // 极少数无音轨或特殊编码文件可能拒绝滤镜链，自动回退 1.0x 原比例重播
                fallbackAttempted = true
                rate = 1.0
                aspectMode = VideoAspectMode.FIT
                withContext(Dispatchers.Main) {
                    onNotice("当前视频不支持变速滤镜，已自动回退 1.0x 原速播放")
                }
                startAt(startMs)
            }
            error == null && !seenPlayback -> {
                embedded = false
                frozenFrame = null
                error = lastFailure ?: "在线播放失败（退出码 $code），直链可能已过期或网络受限"
            }
            else -> {
                embedded = false
                frozenFrame = null
            }
        }
    }

    private fun sendKey(vk: Int) {
        val w = window ?: return
        FfplayWindowFx.sendKey(w, vk, keyUp = false)
        FfplayWindowFx.sendKey(w, vk, keyUp = true)
    }

    private fun stopProcess() {
        val p = process ?: return
        process = null
        window = null
        FfplayManager.unregisterProcess(p)
        runCatching { p.destroy() }
    }

    override fun dispose() {
        disposed = true
        pendingSeekJob?.cancel()
        stopProcess()
        runCatching { proxyReg?.close() }
        proxyReg = null
        scope.cancel()
    }

    private companion object {
        const val TAG = "YunX-NdFfplay"
        val ANSI = Regex("\\x1b\\[[0-9;?]*[A-Za-z]")
        val DURATION = Regex("""Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)""")
        val POSITION = Regex("""(\d+\.\d+)\s+[AM]-V:""")
        val FAILURE = Regex(
            "(?i)(HTTP error|Server returned|Failed to open|Invalid data found|" +
                "No such file|Connection refused|403 Forbidden|401 Unauthorized|404 Not Found|End of file)"
        )
        const val EMBED_HINT_MS = 4_000L
        const val EMBED_GIVE_UP_MS = 45_000L
        const val VK_P = 0x50
        const val VK_M = 0x4D
        const val VK_0 = 0x30
        const val VK_9 = 0x39
    }
}

// =========================================================================
// 2. JavaFX 内置兜底引擎（无需外部 FFmpeg）：原生无重启倍速 / 音量 / 比例 / 播完连播
// =========================================================================

internal class NetdiskJavaFxEngine(
    val panel: JFXPanel,
    private val stream: NetdiskResolvedVideoStream,
    private val initialStartMs: Long,
    initialRate: Double,
    initialVolume: Float,
    initialAspectMode: VideoAspectMode,
    private val onNaturalEnd: (Long) -> Unit
) : NetdiskPlaybackEngine {

    override var playing by mutableStateOf(false)
        private set
    override var positionMs by mutableStateOf(initialStartMs.coerceAtLeast(0L))
        private set
    override var durationMs by mutableStateOf(0L)
        private set
    override var volume by mutableStateOf(initialVolume.coerceIn(0f, 1f))
        private set
    override var muted by mutableStateOf(initialVolume <= 0.001f)
        private set
    override var rate by mutableStateOf(initialRate.coerceIn(0.5, 3.0))
        private set
    override var aspectMode by mutableStateOf(initialAspectMode)
        private set
    override var error by mutableStateOf<String?>(null)
        private set
    override var statusText by mutableStateOf("正在缓冲视频…")
        private set
    override var bufferSpeedBps by mutableStateOf(0L)
        private set
    override var bufferedFraction by mutableStateOf(0f)
        private set
    override var finished by mutableStateOf(false)
        private set
    override var requiresFfplayInstall by mutableStateOf(false)
        private set

    var readyToRender by mutableStateOf(false)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mp4Session: NetdiskMp4PreviewSession? = null
    private var hlsSession: HlsPreviewSession? = null
    private var player: MediaPlayer? = null
    private var mediaView: MediaView? = null
    private var sceneWidth = 0.0
    private var sceneHeight = 0.0
    private var disposed = false

    private var desiredMs: Long? = null
    private var activeTargetMs: Long? = null
    private var resumeAfterSeek = false
    private var desiredRate = rate
    private var seekTimeout: javafx.animation.PauseTransition? = null

    fun start() {
        val ext = NetdiskVideoCatalog.extensionOf(stream.file.fname)
        if (!stream.isHls && !NetdiskVideoCatalog.isJavaFxCompatible(stream.file.fname)) {
            requiresFfplayInstall = true
            error = "内置播放器暂不支持 .${ext.uppercase()} 格式，下载 FFmpeg 精简版引擎后即可流畅在线播放全部格式（支持 MKV / 4K / 真·边下边播）"
            return
        }
        scope.launch {
            statusText = "正在连接网盘缓冲视频…"
            val uriResult = withContext(Dispatchers.IO + NonCancellable) {
                if (stream.isHls) {
                    val s = HlsPreviewSession.prepare(stream.url, stream.headers)
                    if (s != null) {
                        hlsSession = s
                        Result.success(s.uri)
                    } else {
                        Result.failure(IllegalStateException("HLS 视频流准备失败，建议使用 FFplay 引擎"))
                    }
                } else {
                    NetdiskMp4PreviewSession.prepare(
                        sourceUrl = stream.url,
                        headers = stream.headers,
                        fileName = stream.file.fname,
                        onProgress = { dl, total, bps ->
                            bufferSpeedBps = bps
                            if (total > 0L) {
                                bufferedFraction = (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            }
                            if (!readyToRender) {
                                val pct = if (total > 0L) " (${(dl * 100 / total).coerceAtMost(100)}%)" else ""
                                statusText = "正在缓冲 ${formatBytes(dl)}$pct…"
                            }
                        }
                    ).also { res ->
                        res.getOrNull()?.let { mp4Session = it }
                    }.map { it.uri }
                }
            }
            if (disposed) {
                closeSessions()
                return@launch
            }
            uriResult.onSuccess { uri ->
                openMedia(uri)
                // 持续同步后台缓冲速度与缓冲进度条
                launch {
                    while (!disposed) {
                        delay(500)
                        mp4Session?.let { s ->
                            bufferSpeedBps = if (s.isFinished) 0L else s.speedBytesPerSec
                            if (s.totalBytes > 0L) {
                                bufferedFraction = (s.downloadedBytes.toFloat() / s.totalBytes.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                    }
                }
            }.onFailure { e ->
                error = e.message ?: "视频缓冲失败，可尝试安装 FFplay 引擎直接边下边播"
                requiresFfplayInstall = true
            }
        }
    }

    private fun openMedia(uri: String) {
        ensureJavaFxInitialized()
        Platform.runLater {
            if (disposed) return@runLater
            runCatching {
                val loaded = Media(uri)
                val fxPlayer = MediaPlayer(loaded)
                player = fxPlayer

                val view = MediaView(fxPlayer)
                mediaView = view
                panel.background = java.awt.Color.BLACK
                panel.addComponentListener(object : ComponentAdapter() {
                    override fun componentResized(event: ComponentEvent) {
                        Platform.runLater { applyScene(force = false) }
                    }
                })

                loaded.errorProperty().addListener { _, _, err ->
                    if (err != null) {
                        error = "视频解码失败：${err.message}（可能是 H.265/HEVC 编码，建议安装 FFplay 引擎）"
                        requiresFfplayInstall = true
                    }
                }
                fxPlayer.setOnError {
                    val e = fxPlayer.error
                    error = "播放出错：${e?.message ?: "未知错误"}"
                }
                fxPlayer.setOnReady {
                    val dur = fxToMillis(loaded.duration)
                    durationMs = dur
                    fxPlayer.volume = volume.toDouble()
                    fxPlayer.isMute = muted
                    fxPlayer.rate = desiredRate
                    readyToRender = true
                    statusText = ""
                    if (initialStartMs > 0L && (dur <= 0L || initialStartMs < dur - 2000L)) {
                        fxPlayer.seek(javafx.util.Duration.millis(initialStartMs.toDouble()))
                    }
                    fxPlayer.play()
                }
                fxPlayer.setOnEndOfMedia {
                    if (disposed) return@setOnEndOfMedia
                    if (durationMs > 0L) positionMs = durationMs
                    playing = false
                    finished = true
                    val finalDur = durationMs
                    scope.launch(Dispatchers.Main) { onNaturalEnd(finalDur) }
                }
                fxPlayer.currentTimeProperty().addListener { _, _, time ->
                    val ms = fxToMillis(time)
                    positionMs = ms
                    val target = activeTargetMs
                    if (target != null && abs(ms - target) <= SEEK_TOLERANCE_MS) {
                        finishSeek(fxPlayer)
                    }
                }
                fxPlayer.statusProperty().addListener { _, _, status ->
                    playing = status == MediaPlayer.Status.PLAYING
                }
                fxPlayer.muteProperty().addListener { _, _, v -> muted = v }
                fxPlayer.rateProperty().addListener { _, _, v -> rate = v.toDouble() }

                durationMs = fxToMillis(loaded.duration)
                applyScene(force = true)
            }.onFailure {
                error = "内置播放器初始化失败：${it.message}"
            }
        }
    }

    private fun applyScene(force: Boolean) {
        val view = mediaView ?: return
        val w = panel.width.toDouble()
        val h = panel.height.toDouble()
        if (w <= 0.0 || h <= 0.0) return
        if (!force && w == sceneWidth && h == sceneHeight) return
        sceneWidth = w
        sceneHeight = h

        val root = StackPane(view).apply {
            background = Background(BackgroundFill(javafx.scene.paint.Color.BLACK, null, null))
        }
        val scene = Scene(root, w, h)
        view.fitWidthProperty().unbind()
        view.fitHeightProperty().unbind()
        when (aspectMode) {
            VideoAspectMode.FIT -> {
                view.isPreserveRatio = true
                view.fitWidthProperty().bind(scene.widthProperty())
                view.fitHeightProperty().bind(scene.heightProperty())
            }
            VideoAspectMode.FILL -> {
                view.isPreserveRatio = false
                view.fitWidthProperty().bind(scene.widthProperty())
                view.fitHeightProperty().bind(scene.heightProperty())
            }
            VideoAspectMode.RATIO_16_9 -> {
                view.isPreserveRatio = false
                val targetRatio = 16.0 / 9.0
                val (tw, th) = fitAspectBox(w, h, targetRatio)
                view.fitWidth = tw
                view.fitHeight = th
            }
            VideoAspectMode.RATIO_4_3 -> {
                view.isPreserveRatio = false
                val targetRatio = 4.0 / 3.0
                val (tw, th) = fitAspectBox(w, h, targetRatio)
                view.fitWidth = tw
                view.fitHeight = th
            }
        }
        panel.scene = scene
    }

    private fun fitAspectBox(w: Double, h: Double, targetRatio: Double): Pair<Double, Double> {
        return if (w / h > targetRatio) {
            (h * targetRatio) to h
        } else {
            w to (w / targetRatio)
        }
    }

    override fun togglePlay() = post { p ->
        if (finished) {
            finished = false
            p.seek(javafx.util.Duration.ZERO)
            p.rate = desiredRate
            p.play()
            return@post
        }
        when (p.status) {
            MediaPlayer.Status.PLAYING -> p.pause()
            else -> p.play()
        }
    }

    override fun seekTo(ms: Long) {
        finished = false
        Platform.runLater {
            val p = player ?: return@runLater
            val clamped = if (durationMs > 0L) ms.coerceIn(0L, durationMs) else ms.coerceAtLeast(0L)
            desiredMs = clamped
            if (activeTargetMs == null) {
                resumeAfterSeek = p.status == MediaPlayer.Status.PLAYING
                startNextSeek()
            }
        }
    }

    override fun seekRelative(deltaMs: Long) {
        val base = desiredMs ?: positionMs
        seekTo(base + deltaMs)
    }

    private fun startNextSeek() {
        val target = desiredMs ?: return
        val p = player ?: return
        desiredMs = null
        runCatching {
            activeTargetMs = target
            if (p.status == MediaPlayer.Status.PLAYING) p.pause()
            p.seek(javafx.util.Duration.millis(target.toDouble()))
            armSeekTimeout()
        }
    }

    private fun finishSeek(p: MediaPlayer) {
        activeTargetMs = null
        seekTimeout?.let { runCatching { it.stop() } }
        seekTimeout = null
        if (abs(p.rate - desiredRate) > 0.005) runCatching { p.rate = desiredRate }
        if (desiredMs != null) {
            startNextSeek()
        } else if (resumeAfterSeek) {
            runCatching { p.play() }
        }
    }

    private fun armSeekTimeout() {
        seekTimeout?.let { runCatching { it.stop() } }
        val timer = javafx.animation.PauseTransition(javafx.util.Duration.millis(SEEK_TIMEOUT_MS.toDouble()))
        timer.setOnFinished {
            val p = player
            if (p != null && activeTargetMs != null) finishSeek(p)
        }
        seekTimeout = timer
        timer.play()
    }

    override fun updateVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        volume = clamped
        post { p ->
            p.volume = clamped.toDouble()
            p.isMute = clamped <= 0.001f
            muted = p.isMute
        }
    }

    override fun toggleMute() = post { p ->
        p.isMute = !p.isMute
        muted = p.isMute
    }

    override fun updateRate(newRate: Double) {
        val clamped = newRate.coerceIn(0.5, 3.0)
        desiredRate = clamped
        rate = clamped
        post { p -> p.rate = clamped }
    }

    override fun updateAspectMode(mode: VideoAspectMode) {
        if (aspectMode == mode) return
        aspectMode = mode
        Platform.runLater { applyScene(force = true) }
    }

    override fun restart() {
        finished = false
        if (player != null) {
            seekTo(0L)
            post { it.play() }
        } else {
            error = null
            requiresFfplayInstall = false
            start()
        }
    }

    private fun post(block: (MediaPlayer) -> Unit) {
        Platform.runLater {
            val p = player ?: return@runLater
            runCatching { block(p) }
        }
    }

    private fun closeSessions() {
        runCatching { mp4Session?.cancel() }
        mp4Session = null
        runCatching { hlsSession?.cancel() }
        hlsSession = null
    }

    override fun dispose() {
        disposed = true
        val fxPlayer = player
        player = null
        mediaView = null
        seekTimeout?.let { runCatching { it.stop() } }
        seekTimeout = null
        activeTargetMs = null
        desiredMs = null
        Platform.runLater {
            runCatching { fxPlayer?.stop() }
            runCatching { fxPlayer?.dispose() }
            runCatching { panel.scene = null }
        }
        closeSessions()
        scope.cancel()
    }

    private companion object {
        const val SEEK_TOLERANCE_MS = 300L
        const val SEEK_TIMEOUT_MS = 1_500L

        @Volatile
        private var jfxInitialized = false

        @Synchronized
        fun ensureJavaFxInitialized() {
            if (jfxInitialized) return
            if (SwingUtilities.isEventDispatchThread()) {
                JFXPanel()
            } else {
                SwingUtilities.invokeAndWait { JFXPanel() }
            }
            Platform.setImplicitExit(false)
            jfxInitialized = true
        }

        fun fxToMillis(duration: javafx.util.Duration?): Long {
            if (duration == null) return 0L
            val ms = duration.toMillis()
            return if (ms.isFinite() && ms > 0.0) ms.toLong() else 0L
        }
    }
}
