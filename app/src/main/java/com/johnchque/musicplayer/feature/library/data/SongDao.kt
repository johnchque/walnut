package com.johnchque.musicplayer.feature.library.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Below SQLite's bound-variable limit (999 on older builds), so chunked deletes always fit. */
private const val DELETE_CHUNK_SIZE = 900

@Dao
interface SongDao {

    /** All songs sorted by title, ignoring case (the column uses NOCASE collation). */
    @Query("SELECT * FROM songs ORDER BY title")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT id FROM songs")
    suspend fun getAllIds(): List<Long>

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Makes the table match [songs] exactly: inserts or updates them all and deletes the rest. */
    @Transaction
    suspend fun replaceAll(songs: List<SongEntity>) {
        upsertAll(songs)
        val keep = songs.mapTo(HashSet(songs.size)) { it.id }
        getAllIds().filterNot { it in keep }.chunked(DELETE_CHUNK_SIZE).forEach { deleteByIds(it) }
    }
}
