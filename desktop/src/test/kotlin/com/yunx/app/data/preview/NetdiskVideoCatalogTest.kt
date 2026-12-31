package com.yunx.app.data.preview

import com.yunx.app.data.network.model.ShareFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetdiskVideoCatalogTest {

    private fun file(fid: String, name: String, isDir: Boolean = false) = ShareFile(
        fid = fid,
        fname = name,
        fsize = 1024L * 1024L,
        isdir = isDir,
        pdirFid = "0",
        fidToken = ""
    )

    @Test
    fun detectsVideoFilesAndExcludesDirectories() {
        assertTrue(NetdiskVideoCatalog.isVideoFile(file("1", "movie.mp4")))
        assertTrue(NetdiskVideoCatalog.isVideoFile(file("2", "episode.MKV")))
        assertTrue(NetdiskVideoCatalog.isVideoFile(file("3", "clip.mov")))
        assertTrue(NetdiskVideoCatalog.isVideoFile(file("4", "stream.m3u8")))
        assertFalse(NetdiskVideoCatalog.isVideoFile(file("5", "movie.mp4", isDir = true)))
        assertFalse(NetdiskVideoCatalog.isVideoFile(file("6", "readme.txt")))
        assertFalse(NetdiskVideoCatalog.isVideoFile(file("7", "archive.zip")))
    }

    @Test
    fun distinguishesJavaFxCompatibility() {
        assertTrue(NetdiskVideoCatalog.isJavaFxCompatible("a.mp4"))
        assertTrue(NetdiskVideoCatalog.isJavaFxCompatible("b.m4v"))
        assertTrue(NetdiskVideoCatalog.isJavaFxCompatible("c.flv"))
        assertFalse(NetdiskVideoCatalog.isJavaFxCompatible("d.mkv"))
        assertFalse(NetdiskVideoCatalog.isJavaFxCompatible("e.avi"))
        assertFalse(NetdiskVideoCatalog.isJavaFxCompatible("f.webm"))
    }

    @Test
    fun buildsNaturallySortedEpisodePlaylist() {
        val raw = listOf(
            file("f10", "第10集.mp4"),
            file("doc", "字幕说明.txt"),
            file("dir", "花絮", isDir = true),
            file("f2", "第2集.mp4"),
            file("f1", "第1集.mp4"),
            file("f12", "第12集.mp4"),
            file("f3", "第3集.mp4")
        )
        val sorted = NetdiskVideoCatalog.buildPlaylist(raw)
        assertEquals(
            listOf("第1集.mp4", "第2集.mp4", "第3集.mp4", "第10集.mp4", "第12集.mp4"),
            sorted.map { it.fname }
        )
    }

    @Test
    fun sortsChineseEpisodeNumeralsNaturally() {
        val raw = listOf(
            file("c10", "第十集 大结局.mkv"),
            file("c2", "第二集 初遇.mkv"),
            file("c1", "第一集 启程.mkv"),
            file("c12", "第十二集 番外.mkv")
        )
        val sorted = NetdiskVideoCatalog.buildPlaylist(raw)
        assertEquals(
            listOf("第一集 启程.mkv", "第二集 初遇.mkv", "第十集 大结局.mkv", "第十二集 番外.mkv"),
            sorted.map { it.fname }
        )
    }

    @Test
    fun extractsShortEpisodeLabelsAndContentTypes() {
        assertEquals("03", NetdiskVideoCatalog.shortEpisodeLabel("Show.S01E03.1080p.mkv", 0))
        assertEquals("12", NetdiskVideoCatalog.shortEpisodeLabel("EP12 终章.mp4", 0))
        assertEquals("05", NetdiskVideoCatalog.shortEpisodeLabel("第5集 实战.mp4", 0))
        assertEquals("04", NetdiskVideoCatalog.shortEpisodeLabel("无编号视频.mp4", 3))

        assertEquals("video/mp4", NetdiskVideoCatalog.contentTypeFor("test.mp4"))
        assertEquals("video/x-matroska", NetdiskVideoCatalog.contentTypeFor("test.mkv"))
        assertEquals("video/webm", NetdiskVideoCatalog.contentTypeFor("test.webm"))
    }
}
