package com.johnchque.musicplayer.core.di

import android.content.Context
import com.johnchque.musicplayer.feature.library.data.MediaStoreScanner

/** Hand-written dependency container; one instance lives in [com.johnchque.musicplayer.MusicPlayerApp]. */
class AppContainer(context: Context) {
    val mediaStoreScanner = MediaStoreScanner(context.contentResolver)
}
