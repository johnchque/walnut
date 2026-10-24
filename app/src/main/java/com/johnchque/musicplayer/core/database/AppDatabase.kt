package com.johnchque.musicplayer.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.johnchque.musicplayer.feature.library.data.SongDao
import com.johnchque.musicplayer.feature.library.data.SongEntity
import com.johnchque.musicplayer.feature.playback.data.PlaybackStateEntity
import com.johnchque.musicplayer.feature.playback.data.QueueItemEntity
import com.johnchque.musicplayer.feature.playback.data.SavedPlaybackDao

@Database(
    entities = [SongEntity::class, QueueItemEntity::class, PlaybackStateEntity::class],
    version = 3,
    autoMigrations = [
        // v2 adds songs.trackNumber and songs.year.
        AutoMigration(from = 1, to = 2),
        // v3 adds the saved play queue (queue_items) and playback position (playback_state).
        AutoMigration(from = 2, to = 3),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    abstract fun savedPlaybackDao(): SavedPlaybackDao

    companion object {
        const val NAME = "music.db"
    }
}
