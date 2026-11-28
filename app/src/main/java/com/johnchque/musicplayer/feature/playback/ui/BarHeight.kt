package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/**
 * Height of a bar that shows two lines of text in [first] and [second] style (the mini-player,
 * the queue header): 64 dp, or taller when the user's font size needs it. The bottom sheets use
 * it as their peek height, so it's worked out up front instead of measured.
 *
 * Converting the styles' line heights to dp goes through the same (nonlinear, Android 14+) font
 * scaling that draws the text, so the bar grows exactly as much as the text does.
 */
@Composable
internal fun twoLineBarHeight(first: TextStyle, second: TextStyle): Dp {
    val textHeight = with(LocalDensity.current) { first.lineHeight.toDp() + second.lineHeight.toDp() }
    return max(MinBarHeight, textHeight + BarVerticalPadding * 2)
}

private val MinBarHeight = 64.dp

/** Space above and below the two lines once the text outgrows [MinBarHeight]. */
private val BarVerticalPadding = 8.dp
