package com.johnchque.musicplayer.feature.playback.ui

import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.AlbumArt
import com.johnchque.musicplayer.core.ui.formatDuration
import com.johnchque.musicplayer.feature.playback.data.NowPlaying
import com.johnchque.musicplayer.feature.playback.data.PlayQueue
import com.johnchque.musicplayer.feature.playback.data.RepeatMode
import kotlinx.coroutines.delay
import java.text.NumberFormat

/** Now Playing, with the play queue in a sheet that peeks at the bottom. */
@Composable
fun NowPlayingRoute(viewModel: PlayerViewModel, onCollapse: () -> Unit) {
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val queueListState = rememberLazyListState()
    QueueSheetScaffold(
        // 64 dp, taller with large font sizes so the header's two lines aren't cut off.
        headerHeight = twoLineBarHeight(MaterialTheme.typography.titleSmall, MaterialTheme.typography.bodySmall),
        header = { expanded, toggle -> QueueHeader(queue, expanded, toggle) },
        queue = {
            // Opens at the playing song, with the one before it in view for context.
            LaunchedEffect(Unit) { queueListState.scrollToItem((queue.currentIndex - 1).coerceAtLeast(0)) }
            QueueList(
                queue = queue,
                onPlay = viewModel::onPlayQueueItem,
                onMove = viewModel::onMoveQueueItem,
                listState = queueListState,
                // Clear of the navigation bar below and of side bars and cutouts in landscape.
                contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).asPaddingValues(),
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
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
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
    // The sheet already sits below the status bar. The art runs edge to edge; everything else keeps
    // clear of the sides, and of the navigation bar unless something below (the queue sheet's
    // header) already is.
    val insets = if (insetBottom) WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom else WindowInsetsSides.Horizontal
    Box(modifier.fillMaxSize()) {
        BlurredBackdrop(nowPlaying.artworkUri)
        NowPlayingContent(
            nowPlaying = nowPlaying,
            onCollapse = onCollapse,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeek = onSeek,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            clock = clock,
            insets = insets,
        )
    }
}

/**
 * The art, heavily blurred, filling the screen behind Now Playing, under a surface-colored scrim
 * so the theme's text colors stay readable over any cover.
 *
 * The art is mirrored top to bottom (not rotated), so the backdrop doesn't simply repeat the
 * hero art behind it.
 *
 * The blur runs on a small copy of the art that's then scaled up, so the GPU blurs a few thousand
 * pixels instead of the whole screen, and the decode is served from the hero art's cache entry.
 */
@Composable
private fun BlurredBackdrop(artworkUri: Uri?) {
    Box(Modifier.fillMaxSize().clipToBounds()) {
        AlbumArt(
            artworkUri = artworkUri,
            shape = RectangleShape,
            showPlaceholderIcon = false,
            modifier = Modifier.scaledToCover(mirrorVertically = true).size(BackdropArtSize).blur(BackdropBlurRadius),
        )
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = BackdropScrimAlpha)))
    }
}

/**
 * Lays the content out at its own size, then scales it about its center until it covers the
 * parent, optionally mirrored top to bottom.
 */
private fun Modifier.scaledToCover(mirrorVertically: Boolean = false) = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val scale = maxOf(width.toFloat() / placeable.width, height.toFloat() / placeable.height)
    layout(width, height) {
        placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
            scaleX = scale
            scaleY = if (mirrorVertically) -scale else scale
        }
    }
}

private val BackdropArtSize = 48.dp
private val BackdropBlurRadius = 6.dp
private const val BackdropScrimAlpha = 0.45f

@Composable
private fun NowPlayingContent(
    nowPlaying: NowPlaying,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    clock: () -> Long,
    insets: WindowInsetsSides,
) {
    // Spare height is split between the gap below the art and the gap below the controls (the
    // empty Spacer at the end), so the song info sits close under the art on tall screens too.
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.fillMaxWidth().weight(1f, fill = false).overlapNext(HeroOverlap)) {
            AlbumArt(
                artworkUri = nowPlaying.artworkUri,
                shape = RectangleShape,
                modifier = Modifier.squareUpToMaxHeight().fadeOutBottom(),
            )
            HeroTopBar(
                caption = nowPlaying.album?.let { stringResource(R.string.now_playing_from, it) }
                    ?: stringResource(R.string.now_playing_title),
                onCollapse = onCollapse,
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(insets))
                .padding(horizontal = PlayerGutter)
                .padding(top = 24.dp, bottom = 24.dp),
        ) {
            SongInfo(nowPlaying, onToggleShuffle = onToggleShuffle, onCycleRepeat = onCycleRepeat)
            Spacer(Modifier.height(32.dp))
            SongProgress(nowPlaying = nowPlaying, onSeek = onSeek, clock = clock)
            Spacer(Modifier.height(24.dp))
            Controls(
                nowPlaying = nowPlaying,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
            )
        }
        Spacer(Modifier)
    }
}

/**
 * Reports [overlap] less height than the content takes, so the next item in the column starts
 * over the content's bottom edge (here: the song info over the art's faded bottom).
 */
private fun Modifier.overlapNext(overlap: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - overlap.roundToPx()).coerceAtLeast(0)) { placeable.place(0, 0) }
}

private val HeroOverlap = 48.dp

/** The side margin of everything under the cover. */
private val PlayerGutter = 30.dp

/**
 * A drag handle with a caption under it ("Playing from <album>"), centred over the top of the art
 * on a scrim so they read over any cover. Dragging the sheet down closes the player, and so does
 * tapping here. The handle has Material's bottom-sheet handle size (32 x 4 dp).
 */
@Composable
private fun HeroTopBar(caption: String, onCollapse: () -> Unit, modifier: Modifier = Modifier) {
    val closeLabel = stringResource(R.string.player_close)
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier
                .padding(top = 4.dp, bottom = 8.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClick = onCollapse)
                .semantics { contentDescription = closeLabel }
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(width = HandleWidth, height = HandleHeight)
                    .background(Color.White.copy(alpha = 0.8f), CircleShape),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                caption,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Material's bottom-sheet drag handle size. */
private val HandleWidth = 32.dp
private val HandleHeight = 4.dp

/**
 * Fades the bottom [HeroFadeFraction] of the content to transparent, so the hero art melts into
 * the blurred backdrop. The gradient masks the content in its own offscreen layer, which is only
 * redrawn when the content changes (a new cover), not while the rest of the screen animates.
 */
private fun Modifier.fadeOutBottom() = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val mask = Brush.verticalGradient(
            1f - HeroFadeFraction to Color.Black,
            1f to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

private const val HeroFadeFraction = 0.42f

/**
 * Full width and as tall as it is wide, but no taller than the space left over: on short screens
 * the art keeps the full width and is cropped top and bottom rather than shrinking sideways.
 */
private fun Modifier.squareUpToMaxHeight() = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = minOf(width, constraints.maxHeight)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(0, 0) }
}

/**
 * Title and artist on the left; shuffle and repeat to their right, as standard Material icon
 * buttons (40 dp, 24 dp icons, 48 dp touch targets). While on, they get Material's selected
 * container (a solid circle), so the state reads on any cover, not only through a colour change.
 */
@Composable
private fun SongInfo(nowPlaying: NowPlaying, onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                nowPlaying.title.orEmpty(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = SongInfoTextSize),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                nowPlaying.artist ?: stringResource(R.string.unknown_artist),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = SongInfoTextSize, fontWeight = FontWeight.W500),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PlaybackModeButtons(nowPlaying, onToggleShuffle = onToggleShuffle, onCycleRepeat = onCycleRepeat)
    }
}

@Composable
private fun PlaybackModeButtons(nowPlaying: NowPlaying, onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    IconToggleButton(
        checked = nowPlaying.shuffleEnabled,
        onCheckedChange = { onToggleShuffle() },
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = scheme.onSurface,
            checkedContainerColor = scheme.secondaryContainer,
            checkedContentColor = scheme.onSecondaryContainer,
        ),
    ) {
        Icon(painterResource(R.drawable.ic_shuffle_rounded), stringResource(R.string.player_shuffle))
    }
    val repeatState = stringResource(
        when (nowPlaying.repeatMode) {
            RepeatMode.Off -> R.string.player_repeat_off
            RepeatMode.All -> R.string.player_repeat_all
            RepeatMode.One -> R.string.player_repeat_one
        },
    )
    val repeatOn = nowPlaying.repeatMode != RepeatMode.Off
    IconButton(
        onClick = onCycleRepeat,
        // Repeat has three states, so it's a button that cycles rather than a toggle; it gets the
        // same selected container as shuffle while it's on.
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (repeatOn) scheme.secondaryContainer else Color.Transparent,
            contentColor = if (repeatOn) scheme.onSecondaryContainer else scheme.onSurface,
        ),
        modifier = Modifier.semantics { stateDescription = repeatState },
    ) {
        Icon(
            painterResource(if (nowPlaying.repeatMode == RepeatMode.One) R.drawable.ic_repeat_one_rounded else R.drawable.ic_repeat_rounded),
            stringResource(R.string.player_repeat),
        )
    }
}

/** Title and artist at one size, a step under `titleLarge`'s 22 sp so long names fit better. */
private val SongInfoTextSize = 20.sp

/**
 * Elapsed/remaining times and the seek bar, extrapolated from the player's last
 * [PositionSnapshot]. While playing, the bar is advanced only when it would move a whole pixel
 * (or the time ticks over), and only drawing reads the position, so it moves without recomposing
 * and without producing a frame per display refresh. The time labels recompose once a second. A song change resets the bar in the same update as the title, and after a seek the
 * bar holds the chosen position until the player confirms it.
 */
@Composable
private fun SongProgress(nowPlaying: NowPlaying, onSeek: (Long) -> Unit, clock: () -> Long) {
    val snapshot by rememberUpdatedState(nowPlaying.position)
    val durationMs by rememberUpdatedState(nowPlaying.durationMs)
    var nowMs by remember { mutableLongStateOf(clock()) }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var heldFraction by remember { mutableStateOf<Float?>(null) }
    var barWidthPx by remember { mutableIntStateOf(0) }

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
        val position = nowPlaying.position
        // Wakes only when the bar moves a whole pixel or the time ticks over to the next second,
        // not on every frame: in between, a redraw would look exactly the same. For a typical song
        // that's a few redraws a second instead of 60-120, and the app can idle in between.
        while (position.isAdvancing) {
            delay(position.msUntilVisibleChange(nowMs, durationMs, barWidthPx))
            nowMs = clock()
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
            modifier = Modifier.onSizeChanged { barWidthPx = it.width },
        )
        // Pulled up under the bar (its 48 dp touch area is mostly space around a thin line), in the
        // secondary colour. The times take no touches, so the bar under them still does.
        Box(Modifier.fillMaxWidth().offset(y = -TimesLift)) {
            val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(elapsedText, style = MaterialTheme.typography.labelMedium, color = timeColor)
                Text(
                    "-${formatDuration(nowPlaying.durationMs - shownMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = timeColor,
                )
            }
            // Centred on the row itself rather than in the gap between the times, so it doesn't
            // shift each time a time gains or loses a digit.
            audioFormatLabel(nowPlaying)?.let { label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = timeColor,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

/** "FLAC · 44.1 kHz", "MP3" without a known sample rate, or null before the player knows the format. */
@Composable
private fun audioFormatLabel(nowPlaying: NowPlaying): String? {
    val codec = nowPlaying.audioCodec ?: return null
    val rateHz = nowPlaying.sampleRateHz
    if (rateHz <= 0) return codec
    val kiloHertz = remember(rateHz) {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(rateHz / 1000.0)
    }
    return stringResource(R.string.audio_format_with_rate, codec, kiloHertz)
}

/** Puts the times 8 dp below the bar's centre line instead of under its whole 48 dp touch area. */
private val TimesLift = 16.dp

@Composable
private fun Controls(
    nowPlaying: NowPlaying,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        // The outer margins take half a gap, so the three buttons sit a little further apart.
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(SkipButtonSize)) {
            Icon(painterResource(R.drawable.ic_skip_previous_rounded), stringResource(R.string.player_previous), Modifier.size(SkipIconSize))
        }
        // A large bare glyph, no filled circle behind it.
        IconButton(onClick = onPlayPause, modifier = Modifier.size(PlayButtonSize)) {
            if (nowPlaying.isPlaying) {
                Icon(painterResource(R.drawable.ic_pause_rounded), stringResource(R.string.player_pause), Modifier.size(PlayIconSize))
            } else {
                Icon(painterResource(R.drawable.ic_play_rounded), stringResource(R.string.player_play), Modifier.size(PlayIconSize))
            }
        }
        IconButton(onClick = onNext, enabled = nowPlaying.hasNext, modifier = Modifier.size(SkipButtonSize)) {
            Icon(painterResource(R.drawable.ic_skip_next_rounded), stringResource(R.string.player_next), Modifier.size(SkipIconSize))
        }
    }
}

private val PlayButtonSize = 88.dp
private val PlayIconSize = 64.dp
private val SkipButtonSize = 64.dp
private val SkipIconSize = 40.dp

