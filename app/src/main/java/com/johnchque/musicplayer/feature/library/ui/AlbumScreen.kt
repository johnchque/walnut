package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.media.albumArtUri
import com.johnchque.musicplayer.core.ui.formatDuration
import com.johnchque.musicplayer.core.ui.preloadAlbumArt
import com.johnchque.musicplayer.feature.library.domain.AlbumDetail
import com.johnchque.musicplayer.feature.library.domain.Song

/**
 * An album's page. [bottomPadding] keeps the end of the list clear of the collapsed player sheet.
 */
@Composable
fun AlbumRoute(
    albumId: Long,
    onBack: () -> Unit,
    bottomPadding: Dp,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    // Like the artist page: complete on its first frame from the in-memory library, then kept
    // up to date from Room.
    val initialDetail = remember(albumId) { viewModel.albumDetailNow(albumId) }
    val detail by remember(albumId) { viewModel.albumDetail(albumId) }.collectAsStateWithLifecycle(initialValue = initialDetail)
    val currentSongId by viewModel.currentSongId.collectAsStateWithLifecycle()
    AlbumScreen(
        detail = detail,
        currentSongId = currentSongId,
        onBack = onBack,
        onSongClick = { song -> detail?.let { viewModel.onAlbumSongClick(it, song) } },
        bottomPadding = bottomPadding,
    )
}

/**
 * The album's cover at the top with its title, artist, year, song count and length, then its
 * songs in track order, under disc headings when it has more than one disc. A null [detail]
 * means it's still loading.
 */
@Composable
fun AlbumScreen(
    detail: AlbumDetail?,
    currentSongId: Long?,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    // Opaque, so the screen underneath doesn't show through while screens slide over each other.
    val background = Modifier.background(MaterialTheme.colorScheme.background)
    if (detail == null) {
        Box(modifier.then(background).fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = modifier.then(background).fillMaxSize().statusBarsPadding().testTag(AlbumListTestTag),
        contentPadding = PaddingValues(bottom = max(bottomPadding, navigationBar) + 16.dp),
    ) {
        item(key = "hero", contentType = "hero") { AlbumHero(detail, onBack) }
        if (detail.discs.isEmpty()) {
            tracks(detail.songs, detail, currentSongId, onSongClick)
        } else {
            detail.discs.forEach { disc ->
                item(key = "disc-${disc.number}", contentType = "discHeader") { DiscHeader(disc.number) }
                tracks(disc.songs, detail, currentSongId, onSongClick)
            }
        }
    }
}

/**
 * Returns a function that starts loading an album's cover at the size its page draws it. Call it
 * as the page is opened, so the cover is sharp by the time the slide-in ends.
 */
@Composable
fun rememberAlbumArtPreloader(): (albumId: Long) -> Unit {
    val contentResolver = LocalContext.current.contentResolver
    val density = LocalDensity.current
    val windowWidth = LocalWindowInfo.current.containerSize.width
    return remember(contentResolver, density, windowWidth) {
        { albumId -> preloadAlbumArt(contentResolver, albumArtUri(albumId), heroArtSize(windowWidth, density)) }
    }
}

private fun LazyListScope.tracks(
    songs: List<Song>,
    detail: AlbumDetail,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
) {
    items(songs, key = { "song-${it.id}" }, contentType = { "song" }) { song ->
        TrackRow(
            song,
            isCurrent = song.id == currentSongId,
            onClick = { onSongClick(song) },
            showArtist = detail.hasSeveralArtists,
        )
    }
}

@Composable
private fun AlbumHero(detail: AlbumDetail, onBack: () -> Unit) {
    val artist = when {
        detail.artist != null -> detail.artist
        detail.hasSeveralArtists -> stringResource(R.string.album_various_artists)
        else -> stringResource(R.string.unknown_artist)
    }
    val songs = pluralStringResource(R.plurals.artist_song_count, detail.songs.size, detail.songs.size)
    val facts = listOfNotNull(artist, detail.year?.toString(), songs, formatDuration(detail.durationMs))
    DetailHero(
        artworkUri = albumArtUri(detail.albumId),
        title = detail.title ?: stringResource(R.string.unknown_album),
        subtitle = facts.joinToString(" · "),
        onBack = onBack,
    )
}

@Composable
private fun DiscHeader(number: Int) {
    Text(
        if (number > 0) stringResource(R.string.album_disc, number) else stringResource(R.string.album_other_tracks),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(SideInsets)
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** The page's scrolling list, for tests. */
internal const val AlbumListTestTag = "album-page"
