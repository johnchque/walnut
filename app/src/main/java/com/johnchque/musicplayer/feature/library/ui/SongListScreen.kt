package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.johnchque.musicplayer.core.permissions.rememberAudioPermissionState
import com.johnchque.musicplayer.feature.library.domain.Song

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryRoute(
    bottomBar: @Composable () -> Unit = {},
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val permission = rememberAudioPermissionState()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Re-syncing on every resume picks up new files; it's a no-op when MediaStore hasn't changed.
    LifecycleResumeEffect(permission.isGranted) {
        if (permission.isGranted) viewModel.sync()
        onPauseOrDispose {}
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.library_title)) }) },
        bottomBar = bottomBar,
    ) { innerPadding ->
        when {
            !permission.isGranted -> PermissionRequest(permission, Modifier.padding(innerPadding))
            uiState is LibraryUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            else -> {
                val loaded = uiState as LibraryUiState.Loaded
                SongList(loaded.songs, loaded.currentSongId, viewModel::onSongClick, innerPadding)
            }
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
private fun SongList(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    contentPadding: PaddingValues,
) {
    if (songs.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.library_empty))
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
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
