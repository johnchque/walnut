package com.johnchque.musicplayer.feature.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.johnchque.musicplayer.MusicPlayerApp
import com.johnchque.musicplayer.core.media.albumArtUri
import com.johnchque.musicplayer.feature.playback.service.PlaybackService
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A button on the home screen widget. */
enum class WidgetAction(val intentAction: String) {
    PlayPause("com.johnchque.musicplayer.widget.PLAY_PAUSE"),
    Previous("com.johnchque.musicplayer.widget.PREVIOUS"),
    Next("com.johnchque.musicplayer.widget.NEXT"),
}

/**
 * The home screen player widget. It never updates on a schedule: [PlayerWidgetUpdater] pushes
 * changes from the playback service, and this only draws a widget when it's placed (or the
 * launcher asks again, e.g. after a reboot), from the current or last saved song.
 *
 * Buttons come back here and are sent to the playback service through a short-lived
 * [MediaController]. If the service had stopped and nothing is loaded, play is sent as a media
 * button instead, which resumes the saved queue (playback resumption, as for Bluetooth).
 */
class PlayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val container = (context.applicationContext as MusicPlayerApp).container
        val pending = goAsync()
        container.applicationScope.launch {
            try {
                val state = PlayerWidget.current
                    ?: container.savedPlaybackRepository.load()?.let { saved ->
                        val song = saved.songs[saved.currentIndex]
                        WidgetState(song.title, song.artist, albumArtUri(song.albumId))
                    }
                    ?: WidgetState()
                PlayerWidget.show(context, state, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // The launcher drops this app's views when it's updated, and the system's own update
            // broadcast can be skipped (the app is being replaced), leaving buttons that do nothing.
            val manager = AppWidgetManager.getInstance(context)
            onUpdate(context, manager, manager.getAppWidgetIds(ComponentName(context, PlayerWidgetProvider::class.java)))
            return
        }
        val action = WidgetAction.entries.firstOrNull { it.intentAction == intent.action }
        if (action == null) {
            super.onReceive(context, intent)
            return
        }
        val container = (context.applicationContext as MusicPlayerApp).container
        val pending = goAsync()
        container.applicationScope.launch {
            try {
                // A receiver's own context can't bind to services; the app's can.
                perform(context.applicationContext, action)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun perform(context: Context, action: WidgetAction) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val controller = withTimeoutOrNull(CONNECT_TIMEOUT_MS) { future.await() }
        try {
            if (controller == null || controller.mediaItemCount == 0) {
                if (action == WidgetAction.PlayPause) sendPlayMediaButton(context)
                return
            }
            when (action) {
                WidgetAction.PlayPause -> if (controller.playWhenReady) controller.pause() else controller.play()
                WidgetAction.Previous -> controller.seekToPrevious()
                WidgetAction.Next -> controller.seekToNext()
            }
        } finally {
            MediaController.releaseFuture(future)
        }
    }

    /** Asks the app's media button receiver to resume the saved queue. */
    private fun sendPlayMediaButton(context: Context) {
        context.sendBroadcast(
            Intent(Intent.ACTION_MEDIA_BUTTON)
                .setPackage(context.packageName)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)),
        )
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_000L

        fun actionIntent(context: Context, action: WidgetAction): PendingIntent = PendingIntent.getBroadcast(
            context,
            action.ordinal,
            Intent(action.intentAction).setClass(context, PlayerWidgetProvider::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
