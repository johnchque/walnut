package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song

/** The library's pages, in swipe order; the app opens on the first. */
enum class LibraryPage(val titleRes: Int) {
    Artists(R.string.library_tab_artists),
    Songs(R.string.library_tab_songs),
}

/**
 * The library: tab titles in the header and one page per [LibraryPage]. Swiping horizontally
 * anywhere on the lists switches pages. Each list keeps its scroll position across switches.
 */
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onArtistClick: (Artist) -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    pagerState: PagerState = rememberPagerState { LibraryPage.entries.size },
) {
    // Hoisted out of the pager, which disposes off-screen pages, so positions survive a switch.
    val songListState = rememberLazyListState()
    val artistListState = rememberLazyListState()
    val titles = LibraryPage.entries.map { stringResource(it.titleRes) }
    val refreshState = rememberPullToRefreshState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { LibraryPillTabs(stringResource(R.string.library_title), titles, pagerState) },
        bottomBar = bottomBar,
    ) { innerPadding ->
        when (uiState) {
            LibraryUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            is LibraryUiState.Loaded -> HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                // Keep the neighboring page built, so a swipe doesn't have to compose a whole list
                // as it starts (the pager otherwise disposes off-screen pages).
                beyondViewportPageCount = 1,
                key = { LibraryPage.entries[it] },
            ) { page ->
                when (LibraryPage.entries[page]) {
                    // Pulling down on the songs rescans the library on demand.
                    LibraryPage.Songs -> PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        state = refreshState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = refreshState,
                                isRefreshing = isRefreshing,
                                // Below the header, which the list scrolls under.
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = innerPadding.calculateTopPadding()),
                            )
                        },
                    ) {
                        SongList(
                            songs = uiState.songs,
                            currentSongId = uiState.currentSongId,
                            onSongClick = onSongClick,
                            listState = songListState,
                            contentPadding = innerPadding,
                        )
                    }
                    LibraryPage.Artists -> ArtistList(
                        artists = uiState.artists,
                        onArtistClick = onArtistClick,
                        listState = artistListState,
                        contentPadding = innerPadding,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EmptyLibrary(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    // Scrollable so pull-to-refresh still works on an empty library.
    Box(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.library_empty))
    }
}
