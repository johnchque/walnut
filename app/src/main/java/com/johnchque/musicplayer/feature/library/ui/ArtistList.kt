package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.FastScrollbar
import com.johnchque.musicplayer.feature.library.domain.Artist

/** A plain list of artists: name, then song and album counts. Tapping one opens its page. */
@Composable
internal fun ArtistList(
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    if (artists.isEmpty()) {
        EmptyLibrary(contentPadding, modifier)
        return
    }
    Box(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
            // Null (no artist tag) sorts last and is the only null, so it's a unique key too.
            items(artists, key = { it.name ?: "" }, contentType = { "artist" }) { artist ->
                ArtistRow(artist, onClick = { onArtistClick(artist) })
            }
        }
        FastScrollbar(
            listState = listState,
            itemCount = artists.size,
            // Over the list's visible part: below the header, above the player.
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

@Composable
private fun ArtistRow(artist: Artist, onClick: () -> Unit) {
    val songs = pluralStringResource(R.plurals.artist_song_count, artist.songCount, artist.songCount)
    val albums = pluralStringResource(R.plurals.artist_album_count, artist.albumCount, artist.albumCount)
    ListItem(
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.artist_open), onClick = onClick),
        headlineContent = {
            Text(
                artist.name ?: stringResource(R.string.unknown_artist),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                if (artist.albumCount > 0) "$songs · $albums" else songs,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}
