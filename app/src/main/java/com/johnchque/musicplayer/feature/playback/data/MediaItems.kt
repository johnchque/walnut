package com.johnchque.musicplayer.feature.playback.data

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.johnchque.musicplayer.feature.library.domain.Song

/** Playback URI for a MediaStore audio ID. */
fun songUri(songId: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)

/** MediaStore album URI; `ContentResolver.loadThumbnail` returns the album's art for it. */
fun albumArtUri(albumId: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)

/**
 * The album art URI for this app's own UI, carried in the extras. It's deliberately not set as
 * `artworkUri`: System UI would try to open that album URI as an image file, fail, and show no
 * art, whereas without it Media3 passes on the cover embedded in the file, which works.
 */
val MediaMetadata.albumArtUri: Uri?
    get() = extras?.takeIf { it.containsKey(EXTRA_ALBUM_ID) }?.let { albumArtUri(it.getLong(EXTRA_ALBUM_ID)) }

private const val EXTRA_ALBUM_ID = "com.johnchque.musicplayer.ALBUM_ID"

/**
 * A deliberately light item: ID, URI, text metadata and the album ID. The whole queue crosses the
 * controller-session boundary on every queue change, so it never carries artwork bytes.
 */
fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(songUri(id))
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setDurationMs(durationMs)
            .setExtras(Bundle().apply { putLong(EXTRA_ALBUM_ID, albumId) })
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build(),
    )
    .build()

/**
 * Restores the URI when an item arrives without one, which happens when a controller sends
 * items across processes (the URI isn't transferred) or only knows the media ID.
 */
fun MediaItem.withPlaybackUri(): MediaItem {
    if (localConfiguration != null) return this
    val songId = mediaId.toLongOrNull() ?: return this
    return buildUpon().setUri(songUri(songId)).build()
}
