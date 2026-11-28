// The only opt-in to experimental APIs in the app (decided 2026-10-24): Material 3's
// BottomSheetScaffold and SheetState are @ExperimentalMaterial3Api. Keep their use inside this
// file so a Material update only needs fixing here. Used twice: the player sheet, and the queue
// sheet inside Now Playing.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.johnchque.musicplayer.feature.playback.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import kotlin.math.min
import kotlinx.coroutines.launch

/**
 * The app's main layout: [content] (the library) with a Material bottom sheet for the player.
 * Collapsed, the sheet shows [collapsedContent] (the mini-player) above the navigation bar; it has
 * no drag handle, so the mini-player itself is what you drag or tap. Expanded, it shows
 * [expandedContent] (Now Playing) up to just below the status bar. Dragging cross-fades the two. [expandedContent] is only composed while the sheet is at
 * least partly open, so it costs nothing while collapsed.
 *
 * With [showPlayer] false the sheet is out of view and can't be dragged.
 * [content] receives the padding that keeps it clear of the collapsed sheet.
 */
@Composable
fun PlayerSheetScaffold(
    showPlayer: Boolean,
    collapsedHeight: Dp,
    collapsedContent: @Composable (expand: () -> Unit) -> Unit,
    expandedContent: @Composable (collapse: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()
    val expand: () -> Unit = { scope.launch { sheetState.expand() } }
    val collapse: () -> Unit = { scope.launch { sheetState.partialExpand() } }
    val backProgress = remember { Animatable(0f) }

    val density = LocalDensity.current
    val navigationBarPx = WindowInsets.navigationBars.getBottom(density)
    val statusBarPx = WindowInsets.statusBars.getTop(density)
    val peekPx = with(density) { collapsedHeight.roundToPx() } + navigationBarPx
    val peekHeight = if (showPlayer) with(density) { peekPx.toDp() } else 0.dp

    val sheetOpen = showPlayer && sheetState.targetValue == SheetValue.Expanded
    // [content] gets its own back dispatcher, switched off while the sheet is open, so back
    // closes the sheet first instead of reaching e.g. the navigation back stack underneath.
    val contentBackDispatcher = rememberNavigationEventDispatcherOwner(enabled = !sheetOpen)

    // Don't reopen expanded the next time something plays.
    LaunchedEffect(showPlayer) {
        if (!showPlayer && sheetState.currentValue == SheetValue.Expanded) sheetState.partialExpand()
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val layoutHeightPx = constraints.maxHeight
        // Open, the sheet stops below the status bar, like Material's full-height sheets.
        val sheetBodyHeight = with(density) { (layoutHeightPx - statusBarPx).coerceAtLeast(0).toDp() }
        val expandedOffsetPx = statusBarPx.toFloat()
        val collapsedOffsetPx = (layoutHeightPx - peekPx).toFloat()

        // 0 = collapsed, 1 = expanded. Read in the draw phase so dragging doesn't recompose.
        fun openFraction(): Float {
            val offset = runCatching { sheetState.requireOffset() }.getOrNull() ?: return 0f
            val range = collapsedOffsetPx - expandedOffsetPx
            return if (range <= 0f) 1f else ((collapsedOffsetPx - offset) / range).coerceIn(0f, 1f)
        }
        val showExpanded by remember(collapsedOffsetPx, expandedOffsetPx) { derivedStateOf { openFraction() > 0f } }
        val showCollapsed by remember(collapsedOffsetPx, expandedOffsetPx) { derivedStateOf { openFraction() < 1f } }
        val expanded = showPlayer && sheetState.currentValue == SheetValue.Expanded

        BottomSheetScaffold(
            scaffoldState = scaffoldState,
            sheetPeekHeight = peekHeight,
            sheetSwipeEnabled = showPlayer,
            // A full-screen player spans the width; Material's default caps sheets at 640 dp.
            sheetMaxWidth = Dp.Unspecified,
            // No handle: the mini-player is the part you grab.
            sheetDragHandle = null,
            // Square corners, so the mini-player sits flush like a bottom bar.
            sheetShape = RectangleShape,
            // The sheet's colour and shadow are drawn below, inside the layer that shrinks during a
            // back gesture, so what's behind the sheet shows around it rather than a frame of
            // the sheet's own colour. At rest it looks exactly as Material's defaults.
            sheetContainerColor = Color.Transparent,
            sheetContentColor = MaterialTheme.colorScheme.onSurface,
            sheetShadowElevation = 0.dp,
            sheetContent = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(sheetBodyHeight)
                        .predictiveBackSheet { backProgress.value }
                        .shadow(BottomSheetDefaults.Elevation, RectangleShape)
                        .background(BottomSheetDefaults.ContainerColor),
                ) {
                    Box(Modifier.fillMaxSize().predictiveBackContent { backProgress.value }) {
                        if (showExpanded) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = expandedAlpha(openFraction()) }) {
                                expandedContent(collapse)
                            }
                        }
                        if (showCollapsed) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(collapsedHeight)
                                    .graphicsLayer { alpha = collapsedAlpha(openFraction()) },
                            ) {
                                collapsedContent(expand)
                            }
                        }
                    }
                }
            },
        ) {
            // Hidden from accessibility services while covered by the expanded player.
            Box(if (expanded) Modifier.clearAndSetSemantics {} else Modifier) {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides contentBackDispatcher) {
                    content(PaddingValues(bottom = peekHeight))
                }
            }
        }
    }

    // Back closes the sheet, with a predictive preview. [content]'s own back handling is off
    // meanwhile (see above).
    SheetPredictiveBackHandler(enabled = sheetOpen, progress = backProgress, onBack = collapse)
}

// The mini-player is gone by a quarter of the way open; the full player fades in after that,
// so the two never overlap at full strength.
private fun collapsedAlpha(fraction: Float) = (1f - fraction * 4f).coerceIn(0f, 1f)

private fun expandedAlpha(fraction: Float) = ((fraction - 0.25f) / 0.75f).coerceIn(0f, 1f)

/**
 * Now Playing's queue: a sheet whose [header] (height [headerHeight], above the navigation bar)
 * peeks at the bottom of [content], like the mini-player does for the library. Dragging or
 * tapping the header opens it over Now Playing; dragging down or back closes it. [queue] is only
 * composed while the sheet is at least partly open, and gets told when it starts to show so it
 * can scroll to the playing song.
 */
@Composable
fun QueueSheetScaffold(
    headerHeight: Dp,
    header: @Composable (expanded: Boolean, toggle: () -> Unit) -> Unit,
    queue: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()
    val expanded = sheetState.targetValue == SheetValue.Expanded
    val toggle: () -> Unit = {
        scope.launch { if (sheetState.currentValue == SheetValue.Expanded) sheetState.partialExpand() else sheetState.expand() }
    }
    val backProgress = remember { Animatable(0f) }

    val density = LocalDensity.current
    val navigationBarPx = WindowInsets.navigationBars.getBottom(density)
    val peekPx = with(density) { headerHeight.roundToPx() } + navigationBarPx
    val peekHeight = with(density) { peekPx.toDp() }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val layoutHeightPx = constraints.maxHeight
        val collapsedOffsetPx = (layoutHeightPx - peekPx).toFloat()
        // Composed from the first pixel of opening; nothing to build while it only peeks.
        val showQueue by remember(collapsedOffsetPx) {
            derivedStateOf {
                val offset = runCatching { sheetState.requireOffset() }.getOrNull() ?: collapsedOffsetPx
                offset < collapsedOffsetPx - 1f
            }
        }
        BottomSheetScaffold(
            scaffoldState = scaffoldState,
            sheetPeekHeight = peekHeight,
            sheetMaxWidth = Dp.Unspecified,
            sheetDragHandle = null,
            sheetShape = RectangleShape,
            // Colour and shadow drawn inside the shrinking layer below, as for the player sheet.
            sheetContainerColor = Color.Transparent,
            sheetContentColor = MaterialTheme.colorScheme.onSurface,
            sheetShadowElevation = 0.dp,
            // Now Playing keeps the player sheet's own background.
            containerColor = Color.Transparent,
            sheetContent = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(with(density) { layoutHeightPx.toDp() })
                        .predictiveBackSheet { backProgress.value }
                        .shadow(BottomSheetDefaults.Elevation, RectangleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Column(Modifier.fillMaxSize().predictiveBackContent { backProgress.value }) {
                        Box(Modifier.fillMaxWidth().height(headerHeight)) { header(expanded, toggle) }
                        if (showQueue) Box(Modifier.fillMaxWidth().weight(1f)) { queue() }
                    }
                }
            },
        ) {
            content(PaddingValues(bottom = peekHeight))
        }
    }

    // Composed inside the player sheet, so registered after its back handler: this one goes first.
    SheetPredictiveBackHandler(enabled = expanded, progress = backProgress) {
        scope.launch { sheetState.partialExpand() }
    }
}

/**
 * Back closes a sheet, previewed as Material's own sheets do (`ModalBottomSheet`): while the back
 * gesture is in progress the sheet shrinks a little towards its bottom edge ([predictiveBackSheet]),
 * releasing closes it ([onBack]) and cancelling springs it back. [progress] is the gesture's
 * progress through Material's predictive back easing, 0..1.
 *
 * A back button or key press (3-button navigation, a hardware key) isn't previewed: it can arrive
 * as back events too, but marked [BackEventCompat.EDGE_NONE] ("not triggered by an edge swipe"),
 * and those just close the sheet without shrinking it first.
 */
@Composable
private fun SheetPredictiveBackHandler(
    enabled: Boolean,
    progress: Animatable<Float, AnimationVector1D>,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { event ->
                if (event.swipeEdge != BackEventCompat.EDGE_NONE) {
                    progress.snapTo(PredictiveBackEasing.transform(event.progress))
                }
            }
            currentOnBack()
        } finally {
            // Completed or cancelled, the sheet goes back to full size (as it closes, if completed).
            scope.launch { progress.animateTo(0f) }
        }
    }
}

/**
 * The sheet's part of the predictive back preview: up to [SheetBackShrinkX] narrower and
 * [SheetBackShrinkY] shorter at full progress, about its bottom centre (Material's values).
 */
private fun Modifier.predictiveBackSheet(progress: () -> Float) = graphicsLayer {
    val p = progress()
    if (p > 0f && size.width > 0f && size.height > 0f) {
        scaleX = sheetBackScaleX(p)
        scaleY = sheetBackScaleY(p)
        transformOrigin = TransformOrigin(0.5f, 1f)
    }
}

/** The content's part: undoes the sheet's extra vertical squash, so the content keeps its proportions. */
private fun Modifier.predictiveBackContent(progress: () -> Float) = graphicsLayer {
    val p = progress()
    if (p > 0f && size.width > 0f && size.height > 0f) {
        scaleY = sheetBackScaleX(p) / sheetBackScaleY(p)
        transformOrigin = TransformOrigin(0.5f, 0f)
    }
}

private fun GraphicsLayerScope.sheetBackScaleX(p: Float) = 1f - min(SheetBackShrinkX.toPx(), size.width) * p / size.width

private fun GraphicsLayerScope.sheetBackScaleY(p: Float) = 1f - min(SheetBackShrinkY.toPx(), size.height) * p / size.height

private val SheetBackShrinkX = 48.dp
private val SheetBackShrinkY = 24.dp

/** Material's easing for predictive back progress. */
private val PredictiveBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
