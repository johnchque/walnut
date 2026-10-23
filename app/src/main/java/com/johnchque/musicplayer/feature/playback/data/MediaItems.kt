package com.johnchque.musicplayer.feature.playback.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.johnchque.musicplayer.feature.library.domain.Song

/** Playback URI for a MediaStore audio ID. */
fun songUri(songId: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)

/**
 * A deliberately light item: ID, URI and text metadata only. The whole queue crosses the
 * controller-session boundary on every queue change, so no artwork bytes go in here.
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
