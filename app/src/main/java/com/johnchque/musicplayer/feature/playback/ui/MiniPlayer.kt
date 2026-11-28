package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.AlbumArt
import com.johnchque.musicplayer.feature.playback.data.NowPlaying

/**
 * Height of the mini-player, and so of the collapsed player sheet above the navigation bar:
 * 64 dp, taller with large font sizes so its two lines of text aren't cut off.
 */
@Composable
fun miniPlayerHeight(): Dp = twoLineBarHeight(MaterialTheme.typography.titleSmall, MaterialTheme.typography.bodySmall)

private val MiniPlayerArtSize = 44.dp

/** The current song and transport controls. Tapping outside the buttons calls [onClick]; swiping sideways does nothing. */
@Composable
fun MiniPlayer(
    nowPlaying: NowPlaying,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(miniPlayerHeight())
            .clickable(onClickLabel = stringResource(R.string.player_open), onClick = onClick)
            // Claims horizontal drags so a sideways swipe isn't taken as a tap (which would open
            // Now Playing). Vertical drags still reach the player sheet.
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
            // Keeps the art and buttons clear of a side navigation bar or cutout in landscape.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            artworkUri = nowPlaying.artworkUri,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.size(MiniPlayerArtSize),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                nowPlaying.title.orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                nowPlaying.artist ?: stringResource(R.string.unknown_artist),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(painterResource(R.drawable.ic_skip_previous_rounded), stringResource(R.string.player_previous))
        }
        IconButton(onClick = onPlayPause) {
            if (nowPlaying.isPlaying) {
                Icon(painterResource(R.drawable.ic_pause_rounded), stringResource(R.string.player_pause))
            } else {
                Icon(painterResource(R.drawable.ic_play_rounded), stringResource(R.string.player_play))
            }
        }
        IconButton(onClick = onNext, enabled = nowPlaying.hasNext) {
            Icon(painterResource(R.drawable.ic_skip_next_rounded), stringResource(R.string.player_next))
        }
    }
}
