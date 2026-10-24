package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song

/** The library's pages, in swipe order. */
enum class LibraryPage(val titleRes: Int) {
    Songs(R.string.library_tab_songs),
    Artists(R.string.library_tab_artists),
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
    bottomBar: @Composable () -> Unit = {},
    pagerState: PagerState = rememberPagerState { LibraryPage.entries.size },
) {
    // Hoisted out of the pager, which disposes off-screen pages, so positions survive a switch.
    val songListState = rememberLazyListState()
    val artistListState = rememberLazyListState()
    val titles = LibraryPage.entries.map { stringResource(it.titleRes) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { LibraryTabs(titles, pagerState) },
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
                    LibraryPage.Songs -> SongList(
                        songs = uiState.songs,
                        currentSongId = uiState.currentSongId,
                        onSongClick = onSongClick,
                        listState = songListState,
                        contentPadding = innerPadding,
                    )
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
    Box(modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.library_empty))
    }
}
