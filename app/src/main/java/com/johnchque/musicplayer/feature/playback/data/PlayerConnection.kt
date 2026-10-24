package com.johnchque.musicplayer.feature.playback.data

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.playback.service.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * What the UI needs to know about playback. [songId] is null when nothing is loaded.
 * [isPlaying] is true while playing or about to play (e.g. buffering), so the button doesn't flicker.
 */
data class NowPlaying(
    val songId: Long? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: Uri? = null,
    val durationMs: Long = 0,
    val isPlaying: Boolean = false,
    val hasNext: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.Off,
    val position: PositionSnapshot = PositionSnapshot(),
)

/**
 * The UI's handle on [PlaybackService]. Connect while the UI is visible and release when it
 * isn't, so the service can stop once playback ends. Use from the main thread only.
 */
class PlayerConnection(
    private val context: Context,
    private val switchTimer: SwitchTimer,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    /** The song IDs this app last sent as the queue, to skip resending an unchanged queue. */
    private var lastQueueIds: List<Long> = emptyList()

    /** Bumped on every [play], so a superseded call stops before touching the queue. */
    private var playGeneration = 0

    private val _nowPlaying = MutableStateFlow(NowPlaying())
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            switchTimer.onPlayerUpdate(
                mediaId = player.currentMediaItem?.mediaId,
                isPlaying = player.isPlaying,
                changed = events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_POSITION_DISCONTINUITY),
            )
        }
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
     * Plays [songs] as the queue, starting at [index]. If the player already holds this exact
     * queue, it just jumps to [index]; resending thousands of items would cost hundreds of ms.
     */
    suspend fun play(songs: List<Song>, index: Int) {
        switchTimer.start(SwitchTimer.Kind.Tap, songs[index].id.toString(), songs.size)
        connect()
        val controller = checkNotNull(controllerFuture).await()
        val ids = songs.map { it.id }
        val reuse = isSameQueue(
            lastSetIds = lastQueueIds,
            requestedIds = ids,
            index = index,
            playerItemCount = controller.mediaItemCount,
            playerIdAtIndex = { controller.getMediaItemAt(index).mediaId.toLongOrNull() },
        )
        if (reuse) {
            controller.seekTo(index, 0L)
            controller.prepare()
            controller.play()
            return
        }
        // New queue: start the tapped song on its own, and only once it's playing add the songs
        // around it. The controller and session share this process's main thread, so building
        // and sending thousands of items before then would delay the start by hundreds of ms.
        val generation = ++playGeneration
        lastQueueIds = emptyList()
        controller.setMediaItem(songs[index].toMediaItem())
        controller.prepare()
        controller.play()
        val before = withContext(Dispatchers.Default) { songs.subList(0, index).map { it.toMediaItem() } }
        val after = withContext(Dispatchers.Default) { songs.subList(index + 1, songs.size).map { it.toMediaItem() } }
        controller.awaitPlaying(timeoutMs = AWAIT_PLAYING_TIMEOUT_MS)
        if (generation != playGeneration || this.controller !== controller) return
        if (before.isNotEmpty()) controller.addMediaItems(0, before)
        if (after.isNotEmpty()) controller.addMediaItems(after)
        lastQueueIds = ids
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
        val player = controller ?: return
        switchTimer.start(SwitchTimer.Kind.Next, targetMediaId = null, queueSize = player.mediaItemCount)
        player.seekToNext()
    }

    /** Restarts the current song, or goes to the previous one near its start (standard player behavior). */
    fun skipToPrevious() {
        val player = controller ?: return
        switchTimer.start(SwitchTimer.Kind.Previous, targetMediaId = null, queueSize = player.mediaItemCount)
        player.seekToPrevious()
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
            artworkUri = metadata?.albumArtUri,
            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: metadata?.durationMs ?: 0L,
            isPlaying = player.isPlayingOrAboutTo(),
            hasNext = player.hasNextMediaItem(),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = RepeatMode.fromMedia3(player.repeatMode),
            // Captured with the rest of the state, so a song change updates title, duration and
            // position together. The UI extrapolates from here; nothing polls the player.
            position = PositionSnapshot(
                positionMs = player.currentPosition,
                capturedAtMs = elapsedRealtime(),
                speed = if (player.isPlaying) player.playbackParameters.speed else 0f,
            ),
        )
    }

    /** Suspends until this player is playing, or [timeoutMs] passes (e.g. the file failed to load). */
    private suspend fun Player.awaitPlaying(timeoutMs: Long) {
        if (isPlaying) return
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                val listener = object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (!isPlaying) return
                        removeListener(this)
                        continuation.resume(Unit)
                    }
                }
                addListener(listener)
                // Cancellation comes from the timeout on this (main) dispatcher, so this runs on the app thread.
                continuation.invokeOnCancellation { removeListener(listener) }
            }
        }
    }

    private fun Player.isPlayingOrAboutTo() =
        playWhenReady && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED

    private companion object {
        const val AWAIT_PLAYING_TIMEOUT_MS = 2_000L
    }
}
