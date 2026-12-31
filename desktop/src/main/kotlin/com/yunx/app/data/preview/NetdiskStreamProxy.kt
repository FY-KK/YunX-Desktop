package com.yunx.app.data.preview

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.yunx.app.data.network.HttpClients
import com.yunx.app.util.Log
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

/**
 * 网盘视频在线播放的本地回环 HTTP Range 代理（`127.0.0.1:<随机空闲端口>`）。
 *
 * 为什么网盘在线播放走本地代理而非把直链直接塞进 ffplay 命令行：
 * 1. **凭证不进命令行**：Cookie / BDUSS / __puus 只保存在内存路由表中，进程参数中看不到任何敏感头；
 * 2. **完整复用应用网络栈**：走 [HttpClients.downloadClient]，自动继承用户的 HTTP 代理与 HTTP/2 设置，
 *    以及私有 GitHub 仓库的认证拦截器；
 * 3. **精确透传 Range + 平台请求头**：支持 `GET`/`HEAD` 与任意字节定位（206 Partial Content），
 *    拖动 10GB 4K 视频秒级起播；
 * 4. **直链过期自动续签**：网盘直链一般 15–30 分钟过期；长视频中途拖动若遇上游 401/403/410，
 *    代理会自动触发单飞刷新回调换取新直链并透明重试；
 * 5. **实时测速**：统计最近窗口的下游吞吐速率，供播放器顶栏展示「缓冲速度」。
 */
class NetdiskStreamProxy(
    private val clientProvider: () -> OkHttpClient = { HttpClients.downloadClient() }
) {

    data class UpstreamSource(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val fileName: String = "video.mp4",
        val contentLengthHint: Long = -1L
    )

    /** 一次视频会话在代理上的句柄；关闭播放或切换剧集时必须 [close] 注销 */
    inner class Registration internal constructor(
        val token: String,
        val localUrl: String
    ) : AutoCloseable {
        /** 最近 1 秒平均传输速率（字节/秒） */
        fun currentBytesPerSecond(): Long = routes[token]?.currentSpeedBps() ?: 0L

        override fun close() {
            routes.remove(token)?.cancelActive()
        }
    }

    private class RouteState(
        @Volatile var source: UpstreamSource,
        val onRefresh: (suspend () -> UpstreamSource?)?
    ) {
        val refreshLock = Any()

        @Volatile
        var lastRefreshAt = 0L

        private val speedWindowStart = AtomicLong(System.currentTimeMillis())
        private val speedWindowBytes = AtomicLong(0L)

        @Volatile
        private var lastSpeedBps = 0L

        private val activeCalls = ConcurrentHashMap.newKeySet<okhttp3.Call>()

        fun trackCall(call: okhttp3.Call) {
            activeCalls.add(call)
        }

        fun untrackCall(call: okhttp3.Call) {
            activeCalls.remove(call)
        }

        fun cancelActive() {
            activeCalls.forEach { runCatching { it.cancel() } }
            activeCalls.clear()
        }

        fun recordBytes(n: Long) {
            if (n <= 0L) return
            val now = System.currentTimeMillis()
            val start = speedWindowStart.get()
            val elapsed = now - start
            val bytes = speedWindowBytes.addAndGet(n)
            if (elapsed >= 500L) {
                if (speedWindowStart.compareAndSet(start, now)) {
                    val taken = speedWindowBytes.getAndSet(0L)
                    lastSpeedBps = (taken * 1000L) / max(elapsed, 1L)
                }
            } else if (lastSpeedBps == 0L && elapsed >= 120L) {
                lastSpeedBps = (bytes * 1000L) / max(elapsed, 1L)
            }
        }

        fun currentSpeedBps(): Long {
            val elapsed = System.currentTimeMillis() - speedWindowStart.get()
            if (elapsed > 2500L) return 0L
            return lastSpeedBps
        }
    }

    private val lock = Any()
    private val routes = ConcurrentHashMap<String, RouteState>()
    private val random = SecureRandom()

    @Volatile
    private var server: HttpServer? = null

    @Volatile
    private var executor: ExecutorService? = null

    @Volatile
    var port: Int = 0
        private set

    /**
     * 注册一条网盘视频流，返回给播放器使用的本地 `http://127.0.0.1:<port>/stream/<token>/<name>` 地址。
     */
    fun register(
        source: UpstreamSource,
        onRefresh: (suspend () -> UpstreamSource?)? = null
    ): Registration {
        val parsed = source.url.toHttpUrlOrNull()
        require(parsed != null && (parsed.scheme == "http" || parsed.scheme == "https")) {
            "不支持的视频流地址协议"
        }
        ensureStarted()
        val token = randomToken()
        routes[token] = RouteState(source, onRefresh)
        val safeName = sanitizePathName(source.fileName)
        val localUrl = "http://127.0.0.1:$port/stream/$token/$safeName"
        return Registration(token, localUrl)
    }

    /** 停止本地代理并取消所有在飞上游请求（测试清理或进程退出用） */
    fun stop() {
        synchronized(lock) {
            routes.values.forEach { it.cancelActive() }
            routes.clear()
            runCatching { server?.stop(0) }
            server = null
            runCatching { executor?.shutdownNow() }
            executor = null
            port = 0
        }
    }

    private fun ensureStarted() {
        if (server != null) return
        synchronized(lock) {
            if (server != null) return
            val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            s.createContext("/stream/", ::handleStream)
            val pool = Executors.newCachedThreadPool { r ->
                Thread(r, "yunx-video-proxy").apply { isDaemon = true }
            }
            s.executor = pool
            s.start()
            server = s
            executor = pool
            port = s.address.port
            Log.i(TAG, "网盘视频本地代理已启动: http://127.0.0.1:$port")
        }
    }

    private fun handleStream(exchange: HttpExchange) {
        try {
            val method = exchange.requestMethod.uppercase()
            if (method != "GET" && method != "HEAD") {
                sendSimple(exchange, 405, "Method Not Allowed")
                return
            }
            val token = extractToken(exchange.requestURI.rawPath)
            val route = token?.let { routes[it] }
            if (route == null) {
                sendSimple(exchange, 404, "Stream Not Found")
                return
            }
            val clientRange = exchange.requestHeaders.getFirst("Range")
            proxyRequest(exchange, route, method, clientRange, allowRefresh = true)
        } catch (e: IOException) {
            // 播放器拖动 / 关闭时主动断开连接属正常现象
            Log.d(TAG, "本地流连接断开: ${e.message}")
        } catch (t: Throwable) {
            Log.w(TAG, "本地流代理异常: ${t::class.simpleName} ${t.message}")
            runCatching { sendSimple(exchange, 502, "Bad Gateway") }
        } finally {
            runCatching { exchange.close() }
        }
    }

    private fun proxyRequest(
        exchange: HttpExchange,
        route: RouteState,
        method: String,
        clientRange: String?,
        allowRefresh: Boolean
    ) {
        val currentSource = route.source
        val reqBuilder = Request.Builder().url(currentSource.url)
        currentSource.headers.forEach { (k, v) ->
            if (!k.equals("Range", ignoreCase = true) && !k.equals("Host", ignoreCase = true)) {
                reqBuilder.header(k, v)
            }
        }
        if (!clientRange.isNullOrBlank()) {
            reqBuilder.header("Range", clientRange)
        }
        if (method == "HEAD") {
            // 部分网盘 CDN 不支持 HEAD（返回 403/405），改用 bytes=0-0 探测
            reqBuilder.get()
            if (clientRange.isNullOrBlank()) reqBuilder.header("Range", "bytes=0-0")
        } else {
            reqBuilder.get()
        }

        val call = clientProvider().newCall(reqBuilder.build())
        route.trackCall(call)
        try {
            call.execute().use { resp ->
                // 上游直链过期（401/403/410）→ 尝试单飞刷新一次后透明重试
                if (allowRefresh && resp.code in REFRESHABLE_CODES && route.onRefresh != null) {
                    if (tryRefreshSource(route, currentSource.url)) {
                        resp.close()
                        proxyRequest(exchange, route, method, clientRange, allowRefresh = false)
                        return
                    }
                }

                val upstreamContentType = resp.header("Content-Type").orEmpty()
                val effectiveContentType = when {
                    upstreamContentType.isBlank() ||
                        upstreamContentType.startsWith("application/octet-stream", ignoreCase = true) ||
                        upstreamContentType.startsWith("binary/octet-stream", ignoreCase = true) ->
                        NetdiskVideoCatalog.contentTypeFor(currentSource.fileName)
                    else -> upstreamContentType
                }

                val respHeaders = exchange.responseHeaders
                respHeaders.set("Content-Type", effectiveContentType)
                respHeaders.set("Accept-Ranges", resp.header("Accept-Ranges") ?: "bytes")
                respHeaders.set("Cache-Control", "no-store")
                resp.header("Content-Range")?.let { respHeaders.set("Content-Range", it) }
                resp.header("ETag")?.let { respHeaders.set("ETag", it) }

                if (method == "HEAD") {
                    val totalSize = parseTotalFromContentRange(resp.header("Content-Range"))
                        ?: resp.header("Content-Length")?.toLongOrNull()
                        ?: currentSource.contentLengthHint.takeIf { it > 0L }
                    if (totalSize != null && totalSize > 0L) {
                        respHeaders.set("Content-Length", totalSize.toString())
                    }
                    // HEAD 的 status 对 206 归为 200（带完整 Content-Length），便于播放器准确获取文件总大小
                    val headCode = if (resp.code == 206) 200 else resp.code
                    exchange.sendResponseHeaders(headCode, -1L)
                    return
                }

                val body = resp.body
                val contentLen = resp.header("Content-Length")?.toLongOrNull()
                    ?: body?.contentLength()?.takeIf { it >= 0L }
                    ?: -1L
                // HttpServer.sendResponseHeaders: >0 定长，0 chunked，-1 无响应体
                val responseLenParam = if (contentLen > 0L) contentLen else 0L
                exchange.sendResponseHeaders(resp.code, responseLenParam)

                if (body == null) return
                val out = exchange.responseBody
                val buf = ByteArray(STREAM_BUFFER_BYTES)
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        out.write(buf, 0, read)
                        route.recordBytes(read.toLong())
                    }
                }
                out.flush()
            }
        } finally {
            route.untrackCall(call)
            runCatching { call.cancel() }
        }
    }

    /** 单飞刷新直链（冷却窗口内不重复请求，避免并发 Range 触发风控） */
    private fun tryRefreshSource(route: RouteState, failedUrl: String): Boolean {
        val refresher = route.onRefresh ?: return false
        synchronized(route.refreshLock) {
            if (route.source.url != failedUrl) return true
            val now = System.currentTimeMillis()
            if (now - route.lastRefreshAt < REFRESH_COOLDOWN_MS) return false
            route.lastRefreshAt = now
            val refreshed = runCatching { runBlocking { refresher() } }.getOrNull() ?: return false
            route.source = refreshed
            Log.i(TAG, "网盘视频直链已自动续签")
            return true
        }
    }

    private fun extractToken(rawPath: String?): String? {
        if (rawPath.isNullOrBlank()) return null
        val rest = rawPath.removePrefix("/stream/")
        val slash = rest.indexOf('/')
        val token = if (slash > 0) rest.substring(0, slash) else rest
        return token.takeIf { it.isNotBlank() }
    }

    private fun parseTotalFromContentRange(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val totalPart = header.substringAfterLast('/', "").trim()
        return totalPart.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun sanitizePathName(fileName: String): String {
        val ext = NetdiskVideoCatalog.extensionOf(fileName).ifBlank { "mp4" }
        val base = fileName.substringBeforeLast('.', fileName)
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .take(40)
            .ifBlank { "video" }
        return URLEncoder.encode("$base.$ext", StandardCharsets.UTF_8.name()).replace("+", "%20")
    }

    private fun sendSimple(exchange: HttpExchange, status: Int, text: String) {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "text/plain; charset=utf-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun randomToken(): String {
        val bytes = ByteArray(24)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "YunX-StreamProxy"
        private const val STREAM_BUFFER_BYTES = 64 * 1024
        private const val REFRESH_COOLDOWN_MS = 10_000L
        private val REFRESHABLE_CODES = setOf(401, 403, 410)

        /** 进程级共享本地代理（按需懒启动，JVM 退出时自动停止） */
        val shared: NetdiskStreamProxy by lazy {
            NetdiskStreamProxy().also { proxy ->
                runCatching {
                    Runtime.getRuntime().addShutdownHook(Thread { proxy.stop() })
                }
            }
        }
    }
}
