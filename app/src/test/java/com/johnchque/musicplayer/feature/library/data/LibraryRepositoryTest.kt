package com.johnchque.musicplayer.feature.library.data

import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryRepositoryTest {

    private val scanner = FakeScanner()
    private val dao = FakeSongDao()
    private val syncState = FakeSyncState()
    private val repository = LibraryRepository(scanner, dao, syncState)

    @Test
    fun `first sync scans and caches songs`() = runTest {
        scanner.songs = listOf(song(1, "One"), song(2, "Two"))

        repository.sync()

        assertEquals(1, scanner.scanCount)
        assertEquals(listOf(1L, 2L), repository.songs.first().map { it.id })
        assertEquals("v1", syncState.lastFingerprint)
    }

    @Test
    fun `unchanged fingerprint skips the scan`() = runTest {
        scanner.songs = listOf(song(1, "One"))
        repository.sync()

        repository.sync()

        assertEquals(1, scanner.scanCount)
    }

    @Test
    fun `changed fingerprint rescans, updates, adds and removes songs`() = runTest {
        scanner.songs = listOf(song(1, "One"), song(2, "Two"))
        repository.sync()

        scanner.fingerprint = "v2"
        scanner.songs = listOf(song(1, "One (remastered)"), song(3, "Three"))
        repository.sync()

        assertEquals(2, scanner.scanCount)
        assertEquals(
            listOf(1L to "One (remastered)", 3L to "Three"),
            repository.songs.first().map { it.id to it.title },
        )
        assertEquals("v2", syncState.lastFingerprint)
    }

    @Test
    fun `artists are mapped from the cache`() = runTest {
        scanner.songs = listOf(song(1, "One"), song(2, "Two"))
        repository.sync()

        assertEquals(listOf(Artist("Artist", songCount = 2, albumCount = 1)), repository.artists.first())
    }

    @Test
    fun `rescan with no changes writes nothing`() = runTest {
        scanner.songs = listOf(song(1, "One"), song(2, "Two"))
        repository.sync()
        val writesAfterFirstSync = dao.writes

        val result = repository.sync(force = true)

        assertEquals(SyncResult.Scanned(added = 0, updated = 0, removed = 0), result)
        assertEquals(writesAfterFirstSync, dao.writes)
    }

    @Test
    fun `forced sync rescans even with an unchanged fingerprint`() = runTest {
        scanner.songs = listOf(song(1, "One"))
        repository.sync()
        scanner.songs = listOf(song(1, "One"), song(2, "Two"))

        assertEquals(SyncResult.Skipped, repository.sync())
        assertEquals(SyncResult.Scanned(added = 1, updated = 0, removed = 0), repository.sync(force = true))
        assertEquals(listOf(1L, 2L), repository.songs.first().map { it.id })
    }

    @Test
    fun `sync reports added, updated and removed songs`() = runTest {
        scanner.songs = listOf(song(1, "One"), song(2, "Two"))
        repository.sync()

        scanner.fingerprint = "v2"
        scanner.songs = listOf(song(1, "One (remastered)"), song(3, "Three"))

        assertEquals(SyncResult.Scanned(added = 1, updated = 1, removed = 1), repository.sync())
    }

    @Test
    fun `failed scan does not record the fingerprint`() = runTest {
        scanner.failure = IllegalStateException("boom")

        runCatching { repository.sync() }

        assertNull(syncState.lastFingerprint)
    }

    @Test
    fun `sync runs on the injected dispatcher, not the caller's thread`() = runTest {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "sync-dispatcher") }
        try {
            val offMain = LibraryRepository(scanner, dao, syncState, executor.asCoroutineDispatcher())
            scanner.songs = listOf(song(1, "One"))

            offMain.sync()

            assertEquals("sync-dispatcher", scanner.scanThread)
        } finally {
            executor.shutdown()
        }
    }

    private fun song(id: Long, title: String) = Song(id, title, "Artist", "Album", 1, 1_000)

    private class FakeScanner : LibraryScanner {
        var fingerprint = "v1"
        var songs = emptyList<Song>()
        var failure: Throwable? = null
        var scanCount = 0
        var scanThread: String? = null

        override suspend fun fingerprint() = fingerprint

        override suspend fun scan(): List<Song> {
            scanCount++
            scanThread = Thread.currentThread().name
            failure?.let { throw it }
            return songs
        }
    }

    /** In-memory DAO; [applyChanges] uses the real default implementation from [SongDao]. Counts writes. */
    private class FakeSongDao : SongDao {
        private val rows = MutableStateFlow<Map<Long, SongEntity>>(emptyMap())

        override fun observeAll(): Flow<List<SongEntity>> =
            rows.map { it.values.sortedBy { song -> song.id } }

        override fun observeArtists(): Flow<List<ArtistSummary>> = rows.map { songs ->
            songs.values.groupBy { it.artist }.map { (artist, group) ->
                ArtistSummary(artist, group.size, group.mapNotNull { it.album }.distinct().size)
            }
        }

        override fun observeArtistSongs(artist: String?): Flow<List<SongEntity>> = rows.map { songs ->
            songs.values.filter { it.artist.equals(artist, ignoreCase = true) }
        }

        override fun observeAlbumSongs(albumId: Long): Flow<List<SongEntity>> = rows.map { songs ->
            songs.values.filter { it.albumId == albumId }
        }

        var writes = 0

        override suspend fun getAll() = rows.value.values.toList()

        override suspend fun upsertAll(songs: List<SongEntity>) {
            writes++
            rows.value += songs.associateBy { it.id }
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            writes++
            rows.value -= ids.toSet()
        }
    }

    private class FakeSyncState : LibrarySyncState {
        override var lastFingerprint: String? = null
    }
}
