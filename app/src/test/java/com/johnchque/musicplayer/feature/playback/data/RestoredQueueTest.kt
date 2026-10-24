package com.johnchque.musicplayer.feature.playback.data

import com.johnchque.musicplayer.feature.library.data.SongEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestoredQueueTest {

    private fun state(index: Int, positionMs: Long = 42_000) =
        PlaybackStateEntity(currentIndex = index, positionMs = positionMs, shuffleEnabled = true, repeatMode = 2)

    private fun queued(vararg positions: Int) =
        positions.map { QueuedSong(it, SongEntity(100L + it, "Song $it", "A", "B", 1, 60_000)) }

    @Test
    fun `restores the saved song and position`() {
        val restored = restoredQueue(state(index = 2), queued(0, 1, 2, 3))!!

        assertEquals(2, restored.currentIndex)
        assertEquals(42_000L, restored.positionMs)
        assertEquals(true, restored.shuffleEnabled)
        assertEquals(2, restored.repeatMode)
    }

    @Test
    fun `deleted songs shift the index`() {
        // Position 1 was deleted, so the saved song (position 3) is now at index 2.
        val restored = restoredQueue(state(index = 3), queued(0, 2, 3))!!

        assertEquals(2, restored.currentIndex)
        assertEquals("Song 3", restored.songs[restored.currentIndex].title)
        assertEquals(42_000L, restored.positionMs)
    }

    @Test
    fun `a deleted current song resumes the next one from the start`() {
        val restored = restoredQueue(state(index = 2), queued(0, 1, 3))!!

        assertEquals("Song 3", restored.songs[restored.currentIndex].title)
        assertEquals(0L, restored.positionMs)
    }

    @Test
    fun `a deleted last song resumes the new last one`() {
        val restored = restoredQueue(state(index = 3), queued(0, 1))!!

        assertEquals("Song 1", restored.songs[restored.currentIndex].title)
        assertEquals(0L, restored.positionMs)
    }

    @Test
    fun `nothing left means nothing to restore`() {
        assertNull(restoredQueue(state(index = 0), emptyList()))
    }
}
