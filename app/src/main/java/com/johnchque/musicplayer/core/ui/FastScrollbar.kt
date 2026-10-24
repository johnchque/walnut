package com.johnchque.musicplayer.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * A draggable scroll handle for a long [LazyColumn][androidx.compose.foundation.lazy.LazyColumn],
 * drawn along the end edge of whatever area [modifier] gives it (align it over the list, padded
 * like the list's content). It appears while the list scrolls and fades out shortly after.
 * Dragging the handle jumps through the list in proportion (halfway down the track = halfway
 * through the list).
 *
 * Positions come from the list's stable `scrollIndicatorState` and are read only while laying out
 * and drawing, so scrolling doesn't recompose anything. Lists shorter than a few screens get no
 * handle. The handle claims its area from the system back gesture, which shares the screen edge.
 * Hidden from accessibility services, which scroll lists their own way.
 */
@Composable
fun FastScrollbar(
    listState: LazyListState,
    itemCount: Int,
    modifier: Modifier = Modifier,
) {
    val indicator = listState.scrollIndicatorState ?: return
    val isLongEnough by remember(indicator) {
        derivedStateOf { indicator.viewportSize > 0 && indicator.contentSize > indicator.viewportSize * MinScreensOfContent }
    }
    if (!isLongEnough || itemCount == 0) return

    val density = LocalDensity.current
    val thumbHeightPx = with(density) { ThumbTouchHeight.toPx() }
    var trackHeightPx by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    // Where the finger has put the thumb (0 = top, 1 = bottom) while dragging; the list follows it.
    var dragFraction by remember { mutableFloatStateOf(0f) }

    fun listFraction(): Float {
        val scrollRange = indicator.contentSize - indicator.viewportSize
        return if (scrollRange <= 0) 0f else (indicator.scrollOffset.toFloat() / scrollRange).coerceIn(0f, 1f)
    }

    fun thumbFraction() = if (dragging) dragFraction else listFraction()

    // Shown while the list scrolls or the handle is held; hidden a moment after both stop.
    var visible by remember { mutableStateOf(false) }
    val scrolling = listState.isScrollInProgress
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            visible = true
        } else {
            delay(HideDelayMillis)
            visible = false
        }
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(FadeMillis), label = "scrollbar")

    val colors = MaterialTheme.colorScheme

    Box(
        modifier
            .fillMaxHeight()
            .width(ThumbTouchWidth)
            .onSizeChanged { trackHeightPx = it.height }
            .clearAndSetSemantics {},
    ) {
        val thumbTop = { (thumbFraction() * (trackHeightPx - thumbHeightPx)).coerceAtLeast(0f) }

        // The handle: a thin bar inside a finger-sized touch area.
        Box(
            Modifier
                .offset { IntOffset(0, thumbTop().roundToInt()) }
                .size(ThumbTouchWidth, ThumbTouchHeight)
                .graphicsLayer { this.alpha = alpha }
                // Only grabbable while shown; otherwise touches here scroll the list as usual.
                .then(
                    if (visible) {
                        Modifier
                            .systemGestureExclusion()
                            .pointerInput(itemCount) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        dragFraction = listFraction()
                                        dragging = true
                                    },
                                    onDragEnd = { dragging = false },
                                    onDragCancel = { dragging = false },
                                ) { change, dragAmount ->
                                    change.consume()
                                    val range = trackHeightPx - thumbHeightPx
                                    if (range <= 0f) return@detectVerticalDragGestures
                                    dragFraction = (dragFraction + dragAmount / range).coerceIn(0f, 1f)
                                    scrollToFraction(listState, itemCount, dragFraction)
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(if (dragging) ThumbDraggingWidth else ThumbWidth, ThumbHeight)
                    .background(if (dragging) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.6f), CircleShape),
            )
        }

    }
}

/**
 * Scrolls so [fraction] of the list is above the viewport. Rows are close to the same height in
 * these lists, so the item and offset are worked out from the list's (estimated) content size.
 * `requestScrollToItem` jumps on the next frame without animating through what's in between.
 */
private fun scrollToFraction(listState: LazyListState, itemCount: Int, fraction: Float) {
    // The content size is an estimate, so the very bottom of the track always means the very end
    // (asking for the last item at the top makes the list stop at its end).
    if (fraction >= 1f) {
        listState.requestScrollToItem(itemCount - 1)
        return
    }
    val indicator = listState.scrollIndicatorState ?: return
    val targetPx = fraction * (indicator.contentSize - indicator.viewportSize).coerceAtLeast(0)
    val itemPx = indicator.contentSize.toFloat() / itemCount
    if (itemPx <= 0f) return
    val index = (targetPx / itemPx).toInt().coerceIn(0, itemCount - 1)
    listState.requestScrollToItem(index, (targetPx - index * itemPx).roundToInt())
}

/** Below this many screens of content the list is quick enough to scroll by hand. */
private const val MinScreensOfContent = 3
private const val HideDelayMillis = 1_500L
private const val FadeMillis = 150

private val ThumbWidth = 4.dp
private val ThumbDraggingWidth = 6.dp
private val ThumbHeight = 48.dp
/** The handle is thin, but the area that grabs it is finger-sized. */
private val ThumbTouchWidth = 48.dp
private val ThumbTouchHeight = 64.dp
