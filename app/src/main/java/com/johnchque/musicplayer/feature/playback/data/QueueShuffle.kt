package com.johnchque.musicplayer.feature.playback.data

import kotlin.random.Random

/**
 * Shuffle reorders the queue itself, so what the queue shows is exactly what plays next and can
 * be rearranged by hand. Media3's own shuffle keeps a hidden order instead, so the app doesn't use it.
 */

/**
 * The queue's positions in shuffled order: the song at [currentIndex] first (it keeps playing),
 * then every other song in random order.
 */
internal fun shuffledOrder(size: Int, currentIndex: Int, random: Random): List<Int> {
    if (size == 0) return emptyList()
    val current = currentIndex.coerceIn(0, size - 1)
    return listOf(current) + (0 until size).filter { it != current }.shuffled(random)
}

/** The original queue split around the song playing now, for turning shuffle off. */
internal data class UnshuffledQueue(val before: List<Long>, val after: List<Long>)

/**
 * Puts the queue back in its pre-shuffle [origin] order around the playing song ([currentSongId]).
 * Null if that song isn't in [origin] (then the queue stays as it is).
 */
internal fun unshuffle(origin: List<Long>, currentSongId: Long): UnshuffledQueue? {
    val index = origin.indexOf(currentSongId)
    if (index < 0) return null
    return UnshuffledQueue(before = origin.subList(0, index), after = origin.subList(index + 1, origin.size))
}
