package com.johnchque.musicplayer.feature.library.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatTest {

    @Test
    fun `formats minutes and seconds`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("3:05", formatDuration(185_999))
    }

    @Test
    fun `formats hours when an hour or longer`() {
        assertEquals("1:02:03", formatDuration(3_723_000))
    }

    @Test
    fun `negative duration shows zero`() {
        assertEquals("0:00", formatDuration(-5))
    }
}
