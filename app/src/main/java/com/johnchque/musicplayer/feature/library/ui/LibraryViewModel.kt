package com.johnchque.musicplayer.feature.library.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.johnchque.musicplayer.MusicPlayerApp
import com.johnchque.musicplayer.feature.library.data.MediaStoreScanner
import com.johnchque.musicplayer.feature.library.domain.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Loaded(val songs: List<Song>) : LibraryUiState
}

class LibraryViewModel(private val scanner: MediaStoreScanner) : ViewModel() {

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var loaded = false

    /** Scans once per ViewModel; call after the audio permission is granted. */
    fun loadIfNeeded() {
        if (loaded) return
        loaded = true
        viewModelScope.launch {
            _uiState.value = LibraryUiState.Loaded(scanner.scan())
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MusicPlayerApp
                LibraryViewModel(app.container.mediaStoreScanner)
            }
        }
    }
}
