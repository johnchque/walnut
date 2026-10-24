package com.johnchque.musicplayer.feature.library.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtistDetailTest {

    private fun song(id: Long, title: String, albumId: Long, album: String?, track: Int = 0, year: Int? = null) =
        Song(id, title, "Band", album, albumId, 1_000, track, year)

    @Test
    fun `albums go newest first with unknown years last`() {
        val detail = artistDetail(
            "Band",
            listOf(
                song(1, "a", albumId = 10, album = "Old", year = 2001),
                song(2, "b", albumId = 20, album = "No year"),
                song(3, "c", albumId = 30, album = "New", year = 2020),
            ),
        )

        assertEquals(listOf("New", "Old", "No year"), detail.albums.map { it.title })
    }

    @Test
    fun `songs follow disc and track number with untagged tracks last`() {
        val detail = artistDetail(
            "Band",
            listOf(
                song(1, "Untagged", albumId = 10, album = "A"),
                song(2, "Disc 2 track 1", albumId = 10, album = "A", track = 2001),
                song(3, "Track 2", albumId = 10, album = "A", track = 2),
                song(4, "Track 1", albumId = 10, album = "A", track = 1),
            ),
        )

        assertEquals(
            listOf("Track 1", "Track 2", "Disc 2 track 1", "Untagged"),
            detail.albums.single().songs.map { it.title },
        )
    }

    @Test
    fun `queue is every song in display order`() {
        val detail = artistDetail(
            "Band",
            listOf(
                song(1, "old 2", albumId = 10, album = "Old", track = 2, year = 2001),
                song(2, "new 1", albumId = 20, album = "New", track = 1, year = 2020),
                song(3, "old 1", albumId = 10, album = "Old", track = 1, year = 2001),
            ),
        )

        assertEquals(listOf("new 1", "old 1", "old 2"), detail.songs.map { it.title })
    }

    @Test
    fun `track on disc drops the disc number`() {
        assertEquals(3, song(1, "x", 1, "A", track = 2003).trackOnDisc)
        assertNull(song(1, "x", 1, "A", track = 0).trackOnDisc)
    }
}
