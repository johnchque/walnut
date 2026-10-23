package com.johnchque.musicplayer.feature.playback.data

import com.johnchque.musicplayer.feature.playback.data.SwitchTimer.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwitchTimerTest {

    private var now = 0L
    private val finished = mutableListOf<SwitchTiming>()
    private val timer = SwitchTimer(enabled = true, nanoTime = { now }, onFinish = { timing, _ -> finished += timing })

    private fun advanceMs(ms: Long) {
        now += ms * 1_000_000
    }

    @Test
    fun `tap completes when the target song is playing after a change`() {
        timer.start(Kind.Tap, targetMediaId = "7", queueSize = 3)
        advanceMs(40)
        timer.onPlayerUpdate(mediaId = "7", isPlaying = false, changed = true)
        advanceMs(25)
        timer.onPlayerUpdate(mediaId = "7", isPlaying = true, changed = false)

        assertEquals(listOf(SwitchTiming(Kind.Tap, 65.0, 3)), finished)
    }

    @Test
    fun `re-tapping the playing song waits for the restart`() {
        timer.start(Kind.Tap, targetMediaId = "7", queueSize = 3)
        timer.onPlayerUpdate(mediaId = "7", isPlaying = true, changed = false)
        assertTrue(finished.isEmpty())

        advanceMs(10)
        timer.onPlayerUpdate(mediaId = "7", isPlaying = true, changed = true)
        assertEquals(10.0, finished.single().millis, 0.0)
    }

    @Test
    fun `tap ignores updates for other songs`() {
        timer.start(Kind.Tap, targetMediaId = "7", queueSize = 3)
        timer.onPlayerUpdate(mediaId = "3", isPlaying = true, changed = true)
        assertTrue(finished.isEmpty())

        advanceMs(5)
        timer.onPlayerUpdate(mediaId = "7", isPlaying = true, changed = true)
        assertEquals(1, finished.size)
    }

    @Test
    fun `next completes on any new song once playing`() {
        timer.start(Kind.Next, targetMediaId = null, queueSize = 3)
        advanceMs(30)
        timer.onPlayerUpdate(mediaId = "8", isPlaying = true, changed = true)

        assertEquals(listOf(SwitchTiming(Kind.Next, 30.0, 3)), finished)
    }

    @Test
    fun `a newer action replaces an unfinished one`() {
        timer.start(Kind.Next, targetMediaId = null, queueSize = 3)
        advanceMs(100)
        timer.start(Kind.Tap, targetMediaId = "9", queueSize = 3)
        advanceMs(20)
        timer.onPlayerUpdate(mediaId = "9", isPlaying = true, changed = true)

        assertEquals(listOf(SwitchTiming(Kind.Tap, 20.0, 3)), finished)
    }

    @Test
    fun `gives up after the timeout`() {
        timer.start(Kind.Next, targetMediaId = null, queueSize = 3)
        advanceMs(11_000)
        timer.onPlayerUpdate(mediaId = "8", isPlaying = true, changed = true)

        assertTrue(finished.isEmpty())
    }

    @Test
    fun `disabled timer records nothing`() {
        val disabled = SwitchTimer(enabled = false, nanoTime = { now }, onFinish = { timing, _ -> finished += timing })
        disabled.start(Kind.Next, targetMediaId = null, queueSize = 3)
        disabled.onPlayerUpdate(mediaId = "8", isPlaying = true, changed = true)

        assertTrue(finished.isEmpty())
    }
}
