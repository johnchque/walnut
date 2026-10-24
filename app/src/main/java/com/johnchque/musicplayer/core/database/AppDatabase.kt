package com.johnchque.musicplayer.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.johnchque.musicplayer.feature.library.data.SongDao
import com.johnchque.musicplayer.feature.library.data.SongEntity

@Database(
    entities = [SongEntity::class],
    version = 2,
    // v2 adds songs.trackNumber and songs.year.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    companion object {
        const val NAME = "music.db"
    }
}
