package com.johnchque.musicplayer.feature.playback.data

/**
 * Whether the player already holds the queue being requested, so a tap can jump with
 * `seekTo(index, 0)` instead of resending every item with `setMediaItems`, whose cost grows
 * with the queue size.
 *
 * [lastSetIds] is what this app last sent. The player's own item count and the ID at [index] are
 * checked too, in case the queue changed elsewhere (another controller, or a service restart).
 */
internal fun isSameQueue(
    lastSetIds: List<Long>,
    requestedIds: List<Long>,
    index: Int,
    playerItemCount: Int,
    playerIdAtIndex: () -> Long?,
): Boolean =
    requestedIds.isNotEmpty() &&
        playerItemCount == requestedIds.size &&
        lastSetIds == requestedIds &&
        playerIdAtIndex() == requestedIds[index]
