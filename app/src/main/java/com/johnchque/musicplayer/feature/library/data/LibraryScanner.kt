package com.johnchque.musicplayer.feature.library.data

import com.johnchque.musicplayer.feature.library.domain.Song

/** A source of the device's songs. Implemented by [MediaStoreScanner]; faked in tests. */
interface LibraryScanner {
    /** A cheap value that changes whenever the songs may have changed (and not for other media). */
    suspend fun fingerprint(): String

    suspend fun scan(): List<Song>
}

/** Remembers the fingerprint of the last successful sync. */
interface LibrarySyncState {
    var lastFingerprint: String?
}
