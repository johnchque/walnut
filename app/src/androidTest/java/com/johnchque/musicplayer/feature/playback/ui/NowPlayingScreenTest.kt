package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.playback.data.NowPlaying
import com.johnchque.musicplayer.feature.playback.data.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NowPlayingScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<String>()

    private val song = NowPlaying(
        songId = 1,
        title = "Beta Tone",
        artist = "Test Artist",
        album = "Test Album",
        durationMs = 95_000,
        isPlaying = true,
        hasNext = true,
    )

    private fun show(nowPlaying: NowPlaying = song, positionMs: Long = 30_000) = composeRule.setContent {
        NowPlayingScreen(
            nowPlaying = nowPlaying,
            positionMs = positionMs,
            onCollapse = { actions += "collapse" },
            onPlayPause = { actions += "playPause" },
            onNext = { actions += "next" },
            onPrevious = { actions += "previous" },
            onSeek = { actions += "seek:$it" },
            onToggleShuffle = { actions += "shuffle" },
            onCycleRepeat = { actions += "repeat" },
        )
    }

    @Test
    fun showsSongDetailsAndTimes() {
        show()

        composeRule.onNodeWithText("Beta Tone").assertExists()
        composeRule.onNodeWithText("Test Artist").assertExists()
        composeRule.onNodeWithText("Test Album").assertExists()
        composeRule.onNodeWithText("0:30").assertExists()
        composeRule.onNodeWithText("-1:05").assertExists()
    }

    @Test
    fun controlsCallTheirActions() {
        show()

        composeRule.onNodeWithContentDescription("Close Now Playing").performClick()
        composeRule.onNodeWithContentDescription("Shuffle").performClick()
        composeRule.onNodeWithContentDescription("Previous").performClick()
        composeRule.onNodeWithContentDescription("Pause").performClick()
        composeRule.onNodeWithContentDescription("Next").performClick()
        composeRule.onNodeWithContentDescription("Repeat").performClick()

        assertEquals(listOf("collapse", "shuffle", "previous", "playPause", "next", "repeat"), actions)
    }

    @Test
    fun shuffleReportsItsState() {
        show(song.copy(shuffleEnabled = true))
        composeRule.onNodeWithContentDescription("Shuffle").assertIsOn()
    }

    @Test
    fun shuffleOffByDefault() {
        show()
        composeRule.onNodeWithContentDescription("Shuffle").assertIsOff()
    }

    @Test
    fun repeatReportsItsMode() {
        show(song.copy(repeatMode = RepeatMode.One))
        composeRule.onNodeWithContentDescription("Repeat")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "One song"))
    }
}
