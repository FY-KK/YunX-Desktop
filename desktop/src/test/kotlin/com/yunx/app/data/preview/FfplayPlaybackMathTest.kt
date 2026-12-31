package com.yunx.app.data.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FfplayPlaybackMathTest {

    @Test
    fun buildsSpeedAndAspectVideoFilters() {
        assertNull(FfplayPlaybackMath.buildVideoFilter(1.0, VideoAspectMode.FIT))
        assertEquals(
            "setpts=STARTPTS+(PTS-STARTPTS)/1.5",
            FfplayPlaybackMath.buildVideoFilter(1.5, VideoAspectMode.FIT)
        )
        assertEquals(
            "setpts=STARTPTS+(PTS-STARTPTS)/2,setdar=16/9",
            FfplayPlaybackMath.buildVideoFilter(2.0, VideoAspectMode.RATIO_16_9)
        )
        assertEquals(
            "setdar=1920/1080",
            FfplayPlaybackMath.buildVideoFilter(1.0, VideoAspectMode.FILL, 1920, 1080)
        )
    }

    @Test
    fun buildsChainedAtempoFiltersForAllRates() {
        assertNull(FfplayPlaybackMath.buildAudioFilter(1.0))
        assertEquals("atempo=0.5", FfplayPlaybackMath.buildAudioFilter(0.5))
        assertEquals("atempo=1.25", FfplayPlaybackMath.buildAudioFilter(1.25))
        assertEquals("atempo=2", FfplayPlaybackMath.buildAudioFilter(2.0))
        assertEquals("atempo=2,atempo=1.5", FfplayPlaybackMath.buildAudioFilter(3.0))
    }

    @Test
    fun tracksTrueMediaTimeUnderSpeedAndSeek() {
        // 情况 A：seek 到 30s，容器保留 STARTPTS=30s，以 2.0x 播放 10s 墙钟 -> 真实位置 50s
        val trackerA = FfplayTimelineTracker(startMs = 30_000L, rate = 2.0)
        assertEquals(30_000L, trackerA.onReportedSeconds(30.0, 120_000L))
        assertEquals(50_000L, trackerA.onReportedSeconds(40.0, 120_000L))

        // 情况 B：seek 到 30s，容器将 PTS 归零，以 1.5x 播放 10s 墙钟 -> 真实位置 45s
        val trackerB = FfplayTimelineTracker(startMs = 30_000L, rate = 1.5)
        assertEquals(30_000L, trackerB.onReportedSeconds(0.0, 120_000L))
        assertEquals(45_000L, trackerB.onReportedSeconds(10.0, 120_000L))

        // 上界夹紧到总时长
        assertEquals(120_000L, trackerB.onReportedSeconds(90.0, 120_000L))
    }

    @Test
    fun plansVolumeKeyStepsAcrossRange() {
        val (downSteps, afterDown) = FfplayPlaybackMath.planVolumeKeySteps(128, 64)
        assertTrue(downSteps < 0)
        assertTrue(kotlin.math.abs(afterDown - 64) <= 4)

        val (upSteps, afterUp) = FfplayPlaybackMath.planVolumeKeySteps(afterDown, 128)
        assertTrue(upSteps > 0)
        assertTrue(afterUp >= 124)
    }

    @Test
    fun buildCommandOmitsSensitiveHeadersWhenProxied() {
        val cmd = FfplayManager.buildCommand(
            exe = File("ffplay.exe"),
            url = "http://127.0.0.1:45678/stream/token/movie.mkv",
            headers = mapOf("Cookie" to "BDUSS=secret_token", "Referer" to "https://pan.quark.cn/"),
            title = "测试视频",
            startMs = 15_000L,
            rate = 1.5,
            volumePercent = 80,
            aspectMode = VideoAspectMode.RATIO_16_9,
            skipHeaders = true
        )
        assertTrue(cmd.contains("-ss"))
        assertTrue(cmd.contains("15.000"))
        assertTrue(cmd.contains("-vf"))
        assertTrue(cmd.contains("setpts=STARTPTS+(PTS-STARTPTS)/1.5,setdar=16/9"))
        assertTrue(cmd.contains("-af"))
        assertTrue(cmd.contains("atempo=1.5"))
        assertTrue(cmd.contains("-volume"))
        assertTrue(cmd.contains("80"))
        assertFalse(cmd.any { it.contains("secret_token") })
        assertFalse(cmd.contains("-cookies"))
    }
}
