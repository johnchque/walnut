package com.johnchque.musicplayer.feature.playback.data

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.playback.service.PlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await

/**
 * What the UI needs to know about playback. [songId] is null when nothing is loaded.
 * [isPlaying] is true while playing or about to play (e.g. buffering), so the button doesn't flicker.
 */
data class NowPlaying(
    val songId: Long? = null,
    val title: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val hasNext: Boolean = false,
)

/**
 * The UI's handle on [PlaybackService]. Connect while the UI is visible and release when it
 * isn't, so the service can stop once playback ends. Use from the main thread only.
 */
class PlayerConnection(private val context: Context) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _nowPlaying = MutableStateFlow(NowPlaying())
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (controllerFuture !== future || future.isCancelled) return@addListener
            runCatching { future.get() }.getOrNull()?.let { connected ->
                controller = connected
                connected.addListener(listener)
                publish(connected)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun release() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controller = null
    }

    /** Replaces the queue with [songs] and starts playing at [index]. */
    suspend fun play(songs: List<Song>, index: Int) {
        connect()
        val controller = checkNotNull(controllerFuture).await()
        controller.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlayingOrAboutTo()) {
            player.pause()
            return
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
        player.play()
    }

    fun skipToNext() {
        controller?.seekToNext()
    }

    /** Restarts the current song, or goes to the previous one near its start (standard player behavior). */
    fun skipToPrevious() {
        controller?.seekToPrevious()
    }

    private fun publish(player: Player) {
        val item = player.currentMediaItem
        _nowPlaying.value = NowPlaying(
            songId = item?.mediaId?.toLongOrNull(),
            title = item?.mediaMetadata?.title?.toString(),
            artist = item?.mediaMetadata?.artist?.toString(),
            isPlaying = player.isPlayingOrAboutTo(),
            hasNext = player.hasNextMediaItem(),
        )
    }

    private fun Player.isPlayingOrAboutTo() =
        playWhenReady && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED
}
