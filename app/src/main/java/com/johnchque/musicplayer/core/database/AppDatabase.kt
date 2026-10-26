package com.johnchque.musicplayer.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.johnchque.musicplayer.feature.library.data.SongDao
import com.johnchque.musicplayer.feature.library.data.SongEntity
import com.johnchque.musicplayer.feature.playback.data.PlaybackStateEntity
import com.johnchque.musicplayer.feature.playback.data.QueueItemEntity
import com.johnchque.musicplayer.feature.playback.data.SavedPlaybackDao
import com.johnchque.musicplayer.feature.playback.data.ShuffleOriginItemEntity

@Database(
    entities = [SongEntity::class, QueueItemEntity::class, PlaybackStateEntity::class, ShuffleOriginItemEntity::class],
    version = 4,
    autoMigrations = [
        // v2 adds songs.trackNumber and songs.year.
        AutoMigration(from = 1, to = 2),
        // v3 adds the saved play queue (queue_items) and playback position (playback_state).
        AutoMigration(from = 2, to = 3),
        // v4 adds the queue's order from before shuffling (shuffle_origin).
        AutoMigration(from = 3, to = 4),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    abstract fun savedPlaybackDao(): SavedPlaybackDao

    companion object {
        const val NAME = "music.db"
    }
}
