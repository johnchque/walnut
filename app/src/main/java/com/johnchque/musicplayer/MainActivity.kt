package com.johnchque.musicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.johnchque.musicplayer.core.ui.theme.MusicPlayerTheme
import com.johnchque.musicplayer.feature.library.ui.LibraryRoute
import com.johnchque.musicplayer.feature.playback.ui.MiniPlayerRoute

class MainActivity : ComponentActivity() {

    private val playerConnection get() = (application as MusicPlayerApp).container.playerConnection

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusicPlayerTheme {
                LibraryRoute(bottomBar = { MiniPlayerRoute() })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        playerConnection.connect()
    }

    override fun onStop() {
        playerConnection.release()
        super.onStop()
    }
}
