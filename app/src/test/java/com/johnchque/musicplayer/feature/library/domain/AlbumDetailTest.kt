package com.johnchque.musicplayer.feature.library.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumDetailTest {

    private fun song(id: Long, title: String, artist: String? = "Band", track: Int = 0, year: Int? = null, durationMs: Long = 1_000) =
        Song(id, title, artist, "Album", 10, durationMs, track, year)

    @Test
    fun `no songs means no album`() {
        assertNull(albumDetail(10, emptyList()))
    }

    @Test
    fun `songs follow disc and track number with untagged tracks last`() {
        val detail = albumDetail(
            10,
            listOf(song(1, "Untagged"), song(2, "Two", track = 2), song(3, "One", track = 1)),
        )!!

        assertEquals(listOf("One", "Two", "Untagged"), detail.songs.map { it.title })
    }

    @Test
    fun `title, newest year and total length come from the songs`() {
        val detail = albumDetail(
            10,
            listOf(song(1, "a", year = 2019, durationMs = 60_000), song(2, "b", year = 2020, durationMs = 30_000)),
        )!!

        assertEquals("Album", detail.title)
        assertEquals(2020, detail.year)
        assertEquals(90_000, detail.durationMs)
    }

    @Test
    fun `one artist ignoring case is the album's artist`() {
        val detail = albumDetail(10, listOf(song(1, "a", artist = "Band"), song(2, "b", artist = "BAND")))!!

        assertEquals("Band", detail.artist)
        assertFalse(detail.hasSeveralArtists)
    }

    @Test
    fun `several artists make a compilation with no single artist`() {
        val detail = albumDetail(10, listOf(song(1, "a", artist = "One"), song(2, "b", artist = "Two")))!!

        assertNull(detail.artist)
        assertTrue(detail.hasSeveralArtists)
    }

    @Test
    fun `single-disc albums have no disc sections`() {
        val detail = albumDetail(10, listOf(song(1, "a", track = 1001), song(2, "b", track = 1002)))!!

        assertTrue(detail.discs.isEmpty())
    }

    @Test
    fun `multi-disc albums are split by disc with untagged tracks last`() {
        val detail = albumDetail(
            10,
            listOf(song(1, "Bonus"), song(2, "2-1", track = 2001), song(3, "1-2", track = 1002), song(4, "1-1", track = 1001)),
        )!!

        assertEquals(listOf(1, 2, 0), detail.discs.map { it.number })
        assertEquals(listOf(listOf("1-1", "1-2"), listOf("2-1"), listOf("Bonus")), detail.discs.map { d -> d.songs.map { it.title } })
    }
}
