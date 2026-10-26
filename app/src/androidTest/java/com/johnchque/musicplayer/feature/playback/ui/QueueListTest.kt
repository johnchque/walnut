package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.playback.data.PlayQueue
import com.johnchque.musicplayer.feature.playback.data.QueueEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QueueListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val played = mutableListOf<Int>()
    private val moves = mutableListOf<Pair<Int, Int>>()

    private val queue = PlayQueue(
        entries = listOf("First", "Second", "Third").mapIndexed { i, title ->
            QueueEntry(key = "$i#1", songId = i.toLong(), title = title, artist = "Band", durationMs = 60_000)
        },
        currentIndex = 0,
    )

    private fun show() = composeRule.setContent {
        QueueList(
            queue = queue,
            onPlay = { played += it },
            onMove = { from, to -> moves += from to to },
            listState = rememberLazyListState(),
            contentPadding = PaddingValues(),
        )
    }

    @Test
    fun tappingASongPlaysItsPosition() {
        show()

        composeRule.onNodeWithText("Third").performClick()

        assertEquals(listOf(2), played)
    }

    @Test
    fun accessibilityMoveDownMovesBelowTheNextSong() {
        show()

        val actions = composeRule.onNodeWithText("First").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        actions.single { it.label == "Move down" }.action()

        assertEquals(listOf(0 to 1), moves)
    }

    @Test
    fun draggingAHandlePastTheNextSongMovesIt() {
        show()

        // The handle itself (the row is clickable, so its label merges into the row's node). One
        // continuous gesture, like a finger, well past the middle of the second row (72 dp).
        composeRule.onAllNodesWithContentDescription("Drag to reorder", useUnmergedTree = true)[0].performTouchInput {
            swipe(start = center, end = center + Offset(0f, 110.dp.toPx()), durationMillis = 800)
        }
        composeRule.waitForIdle()

        assertEquals(listOf(0 to 1), moves)
    }
}
