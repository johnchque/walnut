package com.johnchque.musicplayer.feature.library.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.johnchque.musicplayer.feature.library.domain.Song

/** Cached copy of a MediaStore track. [id] is the MediaStore audio ID. */
@Entity(tableName = "songs", indices = [Index("title")])
data class SongEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val title: String,
    val artist: String?,
    val album: String?,
    val albumId: Long,
    val durationMs: Long,
)

fun SongEntity.toSong() = Song(id, title, artist, album, albumId, durationMs)

fun Song.toEntity() = SongEntity(id, title, artist, album, albumId, durationMs)
