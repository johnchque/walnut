package com.johnchque.musicplayer.feature.playback.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.foundation.clickable
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerSheetTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var state: PlayerSheetState

    @Before
    fun setUp() {
        composeRule.setContent {
            state = rememberPlayerSheetState()
            val scope = rememberCoroutineScope()
            PlayerSheet(
                state = state,
                collapsedHeight = MiniPlayerHeight,
                collapsedContent = {
                    Text(
                        "Mini",
                        Modifier
                            .fillMaxWidth()
                            .height(MiniPlayerHeight)
                            .clickable { scope.launch { state.animateTo(PlayerSheetValue.Expanded) } },
                    )
                },
                expandedContent = { Text("Full", Modifier.fillMaxSize()) },
            )
        }
    }

    @Test
    fun startsCollapsedWithOnlyTheMiniPlayer() {
        composeRule.onNodeWithText("Mini").assertExists()
        composeRule.onNodeWithText("Full").assertDoesNotExist()
        assertEquals(PlayerSheetValue.Collapsed, state.currentValue)
    }

    @Test
    fun tapExpandsAndSwipeDownCollapses() {
        composeRule.onNodeWithText("Mini").performClick()
        composeRule.waitForIdle()
        assertEquals(PlayerSheetValue.Expanded, state.currentValue)
        composeRule.onNodeWithText("Mini").assertDoesNotExist()

        composeRule.onNodeWithText("Full").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertEquals(PlayerSheetValue.Collapsed, state.currentValue)
        composeRule.onNodeWithText("Full").assertDoesNotExist()
    }

    @Test
    fun swipeUpOnTheMiniPlayerExpands() {
        composeRule.onNodeWithText("Mini").performTouchInput { swipeUp(startY = centerY, endY = centerY - 2000f) }
        composeRule.waitForIdle()
        assertEquals(PlayerSheetValue.Expanded, state.currentValue)
    }

    @Test
    fun backCollapsesWhenExpanded() {
        composeRule.onNodeWithText("Mini").performClick()
        composeRule.waitForIdle()

        Espresso.pressBack()
        composeRule.waitForIdle()

        assertEquals(PlayerSheetValue.Collapsed, state.currentValue)
    }
}
