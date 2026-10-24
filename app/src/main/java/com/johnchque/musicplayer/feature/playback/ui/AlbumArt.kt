package com.johnchque.musicplayer.feature.playback.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import com.johnchque.musicplayer.R
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Album art for [artworkUri] (a MediaStore album URI), loaded at the size this composable is
 * laid out at. Shows a music-note placeholder while loading and when the album has no art, and
 * swaps to new art immediately, with no fade. Decorative: the song title is always shown next to it.
 *
 * Uses the platform's `ContentResolver.loadThumbnail`, so MediaStore generates and caches the
 * thumbnail; decoded bitmaps are also kept in a small in-memory cache for instant re-display.
 */
@Composable
fun AlbumArt(artworkUri: Uri?, shape: Shape, modifier: Modifier = Modifier) {
    val contentResolver = LocalContext.current.contentResolver
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val art by produceState(
        initialValue = artworkUri?.let { AlbumArtCache.get(it, sizePx) },
        artworkUri,
        sizePx,
    ) {
        value = if (artworkUri == null || sizePx == IntSize.Zero) null else loadAlbumArt(contentResolver, artworkUri, sizePx)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onSizeChanged { sizePx = it },
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = art
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize(PlaceholderIconFraction),
            )
        }
    }
}

/** Loads (or reuses) the thumbnail off the main thread; null when the album has no art. */
private suspend fun loadAlbumArt(contentResolver: ContentResolver, uri: Uri, size: IntSize): ImageBitmap? {
    AlbumArtCache.get(uri, size)?.let { return it }
    val bitmap = withContext(Dispatchers.IO) {
        val signal = CancellationSignal()
        // loadThumbnail blocks; if the song changes first, cancel MediaStore's work through the signal.
        val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                signal.cancel()
            }
        }
        try {
            contentResolver.loadThumbnail(uri, Size(size.width, size.height), signal)
        } catch (_: IOException) {
            null // No embedded art for this album.
        } catch (_: OperationCanceledException) {
            null // Superseded; withContext rethrows the coroutine's cancellation.
        } finally {
            watcher.cancel()
        }
    } ?: return null
    return AlbumArtCache.put(uri, size, bitmap)
}

/** Recently shown album art, keyed by URI and size, capped by memory use. */
private object AlbumArtCache {
    private val cache = object : LruCache<String, ImageBitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun get(uri: Uri, size: IntSize): ImageBitmap? = cache.get(key(uri, size))

    fun put(uri: Uri, size: IntSize, bitmap: Bitmap): ImageBitmap =
        bitmap.asImageBitmap().also { cache.put(key(uri, size), it) }

    private fun key(uri: Uri, size: IntSize) = "$uri@${size.width}x${size.height}"

    /** Room for the current song at full-screen and mini-player sizes, plus a few recent ones. */
    private const val MAX_BYTES = 24 * 1024 * 1024
}

private const val PlaceholderIconFraction = 0.4f
