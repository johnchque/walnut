package com.johnchque.musicplayer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.feature.library.ui.LibraryRoute
import com.johnchque.musicplayer.feature.playback.ui.MiniPlayer
import com.johnchque.musicplayer.feature.playback.ui.MiniPlayerHeight
import com.johnchque.musicplayer.feature.playback.ui.NowPlayingRoute
import com.johnchque.musicplayer.feature.playback.ui.PlayerSheet
import com.johnchque.musicplayer.feature.playback.ui.PlayerSheetValue
import com.johnchque.musicplayer.feature.playback.ui.PlayerViewModel
import com.johnchque.musicplayer.feature.playback.ui.rememberPlayerSheetState
import kotlinx.coroutines.launch

/** The library, with the player sheet on top once something is loaded. */
@Composable
fun AppRoot(playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)) {
    val nowPlaying by playerViewModel.nowPlaying.collectAsStateWithLifecycle()
    val sheetState = rememberPlayerSheetState()
    val scope = rememberCoroutineScope()
    val hasPlayer = nowPlaying.songId != null
    val expanded = hasPlayer && sheetState.currentValue == PlayerSheetValue.Expanded

    // Don't reopen expanded the next time something plays.
    LaunchedEffect(hasPlayer) {
        if (!hasPlayer && sheetState.currentValue == PlayerSheetValue.Expanded) {
            sheetState.snapTo(PlayerSheetValue.Collapsed)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LibraryRoute(
            // Hidden from accessibility services while covered by the expanded player.
            modifier = if (expanded) Modifier.clearAndSetSemantics {} else Modifier,
            bottomBar = {
                if (hasPlayer) Spacer(Modifier.navigationBarsPadding().height(MiniPlayerHeight))
            },
        )
        if (hasPlayer) {
            PlayerSheet(
                state = sheetState,
                collapsedHeight = MiniPlayerHeight,
                collapsedContent = {
                    MiniPlayer(
                        nowPlaying = nowPlaying,
                        onClick = { scope.launch { sheetState.animateTo(PlayerSheetValue.Expanded) } },
                        onPlayPause = playerViewModel::onPlayPause,
                        onNext = playerViewModel::onNext,
                        onPrevious = playerViewModel::onPrevious,
                    )
                },
                expandedContent = {
                    NowPlayingRoute(
                        viewModel = playerViewModel,
                        onCollapse = { scope.launch { sheetState.animateTo(PlayerSheetValue.Collapsed) } },
                    )
                },
            )
        }
    }
}
