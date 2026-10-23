package com.johnchque.musicplayer.feature.library.data

import android.content.ContentResolver
import android.provider.MediaStore
import com.johnchque.musicplayer.feature.library.domain.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads every music track from MediaStore. Requires READ_MEDIA_AUDIO. */
class MediaStoreScanner(private val contentResolver: ContentResolver) {

    suspend fun scan(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        contentResolver.query(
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
            while (cursor.moveToNext()) {
                songs += songFromRow(
                    id = cursor.getLong(id),
                    title = cursor.getString(title),
                    displayName = cursor.getString(displayName),
                    artist = cursor.getString(artist),
                    album = cursor.getString(album),
                    albumId = cursor.getLong(albumId),
                    durationMs = cursor.getLong(duration),
                )
            }
        }
        songs.sortedForLibrary()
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
        )
    }
}
