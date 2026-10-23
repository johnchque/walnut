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
): Song = Song(
    id = id,
    title = title.cleanTag() ?: displayName.cleanTag()?.substringBeforeLast('.') ?: "Unknown",
    artist = artist.cleanTag(),
    album = album.cleanTag(),
    albumId = albumId,
    durationMs = durationMs.coerceAtLeast(0),
)

/** Sorts by title, ignoring case, the way users expect a song list to read. */
internal fun List<Song>.sortedForLibrary(): List<Song> =
    sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

private fun String?.cleanTag(): String? = this?.trim()?.takeUnless { it.isEmpty() || it == UNKNOWN_TAG }
