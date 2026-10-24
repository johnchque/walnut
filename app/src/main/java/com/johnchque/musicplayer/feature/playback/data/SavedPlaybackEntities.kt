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

/** Where playback was: a single row ([id] is always 0). [repeatMode] is a Media3 `Player.REPEAT_MODE_*`. */
@Entity(tableName = "playback_state")
data class PlaybackStateEntity(
    @PrimaryKey val id: Int = 0,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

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

    /** Replaces the saved queue with [songIds], in order. */
    @Transaction
    suspend fun replaceQueue(songIds: List<Long>) {
        clearQueue()
        if (songIds.isNotEmpty()) insertQueue(songIds.mapIndexed { position, id -> QueueItemEntity(position, id) })
    }
}
