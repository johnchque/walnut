package com.johnchque.musicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.johnchque.musicplayer.core.ui.theme.MusicPlayerTheme
import com.johnchque.musicplayer.feature.library.ui.LibraryRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusicPlayerTheme {
                LibraryRoute()
            }
        }
    }
}
