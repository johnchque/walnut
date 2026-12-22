package com.johnchque.musicplayer.feature.playback.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.scale
import com.johnchque.musicplayer.feature.playback.data.backdropTone
import com.johnchque.musicplayer.feature.playback.data.coverPalette
import com.johnchque.musicplayer.feature.playback.data.darkBackdropBase
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Now Playing's background: the cover's four strongest colours as large, soft blobs over the
 * theme's surface, in the spirit of BitChord's mesh background. The colours are toned for the theme
 * so its text stays readable without an overlay: deep and dark in dark theme (light text), light
 * in light theme (dark text), see `BackdropColors.kt`. In dark theme the blobs sit on a deep tint of
 * the cover's main colour rather than the grey surface. Without a cover, the theme's own container
 * colours stand in.
 *
 * Cheap by design: the colours are picked once per cover off the main thread and cached; the blobs
 * are painted once into a tiny image (about 64 × 140 px) when the colours or the size change, and
 * every frame just stretches that one image across the screen, as much work as a single gradient
 * fill. The stretch smooths the blobs, so no blur is needed. No motion, and no transition between
 * songs.
 */
@Composable
internal fun CoverBlobBackdrop(artworkUri: Uri?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surface
    val darkTheme = surface.luminance() < 0.5f
    val fallback = listOf(scheme.primaryContainer, scheme.tertiaryContainer, scheme.secondaryContainer, scheme.primaryContainer)
        .map { it.toArgb() }
    val source = rememberCoverPalette(artworkUri) ?: fallback
    val paint = remember(source, darkTheme, surface) {
        BlobPaint(
            // Dark theme: a deep tint of the main colour, so the blobs fade into their own colour.
            base = if (darkTheme) Color(darkBackdropBase(source.first())) else surface,
            blobs = source.map { Color(backdropTone(it, darkTheme)) },
            falloff = if (darkTheme) DarkFalloffAlphas else LightFalloffAlphas,
            darkTheme = darkTheme,
        )
    }
    Spacer(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val width = SmallImageWidthPx
                val height = (width * size.height / size.width.coerceAtLeast(1f)).roundToInt().coerceAtLeast(1)
                val image = ImageBitmap(width, height)
                CanvasDrawScope().draw(this, layoutDirection, Canvas(image), Size(width.toFloat(), height.toFloat())) {
                    drawBlobs(paint)
                }
                val fill = IntSize(size.width.roundToInt(), size.height.roundToInt())
                onDrawBehind { drawImage(image, dstSize = fill, filterQuality = FilterQuality.Low) }
            },
    )
}

private class BlobPaint(val base: Color, val blobs: List<Color>, val falloff: FloatArray, val darkTheme: Boolean)

/** The base and the blobs, at whatever size this scope is. */
private fun DrawScope.drawBlobs(paint: BlobPaint) {
    drawRect(paint.base)
    for (blob in Blobs) {
        val color = paint.blobs[blob.colour]
        val strength = if (paint.darkTheme) blob.darkStrength else blob.strength
        drawRect(
            Brush.radialGradient(
                colorStops = Array(FalloffStops.size) { s -> FalloffStops[s] to color.copy(alpha = paint.falloff[s] * strength) },
                center = Offset(blob.x * size.width, blob.y * size.height),
                radius = size.maxDimension * blob.radius,
            ),
        )
    }
}

/**
 * One blob: which of the cover's colours it takes ([colour], 0 = strongest), its centre as a share
 * of the width and height, its radius as a share of the longer side, and how strong it is at its
 * centre (1 = the full colour), in light and in dark theme. Dark theme's colours are deep, so faint
 * accents vanish into the dark base; they get more strength there.
 */
private class Blob(
    val colour: Int,
    val x: Float,
    val y: Float,
    val radius: Float,
    val strength: Float,
    val darkStrength: Float = strength,
)

/**
 * A diagonal: the two strongest colours fill the top-left and bottom-right corners, large and at
 * full strength; the other two are small, faint accents in the remaining corners, so the background
 * doesn't read as four equal patches. The accents are painted first, so the main two sit on top.
 */
private val Blobs = listOf(
    Blob(colour = 2, x = 0.95f, y = 0.22f, radius = 0.3f, strength = 0.45f, darkStrength = 0.75f),
    Blob(colour = 3, x = 0.08f, y = 0.8f, radius = 0.3f, strength = 0.45f, darkStrength = 0.75f),
    Blob(colour = 0, x = 0f, y = 0f, radius = 0.8f, strength = 1f),
    Blob(colour = 1, x = 1f, y = 1f, radius = 0.8f, strength = 1f),
)

/**
 * How a blob fades from its centre to its edge, with no visible edge where it ends. Light theme:
 * (1 - t)², quick. Dark theme: 1 - t², slower, so the colours fill more of the dark base.
 */
private val FalloffStops = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
private val LightFalloffAlphas = FalloffStops.map { (1f - it) * (1f - it) }.toFloatArray()
private val DarkFalloffAlphas = FalloffStops.map { 1f - it * it }.toFloatArray()

/** The tiny image's width; its height follows the screen's shape. */
private const val SmallImageWidthPx = 64

/**
 * The cover's four colours, or null without a cover. While the next song's colours load (a few
 * ms, off the main thread) the previous ones stay up, so a song change swaps straight to the next.
 */
@Composable
private fun rememberCoverPalette(artworkUri: Uri?): List<Int>? {
    val contentResolver = LocalContext.current.contentResolver
    var palette by remember { mutableStateOf(artworkUri?.let(PaletteCache::get)?.colors) }
    LaunchedEffect(artworkUri) {
        palette = if (artworkUri == null) {
            null
        } else {
            (PaletteCache.get(artworkUri) ?: CachedPalette(decodePalette(contentResolver, artworkUri)).also { PaletteCache.put(artworkUri, it) }).colors
        }
    }
    return palette
}

/** A cover's colours; null [colors] means the album has no art (cached too, so it isn't retried). */
private class CachedPalette(val colors: List<Int>?)

/** Palettes per cover. Thread-safe. */
private object PaletteCache {
    private val cache = LruCache<Uri, CachedPalette>(64)

    fun get(uri: Uri): CachedPalette? = cache.get(uri)

    fun put(uri: Uri, palette: CachedPalette) {
        cache.put(uri, palette)
    }
}

/** Decodes the cover small (MediaStore caches thumbnails) and picks its colours. Null without art. */
private suspend fun decodePalette(contentResolver: ContentResolver, uri: Uri): List<Int>? = withContext(Dispatchers.IO) {
    val thumbnail = try {
        contentResolver.loadThumbnail(uri, android.util.Size(SamplePx, SamplePx), null)
    } catch (_: IOException) {
        return@withContext null
    }
    // Small and readable: a hardware bitmap can't hand over its pixels, and a large one is wasted work.
    val small = thumbnail.scale(SamplePx, SamplePx).let {
        if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it
    }
    val pixels = IntArray(SamplePx * SamplePx).also { small.getPixels(it, 0, SamplePx, 0, 0, SamplePx, SamplePx) }
    coverPalette(pixels, count = 4)
}

private const val SamplePx = 32
