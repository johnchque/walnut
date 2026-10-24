package com.johnchque.musicplayer.feature.library.data

import android.content.Context
import android.provider.MediaStore
import com.johnchque.musicplayer.feature.library.domain.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads every music track from MediaStore. Requires READ_MEDIA_AUDIO. */
class MediaStoreScanner(private val context: Context) : LibraryScanner {

    /**
     * MediaStore's version (per app since Android 16, so only compared for equality) plus the
     * generation of each external volume. Any media change on any volume moves the generation.
     */
    override fun fingerprint(): String {
        val generations = MediaStore.getExternalVolumeNames(context).sorted()
            .joinToString(",") { volume -> "$volume:${MediaStore.getGeneration(context, volume)}" }
        return "$CACHE_SCHEMA|${MediaStore.getVersion(context)}|$generations"
    }

    override suspend fun scan(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            PROJECTION,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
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
    }
}
