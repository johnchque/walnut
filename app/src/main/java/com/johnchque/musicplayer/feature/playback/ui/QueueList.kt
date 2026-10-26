package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.formatDuration
import com.johnchque.musicplayer.feature.playback.data.PlayQueue
import com.johnchque.musicplayer.feature.playback.data.QueueEntry

/**
 * The play queue in play order, with the playing song highlighted. Tapping a song plays it;
 * dragging a song by its handle moves it, and what plays next follows the new order.
 *
 * While a drag is in progress the list shows its own copy of the queue, reordered as the song
 * passes its neighbors; the move is sent to the player once, when the song is dropped, and the
 * copy is dropped once the player's queue matches. The dragged row follows the finger in the draw
 * phase; the others slide out of its way (`animateItem`). Near the list's edges it scrolls.
 */
@Composable
fun QueueList(
    queue: PlayQueue,
    onPlay: (index: Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val drag = remember(listState) { QueueDrag(listState) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    val currentKey = queue.entries.getOrNull(queue.currentIndex)?.key

    // The player's queue caught up with a drop (or changed meanwhile): show it again.
    LaunchedEffect(queue.entries) {
        if (drag.draggingKey == null) drag.rows = null
    }

    val rows = drag.rows ?: queue.entries
    val edgePx = with(LocalDensity.current) { AutoScrollEdge.toPx() }
    val speedPx = with(LocalDensity.current) { AutoScrollSpeed.toPx() }
    LaunchedEffect(drag.draggingKey) {
        if (drag.draggingKey == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val delta = drag.autoScrollDelta(edgePx, speedPx)
            if (delta != 0f) drag.onScrolled(listState.scrollBy(delta))
        }
    }

    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
        itemsIndexed(rows, key = { _, entry -> entry.key }, contentType = { _, _ -> "queueEntry" }) { index, entry ->
            val dragging = entry.key == drag.draggingKey
            val moveUp = stringResource(R.string.queue_move_up)
            val moveDown = stringResource(R.string.queue_move_down)
            QueueRow(
                entry = entry,
                isCurrent = entry.key == currentKey,
                isDragging = dragging,
                onClick = { onPlay(index) },
                modifier = Modifier
                    .then(
                        if (dragging) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer { translationY = drag.offset }
                        } else {
                            Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                        },
                    )
                    .semantics {
                        customActions = listOfNotNull(
                            CustomAccessibilityAction(moveUp) { onMove(index, index - 1); true }.takeIf { index > 0 },
                            CustomAccessibilityAction(moveDown) { onMove(index, index + 1); true }.takeIf { index < rows.lastIndex },
                        )
                    },
                handleModifier = Modifier.pointerInput(entry.key) {
                    detectDragGestures(
                        onDragStart = { drag.start(entry.key, rows) },
                        onDragEnd = { drag.end(onMove) },
                        onDragCancel = { drag.end(onMove) },
                    ) { change, amount ->
                        change.consume()
                        drag.dragBy(amount.y)
                    }
                },
            )
        }
    }
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    isCurrent: Boolean,
    isDragging: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** For the drag handle: where the drag gesture goes. */
    handleModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    ListItem(
        modifier = modifier
            .then(if (isDragging) Modifier.shadow(8.dp, RectangleShape) else Modifier)
            .clickable(onClick = onClick),
        headlineContent = {
            Text(
                entry.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.SemiBold else null,
            )
        },
        supportingContent = {
            val artist = entry.artist ?: stringResource(R.string.unknown_artist)
            Text("$artist · ${formatDuration(entry.durationMs)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = {
            // A finger-sized grab area; dragging starts here right away, while the rest of the
            // row still scrolls the list and taps play the song.
            Box(handleModifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_drag_handle), stringResource(R.string.queue_reorder))
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = when {
                isDragging -> colors.surfaceContainerHighest
                isCurrent -> colors.secondaryContainer
                else -> Color.Transparent
            },
        ),
    )
}

/**
 * One drag in the queue. [rows] is the list's own copy of the queue while a drag is in progress
 * (and until the player's queue catches up after the drop). [offset] is how far the dragged row
 * is drawn from where the list lays it out, so it stays under the finger as rows swap.
 */
private class QueueDrag(private val listState: LazyListState, private val onSwap: () -> Unit) {
    var rows by mutableStateOf<List<QueueEntry>?>(null)
    var draggingKey by mutableStateOf<String?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    private var fromIndex = -1
    private var toIndex = -1

    fun start(key: String, current: List<QueueEntry>) {
        val index = current.indexOfFirst { it.key == key }
        if (index < 0) return
        rows = current.toMutableStateList()
        draggingKey = key
        offset = 0f
        fromIndex = index
        toIndex = index
    }

    fun dragBy(dy: Float) {
        if (draggingKey == null) return
        offset += dy
        swapIfPastNeighbor()
    }

    /** The list scrolled under the dragged row by [consumed] px; keep the row under the finger. */
    fun onScrolled(consumed: Float) {
        offset += consumed
        swapIfPastNeighbor()
    }

    fun end(onMove: (from: Int, to: Int) -> Unit) {
        if (draggingKey == null) return
        if (fromIndex != toIndex) onMove(fromIndex, toIndex) else rows = null
        draggingKey = null
        offset = 0f
    }

    /** How far to scroll this frame: towards an edge the dragged row is close to, else 0. */
    fun autoScrollDelta(edgePx: Float, speedPx: Float): Float {
        val info = draggedInfo() ?: return 0f
        val layout = listState.layoutInfo
        val top = info.offset + offset
        val bottom = top + info.size
        return when {
            top < layout.viewportStartOffset + edgePx && listState.canScrollBackward -> -speedPx
            bottom > layout.viewportEndOffset - edgePx && listState.canScrollForward -> speedPx
            else -> 0f
        }
    }

    private fun draggedInfo(): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingKey }

    /** Swaps the dragged row with the neighbor whose middle it has crossed, if any. */
    private fun swapIfPastNeighbor() {
        val list = rows as? MutableList<QueueEntry> ?: return
        val info = draggedInfo() ?: return
        val center = info.offset + offset + info.size / 2
        val visible = listState.layoutInfo.visibleItemsInfo
        val next = visible.firstOrNull { it.index == toIndex + 1 }
        val previous = visible.firstOrNull { it.index == toIndex - 1 }
        val target = when {
            next != null && center > next.offset + next.size / 2 -> next
            previous != null && center < previous.offset + previous.size / 2 -> previous
            else -> return
        }
        // Moving the list's first visible row would make the list follow it and jump; pin the
        // scroll position first.
        if (toIndex == listState.firstVisibleItemIndex || target.index == listState.firstVisibleItemIndex) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        list.add(target.index, list.removeAt(toIndex))
        // The dragged row will be laid out where the neighbor was; shift it back by as much.
        offset += if (target.index > toIndex) -target.size else target.size
        toIndex = target.index
        onSwap()
    }
}

private val AutoScrollEdge = 56.dp
private val AutoScrollSpeed = 8.dp
