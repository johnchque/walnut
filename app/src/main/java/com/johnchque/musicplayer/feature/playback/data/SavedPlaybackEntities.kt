package com.johnchque.musicplayer.feature.playback.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.johnchque.musicplayer.feature.library.data.SongEntity

/** One song in the saved play queue, at [position] (0-based, in queue order). */
@Entity(tableName = "queue_items")
data class QueueItemEntity(@PrimaryKey val position: Int, val songId: Long)

/**
 * Where playback was: a single row ([id] is always 0). [repeatMode] is a Media3 `Player.REPEAT_MODE_*`.
 * [shuffleEnabled] is Media3's own shuffle, which the app no longer uses (shuffling reorders the
 * queue itself, see [ShuffleOriginItemEntity]); it's always saved as false.
 */
@Entity(tableName = "playback_state")
data class PlaybackStateEntity(
    @PrimaryKey val id: Int = 0,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

/**
 * The queue's order from before it was shuffled, one song per row at [position]. Shuffle is on
 * while this table has rows; turning it off puts the queue back in this order.
 */
@Entity(tableName = "shuffle_origin")
data class ShuffleOriginItemEntity(@PrimaryKey val position: Int, val songId: Long)

/** A queued song joined with its cached details; songs no longer in the library drop out of the join. */
data class QueuedSong(val position: Int, @Embedded val song: SongEntity)

@Dao
interface SavedPlaybackDao {
    @Query("SELECT * FROM playback_state WHERE id = 0")
    suspend fun getState(): PlaybackStateEntity?

    @Upsert
    suspend fun upsertState(state: PlaybackStateEntity)

    /** The saved queue in order, skipping songs that are no longer in the library. */
    @Query("SELECT queue_items.position AS position, songs.* FROM queue_items JOIN songs ON songs.id = queue_items.songId ORDER BY queue_items.position")
    suspend fun getQueuedSongs(): List<QueuedSong>

    @Query("DELETE FROM queue_items")
    suspend fun clearQueue()

    @Insert
    suspend fun insertQueue(items: List<QueueItemEntity>)

    @Query("SELECT songId FROM shuffle_origin ORDER BY position")
    suspend fun getShuffleOrigin(): List<Long>

    @Query("DELETE FROM shuffle_origin")
    suspend fun clearShuffleOrigin()

    @Insert
    suspend fun insertShuffleOrigin(items: List<ShuffleOriginItemEntity>)

    /** Replaces the saved pre-shuffle order with [songIds]; empty turns shuffle off. */
    @Transaction
    suspend fun replaceShuffleOrigin(songIds: List<Long>) {
        clearShuffleOrigin()
        if (songIds.isNotEmpty()) insertShuffleOrigin(songIds.mapIndexed { position, id -> ShuffleOriginItemEntity(position, id) })
    }

    /** Replaces the saved queue with [songIds], in order. */
    @Transaction
    suspend fun replaceQueue(songIds: List<Long>) {
        clearQueue()
        if (songIds.isNotEmpty()) insertQueue(songIds.mapIndexed { position, id -> QueueItemEntity(position, id) })
    }
}
