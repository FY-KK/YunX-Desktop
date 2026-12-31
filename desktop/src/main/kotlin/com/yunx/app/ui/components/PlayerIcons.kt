package com.yunx.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 播放器专用矢量图标集（24dp Material 几何风格）。
 *
 * 本项目使用裁剪后的 `material-icons-extended-trimmed-1.7.3.jar` 控制体积，
 * 播放器新增图标直接以纯矢量路径定义，零依赖膨胀，不破坏打包体积裁剪。
 */
internal object PlayerIcons {

    private fun buildIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private val fill = SolidColor(Color.Black)

    /** 上一集（|<） */
    val SkipPrevious: ImageVector by lazy {
        buildIcon("PlayerSkipPrevious") {
            path(fill = fill) {
                moveTo(6f, 6f)
                horizontalLineTo(8f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
                moveTo(9.5f, 12f)
                lineTo(18f, 18f)
                verticalLineTo(6f)
                close()
            }
        }
    }

    /** 下一集（>|） */
    val SkipNext: ImageVector by lazy {
        buildIcon("PlayerSkipNext") {
            path(fill = fill) {
                moveTo(6f, 18f)
                lineTo(14.5f, 12f)
                lineTo(6f, 6f)
                verticalLineTo(18f)
                close()
                moveTo(16f, 6f)
                verticalLineTo(18f)
                horizontalLineTo(18f)
                verticalLineTo(6f)
                close()
            }
        }
    }

    /** 快退（<<） */
    val FastRewind: ImageVector by lazy {
        buildIcon("PlayerFastRewind") {
            path(fill = fill) {
                moveTo(11f, 18f)
                verticalLineTo(6f)
                lineTo(2.5f, 12f)
                lineTo(11f, 18f)
                close()
                moveTo(11.5f, 12f)
                lineTo(20f, 18f)
                verticalLineTo(6f)
                lineTo(11.5f, 12f)
                close()
            }
        }
    }

    /** 快进（>>） */
    val FastForward: ImageVector by lazy {
        buildIcon("PlayerFastForward") {
            path(fill = fill) {
                moveTo(4f, 18f)
                lineTo(12.5f, 12f)
                lineTo(4f, 6f)
                verticalLineTo(18f)
                close()
                moveTo(13f, 6f)
                verticalLineTo(18f)
                lineTo(21.5f, 12f)
                lineTo(13f, 6f)
                close()
            }
        }
    }

    /** 选集 / 播放列表 */
    val PlaylistPlay: ImageVector by lazy {
        buildIcon("PlayerPlaylistPlay") {
            path(fill = fill) {
                moveTo(3f, 10f)
                horizontalLineTo(14f)
                verticalLineTo(12f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 6f)
                horizontalLineTo(14f)
                verticalLineTo(8f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(16f)
                horizontalLineTo(3f)
                close()
                moveTo(16f, 13f)
                verticalLineTo(21f)
                lineTo(22f, 17f)
                close()
            }
        }
    }

    /** 列表循环 / 自动连播 */
    val RepeatAll: ImageVector by lazy {
        buildIcon("PlayerRepeatAll") {
            path(fill = fill) {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                lineTo(21f, 6f)
                lineTo(17f, 2f)
                verticalLineTo(5f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(7f)
                verticalLineTo(7f)
                close()
                moveTo(17f, 17f)
                horizontalLineTo(7f)
                verticalLineTo(14f)
                lineTo(3f, 18f)
                lineTo(7f, 22f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
                close()
            }
        }
    }

    /** 单集循环 */
    val RepeatOne: ImageVector by lazy {
        buildIcon("PlayerRepeatOne") {
            path(fill = fill) {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                lineTo(21f, 6f)
                lineTo(17f, 2f)
                verticalLineTo(5f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(7f)
                verticalLineTo(7f)
                close()
                moveTo(17f, 17f)
                horizontalLineTo(7f)
                verticalLineTo(14f)
                lineTo(3f, 18f)
                lineTo(7f, 22f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
                close()
                moveTo(13f, 15f)
                verticalLineTo(9f)
                horizontalLineTo(12f)
                lineTo(10f, 10f)
                verticalLineTo(11f)
                horizontalLineTo(11.5f)
                verticalLineTo(15f)
                close()
            }
        }
    }

    /** 画面比例 */
    val AspectRatio: ImageVector by lazy {
        buildIcon("PlayerAspectRatio") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(19f, 12f)
                horizontalLineTo(17f)
                verticalLineTo(15f)
                horizontalLineTo(14f)
                verticalLineTo(17f)
                horizontalLineTo(19f)
                verticalLineTo(12f)
                close()
                moveTo(7f, 9f)
                horizontalLineTo(10f)
                verticalLineTo(7f)
                horizontalLineTo(5f)
                verticalLineTo(12f)
                horizontalLineTo(7f)
                verticalLineTo(9f)
                close()
                moveTo(21f, 3f)
                horizontalLineTo(3f)
                curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
                verticalLineTo(19f)
                curveTo(1f, 20.1f, 1.9f, 21f, 3f, 21f)
                horizontalLineTo(21f)
                curveTo(22.1f, 21f, 23f, 20.1f, 23f, 19f)
                verticalLineTo(5f)
                curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f)
                close()
                moveTo(21f, 19f)
                horizontalLineTo(3f)
                verticalLineTo(5f)
                horizontalLineTo(21f)
                verticalLineTo(19f)
                close()
            }
        }
    }

    /** 键盘快捷键 */
    val Keyboard: ImageVector by lazy {
        buildIcon("PlayerKeyboard") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(20f, 5f)
                horizontalLineTo(4f)
                curveTo(2.9f, 5f, 2f, 5.9f, 2f, 7f)
                verticalLineTo(17f)
                curveTo(2f, 18.1f, 2.9f, 19f, 4f, 19f)
                horizontalLineTo(20f)
                curveTo(21.1f, 19f, 22f, 18.1f, 22f, 17f)
                verticalLineTo(7f)
                curveTo(22f, 5.9f, 21.1f, 5f, 20f, 5f)
                close()
                moveTo(20f, 17f)
                horizontalLineTo(4f)
                verticalLineTo(7f)
                horizontalLineTo(20f)
                verticalLineTo(17f)
                close()
                moveTo(11f, 8f)
                horizontalLineTo(13f)
                verticalLineTo(10f)
                horizontalLineTo(11f)
                close()
                moveTo(11f, 11f)
                horizontalLineTo(13f)
                verticalLineTo(13f)
                horizontalLineTo(11f)
                close()
                moveTo(8f, 8f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(8f)
                close()
                moveTo(8f, 11f)
                horizontalLineTo(10f)
                verticalLineTo(13f)
                horizontalLineTo(8f)
                close()
                moveTo(5f, 11f)
                horizontalLineTo(7f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                close()
                moveTo(5f, 8f)
                horizontalLineTo(7f)
                verticalLineTo(10f)
                horizontalLineTo(5f)
                close()
                moveTo(8f, 14f)
                horizontalLineTo(16f)
                verticalLineTo(16f)
                horizontalLineTo(8f)
                close()
                moveTo(14f, 11f)
                horizontalLineTo(16f)
                verticalLineTo(13f)
                horizontalLineTo(14f)
                close()
                moveTo(14f, 8f)
                horizontalLineTo(16f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                close()
                moveTo(17f, 11f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                close()
                moveTo(17f, 8f)
                horizontalLineTo(19f)
                verticalLineTo(10f)
                horizontalLineTo(17f)
                close()
            }
        }
    }

    /** 倒序/正序排序 */
    val SwapVert: ImageVector by lazy {
        buildIcon("PlayerSwapVert") {
            path(fill = fill) {
                moveTo(16f, 17.01f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                verticalLineTo(17.01f)
                horizontalLineTo(11f)
                lineTo(15f, 21f)
                lineTo(19f, 17.01f)
                horizontalLineTo(16f)
                close()
                moveTo(9f, 3f)
                lineTo(5f, 6.99f)
                horizontalLineTo(8f)
                verticalLineTo(14f)
                horizontalLineTo(10f)
                verticalLineTo(6.99f)
                horizontalLineTo(13f)
                lineTo(9f, 3f)
                close()
            }
        }
    }

    /** 视频胶片图标（用于文件列表高亮视频文件） */
    val VideoFile: ImageVector by lazy {
        buildIcon("PlayerVideoFile") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(18f, 4f)
                lineTo(20f, 8f)
                horizontalLineTo(17f)
                lineTo(15f, 4f)
                horizontalLineTo(13f)
                lineTo(15f, 8f)
                horizontalLineTo(12f)
                lineTo(10f, 4f)
                horizontalLineTo(8f)
                lineTo(10f, 8f)
                horizontalLineTo(7f)
                lineTo(5f, 4f)
                horizontalLineTo(4f)
                curveTo(2.9f, 4f, 2f, 4.9f, 2f, 6f)
                verticalLineTo(18f)
                curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
                horizontalLineTo(20f)
                curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
                verticalLineTo(4f)
                horizontalLineTo(18f)
                close()
                moveTo(10f, 16.5f)
                verticalLineTo(10.5f)
                lineTo(15.5f, 13.5f)
                close()
            }
        }
    }

    /** 搜索放大镜（选集筛选用） */
    val Search: ImageVector by lazy {
        buildIcon("PlayerSearch") {
            path(
                stroke = fill,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 4f)
                arcToRelative(7f, 7f, 0f, true, true, -0.01f, 0f)
                moveTo(16.2f, 16.2f)
                lineTo(20.5f, 20.5f)
            }
        }
    }
}
