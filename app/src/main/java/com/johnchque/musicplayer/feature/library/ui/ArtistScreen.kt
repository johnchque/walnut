package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.media.albumArtUri
import com.johnchque.musicplayer.core.ui.AlbumArt
import com.johnchque.musicplayer.core.ui.preloadAlbumArt
import com.johnchque.musicplayer.feature.library.domain.ArtistAlbum
import com.johnchque.musicplayer.feature.library.domain.ArtistDetail
import com.johnchque.musicplayer.feature.library.domain.Song

/**
 * An artist's page. [artist] is null for songs without an artist. [bottomPadding] keeps the end
 * of the list clear of the collapsed player sheet.
 */
@Composable
fun ArtistRoute(
    artist: String?,
    onBack: () -> Unit,
    bottomPadding: Dp,
    onAlbumClick: (albumId: Long) -> Unit = {},
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    // Starts from the in-memory library so the page is complete on its first frame; the Room
    // flow then takes over (an identical result doesn't recompose anything).
    val initialDetail = remember(artist) { viewModel.artistDetailNow(artist) }
    val detail by remember(artist) { viewModel.artistDetail(artist) }.collectAsStateWithLifecycle(initialValue = initialDetail)
    val currentSongId by viewModel.currentSongId.collectAsStateWithLifecycle()
    val preloadAlbumArt = rememberAlbumArtPreloader()
    ArtistScreen(
        detail = detail,
        currentSongId = currentSongId,
        onBack = onBack,
        onSongClick = { song -> detail?.let { viewModel.onArtistSongClick(it, song) } },
        bottomPadding = bottomPadding,
        onAlbumClick = { album ->
            preloadAlbumArt(album.albumId)
            onAlbumClick(album.albumId)
        },
    )
}

/**
 * The artist's top image (the newest album's cover; MediaStore has no artist photos), a
 * horizontal row of album cards, then every song grouped by album in disc and track order.
 * A null [detail] means it's still loading.
 */
@Composable
fun ArtistScreen(
    detail: ArtistDetail?,
    currentSongId: Long?,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    onAlbumClick: (ArtistAlbum) -> Unit = {},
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
        modifier = modifier.then(background).fillMaxSize().statusBarsPadding().testTag(ArtistListTestTag),
        contentPadding = PaddingValues(bottom = max(bottomPadding, navigationBar) + 16.dp),
    ) {
        item(key = "hero", contentType = "hero") { ArtistHero(detail, onBack) }
        if (detail.albums.isNotEmpty()) {
            item(key = "albums", contentType = "albums") { AlbumCards(detail.albums, onAlbumClick) }
        }
        detail.albums.forEach { album ->
            item(key = "album-${album.albumId}", contentType = "albumHeader") { AlbumHeader(album) }
            items(album.songs, key = { "song-${it.id}" }, contentType = { "song" }) { song ->
                TrackRow(song, isCurrent = song.id == currentSongId, onClick = { onSongClick(song) })
            }
        }
    }
}

/**
 * Returns a function that starts loading an artist page's art (the top image and the first album
 * cards) at the exact sizes the page draws them. Call it as the page is opened: the loads run
 * during the slide-in, so the art is there when the page settles instead of popping in after.
 */
@Composable
fun rememberArtistArtPreloader(): (ArtistDetail) -> Unit {
    val contentResolver = LocalContext.current.contentResolver
    val density = LocalDensity.current
    val windowWidth = LocalWindowInfo.current.containerSize.width
    return remember(contentResolver, density, windowWidth) {
        { detail ->
            val cardSize = with(density) { AlbumCardWidth.roundToPx() }
            detail.albums.firstOrNull()?.let {
                preloadAlbumArt(contentResolver, albumArtUri(it.albumId), heroArtSize(windowWidth, density))
            }
            // The first album's card reuses the (larger) top image.
            detail.albums.drop(1).take(PRELOADED_ALBUM_CARDS).forEach {
                preloadAlbumArt(contentResolver, albumArtUri(it.albumId), IntSize(cardSize, cardSize))
            }
        }
    }
}

@Composable
private fun ArtistHero(detail: ArtistDetail, onBack: () -> Unit) {
    val songCount = detail.songs.size
    val songs = pluralStringResource(R.plurals.artist_song_count, songCount, songCount)
    val albums = pluralStringResource(R.plurals.artist_album_count, detail.albums.size, detail.albums.size)
    DetailHero(
        artworkUri = detail.albums.firstOrNull()?.let { albumArtUri(it.albumId) },
        title = detail.name ?: stringResource(R.string.unknown_artist),
        subtitle = if (detail.albums.isNotEmpty()) "$songs · $albums" else songs,
        onBack = onBack,
    )
}

@Composable
private fun AlbumCards(albums: List<ArtistAlbum>, onAlbumClick: (ArtistAlbum) -> Unit) {
    Column(Modifier.fillMaxWidth().windowInsetsPadding(SideInsets)) {
        Text(
            stringResource(R.string.artist_albums),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { it.albumId }) { album -> AlbumCard(album, onClick = { onAlbumClick(album) }) }
        }
    }
}

@Composable
private fun AlbumCard(album: ArtistAlbum, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.width(AlbumCardWidth)) {
        AlbumArt(
            artworkUri = albumArtUri(album.albumId),
            shape = RectangleShape,
            modifier = Modifier.size(AlbumCardWidth),
        )
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                album.title ?: stringResource(R.string.unknown_album),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                albumSubtitle(album),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AlbumHeader(album: ArtistAlbum) {
    Column(Modifier.fillMaxWidth().windowInsetsPadding(SideInsets).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)) {
        Text(
            album.title ?: stringResource(R.string.unknown_album),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            albumSubtitle(album),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "2020 · 12 songs", or just the song count when the year is unknown. */
@Composable
private fun albumSubtitle(album: ArtistAlbum): String {
    val songs = pluralStringResource(R.plurals.artist_song_count, album.songs.size, album.songs.size)
    return album.year?.let { "$it · $songs" } ?: songs
}

/** The page's scrolling list, for tests. */
internal const val ArtistListTestTag = "artist-page"

/** Cards visible without scrolling the album row on a typical phone. */
private const val PRELOADED_ALBUM_CARDS = 3
private val AlbumCardWidth = 148.dp
