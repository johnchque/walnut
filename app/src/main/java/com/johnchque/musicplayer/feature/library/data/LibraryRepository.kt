package com.johnchque.musicplayer.feature.library.data

import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LibraryRepository(
    private val scanner: LibraryScanner,
    private val songDao: SongDao,
    private val syncState: LibrarySyncState,
) {
    private val syncMutex = Mutex()

    /** The cached library, sorted by title. Emits immediately from Room on launch. */
    val songs: Flow<List<Song>> = songDao.observeAll().map { entities -> entities.map { it.toSong() } }

    /** One artist's songs from the cache; null [artist] = songs without an artist. */
    fun artistSongs(artist: String?): Flow<List<Song>> =
        songDao.observeArtistSongs(artist).map { entities -> entities.map { it.toSong() } }

    /** Artists in the cached library, sorted by name with songs without an artist last. */
    val artists: Flow<List<Artist>> = songDao.observeArtists().map { rows ->
        rows.map { Artist(name = it.artist, songCount = it.songCount, albumCount = it.albumCount) }
    }

    /**
     * Brings the cache in line with MediaStore. Skips the scan when MediaStore's fingerprint
     * hasn't changed since the last successful sync, so calling this on every resume is cheap.
     */
    suspend fun sync() = syncMutex.withLock {
        val fingerprint = scanner.fingerprint()
        if (fingerprint == syncState.lastFingerprint) return@withLock
        songDao.replaceAll(scanner.scan().map { it.toEntity() })
        syncState.lastFingerprint = fingerprint
    }
}
