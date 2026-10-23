package com.johnchque.musicplayer

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.feature.library.ui.LibraryRoute
import com.johnchque.musicplayer.feature.playback.ui.MiniPlayer
import com.johnchque.musicplayer.feature.playback.ui.MiniPlayerHeight
import com.johnchque.musicplayer.feature.playback.ui.NowPlayingRoute
import com.johnchque.musicplayer.feature.playback.ui.PlayerSheetScaffold
import com.johnchque.musicplayer.feature.playback.ui.PlayerViewModel

/** The library, with the player sheet on top once something is loaded. */
@Composable
fun AppRoot(playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)) {
    val nowPlaying by playerViewModel.nowPlaying.collectAsStateWithLifecycle()
    val hasPlayer = nowPlaying.songId != null

    PlayerSheetScaffold(
        showPlayer = hasPlayer,
        collapsedHeight = MiniPlayerHeight,
        collapsedContent = { expand ->
            MiniPlayer(
                nowPlaying = nowPlaying,
                onClick = expand,
                onPlayPause = playerViewModel::onPlayPause,
                onNext = playerViewModel::onNext,
                onPrevious = playerViewModel::onPrevious,
            )
        },
        expandedContent = { collapse ->
            NowPlayingRoute(viewModel = playerViewModel, onCollapse = collapse)
        },
    ) { padding ->
        LibraryRoute(
            bottomBar = {
                if (hasPlayer) Spacer(Modifier.height(padding.calculateBottomPadding()))
            },
        )
    }
}
