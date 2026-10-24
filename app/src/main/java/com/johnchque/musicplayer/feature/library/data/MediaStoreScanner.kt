package com.johnchque.musicplayer.feature.library.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import com.johnchque.musicplayer.feature.library.domain.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads every music track from MediaStore. Requires READ_MEDIA_AUDIO. */
class MediaStoreScanner(private val context: Context) : LibraryScanner {

    /**
     * Changes only when music changes: per external volume, the highest `generation_modified`
     * among music files (moves on any add or edit) and their count (catches deletions, which
     * don't move the generation). Photos, videos and downloads don't affect it, unlike the
     * volume-wide `MediaStore.getGeneration`. Also includes MediaStore's version (per app since
     * Android 16, so only compared for equality) and [CACHE_SCHEMA]. Two small queries per volume.
     */
    override suspend fun fingerprint(): String = withContext(Dispatchers.IO) {
        val volumes = MediaStore.getExternalVolumeNames(context).sorted().joinToString(",") { volume ->
            val uri = MediaStore.Audio.Media.getContentUri(volume)
            "$volume:${latestMusicGeneration(uri)}:${musicCount(uri)}"
        }
        "$CACHE_SCHEMA|${MediaStore.getVersion(context)}|$volumes"
    }

    private fun latestMusicGeneration(uri: Uri): Long {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, MUSIC_SELECTION)
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.MediaColumns.GENERATION_MODIFIED))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
        }
        return context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.GENERATION_MODIFIED), args, null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
    }

    private fun musicCount(uri: Uri): Int =
        context.contentResolver.query(uri, arrayOf(MediaStore.Audio.Media._ID), MUSIC_SELECTION, null, null)
            ?.use { it.count } ?: 0

    override suspend fun scan(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            PROJECTION,
            MUSIC_SELECTION,
            null,
            null,
        )?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val displayName = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val track = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val year = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            while (cursor.moveToNext()) {
                songs += songFromRow(
                    id = cursor.getLong(id),
                    title = cursor.getString(title),
                    displayName = cursor.getString(displayName),
                    artist = cursor.getString(artist),
                    album = cursor.getString(album),
                    albumId = cursor.getLong(albumId),
                    durationMs = cursor.getLong(duration),
                    trackNumber = cursor.getInt(track),
                    year = cursor.getInt(year),
                )
            }
        }
        songs
    }

    private companion object {
        val PROJECTION = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
        )

        /**
         * Bumped whenever the cache stores new MediaStore columns, so the next sync rescans
         * even if MediaStore itself hasn't changed. "s2" = track number and year (schema v2).
         */
        const val CACHE_SCHEMA = "s2"

        const val MUSIC_SELECTION = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    }
}
