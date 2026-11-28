package com.johnchque.musicplayer.feature.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import android.widget.RemoteViews
import com.johnchque.musicplayer.R
import com.johnchque.musicplayer.core.ui.openAppPendingIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** What the home screen widget shows. A null [title] means nothing is loaded. */
data class WidgetState(
    val title: String? = null,
    val artist: String? = null,
    val artworkUri: Uri? = null,
    val isPlaying: Boolean = false,
)

/**
 * Draws the home screen widget with RemoteViews and pushes it to every placed instance. Always a
 * full update (never a partial one), so the art bitmap is replaced rather than piled up.
 *
 * The art is decoded at the widget's size and the last one is kept, so play/pause updates don't
 * decode again. Main thread only.
 */
object PlayerWidget {

    /** The latest state; lets a newly placed widget show the current song while the service runs. */
    var current: WidgetState? = null
        private set

    private var art: Pair<Uri, Bitmap?>? = null

    /** Shows [state] on every placed widget (or just [widgetIds]); does nothing if none are placed. */
    suspend fun show(context: Context, state: WidgetState, widgetIds: IntArray? = null) {
        current = state
        val manager = AppWidgetManager.getInstance(context)
        val ids = widgetIds ?: manager.getAppWidgetIds(ComponentName(context, PlayerWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val bitmap = state.artworkUri?.let { artFor(context, it) }
        // A newer state arrived while the art was loading; that update draws instead.
        if (current !== state) return
        manager.updateAppWidget(ids, views(context, state, bitmap))
    }

    private suspend fun artFor(context: Context, uri: Uri): Bitmap? {
        art?.let { (cachedUri, bitmap) -> if (cachedUri == uri) return bitmap }
        val sizePx = context.resources.getDimensionPixelSize(R.dimen.widget_art_size)
        val bitmap = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
            } catch (_: IOException) {
                null // No embedded art for this album.
            }
        }
        art = uri to bitmap
        return bitmap
    }

    private fun views(context: Context, state: WidgetState, art: Bitmap?) =
        RemoteViews(context.packageName, R.layout.widget_player).apply {
            if (state.title == null) {
                setTextViewText(R.id.widget_title, context.getString(R.string.widget_nothing_playing))
                setTextViewText(R.id.widget_artist, context.getString(R.string.widget_tap_to_open))
            } else {
                setTextViewText(R.id.widget_title, state.title)
                setTextViewText(R.id.widget_artist, state.artist.orEmpty())
            }
            // No background, so the text and icons sit on the wallpaper: match the home screen's labels.
            val colors = WidgetColors.forWallpaper(context)
            setTextColor(R.id.widget_title, colors.primary)
            setTextColor(R.id.widget_artist, colors.secondary)
            for (button in listOf(R.id.widget_previous, R.id.widget_play_pause, R.id.widget_next)) {
                setColorStateList(button, "setImageTintList", ColorStateList.valueOf(colors.primary))
            }

            // Set both ways: the launcher may reapply an update onto the views it already shows.
            if (art != null) {
                setImageViewBitmap(R.id.widget_art, art)
                setViewPadding(R.id.widget_art, 0, 0, 0, 0)
                setColorStateList(R.id.widget_art, "setImageTintList", null)
            } else {
                val padding = context.resources.getDimensionPixelSize(R.dimen.widget_art_placeholder_padding)
                setImageViewResource(R.id.widget_art, R.drawable.ic_music_note)
                setViewPadding(R.id.widget_art, padding, padding, padding, padding)
                setColorStateList(R.id.widget_art, "setImageTintList", R.color.widget_on_background_variant)
            }

            setImageViewResource(R.id.widget_play_pause, if (state.isPlaying) R.drawable.ic_pause_rounded else R.drawable.ic_play_rounded)
            setContentDescription(
                R.id.widget_play_pause,
                context.getString(if (state.isPlaying) R.string.player_pause else R.string.player_play),
            )

            setOnClickPendingIntent(
                android.R.id.background,
                openAppPendingIntent(context),
            )
            setOnClickPendingIntent(R.id.widget_play_pause, PlayerWidgetProvider.actionIntent(context, WidgetAction.PlayPause))
            setOnClickPendingIntent(R.id.widget_previous, PlayerWidgetProvider.actionIntent(context, WidgetAction.Previous))
            setOnClickPendingIntent(R.id.widget_next, PlayerWidgetProvider.actionIntent(context, WidgetAction.Next))
        }
}

/**
 * Text and icon colors for the widget, which has no background: dark on light wallpapers and
 * white on dark ones, the same choice the launcher makes for its own labels (from the wallpaper's
 * "supports dark text" hint). Checked on every update; a new wallpaper takes effect on the next one.
 */
private class WidgetColors(val primary: Int, val secondary: Int) {
    companion object {
        fun forWallpaper(context: Context): WidgetColors {
            val hints = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.colorHints ?: 0
            return if (hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0) {
                WidgetColors(context.getColor(android.R.color.system_neutral1_900), context.getColor(android.R.color.system_neutral2_700))
            } else {
                WidgetColors(context.getColor(android.R.color.white), context.getColor(android.R.color.system_neutral2_100))
            }
        }
    }
}
