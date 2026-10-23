package com.johnchque.musicplayer.feature.playback.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueMatchTest {

    private val queue = listOf(10L, 20L, 30L)

    @Test
    fun `unchanged queue is reused`() {
        assertTrue(isSameQueue(queue, queue.toList(), index = 1, playerItemCount = 3, playerIdAtIndex = { 20L }))
    }

    @Test
    fun `different songs need a new queue`() {
        assertFalse(isSameQueue(queue, listOf(10L, 20L, 40L), index = 1, playerItemCount = 3, playerIdAtIndex = { 20L }))
    }

    @Test
    fun `reordered songs need a new queue`() {
        assertFalse(isSameQueue(queue, listOf(20L, 10L, 30L), index = 0, playerItemCount = 3, playerIdAtIndex = { 10L }))
    }

    @Test
    fun `player with a different item count needs a new queue`() {
        // For example, the service restarted and the player is empty.
        assertFalse(isSameQueue(queue, queue, index = 1, playerItemCount = 0, playerIdAtIndex = { null }))
    }

    @Test
    fun `player holding a different song at the index needs a new queue`() {
        assertFalse(isSameQueue(queue, queue, index = 1, playerItemCount = 3, playerIdAtIndex = { 99L }))
    }

    @Test
    fun `empty request is never reused`() {
        assertFalse(isSameQueue(emptyList(), emptyList(), index = 0, playerItemCount = 0, playerIdAtIndex = { null }))
    }
}
