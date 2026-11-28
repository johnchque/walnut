package com.johnchque.musicplayer.feature.playback.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerSheetTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var showPlayer by mutableStateOf(true)
    private var contentBacks = 0

    private fun show() = composeRule.setContent {
        PlayerSheetScaffold(
            showPlayer = showPlayer,
            collapsedHeight = miniPlayerHeight(),
            collapsedContent = { expand ->
                Text("Mini", Modifier.fillMaxWidth().height(miniPlayerHeight()).clickable(onClick = expand))
            },
            expandedContent = { Text("Full", Modifier.fillMaxSize()) },
        ) {
            // Stands in for the navigation back stack, which also handles back.
            BackHandler { contentBacks++ }
            Text("Library", Modifier.fillMaxSize())
        }
    }

    private fun expandByTap() {
        composeRule.onNodeWithText("Mini").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun startsCollapsedWithOnlyTheMiniPlayer() {
        show()
        composeRule.onNodeWithText("Mini").assertIsDisplayed()
        composeRule.onNodeWithText("Full").assertDoesNotExist()
    }

    @Test
    fun outOfViewWhenNothingIsLoaded() {
        showPlayer = false
        show()
        composeRule.onNodeWithText("Mini").assertIsNotDisplayed()
        composeRule.onNodeWithText("Library").assertIsDisplayed()
    }

    @Test
    fun tapExpandsAndSwipeDownCollapses() {
        show()
        expandByTap()
        composeRule.onNodeWithText("Full").assertIsDisplayed()
        composeRule.onNodeWithText("Mini").assertDoesNotExist()

        composeRule.onNodeWithText("Full").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mini").assertIsDisplayed()
        composeRule.onNodeWithText("Full").assertDoesNotExist()
    }

    @Test
    fun swipeUpOnTheMiniPlayerExpands() {
        show()
        composeRule.onNodeWithText("Mini").performTouchInput { swipeUp(startY = centerY, endY = centerY - 2000f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Full").assertIsDisplayed()
    }

    @Test
    fun backCollapsesWhenExpanded() {
        show()
        expandByTap()

        Espresso.pressBack()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Mini").assertIsDisplayed()
        composeRule.onNodeWithText("Full").assertDoesNotExist()
    }

    @Test
    fun backClosesTheSheetBeforeTheContentHandlesIt() {
        show()
        expandByTap()

        Espresso.pressBack()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mini").assertIsDisplayed()
        assertEquals(0, contentBacks)

        Espresso.pressBack()
        composeRule.waitForIdle()
        assertEquals(1, contentBacks)
    }

    @Test
    fun libraryIsHiddenFromAccessibilityWhileExpanded() {
        show()
        composeRule.onNodeWithText("Library").assertExists()

        expandByTap()

        composeRule.onNodeWithText("Library").assertDoesNotExist()
    }
}
