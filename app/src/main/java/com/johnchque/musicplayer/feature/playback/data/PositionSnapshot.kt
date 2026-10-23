package com.johnchque.musicplayer.feature.playback.data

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
}
