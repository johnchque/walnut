package com.johnchque.musicplayer

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.johnchque.musicplayer.core.ui.slideBack
import com.johnchque.musicplayer.core.ui.slideBackPredictive
import com.johnchque.musicplayer.core.ui.slideForward
import com.johnchque.musicplayer.feature.library.ui.AlbumRoute
import com.johnchque.musicplayer.feature.library.ui.ArtistRoute
import com.johnchque.musicplayer.feature.library.ui.LibraryRoute
import com.johnchque.musicplayer.feature.playback.ui.MiniPlayer
import com.johnchque.musicplayer.feature.playback.ui.miniPlayerHeight
import com.johnchque.musicplayer.feature.playback.ui.NowPlayingRoute
import com.johnchque.musicplayer.feature.playback.ui.PlayerSheetScaffold
import com.johnchque.musicplayer.feature.playback.ui.PlayerViewModel
import kotlinx.serialization.Serializable

/** The library tabs. */
@Serializable
data object LibraryKey : NavKey

/** One artist's page; [name] is null for songs without an artist. */
@Serializable
data class ArtistKey(val name: String?) : NavKey

/** One album's page, by MediaStore album ID. */
@Serializable
data class AlbumKey(val albumId: Long) : NavKey

/**
 * The app's screens (library, artist pages) in a Navigation 3 back stack, with the player sheet on
 * top of all of them once something is loaded. The back stack survives configuration changes and
 * process death, and each screen keeps its own saved state (tab, scroll positions).
 */
@Composable
fun AppRoot(playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)) {
    val nowPlaying by playerViewModel.nowPlaying.collectAsStateWithLifecycle()
    val hasPlayer = nowPlaying.songId != null
    val backStack = rememberNavBackStack(LibraryKey)

    PlayerSheetScaffold(
        showPlayer = hasPlayer,
        collapsedHeight = miniPlayerHeight(),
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
        val bottomPadding = padding.calculateBottomPadding()
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            transitionSpec = { slideForward() },
            popTransitionSpec = { slideBack() },
            predictivePopTransitionSpec = { swipeEdge -> slideBackPredictive(swipeEdge) },
            entryProvider = entryProvider {
                entry<LibraryKey> {
                    LibraryRoute(
                        bottomBar = { if (hasPlayer) Spacer(Modifier.height(bottomPadding)) },
                        onArtistClick = { artist -> backStack.add(ArtistKey(artist.name)) },
                    )
                }
                entry<ArtistKey> { key ->
                    ArtistRoute(
                        artist = key.name,
                        onBack = { backStack.removeLastOrNull() },
                        bottomPadding = bottomPadding,
                        onAlbumClick = { albumId -> backStack.add(AlbumKey(albumId)) },
                    )
                }
                entry<AlbumKey> { key ->
                    AlbumRoute(
                        albumId = key.albumId,
                        onBack = { backStack.removeLastOrNull() },
                        bottomPadding = bottomPadding,
                    )
                }
            },
        )
    }
}
