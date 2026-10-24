package com.johnchque.musicplayer.feature.library.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A row of [SongDao.observeArtists]. */
data class ArtistSummary(val artist: String?, val songCount: Int, val albumCount: Int)

/** Below SQLite's bound-variable limit (999 on older builds), so chunked deletes always fit. */
private const val DELETE_CHUNK_SIZE = 900

@Dao
interface SongDao {

    /** All songs sorted by title, ignoring case (the column uses NOCASE collation). */
    @Query("SELECT * FROM songs ORDER BY title")
    fun observeAll(): Flow<List<SongEntity>>

    /**
     * One row per artist, ignoring case differences in the name, sorted by name with songs
     * without an artist last.
     */
    @Query(
        """
        SELECT artist, COUNT(*) AS songCount, COUNT(DISTINCT album) AS albumCount
        FROM songs
        GROUP BY artist COLLATE NOCASE
        ORDER BY artist IS NULL, artist COLLATE NOCASE
        """,
    )
    fun observeArtists(): Flow<List<ArtistSummary>>

    /**
     * One artist's songs (matched ignoring case; null = songs without an artist), ordered by
     * album, then disc and track number, then title. Grouping by album happens in the UI layer.
     */
    @Query(
        """
        SELECT * FROM songs
        WHERE (:artist IS NULL AND artist IS NULL) OR artist = :artist COLLATE NOCASE
        ORDER BY albumId, trackNumber = 0, trackNumber, title
        """,
    )
    fun observeArtistSongs(artist: String?): Flow<List<SongEntity>>

    /** One album's songs in disc and track order, untagged tracks last, then by title. */
    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY trackNumber = 0, trackNumber, title")
    fun observeAlbumSongs(albumId: Long): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    suspend fun getAll(): List<SongEntity>

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /**
     * Applies a sync's changes in one transaction (so observers see one consistent update).
     * Writes nothing when there are no changes, so Room doesn't notify observers at all.
     */
    @Transaction
    suspend fun applyChanges(changes: LibraryChanges) {
        if (changes.upserts.isNotEmpty()) upsertAll(changes.upserts)
        changes.deletedIds.chunked(DELETE_CHUNK_SIZE).forEach { deleteByIds(it) }
    }
}
