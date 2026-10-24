package com.johnchque.musicplayer.feature.playback.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.feature.library.domain.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaItemsTest {

    private val item = Song(id = 42, title = "Red Song", artist = "Cover Artist", album = "Red Album", albumId = 7, durationMs = 40_000)
        .toMediaItem()

    @Test
    fun albumArtUriComesFromTheAlbumId() {
        assertEquals("content://media/external/audio/albums/7", item.mediaMetadata.albumArtUri.toString())
    }

    @Test
    fun artworkUriStaysUnsetSoTheSystemUsesTheEmbeddedArt() {
        // System UI can't open album URIs as images; leaving this unset lets Media3 pass on the
        // file's embedded cover to the notification and lock screen instead.
        assertNull(item.mediaMetadata.artworkUri)
    }
}
