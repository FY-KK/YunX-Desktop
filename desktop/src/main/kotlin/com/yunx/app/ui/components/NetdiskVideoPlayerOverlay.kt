package com.yunx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.material3.LocalContentColor
import com.yunx.app.data.network.model.ShareFile
import com.yunx.app.data.prefs.SettingsRepository
import com.yunx.app.data.preview.FfplayManager
import com.yunx.app.data.preview.FfplayPlaybackMath
import com.yunx.app.data.preview.FfplayWindowFx
import com.yunx.app.data.preview.NetdiskResolvedVideoStream
import com.yunx.app.data.preview.NetdiskVideoCatalog
import com.yunx.app.data.preview.NetdiskVideoPreviewRequest
import com.yunx.app.data.preview.TheaterFullscreen
import com.yunx.app.data.preview.VideoAspectMode
import com.yunx.app.data.preview.VideoPlayMode
import com.yunx.app.data.preview.VideoPlaybackHistory
import com.yunx.app.ui.BackHandler
import com.yunx.app.ui.EngineInstallPrompt
import com.yunx.app.ui.resolve.formatSize
import com.yunx.app.ui.theme.ComposeEmptyActivityTheme
import javafx.embed.swing.JFXPanel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent
import kotlin.math.abs
import kotlin.math.roundToInt

// ---- 腾讯视频风格深色影院色板 ----
private val TvBg = Color(0xFF0A0B0E)
private val TvChrome = Color(0xFF13151C)
private val TvChromeBorder = Color(0xFF232736)
private val TvDrawerBg = Color(0xFF161821)
private val TvCardBg = Color(0xFF1F2230)
private val TvCardHover = Color(0xFF282C3D)
private val TvAccent = Color(0xFFFF6A00)
private val TvAccentSoft = Color(0x2EFF6A00)
private val TvGold = Color(0xFFFFB443)
private val TvTextPrimary = Color(0xFFF3F5FA)
private val TvTextSecondary = Color(0xFFA0A7BA)
private val TvTextMuted = Color(0xFF6C7388)

/** 控制栏上方展开的功能面板（放置在视频视口之外，不会被重量级原生视频画面遮挡） */
private enum class PlayerStrip {
    NONE, SPEED, PLAY_MODE, ASPECT, ENGINE, SHORTCUTS
}

/** 独立后台作用域，用于播放器关闭后安全执行云端临时目录清理 */
private val playerCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * 腾讯视频风格网盘在线视频播放器全窗覆盖层。
 *
 * 布局特点：
 * - 顶栏、右侧可折叠选集抽屉、功能展开条、进度条与底部控制栏全部处于原生视频视口之外，
 *   兼容 Win32 `SetParent` 嵌入的 FFplay 窗口与 JavaFX `SwingPanel`，任何按钮和菜单都不会被画面盖住；
 * - 支持全屏、连播（自动连播 / 单集循环 / 列表循环 / 播完暂停）、3 秒连播倒计时、
 *   0.5x~3.0x 倍速、音量滑块、画面比例（适应 / 16:9 / 4:3 / 铺满）、方格/列表选集抽屉、
 *   断点续播记忆、网盘后台一键下载、以及完整桌面快捷键。
 */
@Composable
fun NetdiskVideoPlayerOverlay(
    request: NetdiskVideoPreviewRequest?,
    onResolveStream: suspend (ShareFile) -> Result<NetdiskResolvedVideoStream>,
    onDownloadFile: (ShareFile) -> Unit,
    onDismiss: () -> Unit
) {
    var lastRequest by remember { mutableStateOf<NetdiskVideoPreviewRequest?>(null) }
    if (request != null) lastRequest = request
    val shown = lastRequest ?: return
    val visible = request != null

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140)),
        modifier = Modifier.fillMaxSize()
    ) {
        NetdiskVideoPlayerStage(
            request = shown,
            visible = visible,
            onResolveStream = onResolveStream,
            onDownloadFile = onDownloadFile,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NetdiskVideoPlayerStage(
    request: NetdiskVideoPreviewRequest,
    visible: Boolean,
    onResolveStream: suspend (ShareFile) -> Result<NetdiskResolvedVideoStream>,
    onDownloadFile: (ShareFile) -> Unit,
    onDismiss: () -> Unit
) {
    val history = remember { VideoPlaybackHistory.shared }
    val playlist = request.playlist
    var currentIndex by remember(request) {
        mutableIntStateOf(request.initialIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0)))
    }
    val currentFile = playlist.getOrNull(currentIndex)

    // 播放器偏好（跨剧集持久化）
    var playMode by remember { mutableStateOf(history.preferredPlayMode) }
    var rate by remember { mutableStateOf(history.preferredRate) }
    var volume by remember { mutableStateOf(history.preferredVolume) }
    var aspectMode by remember { mutableStateOf(history.preferredAspectMode) }

    // 界面状态
    var fullscreen by remember(request) { mutableStateOf(false) }
    var showEpisodeDrawer by remember(request) { mutableStateOf(playlist.size > 1) }
    var drawerGridMode by remember { mutableStateOf(playlist.size >= 6) }
    var drawerReversed by remember { mutableStateOf(false) }
    var drawerQuery by remember(request) { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var activeStrip by remember { mutableStateOf(PlayerStrip.NONE) }
    var historyVersion by remember { mutableIntStateOf(0) }

    // 提示条：操作反馈 / 断点续播 / 自动连播 3 秒倒计时
    var feedbackToast by remember { mutableStateOf<String?>(null) }
    var resumeBannerMs by remember { mutableStateOf<Long?>(null) }
    var autoNextTargetIndex by remember { mutableStateOf<Int?>(null) }
    var autoNextSeconds by remember { mutableIntStateOf(3) }

    // 引擎选择：优先 FFplay（真·边下边播，全格式），否则兜底 JavaFX
    var useFfplay by remember(request) { mutableStateOf(resolveInitialUseFfplay()) }
    var ffplayExe by remember(request) { mutableStateOf(FfplayManager.locate()) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var forcedStartMs by remember { mutableStateOf<Long?>(null) }

    // 当前集解析状态
    var resolving by remember { mutableStateOf(true) }
    var resolveError by remember { mutableStateOf<String?>(null) }
    var resolvedStream by remember { mutableStateOf<NetdiskResolvedVideoStream?>(null) }
    var episodeStartMs by remember { mutableStateOf(0L) }
    // 记录本集生命周期内产生的所有云端临时清理回调（初链 + 续签链），切集/退出时统一释放
    val pendingCleanups = remember { mutableListOf<suspend () -> Unit>() }

    // 仅一次性消费「从下载弹窗传入的已解析流」
    var consumedPreResolved by remember(request) { mutableStateOf(false) }

    fun showToast(msg: String) {
        feedbackToast = msg
    }

    // 定时自动隐藏轻提示
    LaunchedEffect(feedbackToast) {
        if (feedbackToast != null) {
            delay(2_200)
            feedbackToast = null
        }
    }

    // 续播提示自动隐藏
    LaunchedEffect(resumeBannerMs) {
        if (resumeBannerMs != null) {
            delay(6_500)
            resumeBannerMs = null
        }
    }

    // FFmpeg 安装完成后自动切换到 FFplay 引擎重新起播
    val engineInstalled by EngineInstallPrompt.installed.collectAsState()
    LaunchedEffect(engineInstalled) {
        if (engineInstalled > 0) {
            val found = FfplayManager.locate(forceRefresh = true)
            ffplayExe = found
            if (found != null && SettingsRepository().previewEngine != SettingsRepository.PREVIEW_JAVA_FX) {
                useFfplay = true
            }
        }
    }

    // 自动模式下缺 FFmpeg 时礼貌询问一次
    LaunchedEffect(request) {
        if (ffplayExe == null && SettingsRepository().previewEngine == SettingsRepository.PREVIEW_AUTO) {
            EngineInstallPrompt.ask(EngineInstallPrompt.Reason.PREVIEW)
        }
    }

    // 退出播放器时还原全屏（走 Win32 无边框真全屏，避免破坏嵌入式视频子窗口与 Skiko 表面）
    LaunchedEffect(visible) {
        if (!visible) fullscreen = false
    }
    DisposableEffect(fullscreen) {
        TheaterFullscreen.set(fullscreen)
        onDispose { if (fullscreen) TheaterFullscreen.set(false) }
    }

    // 全屏悬浮 HUD 状态：进入全屏自动收起选集抽屉、2.8 秒无鼠标移动自动隐藏控制栏，实现 100% 铺满全屏
    var fsHudVisible by remember { mutableStateOf(true) }
    var fsHudLastActiveAt by remember { mutableStateOf(0L) }
    var sliderDragging by remember { mutableStateOf(false) }

    fun wakeFullscreenHud() {
        fsHudLastActiveAt = System.currentTimeMillis()
        fsHudVisible = true
    }

    LaunchedEffect(fullscreen) {
        if (fullscreen) {
            showEpisodeDrawer = false
            activeStrip = PlayerStrip.NONE
            wakeFullscreenHud()
        }
    }

    // 全屏模式下通过 Win32 GetCursorPos 轻量检测鼠标移动与屏幕边缘悬停（不依赖子窗口消息路由）
    LaunchedEffect(fullscreen, visible) {
        if (!fullscreen || !visible) return@LaunchedEffect
        var lastX = Int.MIN_VALUE
        var lastY = Int.MIN_VALUE
        fsHudLastActiveAt = System.currentTimeMillis()
        fsHudVisible = true
        while (fullscreen && visible) {
            delay(65)
            val pos = FfplayWindowFx.getCursorScreenPos()
            val mon = TheaterFullscreen.monitorPhysicalBounds
            var inHudZone = false
            if (pos != null) {
                val (cx, cy) = pos
                if (lastX != Int.MIN_VALUE) {
                    val moved = abs(cx - lastX) + abs(cy - lastY)
                    if (moved >= 8) {
                        fsHudLastActiveAt = System.currentTimeMillis()
                        if (!fsHudVisible) fsHudVisible = true
                    }
                }
                lastX = cx
                lastY = cy
                val inTop = cy in mon.y..(mon.y + 64) && cx in mon.x..(mon.x + mon.width)
                val inBottom = cy in (mon.y + mon.height - 155)..(mon.y + mon.height) &&
                    cx in mon.x..(mon.x + mon.width)
                val inDrawer = showEpisodeDrawer &&
                    cx in (mon.x + mon.width - 330)..(mon.x + mon.width) &&
                    cy in mon.y..(mon.y + mon.height)
                inHudZone = inTop || inBottom || inDrawer
                if (inHudZone) {
                    fsHudLastActiveAt = System.currentTimeMillis()
                    if (!fsHudVisible) fsHudVisible = true
                }
            }
            val pinned = inHudZone || sliderDragging || showEpisodeDrawer ||
                activeStrip != PlayerStrip.NONE || autoNextTargetIndex != null
            if (!pinned && fsHudVisible && System.currentTimeMillis() - fsHudLastActiveAt >= 2_800L) {
                fsHudVisible = false
            }
        }
    }

    // 退出播放器时清理本集所有云端临时目录
    DisposableEffect(request) {
        onDispose {
            val tasks = synchronized(pendingCleanups) {
                pendingCleanups.toList().also { pendingCleanups.clear() }
            }
            tasks.forEach { cleanup ->
                playerCleanupScope.launch { runCatching { cleanup() } }
            }
        }
    }

    fun drainCleanupsAsync() {
        val tasks = synchronized(pendingCleanups) {
            pendingCleanups.toList().also { pendingCleanups.clear() }
        }
        tasks.forEach { cleanup ->
            playerCleanupScope.launch { runCatching { cleanup() } }
        }
    }

    fun computeNextIndex(from: Int, mode: VideoPlayMode): Int? {
        if (playlist.isEmpty()) return null
        return when (mode) {
            VideoPlayMode.AUTO_NEXT -> if (from + 1 < playlist.size) from + 1 else null
            VideoPlayMode.REPEAT_ALL -> (from + 1) % playlist.size
            VideoPlayMode.REPEAT_ONE -> from
            VideoPlayMode.STOP_AFTER_ONE -> null
        }
    }

    fun switchToEpisode(index: Int, startFromZero: Boolean = false) {
        if (index !in playlist.indices) return
        autoNextTargetIndex = null
        resumeBannerMs = null
        forcedStartMs = if (startFromZero) 0L else null
        if (index == currentIndex) {
            reloadNonce++
        } else {
            currentIndex = index
        }
    }

    fun goPrevEpisode() {
        if (playlist.size <= 1) return
        val prev = when {
            currentIndex > 0 -> currentIndex - 1
            playMode == VideoPlayMode.REPEAT_ALL -> playlist.lastIndex
            else -> null
        }
        if (prev != null) {
            switchToEpisode(prev)
            showToast("上一集：${NetdiskVideoCatalog.displayTitle(playlist[prev].fname)}")
        } else {
            showToast("已经是第 1 集了")
        }
    }

    fun goNextEpisode() {
        if (playlist.size <= 1) return
        val next = when {
            currentIndex + 1 < playlist.size -> currentIndex + 1
            playMode == VideoPlayMode.REPEAT_ALL -> 0
            else -> null
        }
        if (next != null) {
            switchToEpisode(next)
            showToast("下一集：${NetdiskVideoCatalog.displayTitle(playlist[next].fname)}")
        } else {
            showToast("已经是最后一集了")
        }
    }

    // ---- 按当前集解析网盘直链 ----
    LaunchedEffect(currentFile?.fid, reloadNonce) {
        val file = currentFile ?: return@LaunchedEffect
        autoNextTargetIndex = null
        drainCleanupsAsync()
        resolvedStream = null
        resolveError = null
        resolving = true

        val resumeMs = forcedStartMs ?: history.resumePositionMs(request.shareId, file.fid)
        forcedStartMs = null
        episodeStartMs = resumeMs
        resumeBannerMs = if (resumeMs >= 10_000L) resumeMs else null

        val pre = request.preResolvedStream
        if (!consumedPreResolved && pre != null && request.preResolvedFid == file.fid) {
            consumedPreResolved = true
            pre.cleanupAction?.let { synchronized(pendingCleanups) { pendingCleanups.add(it) } }
            resolvedStream = pre
            resolving = false
            return@LaunchedEffect
        }

        val result = withContext(Dispatchers.IO + NonCancellable) {
            onResolveStream(file)
        }
        result.onSuccess { stream ->
            stream.cleanupAction?.let { synchronized(pendingCleanups) { pendingCleanups.add(it) } }
            resolvedStream = stream
        }.onFailure { err ->
            resolveError = err.message ?: "获取视频播放地址失败"
        }
        resolving = false
    }

    // ---- 创建当前活跃播放引擎 ----
    val activeStream = resolvedStream
    val activeFfplayExe = if (useFfplay) ffplayExe else null
    val jfxPanel = remember { JFXPanel() }

    val engine: NetdiskPlaybackEngine? = remember(activeStream, activeFfplayExe, useFfplay) {
        val stream = activeStream ?: return@remember null
        val onEnd: (Long) -> Unit = { finalDurationMs ->
            history.markCompleted(request.shareId, stream.file.fid, finalDurationMs)
            historyVersion++
            when (playMode) {
                VideoPlayMode.REPEAT_ONE -> {
                    showToast("单集循环：重新播放")
                    switchToEpisode(currentIndex, startFromZero = true)
                }
                VideoPlayMode.AUTO_NEXT, VideoPlayMode.REPEAT_ALL -> {
                    val nextIdx = computeNextIndex(currentIndex, playMode)
                    if (nextIdx != null && (nextIdx != currentIndex || playlist.size == 1)) {
                        if (playlist.size == 1 && playMode == VideoPlayMode.REPEAT_ALL) {
                            switchToEpisode(0, startFromZero = true)
                        } else {
                            autoNextSeconds = 3
                            autoNextTargetIndex = nextIdx
                        }
                    }
                }
                VideoPlayMode.STOP_AFTER_ONE -> Unit
            }
        }
        if (useFfplay && activeFfplayExe != null) {
            NetdiskFfplayEngine(
                exe = activeFfplayExe,
                stream = stream,
                initialStartMs = episodeStartMs,
                initialRate = rate,
                initialVolume = volume,
                initialAspectMode = aspectMode,
                onRefreshStream = {
                    val refreshed = onResolveStream(stream.file).getOrNull()
                    refreshed?.cleanupAction?.let {
                        synchronized(pendingCleanups) { pendingCleanups.add(it) }
                    }
                    refreshed
                },
                onNaturalEnd = onEnd,
                onNotice = { showToast(it) }
            )
        } else {
            NetdiskJavaFxEngine(
                panel = jfxPanel,
                stream = stream,
                initialStartMs = episodeStartMs,
                initialRate = rate,
                initialVolume = volume,
                initialAspectMode = aspectMode,
                onNaturalEnd = onEnd
            )
        }
    }

    // 引擎生命周期 + 关闭/切换时落盘观看进度
    DisposableEffect(engine) {
        when (engine) {
            is NetdiskFfplayEngine -> engine.start()
            is NetdiskJavaFxEngine -> engine.start()
        }
        onDispose {
            if (engine != null && currentFile != null) {
                history.saveProgress(request.shareId, currentFile.fid, engine.positionMs, engine.durationMs)
                historyVersion++
            }
            engine?.dispose()
        }
    }

    // 切换全屏后二次校准 FFplay 子窗口至宿主客户区 100% 尺寸（防止窗口过渡期尺寸滞后）
    LaunchedEffect(fullscreen, engine) {
        val ff = engine as? NetdiskFfplayEngine ?: return@LaunchedEffect
        if (fullscreen) {
            delay(60)
            ff.syncFullClientBounds()
            delay(180)
            ff.syncFullClientBounds()
        }
    }

    // 每 5 秒定时落盘一次进度（防止异常退出丢进度）
    LaunchedEffect(engine, currentFile?.fid) {
        val eng = engine ?: return@LaunchedEffect
        val file = currentFile ?: return@LaunchedEffect
        while (true) {
            delay(5_000)
            if (eng.positionMs > 0L) {
                history.saveProgress(request.shareId, file.fid, eng.positionMs, eng.durationMs)
                historyVersion++
            }
        }
    }

    // 3 秒自动连播倒计时
    LaunchedEffect(autoNextTargetIndex) {
        val target = autoNextTargetIndex ?: return@LaunchedEffect
        for (sec in 3 downTo 1) {
            autoNextSeconds = sec
            delay(1_000)
        }
        if (autoNextTargetIndex == target) {
            autoNextTargetIndex = null
            switchToEpisode(target, startFromZero = false)
        }
    }

    // Esc 键先退出全屏、再收起功能条、最后关闭播放器
    BackHandler(enabled = visible) {
        when {
            fullscreen -> fullscreen = false
            activeStrip != PlayerStrip.NONE -> activeStrip = PlayerStrip.NONE
            else -> onDismiss()
        }
    }

    // 桌面快捷键支持（搜索选集聚焦时不抢占输入键）
    val currentEngineState = rememberUpdatedState(engine)
    val currentSearchFocused = rememberUpdatedState(searchFocused)
    val currentRateState = rememberUpdatedState(rate)
    val currentVolumeState = rememberUpdatedState(volume)
    DisposableEffect(visible) {
        if (!visible) return@DisposableEffect onDispose {}
        val dispatcher = KeyEventDispatcher { e ->
            if (e.id != KeyEvent.KEY_PRESSED || currentSearchFocused.value) return@KeyEventDispatcher false
            val eng = currentEngineState.value
            when (e.keyCode) {
                KeyEvent.VK_SPACE -> {
                    eng?.togglePlay()
                    if (fullscreen) wakeFullscreenHud()
                    showToast(if (eng?.playing == true) "继续播放" else "已暂停")
                    true
                }
                KeyEvent.VK_RIGHT -> {
                    val delta = if (e.isShiftDown) 30_000L else 10_000L
                    eng?.seekRelative(delta)
                    if (fullscreen) wakeFullscreenHud()
                    showToast("快进 ${delta / 1000} 秒")
                    true
                }
                KeyEvent.VK_LEFT -> {
                    val delta = if (e.isShiftDown) -30_000L else -10_000L
                    eng?.seekRelative(delta)
                    if (fullscreen) wakeFullscreenHud()
                    showToast("快退 ${-delta / 1000} 秒")
                    true
                }
                KeyEvent.VK_UP -> {
                    val nv = (currentVolumeState.value + 0.05f).coerceIn(0f, 1f)
                    volume = nv
                    history.preferredVolume = nv
                    eng?.updateVolume(nv)
                    if (fullscreen) wakeFullscreenHud()
                    showToast("音量 ${(nv * 100).roundToInt()}%")
                    true
                }
                KeyEvent.VK_DOWN -> {
                    val nv = (currentVolumeState.value - 0.05f).coerceIn(0f, 1f)
                    volume = nv
                    history.preferredVolume = nv
                    eng?.updateVolume(nv)
                    if (fullscreen) wakeFullscreenHud()
                    showToast("音量 ${(nv * 100).roundToInt()}%")
                    true
                }
                KeyEvent.VK_M -> {
                    eng?.toggleMute()
                    if (fullscreen) wakeFullscreenHud()
                    showToast(if (eng?.muted == true) "已静音" else "已取消静音")
                    true
                }
                KeyEvent.VK_F, KeyEvent.VK_F11 -> {
                    fullscreen = !fullscreen
                    true
                }
                KeyEvent.VK_L -> {
                    if (playlist.size > 1) {
                        showEpisodeDrawer = !showEpisodeDrawer
                        if (fullscreen) wakeFullscreenHud()
                    }
                    true
                }
                KeyEvent.VK_PAGE_DOWN, KeyEvent.VK_N -> {
                    if (fullscreen) wakeFullscreenHud()
                    goNextEpisode()
                    true
                }
                KeyEvent.VK_PAGE_UP, KeyEvent.VK_P -> {
                    if (fullscreen) wakeFullscreenHud()
                    goPrevEpisode()
                    true
                }
                KeyEvent.VK_CLOSE_BRACKET -> {
                    val rates = FfplayPlaybackMath.SUPPORTED_RATES
                    val idx = rates.indexOfFirst { abs(it - currentRateState.value) < 0.02 }.coerceAtLeast(2)
                    val nextRate = rates[(idx + 1).coerceAtMost(rates.lastIndex)]
                    rate = nextRate
                    history.preferredRate = nextRate
                    eng?.updateRate(nextRate)
                    if (fullscreen) wakeFullscreenHud()
                    showToast("倍速 ${formatPlayerRate(nextRate)}x")
                    true
                }
                KeyEvent.VK_OPEN_BRACKET -> {
                    val rates = FfplayPlaybackMath.SUPPORTED_RATES
                    val idx = rates.indexOfFirst { abs(it - currentRateState.value) < 0.02 }.coerceAtLeast(2)
                    val prevRate = rates[(idx - 1).coerceAtLeast(0)]
                    rate = prevRate
                    history.preferredRate = prevRate
                    eng?.updateRate(prevRate)
                    if (fullscreen) wakeFullscreenHud()
                    showToast("倍速 ${formatPlayerRate(prevRate)}x")
                    true
                }
                else -> false
            }
        }
        val manager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        manager.addKeyEventDispatcher(dispatcher)
        onDispose { manager.removeKeyEventDispatcher(dispatcher) }
    }

    // 抽离可复用的顶栏 / 选集抽屉 / 智能提示条 / 底部控制栏（窗口模式内嵌，全屏模式以悬浮 HUD 浮于 100% 铺满视频之上）
    val topBarSlot: @Composable () -> Unit = {
        PlayerTopBar(
            title = currentFile?.let { NetdiskVideoCatalog.displayTitle(it.fname) } ?: request.folderTitle,
            episodeIndex = currentIndex,
            episodeCount = playlist.size,
            platformName = request.platformName,
            speedBps = engine?.bufferSpeedBps ?: 0L,
            isFfplay = useFfplay && ffplayExe != null,
            engineStripOpen = activeStrip == PlayerStrip.ENGINE,
            shortcutsOpen = activeStrip == PlayerStrip.SHORTCUTS,
            onToggleEngineStrip = {
                activeStrip = if (activeStrip == PlayerStrip.ENGINE) PlayerStrip.NONE else PlayerStrip.ENGINE
            },
            onToggleShortcuts = {
                activeStrip = if (activeStrip == PlayerStrip.SHORTCUTS) PlayerStrip.NONE else PlayerStrip.SHORTCUTS
            },
            onBack = { if (fullscreen) fullscreen = false else onDismiss() },
            onClose = onDismiss
        )
    }

    val drawerSlot: @Composable () -> Unit = {
        EpisodeDrawer(
            folderTitle = request.folderTitle,
            shareId = request.shareId,
            playlist = playlist,
            currentIndex = currentIndex,
            gridMode = drawerGridMode,
            reversed = drawerReversed,
            query = drawerQuery,
            historySnapshot = remember(historyVersion, request.shareId) { history.snapshot() },
            onToggleGridMode = { drawerGridMode = !drawerGridMode },
            onToggleReversed = { drawerReversed = !drawerReversed },
            onQueryChange = { drawerQuery = it },
            onSearchFocusChange = { searchFocused = it },
            onSelectEpisode = { idx -> switchToEpisode(idx) },
            onCloseDrawer = { showEpisodeDrawer = false }
        )
    }

    val smartStripSlot: @Composable () -> Unit = {
        PlayerSmartStripArea(
            autoNextTarget = autoNextTargetIndex?.let { playlist.getOrNull(it) },
            autoNextSeconds = autoNextSeconds,
            onPlayAutoNextNow = {
                autoNextTargetIndex?.let { idx ->
                    autoNextTargetIndex = null
                    switchToEpisode(idx)
                }
            },
            onCancelAutoNext = { autoNextTargetIndex = null },
            resumeBannerMs = resumeBannerMs,
            onRestartFromZero = {
                resumeBannerMs = null
                currentFile?.let { history.clearRecord(request.shareId, it.fid) }
                engine?.seekTo(0L)
                showToast("已从头开始播放")
            },
            onDismissResume = { resumeBannerMs = null },
            feedbackToast = feedbackToast,
            activeStrip = activeStrip,
            rate = rate,
            playMode = playMode,
            aspectMode = aspectMode,
            useFfplay = useFfplay,
            ffplayExePresent = ffplayExe != null,
            onPickRate = { r ->
                rate = r
                history.preferredRate = r
                engine?.updateRate(r)
                activeStrip = PlayerStrip.NONE
                showToast("已切换 ${formatPlayerRate(r)}x 倍速")
            },
            onPickPlayMode = { m ->
                playMode = m
                history.preferredPlayMode = m
                activeStrip = PlayerStrip.NONE
                showToast("播放模式：${m.label}")
            },
            onPickAspectMode = { a ->
                aspectMode = a
                history.preferredAspectMode = a
                engine?.updateAspectMode(a)
                activeStrip = PlayerStrip.NONE
                showToast("画面比例：${a.label}")
            },
            onSelectEngine = { wantFfplay ->
                if (wantFfplay && ffplayExe == null) {
                    showToast("请先点击下方下载 FFmpeg 精简版")
                } else {
                    useFfplay = wantFfplay
                    activeStrip = PlayerStrip.NONE
                    showToast(if (wantFfplay) "已切换为 FFplay 流式引擎" else "已切换为内置播放器")
                }
            },
            onFfplayInstalled = {
                ffplayExe = FfplayManager.locate(forceRefresh = true)
                if (ffplayExe != null) {
                    useFfplay = true
                    activeStrip = PlayerStrip.NONE
                    showToast("FFmpeg 下载完成，已切换流式播放")
                }
            },
            onCloseStrip = { activeStrip = PlayerStrip.NONE }
        )
    }

    val bottomDockSlot: @Composable () -> Unit = {
        PlayerBottomDock(
            engine = engine,
            volume = volume,
            rate = rate,
            playMode = playMode,
            aspectMode = aspectMode,
            episodeIndex = currentIndex,
            episodeCount = playlist.size,
            drawerOpen = showEpisodeDrawer,
            fullscreen = fullscreen,
            activeStrip = activeStrip,
            onPrevEpisode = { goPrevEpisode() },
            onNextEpisode = { goNextEpisode() },
            onVolumeChange = { v ->
                volume = v
                history.preferredVolume = v
                engine?.updateVolume(v)
            },
            onToggleStrip = { strip ->
                activeStrip = if (activeStrip == strip) PlayerStrip.NONE else strip
            },
            onToggleDrawer = { showEpisodeDrawer = !showEpisodeDrawer },
            onDownloadCurrent = {
                currentFile?.let {
                    onDownloadFile(it)
                    showToast("正在加入后台下载：${it.fname}")
                }
            },
            onToggleFullscreen = { fullscreen = !fullscreen },
            onDraggingChange = { sliderDragging = it }
        )
    }

    // ---- 主影院框架 ----
    // 窗口模式：顶栏 + (视频视口 | 选集抽屉) + 智能条 + 底部控制栏（零重叠）
    // 全屏模式：主窗口 100% 铺满视频视口（无顶栏/底栏侵占高度，16:9 视频全屏无黑边），
    //          控制栏与选集抽屉改为腾讯视频风格微透明悬浮 HUD，鼠标静置 2.8 秒自动隐去！
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBg)
    ) {
        if (!fullscreen) {
            topBarSlot()
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.Black)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (engine != null && resolveError == null && !resolving) {
                                engine.togglePlay()
                                if (fullscreen) wakeFullscreenHud()
                                showToast(if (engine.playing) "继续播放" else "已暂停")
                            }
                        },
                        onDoubleClick = {
                            fullscreen = !fullscreen
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                VideoViewportContent(
                    resolving = resolving,
                    resolveError = resolveError,
                    currentFile = currentFile,
                    engine = engine,
                    useFfplay = useFfplay,
                    hasFfplayExe = ffplayExe != null,
                    hasNextEpisode = computeNextIndex(currentIndex, VideoPlayMode.AUTO_NEXT) != null,
                    onRetryResolve = { reloadNonce++ },
                    onRetryEngine = { engine?.restart() },
                    onSwitchEngine = {
                        if (useFfplay) {
                            useFfplay = false
                            showToast("已切换为内置播放器")
                        } else if (ffplayExe != null) {
                            useFfplay = true
                            showToast("已切换为 FFplay 流式引擎")
                        } else {
                            activeStrip = PlayerStrip.ENGINE
                        }
                    },
                    onFfplayInstalled = {
                        ffplayExe = FfplayManager.locate(forceRefresh = true)
                        if (ffplayExe != null) {
                            useFfplay = true
                            showToast("FFmpeg 已就绪，正在用 FFplay 流式起播")
                        }
                    },
                    onPlayNext = { goNextEpisode() },
                    onReplay = { switchToEpisode(currentIndex, startFromZero = true) }
                )
            }

            if (!fullscreen) {
                AnimatedVisibility(
                    visible = showEpisodeDrawer && playlist.size > 1,
                    enter = expandHorizontally(tween(180)) + fadeIn(tween(160)),
                    exit = shrinkHorizontally(tween(150)) + fadeOut(tween(120))
                ) {
                    drawerSlot()
                }
            }
        }

        if (!fullscreen) {
            smartStripSlot()
            bottomDockSlot()
        }
    }

    // ---- 全屏悬浮控制 HUD（仅全屏态挂载；不影响主窗口视频尺寸，真正 100% 全屏无重排） ----
    if (fullscreen && visible) {
        val hasStripBanner = autoNextTargetIndex != null || resumeBannerMs != null ||
            feedbackToast != null || activeStrip != PlayerStrip.NONE
        val topVisible = fsHudVisible || showEpisodeDrawer
        val bottomVisible = fsHudVisible || showEpisodeDrawer || hasStripBanner
        val drawerVisible = showEpisodeDrawer && playlist.size > 1
        val bottomHeightDp = when {
            activeStrip == PlayerStrip.ENGINE && ffplayExe == null -> 170
            hasStripBanner -> 128
            else -> 82
        }
        FullscreenFloatingHudWindows(
            topVisible = topVisible,
            bottomVisible = bottomVisible,
            drawerVisible = drawerVisible,
            bottomHeightDp = bottomHeightDp,
            onExitFullscreen = { fullscreen = false },
            topContent = topBarSlot,
            bottomContent = {
                Column(modifier = Modifier.fillMaxSize().background(TvChrome)) {
                    Spacer(Modifier.weight(1f))
                    smartStripSlot()
                    bottomDockSlot()
                }
            },
            drawerContent = drawerSlot
        )
    }
}

/**
 * 全屏悬浮 HUD 窗口组：顶栏 + 底部控制底座 + 可选右侧选集抽屉。
 *
 * 使用独立无边框 `UTILITY` 置顶窗口浮于 100% 铺满屏幕的视频上方：
 * - 视频画面永远保持全屏分辨率（如 1920×1080），呼出/隐藏控制栏零缩放、零黑屏、零定格；
 * - 中央视频区完全无遮挡，单击播放/暂停、双击退出全屏随时可用；
 * - `Window.Type.UTILITY` 不会在 Windows 任务栏多出图标，`isAutoRequestFocus = false` 呼出时不抢焦点。
 */
@Composable
private fun FullscreenFloatingHudWindows(
    topVisible: Boolean,
    bottomVisible: Boolean,
    drawerVisible: Boolean,
    bottomHeightDp: Int,
    onExitFullscreen: () -> Unit,
    topContent: @Composable () -> Unit,
    bottomContent: @Composable () -> Unit,
    drawerContent: @Composable () -> Unit
) {
    val mon = TheaterFullscreen.monitorLogicalBounds
    val topHeight = 49
    val drawerWidth = 304

    // 1. 顶部悬浮栏
    val topState = rememberWindowState(
        position = WindowPosition(mon.x.dp, mon.y.dp),
        size = DpSize(mon.width.dp, topHeight.dp)
    )
    Window(
        onCloseRequest = onExitFullscreen,
        state = topState,
        visible = topVisible,
        undecorated = true,
        resizable = false,
        alwaysOnTop = true,
        focusable = true
    ) {
        val awtWin = this.window
        LaunchedEffect(mon, topVisible) {
            runCatching { if (!awtWin.isDisplayable) awtWin.type = java.awt.Window.Type.UTILITY }
            runCatching { awtWin.isAutoRequestFocus = false }
            runCatching { awtWin.opacity = 0.92f }
            runCatching { awtWin.setBounds(mon.x, mon.y, mon.width, topHeight) }
            if (topVisible) runCatching { FfplayWindowFx.markFloatingHudWindow(awtWin) }
        }
        ComposeEmptyActivityTheme {
            CompositionLocalProvider(LocalContentColor provides TvTextPrimary) {
                Box(Modifier.fillMaxSize().background(TvChrome)) { topContent() }
            }
        }
    }

    // 2. 底部悬浮控制栏（含倍速/连播/比例展开条与进度条）
    val bottomY = mon.y + mon.height - bottomHeightDp
    val bottomState = rememberWindowState(
        position = WindowPosition(mon.x.dp, bottomY.dp),
        size = DpSize(mon.width.dp, bottomHeightDp.dp)
    )
    Window(
        onCloseRequest = onExitFullscreen,
        state = bottomState,
        visible = bottomVisible,
        undecorated = true,
        resizable = false,
        alwaysOnTop = true,
        focusable = true
    ) {
        val awtWin = this.window
        LaunchedEffect(mon, bottomHeightDp, bottomVisible) {
            runCatching { if (!awtWin.isDisplayable) awtWin.type = java.awt.Window.Type.UTILITY }
            runCatching { awtWin.isAutoRequestFocus = false }
            runCatching { awtWin.opacity = 0.94f }
            runCatching { awtWin.setBounds(mon.x, mon.y + mon.height - bottomHeightDp, mon.width, bottomHeightDp) }
            if (bottomVisible) runCatching { FfplayWindowFx.markFloatingHudWindow(awtWin) }
        }
        ComposeEmptyActivityTheme {
            CompositionLocalProvider(LocalContentColor provides TvTextPrimary) {
                bottomContent()
            }
        }
    }

    // 3. 右侧悬浮选集抽屉（仅用户点开「选集」时显示）
    val drawerHeight = (mon.height - topHeight - bottomHeightDp).coerceAtLeast(240)
    val drawerX = mon.x + mon.width - drawerWidth
    val drawerY = mon.y + topHeight
    val drawerState = rememberWindowState(
        position = WindowPosition(drawerX.dp, drawerY.dp),
        size = DpSize(drawerWidth.dp, drawerHeight.dp)
    )
    Window(
        onCloseRequest = onExitFullscreen,
        state = drawerState,
        visible = drawerVisible,
        undecorated = true,
        resizable = false,
        alwaysOnTop = true,
        focusable = true
    ) {
        val awtWin = this.window
        LaunchedEffect(mon, bottomHeightDp, drawerVisible) {
            runCatching { if (!awtWin.isDisplayable) awtWin.type = java.awt.Window.Type.UTILITY }
            runCatching { awtWin.isAutoRequestFocus = false }
            runCatching { awtWin.opacity = 0.95f }
            runCatching { awtWin.setBounds(drawerX, drawerY, drawerWidth, drawerHeight) }
            if (drawerVisible) runCatching { FfplayWindowFx.markFloatingHudWindow(awtWin) }
        }
        ComposeEmptyActivityTheme {
            CompositionLocalProvider(LocalContentColor provides TvTextPrimary) {
                Box(Modifier.fillMaxSize().background(TvDrawerBg)) { drawerContent() }
            }
        }
    }
}

// =========================================================================
// 顶部影院栏
// =========================================================================

@Composable
private fun PlayerTopBar(
    title: String,
    episodeIndex: Int,
    episodeCount: Int,
    platformName: String,
    speedBps: Long,
    isFfplay: Boolean,
    engineStripOpen: Boolean,
    shortcutsOpen: Boolean,
    onToggleEngineStrip: () -> Unit,
    onToggleShortcuts: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = TvChrome,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回文件列表",
                        tint = TvTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))

                // 腾讯视频风格橙色播放小圆标
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(TvAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))

                Text(
                    text = title,
                    color = TvTextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )

                Spacer(Modifier.width(8.dp))

                if (episodeCount > 1) {
                    TopPillBadge(
                        text = "第 ${episodeIndex + 1}/$episodeCount 集",
                        bgColor = TvAccentSoft,
                        textColor = TvGold
                    )
                    Spacer(Modifier.width(6.dp))
                }

                if (platformName.isNotBlank()) {
                    TopPillBadge(
                        text = platformName,
                        bgColor = TvCardBg,
                        textColor = TvTextSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                }

                if (speedBps > 1024L) {
                    TopPillBadge(
                        text = "${formatBytes(speedBps)}/s",
                        bgColor = Color(0xFF1A2822),
                        textColor = Color(0xFF66E2A5),
                        mono = true
                    )
                    Spacer(Modifier.width(6.dp))
                }

                // 引擎切换徽章
                Surface(
                    onClick = onToggleEngineStrip,
                    shape = RoundedCornerShape(6.dp),
                    color = if (engineStripOpen) TvAccentSoft else TvCardBg,
                    border = if (engineStripOpen) BorderStroke(1.dp, TvAccent) else null
                ) {
                    Text(
                        text = if (isFfplay) "FFplay 流式" else "内置播放",
                        color = if (engineStripOpen) TvGold else TvTextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                IconButton(onClick = onToggleShortcuts, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = PlayerIcons.Keyboard,
                        contentDescription = "快捷键说明",
                        tint = if (shortcutsOpen) TvAccent else TvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "关闭播放器",
                        tint = TvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(TvChromeBorder))
        }
    }
}

@Composable
private fun TopPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    mono: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

// =========================================================================
// 中央视频视口（兼容 FFplay 原生子窗口 / JavaFX SwingPanel / 加载与报错态）
// =========================================================================

@Composable
private fun VideoViewportContent(
    resolving: Boolean,
    resolveError: String?,
    currentFile: ShareFile?,
    engine: NetdiskPlaybackEngine?,
    useFfplay: Boolean,
    hasFfplayExe: Boolean,
    hasNextEpisode: Boolean,
    onRetryResolve: () -> Unit,
    onRetryEngine: () -> Unit,
    onSwitchEngine: () -> Unit,
    onFfplayInstalled: () -> Unit,
    onPlayNext: () -> Unit,
    onReplay: () -> Unit
) {
    when {
        resolving -> {
            TheaterStatusCard(
                loading = true,
                title = "正在解析网盘视频直链…",
                subtitle = currentFile?.fname.orEmpty()
            )
        }

        resolveError != null -> {
            TheaterErrorCard(
                message = resolveError,
                showFfplayInstaller = false,
                showSwitchEngine = false,
                hasNextEpisode = hasNextEpisode,
                onRetry = onRetryResolve,
                onSwitchEngine = onSwitchEngine,
                onFfplayInstalled = onFfplayInstalled,
                onPlayNext = onPlayNext
            )
        }

        engine is NetdiskFfplayEngine -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onGloballyPositioned { coords ->
                        if (!coords.isAttached) return@onGloballyPositioned
                        val r = coords.boundsInWindow()
                        engine.updateBounds(
                            r.left.toInt(), r.top.toInt(), r.width.toInt(), r.height.toInt()
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val err = engine.error
                val frozen = engine.frozenFrame
                when {
                    err != null -> TheaterErrorCard(
                        message = err,
                        showFfplayInstaller = false,
                        showSwitchEngine = true,
                        hasNextEpisode = hasNextEpisode,
                        onRetry = onRetryEngine,
                        onSwitchEngine = onSwitchEngine,
                        onFfplayInstalled = onFfplayInstalled,
                        onPlayNext = onPlayNext
                    )

                    engine.finished -> PlaybackEndedCard(
                        title = currentFile?.let { NetdiskVideoCatalog.displayTitle(it.fname) }.orEmpty(),
                        hasNextEpisode = hasNextEpisode,
                        onReplay = onReplay,
                        onPlayNext = onPlayNext
                    )

                    engine.embedded == true -> Unit

                    frozen != null -> {
                        Image(
                            bitmap = frozen,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )
                        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
                        TheaterStatusCard(
                            loading = true,
                            title = engine.statusText.ifBlank { "正在定位画面…" },
                            subtitle = if (engine.bufferSpeedBps > 1024L) "当前速率 ${formatBytes(engine.bufferSpeedBps)}/s" else ""
                        )
                    }

                    else -> TheaterStatusCard(
                        loading = engine.embedded == null,
                        title = engine.statusText.ifBlank { "正在缓冲网盘视频…" },
                        subtitle = if (engine.bufferSpeedBps > 1024L) "当前速率 ${formatBytes(engine.bufferSpeedBps)}/s" else currentFile?.fname.orEmpty()
                    )
                }
            }
        }

        engine is NetdiskJavaFxEngine -> {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val err = engine.error
                when {
                    err != null -> TheaterErrorCard(
                        message = err,
                        showFfplayInstaller = engine.requiresFfplayInstall && !hasFfplayExe,
                        showSwitchEngine = hasFfplayExe,
                        hasNextEpisode = hasNextEpisode,
                        onRetry = onRetryEngine,
                        onSwitchEngine = onSwitchEngine,
                        onFfplayInstalled = onFfplayInstalled,
                        onPlayNext = onPlayNext
                    )

                    engine.finished -> PlaybackEndedCard(
                        title = currentFile?.let { NetdiskVideoCatalog.displayTitle(it.fname) }.orEmpty(),
                        hasNextEpisode = hasNextEpisode,
                        onReplay = onReplay,
                        onPlayNext = onPlayNext
                    )

                    !engine.readyToRender -> TheaterStatusCard(
                        loading = true,
                        title = engine.statusText.ifBlank { "正在缓冲视频…" },
                        subtitle = buildString {
                            if (engine.bufferSpeedBps > 1024L) append("${formatBytes(engine.bufferSpeedBps)}/s")
                            if (engine.bufferedFraction > 0.01f) {
                                if (isNotEmpty()) append("  ·  ")
                                append("已缓冲 ${(engine.bufferedFraction * 100).roundToInt()}%")
                            }
                        }
                    )

                    else -> SwingPanel(
                        background = Color.Black,
                        factory = { engine.panel },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        useFfplay && !hasFfplayExe -> {
            InlineFfplayInstallerCard(onInstalled = onFfplayInstalled, onUseBuiltin = onSwitchEngine)
        }
    }
}

@Composable
private fun TheaterStatusCard(
    loading: Boolean,
    title: String,
    subtitle: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(32.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = TvAccent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(14.dp))
        }
        Text(
            text = title,
            color = TvTextPrimary,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = TvTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PlaybackEndedCard(
    title: String,
    hasNextEpisode: Boolean,
    onReplay: () -> Unit,
    onPlayNext: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(32.dp)
    ) {
        Text(
            text = "本集已播放完毕",
            color = TvTextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (title.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                color = TvTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onReplay,
                border = BorderStroke(1.dp, TvChromeBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TvTextPrimary)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("重播本集")
            }
            if (hasNextEpisode) {
                Button(
                    onClick = onPlayNext,
                    colors = ButtonDefaults.buttonColors(containerColor = TvAccent, contentColor = Color.White)
                ) {
                    Icon(PlayerIcons.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("播放下一集")
                }
            }
        }
    }
}

@Composable
private fun TheaterErrorCard(
    message: String,
    showFfplayInstaller: Boolean,
    showSwitchEngine: Boolean,
    hasNextEpisode: Boolean,
    onRetry: () -> Unit,
    onSwitchEngine: () -> Unit,
    onFfplayInstalled: () -> Unit,
    onPlayNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TvChrome,
        border = BorderStroke(1.dp, TvChromeBorder),
        modifier = Modifier.padding(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp).width(420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "视频加载遇到问题",
                color = TvTextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                color = TvTextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (showFfplayInstaller) {
                InlineFfplayDownloadButton(onInstalled = onFfplayInstalled)
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = TvAccent, contentColor = Color.White)
                ) {
                    Text("重试")
                }
                if (showSwitchEngine) {
                    OutlinedButton(
                        onClick = onSwitchEngine,
                        border = BorderStroke(1.dp, TvChromeBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TvTextPrimary)
                    ) {
                        Text("切换引擎")
                    }
                }
                if (hasNextEpisode) {
                    TextButton(onClick = onPlayNext) {
                        Text("下一集", color = TvGold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineFfplayInstallerCard(
    onInstalled: () -> Unit,
    onUseBuiltin: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TvChrome,
        border = BorderStroke(1.dp, TvChromeBorder),
        modifier = Modifier.padding(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp).width(420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "安装 FFmpeg 流式播放引擎",
                color = TvTextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "下载 FFmpeg 精简版到应用私有目录（不修改系统环境变量），即可直接边下边播网盘 4K / MKV / MP4 / AVI 等全格式视频。",
                color = TvTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            InlineFfplayDownloadButton(onInstalled = onInstalled)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onUseBuiltin) {
                Text("暂不下载，改用内置播放器", color = TvTextSecondary)
            }
        }
    }
}

@Composable
private fun InlineFfplayDownloadButton(onInstalled: () -> Unit) {
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var read by remember { mutableStateOf(0L) }
    var total by remember { mutableStateOf(0L) }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (downloading) {
            if (total > 0L) {
                LinearProgressIndicator(
                    progress = { (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                    color = TvAccent,
                    trackColor = TvCardBg,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
            } else {
                LinearProgressIndicator(
                    color = TvAccent,
                    trackColor = TvCardBg,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (total > 0L) "已下载 ${formatBytes(read)} / ${formatBytes(total)}" else "已下载 ${formatBytes(read)}",
                    color = TvTextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = { job?.cancel() },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("取消", color = TvGold, style = MaterialTheme.typography.labelSmall)
                }
            }
        } else {
            Button(
                onClick = {
                    errMsg = null
                    downloading = true
                    read = 0L
                    total = 0L
                    job = scope.launch {
                        try {
                            FfplayManager.download { r, t ->
                                read = r
                                total = t
                            }.onSuccess { onInstalled() }
                                .onFailure { errMsg = "下载失败：${it.message ?: "未知错误"}" }
                        } catch (c: CancellationException) {
                            errMsg = "已取消下载"
                            throw c
                        } catch (t: Throwable) {
                            errMsg = "下载失败：${t.message ?: "未知错误"}"
                        } finally {
                            downloading = false
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TvAccent, contentColor = Color.White)
            ) {
                Text("一键下载 FFmpeg 精简版（约 60 MB）")
            }
        }
        if (!errMsg.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(errMsg!!, color = Color(0xFFFF7B7B), style = MaterialTheme.typography.labelSmall)
        }
    }
}

// =========================================================================
// 右侧腾讯视频风格选集抽屉（方格选集 / 列表选集 / 搜索 / 正倒序 / 进度记忆）
// =========================================================================

@Composable
private fun EpisodeDrawer(
    folderTitle: String,
    shareId: String,
    playlist: List<ShareFile>,
    currentIndex: Int,
    gridMode: Boolean,
    reversed: Boolean,
    query: String,
    historySnapshot: Map<String, VideoPlaybackHistory.Record>,
    onToggleGridMode: () -> Unit,
    onToggleReversed: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onCloseDrawer: () -> Unit
) {
    val indexedItems = remember(playlist, reversed, query) {
        val base = playlist.mapIndexed { idx, file -> idx to file }
        val ordered = if (reversed) base.reversed() else base
        val q = query.trim()
        if (q.isEmpty()) ordered
        else ordered.filter { (idx, f) ->
            f.fname.contains(q, ignoreCase = true) || "${idx + 1}".contains(q)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex, gridMode, reversed) {
        if (!gridMode) {
            val pos = indexedItems.indexOfFirst { it.first == currentIndex }
            if (pos >= 0) runCatching { listState.animateScrollToItem(pos) }
        }
    }

    Row(modifier = Modifier.fillMaxHeight().width(304.dp)) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(TvChromeBorder))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TvDrawerBg)
                .padding(12.dp)
        ) {
            // 抽屉标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "选集",
                        color = TvTextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$folderTitle · 共 ${playlist.size} 集",
                        color = TvTextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleReversed, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = PlayerIcons.SwapVert,
                        contentDescription = if (reversed) "切换正序" else "切换倒序",
                        tint = if (reversed) TvAccent else TvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleGridMode, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = if (gridMode) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = if (gridMode) "切换列表视图" else "切换方格视图",
                        tint = TvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onCloseDrawer, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "收起选集",
                        tint = TvTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 剧集超过 6 集时显示紧凑搜索栏
            if (playlist.size > 6) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TvCardBg)
                        .border(1.dp, TvChromeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        PlayerIcons.Search,
                        contentDescription = null,
                        tint = TvTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("搜索剧集名称或集数…", color = TvTextMuted, style = MaterialTheme.typography.labelMedium)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = TvTextPrimary, fontSize = 12.sp),
                            cursorBrush = SolidColor(TvAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { onSearchFocusChange(it.isFocused) }
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "清空搜索",
                            tint = TvTextMuted,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onQueryChange("") }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (indexedItems.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("未匹配到相关剧集", color = TvTextMuted, style = MaterialTheme.typography.bodySmall)
                }
            } else if (gridMode) {
                // 腾讯视频经典方格选集
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(indexedItems, key = { it.second.fid }) { (idx, file) ->
                        val active = idx == currentIndex
                        val rec = historySnapshot[VideoPlaybackHistory.shared.keyOf(shareId, file.fid)]
                        val label = NetdiskVideoCatalog.shortEpisodeLabel(file.fname, idx)
                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) TvAccentSoft else TvCardBg)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) TvAccent else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectEpisode(idx) }
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (active) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = TvAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = label,
                                    color = if (active) TvGold else TvTextPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                            if (rec != null && (rec.completed || rec.progressFraction > 0.02f)) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth(if (rec.completed) 1f else rec.progressFraction)
                                        .height(2.5.dp)
                                        .background(if (active) TvAccent else TvGold.copy(alpha = 0.65f))
                                )
                            }
                        }
                    }
                }
                // 方格模式底部显示当前选中集完整标题
                playlist.getOrNull(currentIndex)?.let { activeFile ->
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TvCardBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "正在播放 · 第 ${currentIndex + 1} 集",
                                color = TvAccent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = NetdiskVideoCatalog.displayTitle(activeFile.fname),
                                color = TvTextPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                // 详细列表选集
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(indexedItems, key = { it.second.fid }) { (idx, file) ->
                        val active = idx == currentIndex
                        val rec = historySnapshot[VideoPlaybackHistory.shared.keyOf(shareId, file.fid)]
                        Surface(
                            onClick = { onSelectEpisode(idx) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) TvAccentSoft else TvCardBg,
                            border = BorderStroke(
                                width = if (active) 1.dp else 0.5.dp,
                                color = if (active) TvAccent else TvChromeBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (active) TvAccent else TvCardHover),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (active) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "${idx + 1}",
                                                color = TvTextSecondary,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(9.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = NetdiskVideoCatalog.displayTitle(file.fname),
                                            color = if (active) TvGold else TvTextPrimary,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        val meta = buildString {
                                            if (file.fsize > 0L) append(formatSize(file.fsize))
                                            when {
                                                active -> {
                                                    if (isNotEmpty()) append(" · ")
                                                    append("正在播放")
                                                }
                                                rec?.completed == true -> {
                                                    if (isNotEmpty()) append(" · ")
                                                    append("已看完")
                                                }
                                                rec != null && rec.progressFraction > 0.02f -> {
                                                    if (isNotEmpty()) append(" · ")
                                                    append("看到 ${(rec.progressFraction * 100).roundToInt()}%")
                                                }
                                            }
                                        }
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                color = if (active) TvAccent else TvTextMuted,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                                if (rec != null && (rec.completed || rec.progressFraction > 0.02f)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(if (rec.completed) 1f else rec.progressFraction)
                                            .height(2.dp)
                                            .background(if (active) TvAccent else TvGold.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 智能提示条 + 功能面板展开区（位于视频视口之外，永不被原生画面遮挡）
// =========================================================================

@Composable
private fun PlayerSmartStripArea(
    autoNextTarget: ShareFile?,
    autoNextSeconds: Int,
    onPlayAutoNextNow: () -> Unit,
    onCancelAutoNext: () -> Unit,
    resumeBannerMs: Long?,
    onRestartFromZero: () -> Unit,
    onDismissResume: () -> Unit,
    feedbackToast: String?,
    activeStrip: PlayerStrip,
    rate: Double,
    playMode: VideoPlayMode,
    aspectMode: VideoAspectMode,
    useFfplay: Boolean,
    ffplayExePresent: Boolean,
    onPickRate: (Double) -> Unit,
    onPickPlayMode: (VideoPlayMode) -> Unit,
    onPickAspectMode: (VideoAspectMode) -> Unit,
    onSelectEngine: (Boolean) -> Unit,
    onFfplayInstalled: () -> Unit,
    onCloseStrip: () -> Unit
) {
    val hasBanner = autoNextTarget != null || resumeBannerMs != null ||
        feedbackToast != null || activeStrip != PlayerStrip.NONE

    AnimatedVisibility(
        visible = hasBanner,
        enter = expandVertically(tween(150)) + fadeIn(tween(140)),
        exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF181B25))
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(TvChromeBorder))
            when {
                // 优先级 1：自动连播 3 秒倒计时条
                autoNextTarget != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(TvAccent)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${autoNextSeconds} 秒后自动连播下一集：${NetdiskVideoCatalog.displayTitle(autoNextTarget.fname)}",
                            color = TvTextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onPlayAutoNextNow,
                            colors = ButtonDefaults.buttonColors(containerColor = TvAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("立即播放", style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            onClick = onCancelAutoNext,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("取消", color = TvTextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // 优先级 2：展开的设置条（倍速 / 连播模式 / 画面比例 / 引擎 / 快捷键）
                activeStrip != PlayerStrip.NONE -> {
                    when (activeStrip) {
                        PlayerStrip.SPEED -> StripRow("播放倍速", onCloseStrip) {
                            FfplayPlaybackMath.SUPPORTED_RATES.forEach { r ->
                                val selected = abs(rate - r) < 0.01
                                StripOptionChip(
                                    label = if (abs(r - 1.0) < 0.01) "1.0x 原速" else "${formatPlayerRate(r)}x",
                                    selected = selected,
                                    onClick = { onPickRate(r) }
                                )
                            }
                        }

                        PlayerStrip.PLAY_MODE -> StripRow("连播模式", onCloseStrip) {
                            VideoPlayMode.entries.forEach { m ->
                                StripOptionChip(
                                    label = m.label,
                                    selected = playMode == m,
                                    onClick = { onPickPlayMode(m) }
                                )
                            }
                        }

                        PlayerStrip.ASPECT -> StripRow("画面比例", onCloseStrip) {
                            VideoAspectMode.entries.forEach { a ->
                                StripOptionChip(
                                    label = a.label,
                                    selected = aspectMode == a,
                                    onClick = { onPickAspectMode(a) }
                                )
                            }
                        }

                        PlayerStrip.ENGINE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("播放引擎", color = TvTextSecondary, style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(12.dp))
                                    StripOptionChip(
                                        label = if (ffplayExePresent) "FFplay 流式（推荐·全格式）" else "FFplay 流式（未安装）",
                                        selected = useFfplay && ffplayExePresent,
                                        onClick = { onSelectEngine(true) }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    StripOptionChip(
                                        label = "内置 JavaFX（MP4 兜底）",
                                        selected = !useFfplay || !ffplayExePresent,
                                        onClick = { onSelectEngine(false) }
                                    )
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = onCloseStrip, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = TvTextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (!ffplayExePresent) {
                                    Spacer(Modifier.height(8.dp))
                                    InlineFfplayDownloadButton(onInstalled = onFfplayInstalled)
                                }
                            }
                        }

                        PlayerStrip.SHORTCUTS -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "快捷键：Space 播放/暂停  ·  ←/→ 快退/快进10s（Shift+30s）  ·  ↑/↓ 音量  ·  M 静音  ·  [/] 倍速  ·  P/N 上/下一集  ·  L 选集  ·  F 全屏  ·  Esc 退出",
                                    color = TvTextSecondary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onCloseStrip, modifier = Modifier.size(26.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = TvTextMuted, modifier = Modifier.size(15.dp))
                                }
                            }
                        }

                        PlayerStrip.NONE -> Unit
                    }
                }

                // 优先级 3：断点续播条
                resumeBannerMs != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已为您从 ${formatTime(resumeBannerMs)} 继续播放",
                            color = TvTextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRestartFromZero,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text("从头播放", color = TvAccent, style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = onDismissResume, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭提示", tint = TvTextMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // 优先级 4：操作轻提示
                feedbackToast != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(TvAccent))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = feedbackToast,
                            color = TvTextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StripRow(
    label: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, color = TvTextSecondary, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(4.dp))
        content()
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "收起", tint = TvTextMuted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun StripOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) TvAccent else TvCardBg,
        border = BorderStroke(1.dp, if (selected) TvAccent else TvChromeBorder)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TvTextPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

// =========================================================================
// 底部腾讯视频风格控制底座（全宽橙色进度条 + 播放/选集/倍速/连播/音量/全屏）
// =========================================================================

@Composable
private fun PlayerBottomDock(
    engine: NetdiskPlaybackEngine?,
    volume: Float,
    rate: Double,
    playMode: VideoPlayMode,
    aspectMode: VideoAspectMode,
    episodeIndex: Int,
    episodeCount: Int,
    drawerOpen: Boolean,
    fullscreen: Boolean,
    activeStrip: PlayerStrip,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleStrip: (PlayerStrip) -> Unit,
    onToggleDrawer: () -> Unit,
    onDownloadCurrent: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onDraggingChange: (Boolean) -> Unit = {}
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }

    val durationMs = engine?.durationMs ?: 0L
    val seekable = durationMs > 0L
    val displayPosMs = if (dragging && seekable) (dragFraction * durationMs).toLong() else (engine?.positionMs ?: 0L)
    val progress = if (seekable) (displayPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val playing = engine?.playing == true
    val muted = engine?.muted == true

    Surface(color = TvChrome, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(TvChromeBorder))

            // 进度条行（含拖动实时时间预览）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // 后台缓冲进度底轨（JavaFX 兜底模式下直观显示缓冲进度）
                    val buffered = engine?.bufferedFraction ?: 0f
                    if (buffered > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(TvCardBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(buffered.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(Color(0xFF4A5168))
                            )
                        }
                    }
                    Slider(
                        value = progress,
                        onValueChange = {
                            if (!dragging) onDraggingChange(true)
                            dragging = true
                            dragFraction = it
                        },
                        onValueChangeFinished = {
                            if (seekable) engine?.seekTo((dragFraction * durationMs).toLong())
                            dragging = false
                            onDraggingChange(false)
                        },
                        enabled = seekable,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = TvAccent,
                            inactiveTrackColor = Color(0xFF2D3244),
                            disabledThumbColor = TvTextMuted,
                            disabledActiveTrackColor = TvTextMuted,
                            disabledInactiveTrackColor = Color(0xFF242836)
                        ),
                        modifier = Modifier.fillMaxWidth().height(24.dp)
                    )
                }
                if (dragging && seekable) {
                    Spacer(Modifier.width(8.dp))
                    TopPillBadge(
                        text = "${formatTime(displayPosMs)} / ${formatTime(durationMs)}",
                        bgColor = TvAccent,
                        textColor = Color.White,
                        mono = true
                    )
                }
            }

            // 主控制按钮行
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 上一集
                if (episodeCount > 1) {
                    DockIconButton(
                        icon = PlayerIcons.SkipPrevious,
                        description = "上一集 (P)",
                        enabled = episodeIndex > 0 || playMode == VideoPlayMode.REPEAT_ALL,
                        onClick = onPrevEpisode
                    )
                }

                // 播放 / 暂停（腾讯视频风格突出按钮）
                Surface(
                    onClick = { engine?.togglePlay() },
                    shape = CircleShape,
                    color = TvAccent,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停 (Space)" else "播放 (Space)",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // 下一集
                if (episodeCount > 1) {
                    DockIconButton(
                        icon = PlayerIcons.SkipNext,
                        description = "下一集 (N)",
                        enabled = episodeIndex + 1 < episodeCount || playMode == VideoPlayMode.REPEAT_ALL,
                        onClick = onNextEpisode
                    )
                }

                // 快退 / 快进 10 秒
                DockIconButton(
                    icon = PlayerIcons.FastRewind,
                    description = "快退 10 秒 (←)",
                    enabled = engine != null,
                    onClick = { engine?.seekRelative(-10_000L) }
                )
                DockIconButton(
                    icon = PlayerIcons.FastForward,
                    description = "快进 10 秒 (→)",
                    enabled = engine != null,
                    onClick = { engine?.seekRelative(10_000L) }
                )

                Spacer(Modifier.width(6.dp))

                // 时间显示
                Text(
                    text = "${formatTime(displayPosMs)} / ${if (seekable) formatTime(durationMs) else "--:--"}",
                    color = TvTextPrimary,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                )

                Spacer(Modifier.weight(1f))

                // 音量控制（静音 + 滑块）
                DockIconButton(
                    icon = if (muted || volume <= 0.001f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    description = if (muted) "取消静音 (M)" else "静音 (M)",
                    enabled = engine != null,
                    onClick = { engine?.toggleMute() }
                )
                Slider(
                    value = if (muted) 0f else volume,
                    onValueChange = onVolumeChange,
                    enabled = engine != null,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = TvAccent,
                        inactiveTrackColor = Color(0xFF2F3447)
                    ),
                    modifier = Modifier.width(78.dp).height(24.dp)
                )

                Spacer(Modifier.width(8.dp))

                // 倍速按钮
                DockTextPill(
                    text = if (abs(rate - 1.0) < 0.01) "倍速" else "${formatPlayerRate(rate)}x",
                    icon = Icons.Rounded.Speed,
                    highlighted = activeStrip == PlayerStrip.SPEED || abs(rate - 1.0) >= 0.01,
                    onClick = { onToggleStrip(PlayerStrip.SPEED) }
                )

                Spacer(Modifier.width(6.dp))

                // 连播模式按钮
                DockTextPill(
                    text = playMode.shortLabel,
                    icon = if (playMode == VideoPlayMode.REPEAT_ONE) PlayerIcons.RepeatOne else PlayerIcons.RepeatAll,
                    highlighted = activeStrip == PlayerStrip.PLAY_MODE || playMode != VideoPlayMode.STOP_AFTER_ONE,
                    onClick = { onToggleStrip(PlayerStrip.PLAY_MODE) }
                )

                Spacer(Modifier.width(6.dp))

                // 画面比例按钮
                DockTextPill(
                    text = aspectMode.label,
                    icon = PlayerIcons.AspectRatio,
                    highlighted = activeStrip == PlayerStrip.ASPECT || aspectMode != VideoAspectMode.FIT,
                    onClick = { onToggleStrip(PlayerStrip.ASPECT) }
                )

                // 选集抽屉按钮（多集时展示）
                if (episodeCount > 1) {
                    Spacer(Modifier.width(6.dp))
                    DockTextPill(
                        text = "选集",
                        icon = PlayerIcons.PlaylistPlay,
                        highlighted = drawerOpen,
                        onClick = onToggleDrawer
                    )
                }

                Spacer(Modifier.width(4.dp))

                // 后台下载当前视频
                DockIconButton(
                    icon = Icons.Outlined.Download,
                    description = "后台下载当前视频",
                    enabled = true,
                    onClick = onDownloadCurrent
                )

                // 全屏 / 退出全屏
                DockIconButton(
                    icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    description = if (fullscreen) "退出全屏 (F)" else "全屏 (F)",
                    enabled = true,
                    onClick = onToggleFullscreen
                )
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(34.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) TvTextPrimary else TvTextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DockTextPill(
    text: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (highlighted) TvAccentSoft else TvCardBg,
        border = BorderStroke(1.dp, if (highlighted) TvAccent else Color.Transparent)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) TvGold else TvTextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                color = if (highlighted) TvGold else TvTextPrimary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

private fun resolveInitialUseFfplay(): Boolean = when (SettingsRepository().previewEngine) {
    SettingsRepository.PREVIEW_JAVA_FX -> false
    SettingsRepository.PREVIEW_FFPLAY -> true
    else -> FfplayManager.locate() != null
}

private fun formatPlayerRate(rate: Double): String =
    if (rate == rate.toLong().toDouble()) rate.toLong().toString() else rate.toString()
