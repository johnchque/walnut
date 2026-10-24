package com.johnchque.musicplayer.feature.library.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.core.database.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SongDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: SongDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .build()
        dao = database.songDao()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun observeAll_sortsByTitleIgnoringCase() = runTest {
        dao.upsertAll(listOf(song(1, "beta"), song(2, "Alpha"), song(3, "charlie")))

        assertEquals(listOf("Alpha", "beta", "charlie"), dao.observeAll().first().map { it.title })
    }

    @Test
    fun applyChanges_upsertsAndDeletes() = runTest {
        dao.upsertAll(listOf(song(1, "One"), song(2, "Two")))

        dao.applyChanges(libraryChanges(cached = dao.getAll(), scanned = listOf(song(1, "One (remastered)"), song(3, "Three"))))

        assertEquals(
            listOf(1L to "One (remastered)", 3L to "Three"),
            dao.observeAll().first().map { it.id to it.title },
        )
    }

    @Test
    fun applyChanges_deletesMoreRowsThanTheVariableLimit() = runTest {
        dao.upsertAll((1L..2_500L).map { song(it, "Song $it") })

        dao.applyChanges(libraryChanges(cached = dao.getAll(), scanned = listOf(song(7, "Song 7"))))

        assertEquals(listOf(7L), dao.getAll().map { it.id })
    }

    @Test
    fun observeArtists_groupsCountsAndSortsWithUnknownLast() = runTest {
        dao.upsertAll(
            listOf(
                song(1, "a", artist = "beta", album = "B1"),
                song(2, "b", artist = "Alpha", album = "A1"),
                song(3, "c", artist = "alpha", album = "A2"),
                song(4, "d", artist = null, album = null),
                song(5, "e", artist = "Alpha", album = null),
            ),
        )

        val artists = dao.observeArtists().first()

        assertEquals(listOf("alpha", "beta", null), artists.map { it.artist?.lowercase() })
        assertEquals(listOf(3, 1, 1), artists.map { it.songCount })
        assertEquals(listOf(2, 1, 0), artists.map { it.albumCount })
    }

    @Test
    fun observeArtistSongs_matchesIgnoringCaseAndOrdersByTrack() = runTest {
        dao.upsertAll(
            listOf(
                song(1, "Two", artist = "Band", trackNumber = 2),
                song(2, "One", artist = "band", trackNumber = 1),
                song(3, "Untagged", artist = "BAND"),
                song(4, "Other", artist = "Someone else", trackNumber = 1),
                song(5, "Nobody's", artist = null),
            ),
        )

        assertEquals(listOf("One", "Two", "Untagged"), dao.observeArtistSongs("Band").first().map { it.title })
        assertEquals(listOf("Nobody's"), dao.observeArtistSongs(null).first().map { it.title })
    }

    @Test
    fun observeAlbumSongs_returnsOnlyThatAlbumInTrackOrder() = runTest {
        dao.upsertAll(
            listOf(
                song(1, "Disc 2", albumId = 7, trackNumber = 2001),
                song(2, "Untagged", albumId = 7),
                song(3, "Disc 1", albumId = 7, trackNumber = 1001),
                song(4, "Elsewhere", albumId = 8, trackNumber = 1),
            ),
        )

        assertEquals(listOf("Disc 1", "Disc 2", "Untagged"), dao.observeAlbumSongs(7).first().map { it.title })
    }

    private fun song(
        id: Long,
        title: String,
        artist: String? = "Artist",
        album: String? = "Album",
        trackNumber: Int = 0,
        albumId: Long = 1,
    ) = SongEntity(id, title, artist, album, albumId, 1_000, trackNumber)
}
