package com.yunx.app.data.preview

import com.yunx.app.data.network.model.ShareFile

/**
 * 网盘在线播放器的打开请求：携带当前分享目录的视频连播列表与初始选集。
 */
data class NetdiskVideoPreviewRequest(
    val shareId: String,
    val folderTitle: String,
    val platformName: String,
    val playlist: List<ShareFile>,
    val initialIndex: Int,
    /** 若从下载直链弹窗直接进入预览，复用已取好的流，避免二次请求与重复转存 */
    val preResolvedFid: String? = null,
    val preResolvedStream: NetdiskResolvedVideoStream? = null
)

/**
 * 单集网盘视频的可播放流信息。
 *
 * @param cleanupAction 切换剧集或关闭播放器时必须执行的云端临时转存清理回调（如夸克/115/光鸭的临时目录）
 */
data class NetdiskResolvedVideoStream(
    val file: ShareFile,
    val url: String,
    val headers: Map<String, String>,
    val isHls: Boolean,
    val size: Long,
    val cleanupAction: (suspend () -> Unit)? = null
)
