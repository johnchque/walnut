package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.media.albumArtUri
import com.johnchque.musicplayer.core.ui.AlbumArt
import com.johnchque.musicplayer.core.ui.preloadAlbumArt
import com.johnchque.musicplayer.core.ui.formatDuration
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
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    // Starts from the in-memory library so the page is complete on its first frame; the Room
    // flow then takes over (an identical result doesn't recompose anything).
    val initialDetail = remember(artist) { viewModel.artistDetailNow(artist) }
    val detail by remember(artist) { viewModel.artistDetail(artist) }.collectAsStateWithLifecycle(initialValue = initialDetail)
    val currentSongId by viewModel.currentSongId.collectAsStateWithLifecycle()
    ArtistScreen(
        detail = detail,
        currentSongId = currentSongId,
        onBack = onBack,
        onSongClick = { song -> detail?.let { viewModel.onArtistSongClick(it, song) } },
        bottomPadding = bottomPadding,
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
            item(key = "albums", contentType = "albums") { AlbumCards(detail.albums) }
        }
        detail.albums.forEach { album ->
            item(key = "album-${album.albumId}", contentType = "albumHeader") { AlbumHeader(album) }
            items(album.songs, key = { "song-${it.id}" }, contentType = { "song" }) { song ->
                ArtistSongRow(song, isCurrent = song.id == currentSongId, onClick = { onSongClick(song) })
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
            val heroHeight = minOf(windowWidth, with(density) { MaxHeroHeight.roundToPx() })
            val cardSize = with(density) { AlbumCardWidth.roundToPx() }
            detail.albums.firstOrNull()?.let {
                preloadAlbumArt(contentResolver, albumArtUri(it.albumId), IntSize(windowWidth, heroHeight))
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
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Square on phones; capped so it doesn't fill a landscape screen or tablet.
        Box(Modifier.fillMaxWidth().height(min(maxWidth, MaxHeroHeight))) {
            AlbumArt(
                artworkUri = detail.albums.firstOrNull()?.let { albumArtUri(it.albumId) },
                shape = RectangleShape,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(HeroScrim))
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.35f), CircleShape),
            ) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.artist_back), tint = Color.White)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text(
                    detail.name ?: stringResource(R.string.unknown_artist),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    if (detail.albums.isNotEmpty()) "$songs · $albums" else songs,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun AlbumCards(albums: List<ArtistAlbum>) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.artist_albums),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { it.albumId }) { album -> AlbumCard(album) }
        }
    }
}

@Composable
private fun AlbumCard(album: ArtistAlbum) {
    Card(Modifier.width(AlbumCardWidth).semantics(mergeDescendants = true) {}) {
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
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)) {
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

@Composable
private fun ArtistSongRow(song: Song, isCurrent: Boolean, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            Text(
                song.trackOnDisc?.toString() ?: "–",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(TrackNumberWidth),
            )
        },
        headlineContent = {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.SemiBold else null,
            )
        },
        trailingContent = {
            Text(formatDuration(song.durationMs), style = MaterialTheme.typography.bodySmall)
        },
        colors = if (isCurrent) {
            ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        } else {
            ListItemDefaults.colors()
        },
    )
}

/** The page's scrolling list, for tests. */
internal const val ArtistListTestTag = "artist-page"

private val MaxHeroHeight = 420.dp
/** Cards visible without scrolling the album row on a typical phone. */
private const val PRELOADED_ALBUM_CARDS = 3
private val AlbumCardWidth = 148.dp
private val TrackNumberWidth = 24.dp

/** Darkens the top (for the back button) and the bottom (for the name) so white text stays readable. */
private val HeroScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.35f),
    0.25f to Color.Transparent,
    0.5f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.7f),
)
