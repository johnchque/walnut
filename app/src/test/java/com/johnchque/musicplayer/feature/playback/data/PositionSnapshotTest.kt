package com.johnchque.musicplayer.feature.playback.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionSnapshotTest {

    @Test
    fun `advances with elapsed time while playing`() {
        val snapshot = PositionSnapshot(positionMs = 10_000, capturedAtMs = 1_000, speed = 1f)
        assertEquals(12_500L, snapshot.positionAt(nowMs = 3_500, durationMs = 60_000))
    }

    @Test
    fun `respects playback speed`() {
        val snapshot = PositionSnapshot(positionMs = 0, capturedAtMs = 0, speed = 1.5f)
        assertEquals(3_000L, snapshot.positionAt(nowMs = 2_000, durationMs = 60_000))
    }

    @Test
    fun `stays put while paused`() {
        val snapshot = PositionSnapshot(positionMs = 10_000, capturedAtMs = 1_000, speed = 0f)
        assertEquals(10_000L, snapshot.positionAt(nowMs = 99_000, durationMs = 60_000))
        assertFalse(snapshot.isAdvancing)
    }

    @Test
    fun `never passes the end of the song`() {
        val snapshot = PositionSnapshot(positionMs = 59_000, capturedAtMs = 0, speed = 1f)
        assertEquals(60_000L, snapshot.positionAt(nowMs = 5_000, durationMs = 60_000))
        assertTrue(snapshot.isAdvancing)
    }

    @Test
    fun `a clock reading before the capture doesn't go backwards`() {
        val snapshot = PositionSnapshot(positionMs = 5_000, capturedAtMs = 1_000, speed = 1f)
        assertEquals(5_000L, snapshot.positionAt(nowMs = 900, durationMs = 60_000))
    }

    @Test
    fun `unknown duration only clamps at zero`() {
        val snapshot = PositionSnapshot(positionMs = 5_000, capturedAtMs = 0, speed = 1f)
        assertEquals(6_000L, snapshot.positionAt(nowMs = 1_000, durationMs = 0))
    }
}
