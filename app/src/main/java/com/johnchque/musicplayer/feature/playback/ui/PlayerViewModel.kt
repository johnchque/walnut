package com.johnchque.musicplayer.feature.playback.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.johnchque.musicplayer.MusicPlayerApp
import com.johnchque.musicplayer.feature.playback.data.NowPlaying
import com.johnchque.musicplayer.feature.playback.data.PlayQueue
import com.johnchque.musicplayer.feature.playback.data.PlayerConnection
import kotlinx.coroutines.flow.StateFlow

/** Shared by the mini-player and the Now Playing screen. */
class PlayerViewModel(private val playerConnection: PlayerConnection) : ViewModel() {

    val nowPlaying: StateFlow<NowPlaying> = playerConnection.nowPlaying

    val queue: StateFlow<PlayQueue> = playerConnection.queue

    fun onPlayQueueItem(index: Int) = playerConnection.playQueueItem(index)

    fun onMoveQueueItem(from: Int, to: Int) = playerConnection.moveQueueItem(from, to)

    fun onPlayPause() = playerConnection.togglePlayPause()

    fun onNext() = playerConnection.skipToNext()

    fun onPrevious() = playerConnection.skipToPrevious()

    fun onSeek(positionMs: Long) = playerConnection.seekTo(positionMs)

    fun onToggleShuffle() = playerConnection.toggleShuffle()

    fun onCycleRepeat() = playerConnection.cycleRepeatMode()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                PlayerViewModel((this[APPLICATION_KEY] as MusicPlayerApp).container.playerConnection)
            }
        }
    }
}
