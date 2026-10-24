package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.library.domain.artistDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArtistScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clicked = mutableListOf<String>()
    private var backs = 0

    private val detail = artistDetail(
        "Test Band",
        listOf(
            Song(1, "Old Two", "Test Band", "Old Album", 10, 60_000, trackNumber = 2, year = 2001),
            Song(2, "Old One", "Test Band", "Old Album", 10, 60_000, trackNumber = 1, year = 2001),
            Song(3, "New One", "Test Band", "New Album", 20, 60_000, trackNumber = 1, year = 2020),
        ),
    )

    private fun show() = composeRule.setContent {
        ArtistScreen(
            detail = detail,
            currentSongId = null,
            onBack = { backs++ },
            onSongClick = { clicked += it.title },
            bottomPadding = 0.dp,
        )
    }

    @Test
    fun showsNameCountsAndAlbumCardsNewestFirst() {
        show()

        composeRule.onNodeWithText("Test Band").assertIsDisplayed()
        composeRule.onNodeWithText("3 songs · 2 albums").assertIsDisplayed()
        composeRule.onNodeWithText("Albums").assertExists()
        // Each album appears on its card and as a section header.
        assertEquals(2, composeRule.onAllNodesWithText("New Album").fetchSemanticsNodes().size)
        assertEquals(2, composeRule.onAllNodesWithText("2020 · 1 song").fetchSemanticsNodes().size)
    }

    @Test
    fun everySongIsListedUnderItsAlbum() {
        show()

        listOf("Old Album", "New One", "Old One", "Old Two").forEach { text ->
            composeRule.onNodeWithTag(ArtistListTestTag).performScrollToNode(hasText(text))
            assertTrue(composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test
    fun tappingASongPlaysItAndBackGoesBack() {
        show()

        // Back sits on the top image, so tap it before scrolling down to the song.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithTag(ArtistListTestTag).performScrollToNode(hasText("Old One"))
        composeRule.onNodeWithText("Old One").performClick()

        assertEquals(listOf("Old One"), clicked)
        assertEquals(1, backs)
    }
}
