package com.johnchque.musicplayer.feature.library.domain

/**
 * A playable track from the device's MediaStore. [id] is the MediaStore audio ID.
 * [trackNumber] is MediaStore's `TRACK`: disc × 1000 + track (e.g. 2003 = disc 2, track 3), or 0
 * when untagged, so sorting by it orders discs and tracks together. [year] is null when unknown.
 */
data class Song(
    val id: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int = 0,
    val year: Int? = null,
) {
    /** The track's number on its disc (1-based), or null when untagged. */
    val trackOnDisc: Int? get() = (trackNumber % 1000).takeIf { it > 0 }
}
