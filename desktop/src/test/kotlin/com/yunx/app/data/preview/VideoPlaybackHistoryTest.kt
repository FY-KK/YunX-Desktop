package com.yunx.app.data.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.prefs.AbstractPreferences

class VideoPlaybackHistoryTest {

    private class MemoryPrefs : AbstractPreferences(null, "") {
        private val map = linkedMapOf<String, String>()
        override fun putSpi(key: String, value: String) { map[key] = value }
        override fun getSpi(key: String): String? = map[key]
        override fun removeSpi(key: String) { map.remove(key) }
        override fun removeNodeSpi() { map.clear() }
        override fun keysSpi(): Array<String> = map.keys.toTypedArray()
        override fun childrenNamesSpi(): Array<String> = emptyArray()
        override fun childSpi(name: String): AbstractPreferences = MemoryPrefs()
        override fun syncSpi() {}
        override fun flushSpi() {}
    }

    @Test
    fun savesAndResumesMidVideoProgress() {
        val prefs = MemoryPrefs()
        val history = VideoPlaybackHistory { prefs }

        // 小于 5 秒不记录
        history.saveProgress("s1", "f1", 3_000L, 600_000L)
        assertEquals(0L, history.resumePositionMs("s1", "f1"))

        // 正常中段进度可恢复，且新实例能从持久化读回
        history.saveProgress("s1", "f1", 125_000L, 600_000L)
        assertEquals(125_000L, history.resumePositionMs("s1", "f1"))

        val reloaded = VideoPlaybackHistory { prefs }
        assertEquals(125_000L, reloaded.resumePositionMs("s1", "f1"))
        val rec = reloaded.recordFor("s1", "f1")
        assertFalse(rec!!.completed)
        assertEquals(125_000L, rec.positionMs)

        // 接近片尾（剩余 <15s）标记已看完，下次从头播
        reloaded.saveProgress("s1", "f1", 590_000L, 600_000L)
        assertTrue(reloaded.recordFor("s1", "f1")!!.completed)
        assertEquals(0L, reloaded.resumePositionMs("s1", "f1"))

        // 清除记录
        reloaded.clearRecord("s1", "f1")
        assertNull(reloaded.recordFor("s1", "f1"))
    }

    @Test
    fun persistsPlayerPreferences() {
        val prefs = MemoryPrefs()
        val history = VideoPlaybackHistory { prefs }
        history.preferredPlayMode = VideoPlayMode.REPEAT_ALL
        history.preferredRate = 1.75
        history.preferredVolume = 0.65f
        history.preferredAspectMode = VideoAspectMode.RATIO_16_9

        val reloaded = VideoPlaybackHistory { prefs }
        assertEquals(VideoPlayMode.REPEAT_ALL, reloaded.preferredPlayMode)
        assertEquals(1.75, reloaded.preferredRate, 0.001)
        assertEquals(0.65f, reloaded.preferredVolume, 0.001f)
        assertEquals(VideoAspectMode.RATIO_16_9, reloaded.preferredAspectMode)
    }
}
