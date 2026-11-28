package com.johnchque.musicplayer.feature.playback.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.scale
import com.johnchque.musicplayer.feature.playback.data.backdropTone
import com.johnchque.musicplayer.feature.playback.data.coverColors
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Now Playing's background: one 45° gradient from the cover's strongest colour (top right),
 * through its second colour, to the theme's surface (bottom left, behind the controls). The cover's
 * colours are toned for the theme so its text stays readable without an overlay: dark in dark
 * theme (light text), light in light theme (dark text). See `BackdropColors.kt`. Without a cover,
 * the theme's own container colours stand in.
 *
 * Cheap by design: the colours are picked once per cover off the main thread and cached, and each
 * frame is a single gradient fill: no image, no blur, no overlay. A song change swaps the colours
 * straight away, with no transition.
 */
@Composable
internal fun CoverGradientBackdrop(artworkUri: Uri?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surface
    val darkTheme = surface.luminance() < 0.5f
    val fallback = scheme.primaryContainer.toArgb() to scheme.tertiaryContainer.toArgb()
    val source = rememberCoverColors(artworkUri) ?: fallback
    val stops = remember(source, darkTheme, surface) {
        listOf(Color(backdropTone(source.first, darkTheme)), Color(backdropTone(source.second, darkTheme)), surface)
    }
    Spacer(
        modifier
            .fillMaxSize()
            .drawWithCache {
                // A true 45° angle whatever the screen's shape: from the top-right corner along the
                // diagonal, ending level with the bottom-left corner.
                val reach = (size.width + size.height) / 2f
                val brush = Brush.linearGradient(
                    colors = stops,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width - reach, reach),
                )
                onDrawBehind { drawRect(brush) }
            },
    )
}

/**
 * The cover's two colours (see `coverColors`), or null without a cover. While the next song's
 * colours load (a few ms, off the main thread) the previous ones stay up, so a song change goes
 * straight from one cover's colours to the next.
 */
@Composable
private fun rememberCoverColors(artworkUri: Uri?): Pair<Int, Int>? {
    val contentResolver = LocalContext.current.contentResolver
    var colors by remember { mutableStateOf(artworkUri?.let(ColorCache::get)?.colors) }
    LaunchedEffect(artworkUri) {
        colors = if (artworkUri == null) {
            null
        } else {
            (ColorCache.get(artworkUri) ?: CachedColors(decodeColors(contentResolver, artworkUri)).also { ColorCache.put(artworkUri, it) }).colors
        }
    }
    return colors
}

/** A cover's colours; null [colors] means the album has no art (cached too, so it isn't retried). */
private class CachedColors(val colors: Pair<Int, Int>?)

/** Colours per cover. Thread-safe. */
private object ColorCache {
    private val cache = LruCache<Uri, CachedColors>(64)

    fun get(uri: Uri): CachedColors? = cache.get(uri)

    fun put(uri: Uri, colors: CachedColors) {
        cache.put(uri, colors)
    }
}

/** Decodes the cover small (MediaStore caches thumbnails) and picks its colours. Null without art. */
private suspend fun decodeColors(contentResolver: ContentResolver, uri: Uri): Pair<Int, Int>? = withContext(Dispatchers.IO) {
    val thumbnail = try {
        contentResolver.loadThumbnail(uri, Size(SamplePx, SamplePx), null)
    } catch (_: IOException) {
        return@withContext null
    }
    // Small and readable: a hardware bitmap can't hand over its pixels, and a large one is wasted work.
    val small = thumbnail.scale(SamplePx, SamplePx).let {
        if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it
    }
    val pixels = IntArray(SamplePx * SamplePx).also { small.getPixels(it, 0, SamplePx, 0, 0, SamplePx, SamplePx) }
    coverColors(pixels)
}

private const val SamplePx = 32
