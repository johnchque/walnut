package com.johnchque.musicplayer.core.ui

import android.content.ContentResolver
import android.net.Uri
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Album art for [artworkUri] (a MediaStore album URI), loaded at the size this composable is
 * laid out at. Shows a music-note placeholder while loading and when the album has no art, and
 * swaps to new art immediately, with no fade. Decorative: the song title is always shown next to it.
 *
 * Uses the platform's `ContentResolver.loadThumbnail`, so MediaStore generates and caches the
 * thumbnail; decoded bitmaps are also kept in a small in-memory cache. Any cached decode at least
 * as big as needed is shown on the very first frame, before layout. [preloadAlbumArt] fills the
 * cache ahead of time (e.g. when a screen is about to open).
 */
@Composable
fun AlbumArt(artworkUri: Uri?, shape: Shape, modifier: Modifier = Modifier, showPlaceholderIcon: Boolean = true) {
    val contentResolver = LocalContext.current.contentResolver
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val art by produceState(
        // Before layout the size is unknown; any cached decode of this album is better than a placeholder.
        initialValue = artworkUri?.let { AlbumArtCache.get(it, IntSize.Zero) },
        artworkUri,
        sizePx,
    ) {
        when {
            artworkUri == null -> value = null
            // Keep showing what we have until the size is known; then load if it isn't big enough.
            sizePx != IntSize.Zero -> value = loadAlbumArt(contentResolver, artworkUri, sizePx)
        }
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
        } else if (showPlaceholderIcon) {
            Icon(
                painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize(PlaceholderIconFraction),
            )
        }
    }
}

/**
 * Starts decoding [artworkUri] at [size] pixels in the background, so an [AlbumArt] of that size
 * (or smaller) shows it immediately later. Doesn't wait; survives the caller leaving the screen.
 */
fun preloadAlbumArt(contentResolver: ContentResolver, artworkUri: Uri, size: IntSize) {
    if (size != IntSize.Zero) AlbumArtCache.load(contentResolver, artworkUri, size)
}

/** The art for [uri] at [size]: cached, already loading, or loaded now. Null when the album has no art. */
private suspend fun loadAlbumArt(contentResolver: ContentResolver, uri: Uri, size: IntSize): ImageBitmap? =
    AlbumArtCache.get(uri, size) ?: AlbumArtCache.load(contentResolver, uri, size).await()

/**
 * Album art decoded by MediaStore, one entry per album, capped by memory use.
 *
 * MediaStore caps album thumbnails (600 × 600 px on Android 16), so a request may come back
 * smaller than asked. Each entry therefore remembers the largest size requested: it serves any
 * request up to that, since asking again can't return anything bigger. Loads run once per album
 * in a shared scope; concurrent requests (a preload and the screen it was for) share the load.
 * Each takes tens of ms, so they're left to finish rather than cancelled.
 */
private object AlbumArtCache {
    private class Entry(val image: ImageBitmap, val requested: IntSize)

    private val cache = object : LruCache<Uri, Entry>(MAX_BYTES) {
        override fun sizeOf(key: Uri, value: Entry) = value.image.width * value.image.height * 4
    }
    private val inFlight = mutableMapOf<Uri, Pair<IntSize, Deferred<ImageBitmap?>>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Cached art good enough for [size] (any cached art when [size] is zero), or null. */
    fun get(uri: Uri, size: IntSize): ImageBitmap? = cache.get(uri)?.takeIf { it.requested.covers(size) }?.image

    /** Starts (or joins) a load of [uri] for [size]. Main thread only. */
    fun load(contentResolver: ContentResolver, uri: Uri, size: IntSize): Deferred<ImageBitmap?> {
        get(uri, size)?.let { return CompletableDeferred(it) }
        inFlight[uri]?.takeIf { (requested, _) -> requested.covers(size) }?.let { (_, load) -> return load }
        val load = scope.async {
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    // Start uploading to the GPU now, off the main thread, so the first frame
                    // that shows it (often mid-transition) doesn't have to.
                    contentResolver.loadThumbnail(uri, Size(size.width, size.height), null).also { it.prepareToDraw() }
                } catch (_: IOException) {
                    null // No embedded art for this album.
                }
            }
            // A small load finishing after a bigger one mustn't replace the bigger art.
            bitmap?.asImageBitmap()?.also { if (get(uri, size) == null) cache.put(uri, Entry(it, size)) }
        }
        inFlight[uri] = size to load
        load.invokeOnCompletion { scope.launch { if (inFlight[uri]?.second === load) inFlight.remove(uri) } }
        return load
    }

    private fun IntSize.covers(other: IntSize) = width >= other.width && height >= other.height

    /** Room for the current song at full-screen and mini-player sizes, plus a few recent ones. */
    private const val MAX_BYTES = 24 * 1024 * 1024
}

private const val PlaceholderIconFraction = 0.4f
