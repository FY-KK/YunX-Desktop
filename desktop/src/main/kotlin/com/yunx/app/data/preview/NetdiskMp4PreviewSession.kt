package com.yunx.app.data.preview

import com.yunx.app.data.network.HttpClients
import com.yunx.app.util.Log
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import kotlin.math.max

/**
 * 网盘单文件 MP4/FLV 的 JavaFX 兜底缓冲会话。
 *
 * 与面向视频平台的 [Mp4PreviewSession] 的区别：
 * - 允许 HTTP 与 HTTPS 网盘 CDN 地址（如百度明文 CDN 可能是 `http://`）；
 * - 直接复用 [HttpClients.downloadClient] 跟随网盘 CDN 跳转并携带对应平台请求头，
 *   不因跨子域 CDN 重定向剥离 Cookie/Referer；
 * - 暴露实时缓冲字节数、总大小与下载速度，供腾讯视频风格播放器展示加载与缓冲状态；
 * - faststart MP4 下够前导（4 MiB）即可起播，大文件不再白等过久。
 */
internal class NetdiskMp4PreviewSession private constructor(
    val file: File,
    private val job: BufferJob
) {
    val uri: String = file.toURI().toString()
    val downloadedBytes: Long get() = job.downloaded
    val totalBytes: Long get() = job.total
    val speedBytesPerSec: Long get() = job.speedBps
    val isFinished: Boolean get() = job.finished

    fun cancel() = job.cancel()

    companion object {
        private const val TAG = "YunX-NetdiskMp4"

        /** faststart MP4 起播前导字节数（4 MiB 足够解析 moov + 首段缓冲） */
        private const val PROLOGUE_BYTES = 4L * 1024 * 1024

        /** 容器头扫描上限 */
        private const val HEAD_SCAN_LIMIT = 4L * 1024 * 1024

        /** 等待可起播上限（45 秒） */
        private const val READY_TIMEOUT_MS = 45_000L

        private const val POLL_MS = 60L

        private val cacheDir: File
            get() = File(System.getProperty("java.io.tmpdir"), "yunx-netdisk-preview")

        fun prepare(
            sourceUrl: String,
            headers: Map<String, String>,
            fileName: String,
            onProgress: (downloaded: Long, total: Long, speedBps: Long) -> Unit = { _, _, _ -> }
        ): Result<NetdiskMp4PreviewSession> {
            val parsed = sourceUrl.toHttpUrlOrNull()
            if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https")) {
                return Result.failure(IllegalArgumentException("不支持的视频链接协议"))
            }
            val ext = NetdiskVideoCatalog.extensionOf(fileName).ifBlank { "mp4" }
            return runCatching {
                val dir = cacheDir.apply { mkdirs() }
                sweepStaleFiles(dir)
                val file = File(dir, "nd-${UUID.randomUUID()}.$ext")
                val job = BufferJob(sourceUrl, headers, ext == "flv", file, onProgress)
                job.start()
                val ready = job.awaitPlayable(READY_TIMEOUT_MS, POLL_MS)
                if (ready) {
                    NetdiskMp4PreviewSession(file, job)
                } else {
                    val err = job.failure
                    job.cancel()
                    throw err ?: IOException("视频缓冲超时（非 faststart 大文件建议使用 FFplay 引擎直接流式播放）")
                }
            }.onFailure {
                Log.w(TAG, "网盘 MP4 兜底缓冲失败: ${it.message}")
            }
        }

        private fun sweepStaleFiles(dir: File) {
            val threshold = System.currentTimeMillis() - 12 * 60 * 60 * 1000L
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < threshold) {
                    runCatching { f.delete() }
                }
            }
        }
    }

    private class BufferJob(
        private val url: String,
        private val headers: Map<String, String>,
        private val isFlv: Boolean,
        private val file: File,
        private val onProgress: (Long, Long, Long) -> Unit
    ) {
        private val client: OkHttpClient = HttpClients.downloadClient()

        @Volatile
        var downloaded = 0L

        @Volatile
        var total = -1L

        @Volatile
        var speedBps = 0L

        @Volatile
        var failure: Throwable? = null

        @Volatile
        var finished = false

        @Volatile
        private var cancelled = false

        @Volatile
        private var call: Call? = null

        @Volatile
        private var response: Response? = null

        @Volatile
        private var out: OutputStream? = null

        @Volatile
        private var worker: Thread? = null

        @Volatile
        private var headResult: Boolean? = null

        private var lastScanBytes = -1L

        fun start() {
            worker = Thread({ runDownload() }, "netdisk-mp4-buffer").apply {
                isDaemon = true
                start()
            }
        }

        fun cancel() {
            if (cancelled) return
            cancelled = true
            runCatching { call?.cancel() }
            runCatching { response?.close() }
            runCatching { out?.close() }
            runCatching { worker?.join(1000) }
            runCatching { file.delete() }
        }

        fun awaitPlayable(timeoutMs: Long, pollMs: Long): Boolean {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (cancelled || failure != null) return false
                if (isFlv || headScan() == true) {
                    val need = if (total in 0 until PROLOGUE_BYTES) total else PROLOGUE_BYTES
                    if (downloaded >= need && downloaded > 0L) return true
                }
                if (finished) return downloaded > 0L
                Thread.sleep(pollMs)
            }
            return false
        }

        private fun runDownload() {
            try {
                val reqBuilder = Request.Builder().url(url)
                headers.forEach { (k, v) ->
                    if (!k.equals("Range", ignoreCase = true)) reqBuilder.header(k, v)
                }
                val activeCall = client.newCall(reqBuilder.get().build())
                call = activeCall
                val resp = activeCall.execute()
                response = resp
                resp.use { r ->
                    if (!r.isSuccessful) throw IOException("上游返回 HTTP ${r.code}")
                    if (r.header("Content-Type").orEmpty().contains("text/html", ignoreCase = true)) {
                        throw IOException("直链返回了网页而非视频流，可能已失效或需登录")
                    }
                    total = r.body?.contentLength() ?: -1L
                    val body = r.body ?: throw IOException("响应无内容")
                    val output = file.outputStream()
                    out = output
                    val buf = ByteArray(64 * 1024)
                    var windowStart = System.currentTimeMillis()
                    var windowBytes = 0L
                    body.byteStream().use { input ->
                        while (!cancelled) {
                            val read = input.read(buf)
                            if (read < 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            windowBytes += read
                            val now = System.currentTimeMillis()
                            val elapsed = now - windowStart
                            if (elapsed >= 400L) {
                                speedBps = (windowBytes * 1000L) / max(elapsed, 1L)
                                windowStart = now
                                windowBytes = 0L
                                onProgress(downloaded, total, speedBps)
                            }
                        }
                    }
                    output.flush()
                }
                finished = true
                onProgress(downloaded, total, speedBps)
            } catch (t: Throwable) {
                if (!cancelled) {
                    failure = t
                    Log.w(TAG, "网盘 MP4 缓冲中断: ${t.message}")
                }
            } finally {
                runCatching { out?.close() }
                if (cancelled) runCatching { file.delete() }
            }
        }

        private fun headScan(): Boolean? {
            headResult?.let { return it }
            val have = downloaded
            if (have < 8 || have == lastScanBytes) return headResult
            lastScanBytes = have
            val res = scanBoxes(have)
            headResult = res
            return res
        }

        private fun scanBoxes(available: Long): Boolean? {
            val limit = minOf(available, HEAD_SCAN_LIMIT)
            if (limit < 8) return null
            val data = ByteArray(limit.toInt())
            val read = runCatching { FileInputStream(file).use { it.read(data) } }.getOrDefault(-1)
            if (read < 8) return null
            var pos = 0
            while (pos + 8 <= read) {
                var size = readUInt32(data, pos)
                val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
                var headerSize = 8L
                if (size == 1L) {
                    if (pos + 16 > read) return null
                    size = readUInt64(data, pos + 8)
                    headerSize = 16L
                } else if (size == 0L) {
                    size = read - pos.toLong()
                }
                if (size < headerSize) return null
                if (type == "moov") return if (pos + size <= read) true else null
                if (type == "mdat" || type == "moof") return false
                val next = pos + size
                if (next > read) return null
                pos = next.toInt()
            }
            return null
        }

        private fun readUInt32(data: ByteArray, offset: Int): Long =
            ((data[offset].toLong() and 0xFF) shl 24) or
                ((data[offset + 1].toLong() and 0xFF) shl 16) or
                ((data[offset + 2].toLong() and 0xFF) shl 8) or
                (data[offset + 3].toLong() and 0xFF)

        private fun readUInt64(data: ByteArray, offset: Int): Long {
            var value = 0L
            for (i in 0 until 8) value = (value shl 8) or (data[offset + i].toLong() and 0xFF)
            return value
        }
    }
}
