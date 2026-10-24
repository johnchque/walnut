package com.johnchque.musicplayer.feature.library.domain

/** One disc of an album, for albums with more than one. */
data class AlbumDisc(val number: Int, val songs: List<Song>)

/**
 * Everything the album page shows. [artist] is the album's one artist, or null when its songs
 * have several (a compilation) or none. [songs] are in disc and track order.
 */
data class AlbumDetail(
    val albumId: Long,
    val title: String?,
    val artist: String?,
    val hasSeveralArtists: Boolean,
    val year: Int?,
    val songs: List<Song>,
) {
    val durationMs: Long = songs.sumOf { it.durationMs }

    /**
     * The songs split by disc when the album has more than one disc; empty otherwise, so the page
     * only shows disc headings when they help. Untagged tracks come last, as disc 0.
     */
    val discs: List<AlbumDisc> = songs.groupBy { it.trackNumber / 1000 }
        .takeIf { byDisc -> byDisc.keys.count { it > 0 } > 1 }
        ?.map { (number, discSongs) -> AlbumDisc(number, discSongs) }
        .orEmpty()
}

/** Builds an album's page from its [songs]; null if it has none (e.g. it was just deleted). */
fun albumDetail(albumId: Long, songs: List<Song>): AlbumDetail? {
    if (songs.isEmpty()) return null
    val artists = songs.mapNotNull { it.artist }.distinctBy { it.lowercase() }
    return AlbumDetail(
        albumId = albumId,
        title = songs.firstNotNullOfOrNull { it.album },
        artist = artists.singleOrNull(),
        hasSeveralArtists = artists.size > 1,
        year = songs.mapNotNull { it.year }.maxOrNull(),
        songs = songs.sortedWith(TrackOrder),
    )
}

/** Disc and track order, with untagged tracks last, then by title. */
internal val TrackOrder: Comparator<Song> = compareBy<Song>({ it.trackNumber == 0 }, { it.trackNumber })
    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
