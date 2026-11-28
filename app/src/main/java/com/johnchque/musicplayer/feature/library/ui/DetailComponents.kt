package com.johnchque.musicplayer.feature.library.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.AlbumArt
import com.johnchque.musicplayer.core.ui.formatDuration
import com.johnchque.musicplayer.feature.library.domain.Song

// Pieces shared by the artist and album pages.

/**
 * The big image at the top of a detail page, with a back button and the page's [title] and
 * [subtitle] over it. Square on phones; capped so it doesn't fill a landscape screen or tablet.
 */
@Composable
internal fun DetailHero(artworkUri: Uri?, title: String, subtitle: String, onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(min(maxWidth, MaxHeroHeight))) {
            // The art and scrim run edge to edge; the button and text keep clear of side bars and cutouts.
            AlbumArt(artworkUri = artworkUri, shape = RectangleShape, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(HeroScrim))
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .windowInsetsPadding(SideInsets)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.35f), CircleShape),
            ) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.artist_back), tint = Color.White)
            }
            Column(Modifier.align(Alignment.BottomStart).windowInsetsPadding(SideInsets).padding(16.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
    }
}

/** The pixel size [DetailHero] draws its image at, for preloading it. */
internal fun heroArtSize(windowWidthPx: Int, density: Density): IntSize =
    IntSize(windowWidthPx, minOf(windowWidthPx, with(density) { MaxHeroHeight.roundToPx() }))

/**
 * A song on a detail page: track number, title and duration, highlighted while it plays.
 * [showArtist] adds the song's artist below the title (for albums by several artists).
 */
@Composable
internal fun TrackRow(song: Song, isCurrent: Boolean, onClick: () -> Unit, showArtist: Boolean = false) {
    ListItem(
        modifier = Modifier.windowInsetsPadding(SideInsets).clickable(onClick = onClick),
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
        supportingContent = if (showArtist) {
            { Text(song.artist ?: stringResource(R.string.unknown_artist), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else {
            null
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

/**
 * The left and right system insets (a side navigation bar or a display cutout in landscape).
 * Text and buttons on the detail pages stay inside them; art and backgrounds run edge to edge.
 */
internal val SideInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

private val MaxHeroHeight = 420.dp
private val TrackNumberWidth = 24.dp

/** Darkens the top (for the back button) and the bottom (for the title) so white text stays readable. */
private val HeroScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.35f),
    0.25f to Color.Transparent,
    0.5f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.7f),
)
