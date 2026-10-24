package com.johnchque.musicplayer.feature.library.domain

/** One album on an artist's page, with its songs in disc and track order. */
data class ArtistAlbum(
    val albumId: Long,
    val title: String?,
    val year: Int?,
    val songs: List<Song>,
)

/** Everything the artist page shows. [name] is null for songs without an artist. */
data class ArtistDetail(val name: String?, val albums: List<ArtistAlbum>) {
    /** All songs in the order shown: album by album, track by track. Used as the play queue. */
    val songs: List<Song> = albums.flatMap { it.songs }
}

/**
 * Groups an artist's [songs] by album. Albums go newest first (unknown years last, then by title);
 * songs go by disc and track number, with untagged tracks last, then by title.
 */
fun artistDetail(name: String?, songs: List<Song>): ArtistDetail {
    val albums = songs.groupBy { it.albumId }.map { (albumId, albumSongs) ->
        ArtistAlbum(
            albumId = albumId,
            title = albumSongs.firstNotNullOfOrNull { it.album },
            year = albumSongs.mapNotNull { it.year }.maxOrNull(),
            songs = albumSongs.sortedWith(
                compareBy<Song>({ it.trackNumber == 0 }, { it.trackNumber })
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
            ),
        )
    }.sortedWith(
        compareBy<ArtistAlbum>({ it.year == null }, { -(it.year ?: 0) })
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title.orEmpty() }
            .thenBy { it.albumId },
    )
    return ArtistDetail(name, albums)
}
