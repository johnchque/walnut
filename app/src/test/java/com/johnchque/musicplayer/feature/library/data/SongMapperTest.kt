package com.johnchque.musicplayer.feature.library.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongMapperTest {

    private fun row(
        title: String? = "Song",
        displayName: String? = "song.mp3",
        artist: String? = "Artist",
        album: String? = "Album",
        durationMs: Long = 180_000,
    ) = songFromRow(
        id = 42,
        title = title,
        displayName = displayName,
        artist = artist,
        album = album,
        albumId = 7,
        durationMs = durationMs,
    )

    @Test
    fun `maps all columns`() {
        val song = row()
        assertEquals(42L, song.id)
        assertEquals("Song", song.title)
        assertEquals("Artist", song.artist)
        assertEquals("Album", song.album)
        assertEquals(7L, song.albumId)
        assertEquals(180_000L, song.durationMs)
    }

    @Test
    fun `blank title falls back to file name without extension`() {
        assertEquals("my track", row(title = "  ", displayName = "my track.flac").title)
        assertEquals("my track", row(title = null, displayName = "my track.flac").title)
    }

    @Test
    fun `missing title and file name fall back to Unknown`() {
        assertEquals("Unknown", row(title = null, displayName = null).title)
    }

    @Test
    fun `MediaStore unknown placeholder becomes null`() {
        val song = row(artist = UNKNOWN_TAG, album = UNKNOWN_TAG)
        assertNull(song.artist)
        assertNull(song.album)
    }

    @Test
    fun `negative duration is clamped to zero`() {
        assertEquals(0L, row(durationMs = -1).durationMs)
    }

    @Test
    fun `library sort ignores case`() {
        val sorted = listOf(row(title = "beta"), row(title = "Alpha"), row(title = "charlie"))
            .sortedForLibrary()
            .map { it.title }
        assertEquals(listOf("Alpha", "beta", "charlie"), sorted)
    }
}
