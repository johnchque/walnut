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

    @Test
    fun `a long song wakes once per pixel, not once per frame`() {
        // 3:30 on a 900 px bar: the bar moves a pixel every 233.3 ms.
        val snapshot = PositionSnapshot(positionMs = 0, capturedAtMs = 0, speed = 1f)
        assertEquals(234L, snapshot.msUntilVisibleChange(nowMs = 0, durationMs = 210_000, widthPx = 900))
    }

    @Test
    fun `the next second ticking over comes first when it's sooner`() {
        // At 0:00.950 the label changes in 50 ms, before the next pixel (216.7 ms).
        val snapshot = PositionSnapshot(positionMs = 950, capturedAtMs = 0, speed = 1f)
        assertEquals(50L, snapshot.msUntilVisibleChange(nowMs = 0, durationMs = 210_000, widthPx = 900))
    }

    @Test
    fun `a short song moves a pixel more often`() {
        // 0:30 on a 900 px bar: a pixel every 33.3 ms.
        val snapshot = PositionSnapshot(positionMs = 0, capturedAtMs = 0, speed = 1f)
        assertEquals(34L, snapshot.msUntilVisibleChange(nowMs = 0, durationMs = 30_000, widthPx = 900))
    }

    @Test
    fun `faster playback wakes sooner`() {
        val snapshot = PositionSnapshot(positionMs = 0, capturedAtMs = 0, speed = 2f)
        assertEquals(117L, snapshot.msUntilVisibleChange(nowMs = 0, durationMs = 210_000, widthPx = 900))
    }

    @Test
    fun `never wakes more often than once a frame`() {
        // 0:10 on a 1000 px bar would be a pixel every 10 ms.
        val snapshot = PositionSnapshot(positionMs = 0, capturedAtMs = 0, speed = 1f)
        assertEquals(16L, snapshot.msUntilVisibleChange(nowMs = 0, durationMs = 10_000, widthPx = 1000))
    }

    @Test
    fun `waits a second while paused`() {
        val snapshot = PositionSnapshot(positionMs = 5_000, capturedAtMs = 0, speed = 0f)
        assertEquals(1_000L, snapshot.msUntilVisibleChange(nowMs = 0, durationMs = 210_000, widthPx = 900))
    }
}
