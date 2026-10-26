package com.johnchque.musicplayer.feature.playback.service

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.johnchque.musicplayer.core.ui.openAppPendingIntent
import com.johnchque.musicplayer.MusicPlayerApp
import com.johnchque.musicplayer.feature.playback.data.SavedPlaybackRepository
import com.johnchque.musicplayer.feature.playback.data.SavedQueue
import com.johnchque.musicplayer.feature.playback.data.toMediaItem
import com.johnchque.musicplayer.feature.playback.data.withPlaybackUri
import com.johnchque.musicplayer.feature.widget.PlayerWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch

/**
 * Owns the app's single [ExoPlayer] for the whole session. Media3 promotes this service to the
 * foreground and posts the media notification while playback is active.
 *
 * The queue and position are saved as playback changes ([PlaybackStateSaver]) and restored when
 * the service starts, paused and unprepared, so the app shows where you left off without posting
 * a notification. A media button or Bluetooth device can also resume playback after the app was
 * killed (playback resumption, through the manifest's `MediaButtonReceiver`).
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var stateSaver: PlaybackStateSaver? = null
    private var widgetUpdater: PlayerWidgetUpdater? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as MusicPlayerApp).container
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        stateSaver = PlaybackStateSaver(player, container.savedPlaybackRepository, container.applicationScope)
            .also(player::addListener)
        // Shuffle reorders the queue itself (PlayerConnection), so Media3's own hidden shuffle
        // order stays off, even if another controller (a car, a watch) switches it on.
        player.addListener(object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                if (shuffleModeEnabled) player.shuffleModeEnabled = false
            }
        })
        widgetUpdater = PlayerWidgetUpdater(this, container.applicationScope).also(player::addListener)

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(openAppPendingIntent(this))
            .setCallback(SessionCallback(container.savedPlaybackRepository, container.applicationScope))
            .build()

        restoreSavedQueue(container.savedPlaybackRepository, container.applicationScope)
    }

    /**
     * Loads the last queue into the player without preparing it: the app shows the song and
     * position, and nothing plays or posts a notification until the user presses play. Skipped
     * if something was already loaded meanwhile (a tap in the app, or playback resumption).
     */
    private fun restoreSavedQueue(repository: SavedPlaybackRepository, scope: CoroutineScope) {
        scope.launch {
            val saved = repository.load() ?: return@launch
            val player = mediaSession?.player ?: return@launch
            if (player.mediaItemCount == 0) saved.loadInto(player)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    /** Swiping the app away keeps music playing; if nothing is playing, the service stops. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // Save before the player is released; the write itself runs in the app-wide scope.
        stateSaver?.saveNow()
        widgetUpdater?.onServiceStopped()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        stateSaver = null
        widgetUpdater = null
        super.onDestroy()
    }

    private class SessionCallback(
        private val savedPlayback: SavedPlaybackRepository,
        private val scope: CoroutineScope,
    ) : MediaSession.Callback {
        // setMediaItems also routes through here by default.
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.mapTo(mutableListOf()) { it.withPlaybackUri() })

        /**
         * Called when a media button or Bluetooth device asks to play with nothing loaded, e.g.
         * after the app was killed. Returns the saved queue; Media3 then prepares and plays it.
         *
         * `@UnstableApi`, approved 2026-10-24 as commonly used (Google's Media3 session demo and
         * Gramophone implement it; the Media3 guide's only way to support resumption). Keep the
         * opt-in on this method only.
         */
        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
            val saved = savedPlayback.load() ?: throw IllegalStateException("No saved queue to resume")
            mediaSession.player.repeatMode = saved.repeatMode
            MediaItemsWithStartPosition(saved.songs.map { it.toMediaItem() }, saved.currentIndex, saved.positionMs)
        }
    }
}

/** Puts this saved queue into [player] at the saved song and position, without preparing it. */
private fun SavedQueue.loadInto(player: Player) {
    player.setMediaItems(songs.map { it.toMediaItem() }, currentIndex, positionMs)
    // The saved order is already the shuffled one, if shuffle was on (see PlayerConnection).
    player.shuffleModeEnabled = false
    player.repeatMode = repeatMode
}
