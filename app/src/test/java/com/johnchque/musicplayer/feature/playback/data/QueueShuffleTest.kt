package com.johnchque.musicplayer.feature.playback.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueShuffleTest {

    @Test
    fun `the playing song goes first and every other song follows once`() {
        val order = shuffledOrder(size = 10, currentIndex = 4, random = Random(1))

        assertEquals(4, order.first())
        assertEquals((0 until 10).toSet(), order.toSet())
        assertEquals(10, order.size)
    }

    @Test
    fun `the rest is actually shuffled`() {
        val order = shuffledOrder(size = 50, currentIndex = 0, random = Random(7))

        assertTrue(order.drop(1) != (1 until 50).toList())
    }

    @Test
    fun `an empty or single-song queue stays as it is`() {
        assertEquals(emptyList<Int>(), shuffledOrder(0, 0, Random(1)))
        assertEquals(listOf(0), shuffledOrder(1, 0, Random(1)))
    }

    @Test
    fun `unshuffling splits the original order around the playing song`() {
        val split = unshuffle(origin = listOf(10L, 20L, 30L, 40L), currentSongId = 30L)!!

        assertEquals(listOf(10L, 20L), split.before)
        assertEquals(listOf(40L), split.after)
    }

    @Test
    fun `unshuffling without the playing song in the original order does nothing`() {
        assertNull(unshuffle(origin = listOf(10L, 20L), currentSongId = 99L))
    }
}
