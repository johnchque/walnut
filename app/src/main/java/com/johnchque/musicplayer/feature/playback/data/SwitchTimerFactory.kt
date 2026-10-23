package com.johnchque.musicplayer.feature.playback.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.os.Trace
import android.util.Log
import java.util.Locale

private const val TAG = "SwitchTiming"

/**
 * A [SwitchTimer] that's on only in debuggable builds. Each switch is logged under the
 * `SwitchTiming` tag and shows as a `Switch:<kind>` async slice in Perfetto/system traces.
 */
fun switchTimerFor(context: Context): SwitchTimer = SwitchTimer(
    enabled = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
    nanoTime = SystemClock::elapsedRealtimeNanos,
    onStart = { kind, cookie -> Trace.beginAsyncSection("Switch:$kind", cookie) },
    onFinish = { timing, cookie ->
        Trace.endAsyncSection("Switch:${timing.kind}", cookie)
        Log.i(TAG, String.format(Locale.US, "%s %.1f ms (queue %d)", timing.kind, timing.millis, timing.queueSize))
    },
)
