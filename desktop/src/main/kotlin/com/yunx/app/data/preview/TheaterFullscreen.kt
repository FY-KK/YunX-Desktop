package com.yunx.app.data.preview

import com.sun.jna.platform.win32.WinDef
import com.yunx.app.ui.components.PreviewFullscreen
import com.yunx.app.util.Log
import java.awt.Frame
import java.awt.Rectangle
import java.awt.Window
import javax.swing.SwingUtilities

/**
 * 网盘影院播放器的真·无边框全屏管理器（Windows 原生 Borderless Fullscreen）。
 *
 * 为什么不直接用 Compose 的 `WindowPlacement.Fullscreen`（底层调 AWT `GraphicsDevice.setFullScreenWindow`）：
 * 1. AWT 独占全屏在 Windows 上会破坏嵌入式 `SetParent`（`WS_CHILD`）SDL2 视频子窗口的 D3D 表面，导致画面定格、仅剩声音；
 * 2. AWT 独占全屏会导致 Skiko OpenGL/ANGLE 渲染表面错位，出现重影控制栏；
 * 3. 无边框全屏直接修改宿主 HWND 样式并精确铺满显示器 `rcMonitor`（自动压住任务栏），
 *    不销毁/重建 HWND、零黑屏闪断，且支持在 100% 铺满的视频画面之上平滑悬浮腾讯视频风格控制栏与选集抽屉。
 */
internal object TheaterFullscreen {

    private const val TAG = "YunX-TheaterFS"

    private var active = false
    private var savedHwnd: WinDef.HWND? = null
    private var savedStyle = 0
    private var savedExStyle = 0
    private var savedRect: Rectangle? = null
    private var wasMaximized = false
    private var fallbackUsed = false

    /** 当前全屏所在显示器的物理像素矩形（用于 Win32 GetCursorPos 判定） */
    @Volatile
    var monitorPhysicalBounds: Rectangle = Rectangle(0, 0, 1920, 1080)
        private set

    /** 当前全屏所在显示器的 AWT 逻辑矩形（与 Compose Dp 坐标对齐，用于悬浮 HUD 精确定位） */
    @Volatile
    var monitorLogicalBounds: Rectangle = Rectangle(0, 0, 1920, 1080)
        private set

    fun set(on: Boolean) {
        val win = PreviewFullscreen.window
        if (on) enter(win) else exit(win)
    }

    private fun enter(win: Window?) {
        if (active) return
        if (!FfplayManager.isWindows() || win == null) {
            active = true
            fallbackUsed = true
            PreviewFullscreen.set(true)
            return
        }
        val hwnd = FfplayManager.hostWindowHandle(win)
        val styles = hwnd?.let { FfplayWindowFx.getWindowStyles(it) }
        val rect = hwnd?.let { FfplayWindowFx.getWindowRect(it) }
        val monPhysical = hwnd?.let { FfplayWindowFx.getMonitorBounds(it) }
        if (hwnd == null || styles == null || rect == null || monPhysical == null) {
            active = true
            fallbackUsed = true
            PreviewFullscreen.set(true)
            return
        }

        val frame = win as? Frame
        wasMaximized = frame != null && (frame.extendedState and Frame.MAXIMIZED_BOTH) != 0
        savedHwnd = hwnd
        savedStyle = styles.first
        savedExStyle = styles.second
        savedRect = rect
        monitorPhysicalBounds = monPhysical
        monitorLogicalBounds = runCatching { win.graphicsConfiguration.bounds }.getOrDefault(monPhysical)

        // 先退出最大化态再改无边框矩形：保留 MAXIMIZED_BOTH 标志会让 Windows 夹紧窗口到 WorkingArea（露出任务栏）
        if (wasMaximized && frame != null) {
            runCatching {
                frame.extendedState = frame.extendedState and Frame.MAXIMIZED_BOTH.inv()
            }
        }

        val ok = FfplayWindowFx.applyBorderlessFullscreen(hwnd, monPhysical)
        if (!ok) {
            active = true
            fallbackUsed = true
            PreviewFullscreen.set(true)
            return
        }
        active = true
        fallbackUsed = false
        Log.i(TAG, "进入无边框全屏: physical=$monPhysical logical=$monitorLogicalBounds")
        SwingUtilities.invokeLater {
            runCatching {
                win.validate()
                win.repaint()
            }
        }
    }

    private fun exit(win: Window?) {
        if (!active) return
        active = false
        if (fallbackUsed) {
            fallbackUsed = false
            PreviewFullscreen.set(false)
            return
        }
        val hwnd = savedHwnd ?: FfplayManager.hostWindowHandle(win)
        val rect = savedRect
        val restoreMax = wasMaximized
        savedHwnd = null
        savedRect = null
        wasMaximized = false

        if (hwnd != null && rect != null) {
            FfplayWindowFx.restoreWindowedStyle(hwnd, savedStyle, savedExStyle, rect)
        }
        if (win != null) {
            SwingUtilities.invokeLater {
                runCatching {
                    val frame = win as? Frame
                    if (restoreMax && frame != null) {
                        frame.extendedState = frame.extendedState or Frame.MAXIMIZED_BOTH
                    }
                    win.validate()
                    win.repaint()
                }
            }
        }
        Log.i(TAG, "已退出无边框全屏")
    }
}
