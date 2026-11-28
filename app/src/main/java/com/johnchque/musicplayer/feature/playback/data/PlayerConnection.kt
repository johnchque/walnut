package com.johnchque.musicplayer.feature.playback.data

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.playback.service.PlaybackService
import kotlin.coroutines.resume
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    /** The playing track's codec ("FLAC", "MP3"), or null until the player knows it. */
    val audioCodec: String? = null,
    /** The playing track's sample rate in Hz, or 0 when unknown. */
    val sampleRateHz: Int = 0,
)

/** One song in the play queue as the queue screen shows it. [key] is unique within the queue. */
data class QueueEntry(
    val key: String,
    val songId: Long?,
    val title: String,
    val artist: String?,
    val durationMs: Long,
)

/** The play queue in play order, and which entry is playing (-1 when nothing is loaded). */
data class PlayQueue(val entries: List<QueueEntry> = emptyList(), val currentIndex: Int = -1)

/**
 * The UI's handle on [PlaybackService]. Connect while the UI is visible and release when it
 * isn't, so the service can stop once playback ends. Use from the main thread only.
 */
class PlayerConnection(
    private val context: Context,
    private val switchTimer: SwitchTimer,
    private val savedPlayback: SavedPlaybackRepository,
    private val scope: CoroutineScope,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
    private val random: Random = Random.Default,
) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    /**
     * The song list this app last played (in its own order, even when shuffled), to skip resending
     * an unchanged queue. Cleared when the queue is rearranged by hand.
     */
    private var lastQueueIds: List<Long> = emptyList()

    /**
     * The queue's order from before shuffling while shuffle is on, else null. Kept in Room too, so
     * shuffle survives the app being killed; [shuffleOriginLoad] reads it back once.
     */
    private var shuffleOrigin: List<Long>? = null
    private var shuffleOriginLoad: Job? = null

    /** Bumped on every [play], so a superseded call stops before touching the queue. */
    private var playGeneration = 0

    private val _nowPlaying = MutableStateFlow(NowPlaying())
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying.asStateFlow()

    private val _queue = MutableStateFlow(PlayQueue())

    /** The play queue in play order; rebuilt when the queue changes, not on every song change. */
    val queue: StateFlow<PlayQueue> = _queue.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
                publishQueue(player)
            } else if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                _queue.value = _queue.value.copy(currentIndex = player.currentMediaItemIndex)
            }
            switchTimer.onPlayerUpdate(
                mediaId = player.currentMediaItem?.mediaId,
                isPlaying = player.isPlaying,
                changed = events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_POSITION_DISCONTINUITY),
            )
        }
    }

    fun connect() {
        if (shuffleOriginLoad == null) {
            shuffleOriginLoad = scope.launch {
                shuffleOrigin = savedPlayback.loadShuffleOrigin()
                controller?.let(::publish)
            }
        }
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
                publishQueue(connected)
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
     * With shuffle on, the tapped song plays first and the rest follow in random order.
     */
    suspend fun play(songs: List<Song>, index: Int) {
        switchTimer.start(SwitchTimer.Kind.Tap, songs[index].id.toString(), songs.size)
        connect()
        val controller = checkNotNull(controllerFuture).await()
        shuffleOriginLoad?.join()
        val ids = songs.map { it.id }
        val shuffled = shuffleOrigin != null
        val reuseIndex = if (shuffled) {
            // Same list, already shuffled: jump to the song wherever the shuffle put it.
            if (ids == lastQueueIds && controller.mediaItemCount == ids.size) controller.indexOfSong(ids[index]) else -1
        } else {
            index.takeIf {
                isSameQueue(
                    lastSetIds = lastQueueIds,
                    requestedIds = ids,
                    index = index,
                    playerItemCount = controller.mediaItemCount,
                    playerIdAtIndex = { controller.getMediaItemAt(index).mediaId.toLongOrNull() },
                )
            } ?: -1
        }
        if (reuseIndex >= 0) {
            controller.seekTo(reuseIndex, 0L)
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
        val (before, after) = withContext(Dispatchers.Default) {
            if (shuffled) {
                emptyList<MediaItem>() to shuffledOrder(songs.size, index, random).drop(1).map { songs[it].toMediaItem() }
            } else {
                songs.subList(0, index).map { it.toMediaItem() } to songs.subList(index + 1, songs.size).map { it.toMediaItem() }
            }
        }
        if (shuffled) saveShuffleOrigin(ids)
        controller.awaitPlaying(timeoutMs = AWAIT_PLAYING_TIMEOUT_MS)
        if (generation != playGeneration || this.controller !== controller) return
        if (before.isNotEmpty()) controller.addMediaItems(0, before)
        if (after.isNotEmpty()) controller.addMediaItems(after)
        lastQueueIds = ids
    }

    /** Plays the queue's song at [index] (from the queue screen). */
    fun playQueueItem(index: Int) {
        val player = controller ?: return
        if (index !in 0 until player.mediaItemCount) return
        switchTimer.start(SwitchTimer.Kind.Tap, player.getMediaItemAt(index).mediaId, player.mediaItemCount)
        player.seekTo(index, 0L)
        player.prepare()
        player.play()
    }

    /** Moves the queue's song at [from] to [to]; what plays next follows the new order. */
    fun moveQueueItem(from: Int, to: Int) {
        val player = controller ?: return
        if (from == to || from !in 0 until player.mediaItemCount || to !in 0 until player.mediaItemCount) return
        player.moveMediaItem(from, to)
        // Unshuffled, the queue no longer matches the list it came from; shuffled, the list it
        // came from is the pre-shuffle order, which a move doesn't change.
        if (shuffleOrigin == null) lastQueueIds = emptyList()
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

    /**
     * Shuffle on: the playing song stays, and the rest of the queue is reordered at random around
     * it. Off: the queue goes back to its pre-shuffle order (moves made while shuffled are undone).
     * Only the other songs are removed and re-added, so the playing song never stops.
     */
    fun toggleShuffle() {
        val player = controller ?: return
        val origin = shuffleOrigin
        if (origin == null) shuffleOn(player) else shuffleOff(player, origin)
        publish(player)
    }

    private fun shuffleOn(player: Player) {
        val count = player.mediaItemCount
        val items = List(count) { player.getMediaItemAt(it) }
        saveShuffleOrigin(items.map { it.mediaId.toLongOrNull() ?: return })
        if (count < 2) return
        val current = player.currentMediaItemIndex
        val rest = shuffledOrder(count, current, random).drop(1).map { items[it] }
        player.keepOnlyCurrentItem(current)
        player.addMediaItems(rest)
    }

    private fun shuffleOff(player: Player, origin: List<Long>) {
        saveShuffleOrigin(null)
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val split = unshuffle(origin, currentId) ?: return
        val itemsById = HashMap<Long, MediaItem>(player.mediaItemCount)
        for (i in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(i)
            item.mediaId.toLongOrNull()?.let { itemsById.putIfAbsent(it, item) }
        }
        player.keepOnlyCurrentItem(player.currentMediaItemIndex)
        val before = split.before.mapNotNull(itemsById::get)
        val after = split.after.mapNotNull(itemsById::get)
        if (before.isNotEmpty()) player.addMediaItems(0, before)
        if (after.isNotEmpty()) player.addMediaItems(after)
    }

    /** Removes every queued item except the one at [current], which keeps playing. */
    private fun Player.keepOnlyCurrentItem(current: Int) {
        if (current + 1 < mediaItemCount) removeMediaItems(current + 1, mediaItemCount)
        if (current > 0) removeMediaItems(0, current)
    }

    private fun saveShuffleOrigin(ids: List<Long>?) {
        shuffleOrigin = ids
        scope.launch { savedPlayback.saveShuffleOrigin(ids) }
    }

    private fun Player.indexOfSong(songId: Long): Int {
        val mediaId = songId.toString()
        return (0 until mediaItemCount).firstOrNull { getMediaItemAt(it).mediaId == mediaId } ?: -1
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        player.repeatMode = RepeatMode.fromMedia3(player.repeatMode).next().media3Mode
    }

    private fun publish(player: Player) {
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        val audioFormat = player.selectedAudioFormat()
        _nowPlaying.value = NowPlaying(
            songId = item?.mediaId?.toLongOrNull(),
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            album = metadata?.albumTitle?.toString(),
            artworkUri = metadata?.albumArtUri,
            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: metadata?.durationMs ?: 0L,
            isPlaying = player.isPlayingOrAboutTo(),
            hasNext = player.hasNextMediaItem(),
            shuffleEnabled = shuffleOrigin != null,
            repeatMode = RepeatMode.fromMedia3(player.repeatMode),
            // Captured with the rest of the state, so a song change updates title, duration and
            // position together. The UI extrapolates from here; nothing polls the player.
            position = PositionSnapshot(
                positionMs = player.currentPosition,
                capturedAtMs = elapsedRealtime(),
                speed = if (player.isPlaying) player.playbackParameters.speed else 0f,
            ),
            audioCodec = audioCodecName(audioFormat?.sampleMimeType),
            sampleRateHz = audioFormat?.sampleRate?.takeIf { it != Format.NO_VALUE } ?: 0,
        )
    }

    /** The format of the audio track the player is playing, or null before it has one. */
    private fun Player.selectedAudioFormat(): Format? {
        val group = currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected } ?: return null
        return (0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat)
    }

    /**
     * Rebuilds the queue list from the player. A few ms for thousands of songs, and only when the
     * queue itself changes (a new list, a move, shuffle), not on song changes.
     */
    private fun publishQueue(player: Player) {
        val occurrences = HashMap<String, Int>()
        val entries = List(player.mediaItemCount) { i ->
            val item = player.getMediaItemAt(i)
            val metadata = item.mediaMetadata
            // The same song can be queued twice; count repeats so each row keeps a unique key.
            val seen = occurrences.merge(item.mediaId, 1, Int::plus) ?: 1
            QueueEntry(
                key = "${item.mediaId}#$seen",
                songId = item.mediaId.toLongOrNull(),
                title = metadata.title?.toString().orEmpty(),
                artist = metadata.artist?.toString(),
                durationMs = metadata.durationMs ?: 0L,
            )
        }
        _queue.value = PlayQueue(entries, if (entries.isEmpty()) -1 else player.currentMediaItemIndex)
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
