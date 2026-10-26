package com.johnchque.musicplayer.feature.playback.data

import com.johnchque.musicplayer.feature.library.data.toSong
import com.johnchque.musicplayer.feature.library.domain.Song

/** A play queue and position saved by [SavedPlaybackRepository], ready to load into the player. */
data class SavedQueue(
    val songs: List<Song>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

/** Saves and restores the play queue and position, so playback can resume after the app is killed. */
class SavedPlaybackRepository(private val dao: SavedPlaybackDao) {

    /** The saved queue with deleted songs left out, or null if nothing was saved (or nothing is left). */
    suspend fun load(): SavedQueue? {
        val state = dao.getState() ?: return null
        return restoredQueue(state, dao.getQueuedSongs())
    }

    suspend fun saveQueue(songIds: List<Long>) = dao.replaceQueue(songIds)

    suspend fun saveState(state: PlaybackStateEntity) = dao.upsertState(state)

    /** The queue's order from before shuffling, or null when shuffle is off. */
    suspend fun loadShuffleOrigin(): List<Long>? = dao.getShuffleOrigin().takeIf { it.isNotEmpty() }

    /** Saves the pre-shuffle order ([songIds]), or turns shuffle off with null. */
    suspend fun saveShuffleOrigin(songIds: List<Long>?) = dao.replaceShuffleOrigin(songIds.orEmpty())
}

/**
 * Maps the saved [state] onto the [queued] songs that still exist. If the song that was playing
 * is gone, playback resumes from the start of the next remaining song (or the last one).
 */
internal fun restoredQueue(state: PlaybackStateEntity, queued: List<QueuedSong>): SavedQueue? {
    if (queued.isEmpty()) return null
    val exact = queued.indexOfFirst { it.position == state.currentIndex }
    val index: Int
    val positionMs: Long
    if (exact >= 0) {
        index = exact
        positionMs = state.positionMs
    } else {
        index = queued.indexOfFirst { it.position > state.currentIndex }.takeIf { it >= 0 } ?: queued.lastIndex
        positionMs = 0L
    }
    return SavedQueue(
        songs = queued.map { it.song.toSong() },
        currentIndex = index,
        positionMs = positionMs,
        shuffleEnabled = state.shuffleEnabled,
        repeatMode = state.repeatMode,
    )
}
