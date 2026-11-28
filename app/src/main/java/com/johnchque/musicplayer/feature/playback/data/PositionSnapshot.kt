package com.johnchque.musicplayer.feature.playback.data

import kotlin.math.ceil

/**
 * The playback position as of [capturedAtMs] (on the `SystemClock.elapsedRealtime` clock),
 * advancing at [speed] (0 while paused or buffering). Taken on every player event, so the UI can
 * compute the position for any frame without polling the player.
 */
data class PositionSnapshot(
    val positionMs: Long = 0,
    val capturedAtMs: Long = 0,
    val speed: Float = 0f,
) {
    val isAdvancing: Boolean get() = speed > 0f

    /** The position at [nowMs], kept within 0..[durationMs] when the duration is known. */
    fun positionAt(nowMs: Long, durationMs: Long): Long {
        val elapsed = (nowMs - capturedAtMs).coerceAtLeast(0)
        val position = positionMs + (elapsed * speed).toLong()
        return if (durationMs > 0) position.coerceIn(0, durationMs) else position.coerceAtLeast(0)
    }

    /**
     * How long after [nowMs] (wall clock) the position next changes something visible: a seek bar
     * [widthPx] wide for [durationMs] moving a whole pixel, or the shown time ticking over to the
     * next second, whichever comes first. Between those moments, redrawing would show nothing new.
     *
     * Kept between [MIN_TICK_MS] (one frame at 60 Hz) and a second; a second when not advancing.
     */
    fun msUntilVisibleChange(nowMs: Long, durationMs: Long, widthPx: Int): Long {
        if (!isAdvancing) return MAX_TICK_MS
        val position = positionAt(nowMs, durationMs).toDouble()
        val untilNextSecond = 1000.0 - position % 1000.0
        val untilNextPixel = if (durationMs > 0 && widthPx > 0) {
            val msPerPixel = durationMs.toDouble() / widthPx
            msPerPixel - position % msPerPixel
        } else {
            untilNextSecond
        }
        // In song time; the clock runs 1 / speed times slower. Rounded up, so the wake lands just past it.
        val wait = ceil(minOf(untilNextSecond, untilNextPixel) / speed).toLong()
        return wait.coerceIn(MIN_TICK_MS, MAX_TICK_MS)
    }

    private companion object {
        const val MIN_TICK_MS = 16L
        const val MAX_TICK_MS = 1_000L
    }
}
