package com.johnchque.musicplayer.feature.playback.service

import androidx.media3.common.Player
import com.johnchque.musicplayer.feature.playback.data.PlaybackStateEntity
import com.johnchque.musicplayer.feature.playback.data.SavedPlaybackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Saves the play queue and position as playback changes, so they can be restored after the app
 * is killed. The queue is saved shortly after it settles (a new queue arrives in steps), the
 * position on song changes, pauses, seeks and mode changes, and every 15 s while playing.
 *
 * Reads the player on the main thread and writes in [scope], which should outlive the service so
 * the last save (from [saveNow]) isn't cut off. An empty player never overwrites a saved queue.
 */
class PlaybackStateSaver(
    private val player: Player,
    private val repository: SavedPlaybackRepository,
    private val scope: CoroutineScope,
) : Player.Listener {

    private var pendingQueueSave: Job? = null
    private var periodicSave: Job? = null

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.contains(Player.EVENT_TIMELINE_CHANGED)) scheduleQueueSave()
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_POSITION_DISCONTINUITY,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED,
            )
        ) {
            saveState()
        }
        if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) updatePeriodicSave()
    }

    /** Saves everything right away; call before releasing the player. */
    fun saveNow() {
        val queue = if (pendingQueueSave?.isActive == true) queueIds() else null
        pendingQueueSave?.cancel()
        periodicSave?.cancel()
        val state = stateSnapshot()
        scope.launch {
            queue?.let { repository.saveQueue(it) }
            state?.let { repository.saveState(it) }
        }
    }

    private fun scheduleQueueSave() {
        pendingQueueSave?.cancel()
        pendingQueueSave = scope.launch {
            delay(QUEUE_SAVE_DELAY_MS)
            val queue = queueIds() ?: return@launch
            val state = stateSnapshot()
            repository.saveQueue(queue)
            state?.let { repository.saveState(it) }
        }
    }

    private fun saveState() {
        val state = stateSnapshot() ?: return
        scope.launch { repository.saveState(state) }
    }

    private fun updatePeriodicSave() {
        periodicSave?.cancel()
        if (!player.isPlaying) return
        periodicSave = scope.launch {
            while (true) {
                delay(PERIODIC_SAVE_MS)
                saveState()
            }
        }
    }

    private fun queueIds(): List<Long>? {
        if (player.mediaItemCount == 0) return null
        return List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId.toLongOrNull() }.filterNotNull()
    }

    private fun stateSnapshot(): PlaybackStateEntity? {
        if (player.mediaItemCount == 0) return null
        return PlaybackStateEntity(
            currentIndex = player.currentMediaItemIndex,
            positionMs = player.currentPosition,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
        )
    }

    private companion object {
        const val QUEUE_SAVE_DELAY_MS = 1_000L
        const val PERIODIC_SAVE_MS = 15_000L
    }
}
