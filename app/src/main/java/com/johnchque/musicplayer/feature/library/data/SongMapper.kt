package com.johnchque.musicplayer.feature.library.data

import com.johnchque.musicplayer.feature.library.domain.Song

/** MediaStore's placeholder for missing tags (MediaStore.UNKNOWN_STRING). */
internal const val UNKNOWN_TAG = "<unknown>"

/**
 * Builds a [Song] from raw MediaStore column values. Kept free of Android types so it can be
 * unit tested on the JVM.
 */
internal fun songFromRow(
    id: Long,
    title: String?,
    displayName: String?,
    artist: String?,
    album: String?,
    albumId: Long,
    durationMs: Long,
    trackNumber: Int = 0,
    year: Int = 0,
): Song = Song(
    id = id,
    title = title.cleanTag() ?: displayName.cleanTag()?.substringBeforeLast('.') ?: "Unknown",
    artist = artist.cleanTag(),
    album = album.cleanTag(),
    albumId = albumId,
    durationMs = durationMs.coerceAtLeast(0),
    trackNumber = trackNumber.coerceAtLeast(0),
    year = year.takeIf { it > 0 },
)

private fun String?.cleanTag(): String? = this?.trim()?.takeUnless { it.isEmpty() || it == UNKNOWN_TAG }
