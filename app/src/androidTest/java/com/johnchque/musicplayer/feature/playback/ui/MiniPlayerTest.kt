package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.playback.data.NowPlaying
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MiniPlayerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clicks = mutableListOf<String>()

    private fun show(nowPlaying: NowPlaying) = composeRule.setContent {
        MiniPlayer(
            nowPlaying = nowPlaying,
            onClick = { clicks += "open" },
            onPlayPause = { clicks += "playPause" },
            onNext = { clicks += "next" },
            onPrevious = { clicks += "previous" },
        )
    }

    @Test
    fun showsSongAndPauseWhilePlaying() {
        show(NowPlaying(songId = 1, title = "Beta Tone", artist = "Test Artist", isPlaying = true, hasNext = true))

        composeRule.onNodeWithText("Beta Tone").assertExists()
        composeRule.onNodeWithText("Test Artist").assertExists()
        composeRule.onNodeWithContentDescription("Pause").assertExists()
    }

    @Test
    fun buttonsCallTheirActions() {
        show(NowPlaying(songId = 1, title = "Beta Tone", isPlaying = false, hasNext = true))

        composeRule.onNodeWithContentDescription("Previous").performClick()
        composeRule.onNodeWithContentDescription("Play").performClick()
        composeRule.onNodeWithContentDescription("Next").performClick()

        assertEquals(listOf("previous", "playPause", "next"), clicks)
    }

    @Test
    fun tappingTheSongOpensNowPlaying() {
        show(NowPlaying(songId = 1, title = "Beta Tone"))

        composeRule.onNodeWithText("Beta Tone").performClick()

        assertEquals(listOf("open"), clicks)
    }

    @Test
    fun swipingSidewaysDoesNotOpenNowPlaying() {
        show(NowPlaying(songId = 1, title = "Beta Tone"))

        composeRule.onNodeWithText("Beta Tone").performTouchInput { swipeRight(startX = left + 10f, endX = right - 10f) }
        composeRule.onNodeWithText("Beta Tone").performTouchInput { swipeLeft(startX = right - 10f, endX = left + 10f) }

        assertEquals(emptyList<String>(), clicks)
    }

    @Test
    fun nextDisabledOnLastSong() {
        show(NowPlaying(songId = 1, title = "Last", hasNext = false))

        composeRule.onNodeWithContentDescription("Next").assertIsNotEnabled()
    }
}
