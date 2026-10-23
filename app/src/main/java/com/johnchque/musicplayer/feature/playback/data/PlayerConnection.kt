package com.johnchque.musicplayer.feature.playback.data

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.playback.service.PlaybackService
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive

/**
 * What the UI needs to know about playback. [songId] is null when nothing is loaded.
 * [isPlaying] is true while playing or about to play (e.g. buffering), so the button doesn't flicker.
 */
data class NowPlaying(
    val songId: Long? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0,
    val isPlaying: Boolean = false,
    val hasNext: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.Off,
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

    /**
     * The playback position, polled while collected. Media3 doesn't push position changes, so
     * collect this only while a position is on screen.
     */
    fun positionUpdates(): Flow<Long> = flow {
        while (currentCoroutineContext().isActive) {
            emit(controller?.currentPosition ?: 0L)
            delay(POSITION_POLL_INTERVAL_MS)
        }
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

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun toggleShuffle() {
        val player = controller ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        player.repeatMode = RepeatMode.fromMedia3(player.repeatMode).next().media3Mode
    }

    private fun publish(player: Player) {
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        _nowPlaying.value = NowPlaying(
            songId = item?.mediaId?.toLongOrNull(),
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            album = metadata?.albumTitle?.toString(),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: metadata?.durationMs ?: 0L,
            isPlaying = player.isPlayingOrAboutTo(),
            hasNext = player.hasNextMediaItem(),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = RepeatMode.fromMedia3(player.repeatMode),
        )
    }

    private fun Player.isPlayingOrAboutTo() =
        playWhenReady && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED

    private companion object {
        const val POSITION_POLL_INTERVAL_MS = 200L
    }
}
