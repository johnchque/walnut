package com.johnchque.musicplayer.feature.library.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.johnchque.musicplayer.MusicPlayerApp
import com.johnchque.musicplayer.feature.library.data.LibraryRepository
import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.ArtistDetail
import com.johnchque.musicplayer.feature.library.domain.artistDetail
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.playback.data.PlayerConnection
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Loaded(
        val songs: List<Song>,
        val artists: List<Artist> = emptyList(),
        val currentSongId: Long? = null,
    ) : LibraryUiState
}

class LibraryViewModel(
    private val repository: LibraryRepository,
    private val playerConnection: PlayerConnection,
) : ViewModel() {

    private val firstSyncDone = MutableStateFlow(false)
    private var syncJob: Job? = null

    /** Shows the cached list right away; only an empty cache waits for the first sync. */
    val uiState: StateFlow<LibraryUiState> = combine(
        repository.songs,
        repository.artists,
        firstSyncDone,
        playerConnection.nowPlaying,
    ) { songs, artists, synced, nowPlaying ->
        if (songs.isEmpty() && !synced) {
            LibraryUiState.Loading
        } else {
            LibraryUiState.Loaded(songs, artists, nowPlaying.songId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState.Loading)

    /** Syncs the cache with MediaStore; call after the audio permission is granted and on resume. */
    fun sync() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            try {
                repository.sync()
            } finally {
                firstSyncDone.value = true
            }
        }
    }

    /** Plays the whole list as the queue, starting at [song]. */
    fun onSongClick(song: Song) {
        val songs = (uiState.value as? LibraryUiState.Loaded)?.songs ?: return
        val index = songs.indexOfFirst { it.id == song.id }.takeIf { it >= 0 } ?: return
        viewModelScope.launch { playerConnection.play(songs, index) }
    }

    /** The song playing now, for highlighting it; changes only when the song does. */
    val currentSongId: StateFlow<Long?> = playerConnection.nowPlaying
        .map { it.songId }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The artist's page built right away from the songs the library already holds in memory, so
     * the page can draw complete on its first frame (no loading step mid-transition). Null if the
     * library isn't loaded. [artistDetail] keeps it up to date afterwards.
     */
    fun artistDetailNow(artist: String?): ArtistDetail? {
        val songs = (uiState.value as? LibraryUiState.Loaded)?.songs ?: return null
        return artistDetail(artist, songs.filter { it.artist.equals(artist, ignoreCase = true) })
    }

    /** One artist's page, grouped by album; re-emits when the library changes. */
    fun artistDetail(artist: String?): Flow<ArtistDetail> =
        repository.artistSongs(artist).map { songs -> artistDetail(artist, songs) }

    /** Plays the artist's songs in page order as the queue, starting at [song]. */
    fun onArtistSongClick(detail: ArtistDetail, song: Song) {
        val index = detail.songs.indexOfFirst { it.id == song.id }.takeIf { it >= 0 } ?: return
        viewModelScope.launch { playerConnection.play(detail.songs, index) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MusicPlayerApp).container
                LibraryViewModel(container.libraryRepository, container.playerConnection)
            }
        }
    }
}
