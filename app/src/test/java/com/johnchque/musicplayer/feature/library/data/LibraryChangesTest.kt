package com.johnchque.musicplayer.feature.library.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryChangesTest {

    private fun song(id: Long, title: String) = SongEntity(id, title, "Artist", "Album", 1, 1_000)

    @Test
    fun `identical scan needs no writes`() {
        val songs = listOf(song(1, "One"), song(2, "Two"))

        assertTrue(libraryChanges(cached = songs, scanned = songs.map { it.copy() }).isEmpty)
    }

    @Test
    fun `only new and changed songs are upserted, missing ones deleted`() {
        val changes = libraryChanges(
            cached = listOf(song(1, "One"), song(2, "Two"), song(3, "Three")),
            scanned = listOf(song(1, "One"), song(2, "Two (live)"), song(4, "Four")),
        )

        assertEquals(listOf(2L, 4L), changes.upserts.map { it.id })
        assertEquals(listOf(3L), changes.deletedIds)
        assertEquals(1, changes.added)
        assertEquals(1, changes.updated)
    }
}
