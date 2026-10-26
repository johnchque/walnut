package com.johnchque.musicplayer.core.di

import android.content.Context
import androidx.room.Room
import com.johnchque.musicplayer.core.database.AppDatabase
import com.johnchque.musicplayer.feature.library.data.LibraryRepository
import com.johnchque.musicplayer.feature.library.data.MediaStoreScanner
import com.johnchque.musicplayer.feature.library.data.PrefsLibrarySyncState
import com.johnchque.musicplayer.feature.playback.data.PlayerConnection
import com.johnchque.musicplayer.feature.playback.data.SavedPlaybackRepository
import com.johnchque.musicplayer.feature.playback.data.switchTimerFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hand-written dependency container; one instance lives in [com.johnchque.musicplayer.MusicPlayerApp]. */
class AppContainer(context: Context) {
    private val database = Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    val libraryRepository = LibraryRepository(
        scanner = MediaStoreScanner(context),
        songDao = database.songDao(),
        syncState = PrefsLibrarySyncState(context),
    )

    /** Lives as long as the process; for work that must finish even if a screen or the service ends. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val savedPlaybackRepository = SavedPlaybackRepository(database.savedPlaybackDao())

    val playerConnection = PlayerConnection(context, switchTimerFor(context), savedPlaybackRepository, applicationScope)
}
