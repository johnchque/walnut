package com.johnchque.musicplayer.feature.playback.data

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatModeTest {

    @Test
    fun `cycles off, all, one, then back to off`() {
        assertEquals(RepeatMode.All, RepeatMode.Off.next())
        assertEquals(RepeatMode.One, RepeatMode.All.next())
        assertEquals(RepeatMode.Off, RepeatMode.One.next())
    }

    @Test
    fun `maps to and from Media3 modes`() {
        RepeatMode.entries.forEach { assertEquals(it, RepeatMode.fromMedia3(it.media3Mode)) }
        assertEquals(Player.REPEAT_MODE_ONE, RepeatMode.One.media3Mode)
    }

    @Test
    fun `unknown Media3 mode falls back to off`() {
        assertEquals(RepeatMode.Off, RepeatMode.fromMedia3(42))
    }
}
