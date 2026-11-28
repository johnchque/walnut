package com.johnchque.musicplayer.feature.library.data

import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LibraryRepository(
    private val scanner: LibraryScanner,
    private val songDao: SongDao,
    private val syncState: LibrarySyncState,
    /** Runs [sync]'s comparison of the cache with the scan, which is CPU work on large libraries. */
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val syncMutex = Mutex()

    /** The cached library, sorted by title. Emits immediately from Room on launch. */
    val songs: Flow<List<Song>> = songDao.observeAll().map { entities -> entities.map { it.toSong() } }

    /** One artist's songs from the cache; null [artist] = songs without an artist. */
    fun artistSongs(artist: String?): Flow<List<Song>> =
        songDao.observeArtistSongs(artist).map { entities -> entities.map { it.toSong() } }

    /** One album's songs from the cache. */
    fun albumSongs(albumId: Long): Flow<List<Song>> =
        songDao.observeAlbumSongs(albumId).map { entities -> entities.map { it.toSong() } }

    /** Artists in the cached library, sorted by name with songs without an artist last. */
    val artists: Flow<List<Artist>> = songDao.observeArtists().map { rows ->
        rows.map { Artist(name = it.artist, songCount = it.songCount, albumCount = it.albumCount) }
    }

    /**
     * Brings the cache in line with MediaStore, writing only the rows that changed. Skips the
     * scan when the music fingerprint hasn't changed since the last successful sync, so calling
     * this on every resume is cheap; [force] rescans anyway (pull-to-refresh).
     *
     * Main-safe: the whole sync runs on [defaultDispatcher], so comparing thousands of songs
     * (and the first read of the saved fingerprint) never happens on the caller's main thread.
     */
    suspend fun sync(force: Boolean = false): SyncResult = withContext(defaultDispatcher) {
        syncMutex.withLock {
            val fingerprint = scanner.fingerprint()
            if (!force && fingerprint == syncState.lastFingerprint) return@withLock SyncResult.Skipped
            val changes = libraryChanges(cached = songDao.getAll(), scanned = scanner.scan().map { it.toEntity() })
            if (!changes.isEmpty) songDao.applyChanges(changes)
            syncState.lastFingerprint = fingerprint
            SyncResult.Scanned(added = changes.added, updated = changes.updated, removed = changes.deletedIds.size)
        }
    }
}

/** The outcome of [LibraryRepository.sync]. */
sealed interface SyncResult {
    /** The music fingerprint was unchanged, so nothing was scanned. */
    data object Skipped : SyncResult

    /** MediaStore was scanned; these counts were written to the cache (all zero = nothing written). */
    data class Scanned(val added: Int, val updated: Int, val removed: Int) : SyncResult
}
