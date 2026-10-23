package com.johnchque.musicplayer.feature.playback.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.johnchque.musicplayer.MusicPlayerApp
import com.johnchque.musicplayer.feature.playback.data.NowPlaying
import com.johnchque.musicplayer.feature.playback.data.PlayerConnection
import kotlinx.coroutines.flow.StateFlow

class MiniPlayerViewModel(private val playerConnection: PlayerConnection) : ViewModel() {

    val nowPlaying: StateFlow<NowPlaying> = playerConnection.nowPlaying

    fun onPlayPause() = playerConnection.togglePlayPause()

    fun onNext() = playerConnection.skipToNext()

    fun onPrevious() = playerConnection.skipToPrevious()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                MiniPlayerViewModel((this[APPLICATION_KEY] as MusicPlayerApp).container.playerConnection)
            }
        }
    }
}
