package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.feature.playback.data.NowPlaying

@Composable
fun MiniPlayerRoute(viewModel: MiniPlayerViewModel = viewModel(factory = MiniPlayerViewModel.Factory)) {
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    MiniPlayer(
        nowPlaying = nowPlaying,
        onPlayPause = viewModel::onPlayPause,
        onNext = viewModel::onNext,
        onPrevious = viewModel::onPrevious,
    )
}

/** Bottom bar with the current song and transport controls. Hidden until something is loaded. */
@Composable
fun MiniPlayer(
    nowPlaying: NowPlaying,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (nowPlaying.songId == null) return
    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
                Icon(painterResource(R.drawable.ic_skip_previous), stringResource(R.string.player_previous))
            }
            IconButton(onClick = onPlayPause) {
                if (nowPlaying.isPlaying) {
                    Icon(painterResource(R.drawable.ic_pause), stringResource(R.string.player_pause))
                } else {
                    Icon(painterResource(R.drawable.ic_play), stringResource(R.string.player_play))
                }
            }
            IconButton(onClick = onNext, enabled = nowPlaying.hasNext) {
                Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.player_next))
            }
        }
    }
}
