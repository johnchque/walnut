package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.library.domain.AlbumDetail
import com.johnchque.musicplayer.feature.library.domain.Song
import com.johnchque.musicplayer.feature.library.domain.albumDetail
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clicked = mutableListOf<String>()
    private var backs = 0

    private fun show(detail: AlbumDetail) = composeRule.setContent {
        AlbumScreen(
            detail = detail,
            currentSongId = null,
            onBack = { backs++ },
            onSongClick = { clicked += it.title },
            bottomPadding = 0.dp,
        )
    }

    @Test
    fun showsTitleFactsAndSongsInTrackOrder() {
        show(
            albumDetail(
                10,
                listOf(
                    Song(1, "Second", "Test Band", "Test Album", 10, 90_000, trackNumber = 2, year = 2020),
                    Song(2, "First", "Test Band", "Test Album", 10, 90_000, trackNumber = 1, year = 2020),
                ),
            )!!,
        )

        composeRule.onNodeWithText("Test Album").assertIsDisplayed()
        composeRule.onNodeWithText("Test Band · 2020 · 2 songs · 3:00").assertIsDisplayed()
        composeRule.onNodeWithText("First").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("First"), clicked)
        assertEquals(1, backs)
    }

    @Test
    fun multiDiscCompilationShowsDiscHeadingsAndEachSongsArtist() {
        show(
            albumDetail(
                10,
                listOf(
                    Song(1, "Opener", "Artist One", "Mix", 10, 60_000, trackNumber = 1001),
                    Song(2, "Closer", "Artist Two", "Mix", 10, 60_000, trackNumber = 2001),
                ),
            )!!,
        )

        composeRule.onNodeWithText("Various artists · 2 songs · 2:00").assertIsDisplayed()
        composeRule.onNodeWithTag(AlbumListTestTag).performScrollToNode(hasText("Disc 2"))
        composeRule.onNodeWithText("Disc 1").assertExists()
        composeRule.onNodeWithText("Artist Two").assertExists()
    }
}
