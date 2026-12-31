package com.yunx.app.data.preview

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetdiskStreamProxyTest {

    @Test
    fun proxiesRangeRequestsWithPlatformHeadersAndMimeType() {
        val upstream = MockWebServer()
        upstream.start()
        val client = OkHttpClient()
        val proxy = NetdiskStreamProxy { client }
        try {
            val payload = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
            upstream.enqueue(
                MockResponse()
                    .setResponseCode(206)
                    .setHeader("Content-Type", "application/octet-stream")
                    .setHeader("Content-Range", "bytes 10-19/${payload.length}")
                    .setBody(payload.substring(10, 20))
            )

            val reg = proxy.register(
                NetdiskStreamProxy.UpstreamSource(
                    url = upstream.url("/dl/video").toString(),
                    headers = mapOf(
                        "Cookie" to "sid=abc123",
                        "Referer" to "https://pan.quark.cn/",
                        "User-Agent" to "YunX-Test-UA"
                    ),
                    fileName = "episode01.mkv",
                    contentLengthHint = payload.length.toLong()
                )
            )

            val req = Request.Builder()
                .url(reg.localUrl)
                .header("Range", "bytes=10-19")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                assertEquals(206, resp.code)
                assertEquals("video/x-matroska", resp.header("Content-Type"))
                assertEquals("bytes 10-19/${payload.length}", resp.header("Content-Range"))
                assertEquals("ABCDEFGHIJ", resp.body?.string())
            }

            val recorded = upstream.takeRequest()
            assertEquals("sid=abc123", recorded.getHeader("Cookie"))
            assertEquals("https://pan.quark.cn/", recorded.getHeader("Referer"))
            assertEquals("YunX-Test-UA", recorded.getHeader("User-Agent"))
            assertEquals("bytes=10-19", recorded.getHeader("Range"))

            // 注销后返回 404
            reg.close()
            client.newCall(Request.Builder().url(reg.localUrl).get().build()).execute().use { resp ->
                assertEquals(404, resp.code)
            }
        } finally {
            proxy.stop()
            upstream.shutdown()
        }
    }

    @Test
    fun autoRefreshesExpiredUpstreamOn403() {
        val upstream = MockWebServer()
        upstream.start()
        val client = OkHttpClient()
        val proxy = NetdiskStreamProxy { client }
        try {
            // 首次返回 403（模拟网盘直链过期），刷新后新 URL 返回 200
            upstream.enqueue(MockResponse().setResponseCode(403).setBody("expired"))
            upstream.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "video/mp4")
                    .setBody("FRESH_VIDEO_DATA")
            )

            var refreshedCalled = false
            val reg = proxy.register(
                source = NetdiskStreamProxy.UpstreamSource(
                    url = upstream.url("/expired").toString(),
                    fileName = "movie.mp4"
                ),
                onRefresh = {
                    refreshedCalled = true
                    NetdiskStreamProxy.UpstreamSource(
                        url = upstream.url("/fresh").toString(),
                        headers = mapOf("Cookie" to "fresh=1"),
                        fileName = "movie.mp4"
                    )
                }
            )

            client.newCall(Request.Builder().url(reg.localUrl).get().build()).execute().use { resp ->
                assertEquals(200, resp.code)
                assertEquals("FRESH_VIDEO_DATA", resp.body?.string())
            }
            assertTrue(refreshedCalled)
            assertEquals("/expired", upstream.takeRequest().path)
            val second = upstream.takeRequest()
            assertEquals("/fresh", second.path)
            assertEquals("fresh=1", second.getHeader("Cookie"))
            reg.close()
        } finally {
            proxy.stop()
            upstream.shutdown()
        }
    }
}
