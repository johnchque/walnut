package com.johnchque.musicplayer.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.johnchque.musicplayer.feature.library.data.SongDao
import com.johnchque.musicplayer.feature.library.data.SongEntity

@Database(entities = [SongEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    companion object {
        const val NAME = "music.db"
    }
}
