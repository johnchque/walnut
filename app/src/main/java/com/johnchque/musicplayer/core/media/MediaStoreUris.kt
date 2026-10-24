package com.johnchque.musicplayer.core.media

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

/** Playback URI for a MediaStore audio ID. */
fun songUri(songId: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)

/** MediaStore album URI; `ContentResolver.loadThumbnail` returns the album's art for it. */
fun albumArtUri(albumId: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)
