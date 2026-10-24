package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.permissions.AudioPermissionState
import com.johnchque.musicplayer.core.ui.ScreenHeader
import com.johnchque.musicplayer.core.ui.formatDuration
import com.johnchque.musicplayer.core.permissions.rememberAudioPermissionState
import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song

@Composable
fun LibraryRoute(
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val permission = rememberAudioPermissionState()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val preloadArtistArt = rememberArtistArtPreloader()

    // Re-syncing on every resume picks up new files; it's a no-op when MediaStore hasn't changed.
    LifecycleResumeEffect(permission.isGranted) {
        if (permission.isGranted) viewModel.sync()
        onPauseOrDispose {}
    }

    if (permission.isGranted) {
        LibraryScreen(
            uiState = uiState,
            onSongClick = viewModel::onSongClick,
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refresh,
            onArtistClick = { artist ->
                // Start loading the page's art now, so it's ready by the end of the slide-in.
                viewModel.artistDetailNow(artist.name)?.let(preloadArtistArt)
                onArtistClick(artist)
            },
            modifier = modifier,
            bottomBar = bottomBar,
        )
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = { ScreenHeader(stringResource(R.string.app_name)) },
            bottomBar = bottomBar,
        ) { innerPadding ->
            PermissionRequest(permission, Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun PermissionRequest(permission: AudioPermissionState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.permission_rationale),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = permission::request) { Text(stringResource(R.string.permission_grant)) }
        if (permission.wasDenied) {
            TextButton(onClick = permission::openAppSettings) { Text(stringResource(R.string.permission_open_settings)) }
        }
    }
}

@Composable
internal fun SongList(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    if (songs.isEmpty()) {
        EmptyLibrary(contentPadding, modifier)
        return
    }
    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
        items(songs, key = { it.id }, contentType = { "song" }) { song ->
            SongRow(song, isCurrent = song.id == currentSongId, onClick = { onSongClick(song) })
        }
    }
}

@Composable
private fun SongRow(song: Song, isCurrent: Boolean, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.SemiBold else null,
            )
        },
        supportingContent = {
            val artist = song.artist ?: stringResource(R.string.unknown_artist)
            Text(
                "$artist · ${formatDuration(song.durationMs)}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        colors = if (isCurrent) {
            ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        } else {
            ListItemDefaults.colors()
        },
    )
}
