package com.johnchque.musicplayer

import android.app.Application
import com.johnchque.musicplayer.core.di.AppContainer

class MusicPlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
