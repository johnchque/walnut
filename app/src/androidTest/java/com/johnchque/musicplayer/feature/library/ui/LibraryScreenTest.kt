package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.library.domain.Artist
import com.johnchque.musicplayer.feature.library.domain.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val openedArtists = mutableListOf<String?>()
    private val playedSongs = mutableListOf<String>()
    private var refreshes = 0

    private val state = LibraryUiState.Loaded(
        songs = listOf(Song(1, "Beta Tone", "Test Artist", "Test Album", 1, 95_000)),
        artists = listOf(Artist("Test Artist", songCount = 2, albumCount = 1), Artist(null, songCount = 1, albumCount = 0)),
    )

    @Before
    fun setUp() {
        composeRule.setContent {
            LibraryScreen(
                uiState = state,
                onSongClick = { playedSongs += it.title },
                onArtistClick = { openedArtists += it.name },
                onRefresh = { refreshes++ },
            )
        }
    }

    @Test
    fun pullingDownOnTheSongsRefreshes() {
        composeRule.onNodeWithText("Beta Tone").performTouchInput { swipeDown(startY = top, endY = top + 1500f) }
        composeRule.waitForIdle()

        assertEquals(1, refreshes)
    }

    @Test
    fun tappingAnArtistOpensItWithoutPlaying() {
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Test Artist").performClick()

        assertEquals(listOf<String?>("Test Artist"), openedArtists)
        assertTrue(playedSongs.isEmpty())
    }

    @Test
    fun startsOnSongsWithTheSongsTabSelected() {
        composeRule.onNodeWithText("Beta Tone").assertIsDisplayed()
        composeRule.onNodeWithText("Songs").assertIsSelected()
        composeRule.onNodeWithText("Artists").assertIsNotSelected()
    }

    @Test
    fun swipingLeftShowsArtistsAndRightGoesBack() {
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("2 songs · 1 album").assertIsDisplayed()
        composeRule.onNodeWithText("Unknown artist").assertIsDisplayed()
        composeRule.onNodeWithText("1 song").assertIsDisplayed()
        composeRule.onNodeWithText("Artists").assertIsSelected()

        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Beta Tone").assertIsDisplayed()
        composeRule.onNodeWithText("Songs").assertIsSelected()
    }

    @Test
    fun currentTitleSlidesToTheLeftEdge() {
        val songsStart = composeRule.onNodeWithText("Songs").getUnclippedBoundsInRoot().left

        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        // "Artists" now sits where "Songs" was, and "Songs" has slid off the left edge.
        val artists = composeRule.onNodeWithText("Artists").getUnclippedBoundsInRoot()
        assertEquals(songsStart.value, artists.left.value, 1f)
        assertTrue(composeRule.onNodeWithText("Songs").getUnclippedBoundsInRoot().right.value <= 0f)

        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        assertEquals(songsStart.value, composeRule.onNodeWithText("Songs").getUnclippedBoundsInRoot().left.value, 1f)
    }

    @Test
    fun tappingTheVisibleArtistsTabSwitchesPage() {
        composeRule.onNodeWithText("Artists").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 songs · 1 album").assertIsDisplayed()
    }

    @Test
    fun offScreenSongsTabStillWorksForAccessibility() {
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        // Off-screen for touch, but TalkBack can still activate it.
        composeRule.onNodeWithText("Songs").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Beta Tone").assertIsDisplayed()
    }
}
