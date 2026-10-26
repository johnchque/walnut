package com.johnchque.musicplayer.feature.playback.ui

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.AlbumArt
import com.johnchque.musicplayer.core.ui.formatDuration
import com.johnchque.musicplayer.feature.playback.data.NowPlaying
import com.johnchque.musicplayer.feature.playback.data.PlayQueue
import com.johnchque.musicplayer.feature.playback.data.RepeatMode

/** Now Playing, with the play queue in a sheet that peeks at the bottom. */
@Composable
fun NowPlayingRoute(viewModel: PlayerViewModel, onCollapse: () -> Unit) {
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val queueListState = rememberLazyListState()
    QueueSheetScaffold(
        headerHeight = QueueHeaderHeight,
        header = { expanded, toggle -> QueueHeader(queue, expanded, toggle) },
        queue = {
            // Opens at the playing song, with the one before it in view for context.
            LaunchedEffect(Unit) { queueListState.scrollToItem((queue.currentIndex - 1).coerceAtLeast(0)) }
            QueueList(
                queue = queue,
                onPlay = viewModel::onPlayQueueItem,
                onMove = viewModel::onMoveQueueItem,
                listState = queueListState,
                contentPadding = WindowInsets.navigationBars.asPaddingValues(),
            )
        },
    ) { padding ->
        NowPlayingScreen(
            nowPlaying = nowPlaying,
            onCollapse = onCollapse,
            onPlayPause = viewModel::onPlayPause,
            onNext = viewModel::onNext,
            onPrevious = viewModel::onPrevious,
            onSeek = viewModel::onSeek,
            onToggleShuffle = viewModel::onToggleShuffle,
            onCycleRepeat = viewModel::onCycleRepeat,
            modifier = Modifier.padding(padding),
            insetBottom = false,
        )
    }
}

/**
 * The queue sheet's top bar: what plays next and where the playing song is in the queue. Tapping
 * it opens or closes the queue (dragging it works too).
 */
@Composable
private fun QueueHeader(queue: PlayQueue, expanded: Boolean, toggle: () -> Unit) {
    val next = queue.entries.getOrNull(queue.currentIndex + 1)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                onClickLabel = stringResource(if (expanded) R.string.queue_close else R.string.queue_open),
                onClick = toggle,
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(R.drawable.ic_queue_music), contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.queue_title), style = MaterialTheme.typography.titleSmall)
            Text(
                if (next != null) stringResource(R.string.queue_up_next, next.title) else stringResource(R.string.queue_last_song),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (queue.currentIndex >= 0) {
            Text(
                stringResource(R.string.queue_position, queue.currentIndex + 1, queue.entries.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val QueueHeaderHeight = 64.dp

@Composable
fun NowPlayingScreen(
    nowPlaying: NowPlaying,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    clock: () -> Long = SystemClock::elapsedRealtime,
    insetBottom: Boolean = true,
) {
    // The sheet already sits below the status bar; keep clear of the sides, and of the navigation
    // bar unless something below (the queue sheet's header) already is.
    val insets = if (insetBottom) WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom else WindowInsetsSides.Horizontal
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(insets))
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCollapse) {
                Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.player_close))
            }
            Text(
                stringResource(R.string.now_playing_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        Spacer(Modifier.weight(1f))
        AlbumArt(
            artworkUri = nowPlaying.artworkUri,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f),
        )
        Spacer(Modifier.weight(1f))

        SongInfo(nowPlaying)
        Spacer(Modifier.height(16.dp))
        SongProgress(nowPlaying = nowPlaying, onSeek = onSeek, clock = clock)
        Controls(
            nowPlaying = nowPlaying,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SongInfo(nowPlaying: NowPlaying) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            nowPlaying.title.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            nowPlaying.artist ?: stringResource(R.string.unknown_artist),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        nowPlaying.album?.let { album ->
            Text(
                album,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Elapsed/remaining times and the seek bar, extrapolated from the player's last
 * [PositionSnapshot]. While playing, a frame loop advances the bar; only drawing reads the
 * per-frame position, so the bar glides without recomposing. The time labels recompose once
 * a second. A song change resets the bar in the same update as the title, and after a seek the
 * bar holds the chosen position until the player confirms it.
 */
@Composable
private fun SongProgress(nowPlaying: NowPlaying, onSeek: (Long) -> Unit, clock: () -> Long) {
    val snapshot by rememberUpdatedState(nowPlaying.position)
    val durationMs by rememberUpdatedState(nowPlaying.durationMs)
    var nowMs by remember { mutableLongStateOf(clock()) }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var heldFraction by remember { mutableStateOf<Float?>(null) }

    fun liveFraction(): Float {
        val duration = durationMs
        return if (duration > 0) snapshot.positionAt(nowMs, duration).toFloat() / duration else 0f
    }

    fun shownFraction(): Float = scrubFraction ?: heldFraction ?: liveFraction()

    fun shownPositionMs(): Long =
        (scrubFraction ?: heldFraction)?.let { (it * durationMs).toLong() } ?: snapshot.positionAt(nowMs, durationMs)

    LaunchedEffect(nowPlaying.position) {
        heldFraction = null // the player has reported again, so it knows about any seek
        nowMs = clock()
        if (nowPlaying.position.isAdvancing) {
            while (true) withFrameMillis { nowMs = clock() }
        }
    }

    // Recomposes only when the displayed second changes, not on every frame.
    val shownSeconds by remember { derivedStateOf { shownPositionMs() / 1000 } }
    val shownMs = shownSeconds * 1000
    val elapsedText = formatDuration(shownMs)

    Column(Modifier.fillMaxWidth()) {
        SeekBar(
            progress = { shownFraction() },
            onScrub = { scrubFraction = it },
            onScrubFinished = {
                val target = scrubFraction ?: return@SeekBar
                heldFraction = target
                scrubFraction = null
                onSeek((target * durationMs).toLong())
            },
            isScrubbing = scrubFraction != null,
            enabled = nowPlaying.durationMs > 0,
            accessibilityProgress = if (nowPlaying.durationMs > 0) shownMs.toFloat() / nowPlaying.durationMs else 0f,
            stateDescription = elapsedText,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(elapsedText, style = MaterialTheme.typography.labelMedium)
            Text(
                "-${formatDuration(nowPlaying.durationMs - shownMs)}",
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun Controls(
    nowPlaying: NowPlaying,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconToggleButton(checked = nowPlaying.shuffleEnabled, onCheckedChange = { onToggleShuffle() }) {
            Icon(
                painterResource(R.drawable.ic_shuffle),
                stringResource(R.string.player_shuffle),
                tint = activeTint(nowPlaying.shuffleEnabled),
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(painterResource(R.drawable.ic_skip_previous), stringResource(R.string.player_previous))
        }
        FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(72.dp)) {
            if (nowPlaying.isPlaying) {
                Icon(painterResource(R.drawable.ic_pause), stringResource(R.string.player_pause), Modifier.size(36.dp))
            } else {
                Icon(painterResource(R.drawable.ic_play), stringResource(R.string.player_play), Modifier.size(36.dp))
            }
        }
        IconButton(onClick = onNext, enabled = nowPlaying.hasNext) {
            Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.player_next))
        }
        val repeatState = stringResource(
            when (nowPlaying.repeatMode) {
                RepeatMode.Off -> R.string.player_repeat_off
                RepeatMode.All -> R.string.player_repeat_all
                RepeatMode.One -> R.string.player_repeat_one
            },
        )
        IconButton(onClick = onCycleRepeat, modifier = Modifier.semantics { stateDescription = repeatState }) {
            Icon(
                painterResource(if (nowPlaying.repeatMode == RepeatMode.One) R.drawable.ic_repeat_one else R.drawable.ic_repeat),
                stringResource(R.string.player_repeat),
                tint = activeTint(nowPlaying.repeatMode != RepeatMode.Off),
            )
        }
    }
}

@Composable
private fun activeTint(active: Boolean) =
    if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current.copy(alpha = 0.6f)
