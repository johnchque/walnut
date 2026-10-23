package com.johnchque.musicplayer.feature.library.domain

/** A playable track from the device's MediaStore. [id] is the MediaStore audio ID. */
data class Song(
    val id: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val albumId: Long,
    val durationMs: Long,
)
