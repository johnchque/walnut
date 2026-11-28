package com.johnchque.musicplayer.feature.playback.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioCodecTest {

    @Test
    fun `common formats get their familiar names`() {
        assertEquals("FLAC", audioCodecName("audio/flac"))
        assertEquals("MP3", audioCodecName("audio/mpeg"))
        assertEquals("AAC", audioCodecName("audio/mp4a-latm"))
        assertEquals("Opus", audioCodecName("audio/opus"))
        assertEquals("Vorbis", audioCodecName("audio/vorbis"))
        assertEquals("ALAC", audioCodecName("audio/alac"))
        assertEquals("PCM", audioCodecName("audio/raw"))
    }

    @Test
    fun `other audio types fall back to their subtype`() {
        assertEquals("AMR-WB", audioCodecName("audio/amr-wb"))
    }

    @Test
    fun `unknown or non-audio types give no name`() {
        assertNull(audioCodecName(null))
        assertNull(audioCodecName("video/avc"))
        assertNull(audioCodecName("audio/"))
    }
}
