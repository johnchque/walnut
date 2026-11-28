package com.johnchque.musicplayer.feature.playback.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * A seek bar drawn as a rounded line with no knob, which thickens while it's dragged so the finger
 * has something to hold on to. It can follow playback every frame cheaply: [progress] (0..1) is read only while
 * drawing, so a moving position redraws the bar without recomposing anything. Material 3's
 * `Slider` takes its value during composition, so it would recompose on every frame.
 *
 * Touch: tap or drag horizontally; vertical drags pass through (e.g. to the player sheet).
 * [onScrub] reports the touched fraction and [onScrubFinished] fires on release.
 * Accessibility uses [accessibilityProgress] and [stateDescription], which should change at most
 * once a second, and supports setting the progress directly.
 */
@Composable
fun SeekBar(
    progress: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    isScrubbing: Boolean,
    enabled: Boolean,
    accessibilityProgress: Float,
    stateDescription: String,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.secondaryContainer
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scrub by rememberUpdatedState(onScrub)
    val scrubFinished by rememberUpdatedState(onScrubFinished)
    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing) TrackHeightScrubbing else TrackHeight,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "seekBarThickness",
    )

    Spacer(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(accessibilityProgress.coerceIn(0f, 1f), 0f..1f)
                this.stateDescription = stateDescription
                if (enabled) {
                    setProgress { target ->
                        scrub(target.coerceIn(0f, 1f))
                        scrubFinished()
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(enabled, isRtl) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    scrub(fractionAt(offset.x, size.width.toFloat(), TouchInset.toPx(), isRtl))
                    scrubFinished()
                }
            }
            .pointerInput(enabled, isRtl) {
                if (!enabled) return@pointerInput
                val inset = TouchInset.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { offset -> scrub(fractionAt(offset.x, size.width.toFloat(), inset, isRtl)) },
                    onDragEnd = { scrubFinished() },
                    onDragCancel = { scrubFinished() },
                ) { change, _ ->
                    change.consume()
                    scrub(fractionAt(change.position.x, size.width.toFloat(), inset, isRtl))
                }
            }
            .drawBehind {
                // Half the line's current thickness: the rounded ends then reach exactly to the edges,
                // in line with whatever sits above and below the bar, thin or thickened.
                val inset = trackHeight.toPx() / 2f
                val start = Offset(if (isRtl) size.width - inset else inset, size.height / 2)
                val end = Offset(if (isRtl) inset else size.width - inset, size.height / 2)
                val fraction = progress().coerceIn(0f, 1f)
                val reached = Offset(start.x + (end.x - start.x) * fraction, start.y)
                val trackWidth = trackHeight.toPx()
                drawLine(inactiveColor, start, end, trackWidth, StrokeCap.Round)
                // At zero the round caps still draw a dot, so the start of the song stays visible.
                drawLine(activeColor, start, reached, trackWidth, StrokeCap.Round)
            },
    )
}

private fun fractionAt(x: Float, width: Float, inset: Float, isRtl: Boolean): Float {
    val trackWidth = (width - 2 * inset).coerceAtLeast(1f)
    val fraction = ((x - inset) / trackWidth).coerceIn(0f, 1f)
    return if (isRtl) 1f - fraction else fraction
}

private val TrackHeight = 7.dp
private val TrackHeightScrubbing = 12.dp

/** Where touches map to 0 and 1: the resting line's ends. (Thickened, they're up to 2.5 dp further out.) */
private val TouchInset = TrackHeight / 2
