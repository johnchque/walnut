package com.johnchque.musicplayer.feature.playback.data

/** One measured switch: from the user's action until the target song is playing. */
data class SwitchTiming(val kind: SwitchTimer.Kind, val millis: Double, val queueSize: Int)

/**
 * Measures how long a song switch takes, from the user's action until the player reports the
 * new song playing. Debug builds only; free of Android types so it can be unit tested.
 *
 * A switch completes on the first update that (1) follows a song change or a position jump and
 * (2) is playing, and (3) is on [start]'s target song when one was given. Requiring a change
 * stops a re-tap of the already-playing song from completing instantly.
 */
class SwitchTimer(
    private val enabled: Boolean,
    private val nanoTime: () -> Long,
    private val onStart: (kind: Kind, cookie: Int) -> Unit = { _, _ -> },
    private val onFinish: (timing: SwitchTiming, cookie: Int) -> Unit,
) {
    enum class Kind { Tap, Next, Previous }

    private class Pending(
        val kind: Kind,
        val targetMediaId: String?,
        val queueSize: Int,
        val startNanos: Long,
        val cookie: Int,
    ) {
        var sawChange = false
    }

    private var pending: Pending? = null
    private var nextCookie = 0

    fun start(kind: Kind, targetMediaId: String?, queueSize: Int) {
        if (!enabled) return
        val cookie = nextCookie++
        // A newer action replaces an unfinished one; its time would be meaningless.
        pending = Pending(kind, targetMediaId, queueSize, nanoTime(), cookie)
        onStart(kind, cookie)
    }

    /** Call on every player update. [changed] is true when the song changed or the position jumped. */
    fun onPlayerUpdate(mediaId: String?, isPlaying: Boolean, changed: Boolean) {
        val current = pending ?: return
        val elapsedNanos = nanoTime() - current.startNanos
        if (elapsedNanos > TIMEOUT_NANOS) {
            pending = null
            return
        }
        if (changed) current.sawChange = true
        val onTarget = current.targetMediaId == null || current.targetMediaId == mediaId
        if (current.sawChange && isPlaying && onTarget) {
            pending = null
            onFinish(SwitchTiming(current.kind, elapsedNanos / 1_000_000.0, current.queueSize), current.cookie)
        }
    }

    private companion object {
        const val TIMEOUT_NANOS = 10_000_000_000L
    }
}
