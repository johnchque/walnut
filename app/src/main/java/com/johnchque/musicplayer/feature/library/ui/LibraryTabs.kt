package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor

/**
 * The library's header: one title per page, side by side ("Artists  Songs"). The current page's
 * title always sits at the left edge: on Songs the row has slid left so "Songs" is where
 * "Artists" was, with "Artists" off-screen. While swiping, the slide and the opacity (current title
 * opaque, others dimmed) follow the finger. The pager position is read only while drawing, so
 * swiping doesn't recompose the header. Tapping a title scrolls to its page.
 */
@Composable
fun LibraryTabs(titles: List<String>, pagerState: PagerState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    // Each title's x within the row, measured at layout; the row slides by the distance between them.
    val titleStarts = remember(titles.size) { mutableStateListOf(*Array(titles.size) { 0f }) }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                // Clear of a side navigation bar or cutout in landscape; the surface stays full width.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                // Titles that slid off to the side are hidden at the inset edge, not drawn into it.
                .clipToBounds()
                .height(64.dp)
                .padding(horizontal = 4.dp)
                // Lay titles out at their natural width even if they don't all fit; the extra slides off-screen.
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -slideOffset(pagerState, titleStarts) }
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            titles.forEachIndexed { index, title ->
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .onPlaced { titleStarts[index] = it.positionInParent().x }
                        .selectable(
                            selected = pagerState.currentPage == index,
                            role = Role.Tab,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = tabAlpha(pagerState, index) },
                    )
                }
            }
        }
    }
}

/** How far the row has slid: the current title's x, interpolated between titles mid-swipe. */
private fun slideOffset(pagerState: PagerState, titleStarts: List<Float>): Float {
    if (titleStarts.isEmpty()) return 0f
    val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, titleStarts.lastIndex.toFloat())
    val from = floor(position).toInt()
    val to = (from + 1).coerceAtMost(titleStarts.lastIndex)
    val first = titleStarts.first()
    return lerp(titleStarts[from], titleStarts[to], position - from) - first
}

/** 1 for the current page, fading to [DimmedAlpha] one page away. */
private fun tabAlpha(pagerState: PagerState, index: Int): Float {
    val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val closeness = (1f - abs(position - index)).coerceIn(0f, 1f)
    return DimmedAlpha + (1f - DimmedAlpha) * closeness
}

private const val DimmedAlpha = 0.4f
