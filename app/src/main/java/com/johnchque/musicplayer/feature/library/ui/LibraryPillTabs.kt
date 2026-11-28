package com.johnchque.musicplayer.feature.library.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.floor
import kotlinx.coroutines.launch

/**
 * The library's header: a fixed [title], and under it one text tab per page ("Artists", "Songs")
 * with a filled pill behind the selected one, in the style of Gramophone's library tabs. The pill
 * slides with the finger while swiping between pages; tapping a tab scrolls to its page.
 *
 * The pill is drawn behind the tabs from the pager position, read only while drawing, so swiping
 * doesn't recompose the header; the tab text colours change only when the page does.
 */
@Composable
fun LibraryPillTabs(title: String, labels: List<String>, pagerState: PagerState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val pillColor = MaterialTheme.colorScheme.secondaryContainer
    // Each tab's bounds within the row, measured at layout; the pill moves between them.
    val tabBounds = remember(labels.size) { mutableStateListOf(*Array(labels.size) { Rect.Zero }) }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .statusBarsPadding()
                // Clear of a side navigation bar or cutout in landscape; the surface stays full width.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(top = 20.dp, bottom = 4.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = TitleInset).semantics { heading() },
            )
            Row(
                Modifier
                    .padding(start = RowInset, end = RowInset, top = 12.dp)
                    .drawBehind {
                        val pill = pillBounds(pagerState, tabBounds) ?: return@drawBehind
                        val inset = PillVerticalInset.toPx()
                        val height = pill.height - 2 * inset
                        drawRoundRect(
                            color = pillColor,
                            topLeft = Offset(pill.left, pill.top + inset),
                            size = Size(pill.width, height),
                            cornerRadius = CornerRadius(height / 2f),
                        )
                    }
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                labels.forEachIndexed { index, label ->
                    val selected = pagerState.currentPage == index
                    Box(
                        Modifier
                            .onPlaced { tabBounds[index] = it.boundsInParent() }
                            // A 48 dp touch target; the pill is drawn a little shorter inside it.
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            )
                            .padding(horizontal = TabTextPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Where the pill is: the current tab's bounds, moving towards the next one mid-swipe. */
private fun pillBounds(pagerState: PagerState, tabBounds: List<Rect>): Rect? {
    if (tabBounds.isEmpty() || tabBounds.any { it.width == 0f }) return null
    val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, tabBounds.lastIndex.toFloat())
    val from = floor(position).toInt()
    val to = (from + 1).coerceAtMost(tabBounds.lastIndex)
    val fraction = position - from
    val a = tabBounds[from]
    val b = tabBounds[to]
    return Rect(lerp(a.left, b.left, fraction), a.top, lerp(a.right, b.right, fraction), a.bottom)
}

/** The title's side margin; the first tab's text lines up with it. */
private val TitleInset = 16.dp
private val TabTextPadding = 12.dp
private val RowInset = TitleInset - TabTextPadding

/** The pill is 40 dp tall inside the 48 dp touch target. */
private val PillVerticalInset = 4.dp
