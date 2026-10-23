package com.johnchque.musicplayer.feature.playback.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class PlayerSheetValue { Collapsed, Expanded }

typealias PlayerSheetState = AnchoredDraggableState<PlayerSheetValue>

/** Survives configuration changes and process death. */
@Composable
fun rememberPlayerSheetState(): PlayerSheetState =
    rememberSaveable(saver = AnchoredDraggableState.Saver()) { AnchoredDraggableState(PlayerSheetValue.Collapsed) }

/**
 * A full-height panel that rests with only its top [collapsedHeight] (plus the navigation bar)
 * visible. Drag it, or call [PlayerSheetState.animateTo], to move between the two positions.
 * [collapsedContent] fades out and [expandedContent] fades in as it opens. [expandedContent] is
 * only composed while the sheet is at least partly open, so it costs nothing while collapsed.
 *
 * Offsets are read in the layout and draw phases only, so dragging doesn't recompose.
 */
@Composable
fun PlayerSheet(
    state: PlayerSheetState,
    collapsedHeight: Dp,
    collapsedContent: @Composable () -> Unit,
    expandedContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val fullHeightPx = constraints.maxHeight.toFloat()
        val peekPx = with(density) { collapsedHeight.toPx() } + WindowInsets.navigationBars.getBottom(density)
        val collapsedOffsetPx = (fullHeightPx - peekPx).coerceAtLeast(0f)

        LaunchedEffect(state, collapsedOffsetPx) {
            state.updateAnchors(
                DraggableAnchors {
                    PlayerSheetValue.Collapsed at collapsedOffsetPx
                    PlayerSheetValue.Expanded at 0f
                },
            )
        }

        // Before anchors exist, offset is NaN; treat that as resting at the target position.
        fun currentOffset(): Float = state.offset.takeUnless { it.isNaN() }
            ?: if (state.currentValue == PlayerSheetValue.Expanded) 0f else collapsedOffsetPx

        fun openFraction(): Float =
            if (collapsedOffsetPx == 0f) 1f else (1f - currentOffset() / collapsedOffsetPx).coerceIn(0f, 1f)

        // Keyed on the collapsed offset: it changes when insets arrive or the window resizes.
        val showExpanded by remember(collapsedOffsetPx) { derivedStateOf { openFraction() > 0f } }
        val showCollapsed by remember(collapsedOffsetPx) { derivedStateOf { openFraction() < 1f } }

        var backProgress by remember { mutableFloatStateOf(0f) }
        PredictiveBackHandler(enabled = state.targetValue == PlayerSheetValue.Expanded) { backEvents ->
            try {
                backEvents.collect { backProgress = it.progress }
                state.animateTo(PlayerSheetValue.Collapsed)
            } finally {
                backProgress = 0f
            }
        }

        Surface(
            modifier = Modifier
                .offset { IntOffset(0, currentOffset().roundToInt()) }
                .graphicsLayer {
                    // Predictive back preview: shrink slightly toward the bottom as the gesture progresses.
                    val scale = 1f - BACK_SCALE_DELTA * backProgress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    shape = RoundedCornerShape(CORNER_RADIUS * backProgress)
                    clip = backProgress > 0f
                }
                .fillMaxSize()
                .anchoredDraggable(
                    state = state,
                    orientation = Orientation.Vertical,
                    flingBehavior = AnchoredDraggableDefaults.flingBehavior(state),
                ),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Box {
                if (showExpanded) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = expandedAlpha(openFraction()) }) {
                        expandedContent()
                    }
                }
                if (showCollapsed) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(collapsedHeight)
                            .align(Alignment.TopStart)
                            .graphicsLayer { alpha = collapsedAlpha(openFraction()) },
                    ) {
                        collapsedContent()
                    }
                }
            }
        }
    }
}

// The mini-player is gone by a quarter of the way open; the full player fades in after that,
// so the two never overlap at full strength.
private fun collapsedAlpha(fraction: Float) = (1f - fraction * 4f).coerceIn(0f, 1f)

private fun expandedAlpha(fraction: Float) = ((fraction - 0.25f) / 0.75f).coerceIn(0f, 1f)

private const val BACK_SCALE_DELTA = 0.1f
private val CORNER_RADIUS = 28.dp
