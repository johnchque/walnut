package com.johnchque.musicplayer.feature.library.data

/** What a sync must write to make the cache match a scan. */
data class LibraryChanges(
    val upserts: List<SongEntity>,
    val deletedIds: List<Long>,
    val added: Int,
    val updated: Int,
) {
    val isEmpty: Boolean get() = upserts.isEmpty() && deletedIds.isEmpty()
}

/**
 * Compares the [cached] rows with a fresh [scanned] list: new and changed songs are upserted,
 * songs no longer scanned are deleted, and unchanged songs aren't written at all.
 */
fun libraryChanges(cached: List<SongEntity>, scanned: List<SongEntity>): LibraryChanges {
    val cachedById = cached.associateBy { it.id }
    val upserts = mutableListOf<SongEntity>()
    var added = 0
    for (song in scanned) {
        val existing = cachedById[song.id]
        if (existing == null) added++
        if (existing != song) upserts += song
    }
    val scannedIds = scanned.mapTo(HashSet(scanned.size)) { it.id }
    val deletedIds = cached.mapNotNull { song -> song.id.takeUnless { it in scannedIds } }
    return LibraryChanges(upserts, deletedIds, added = added, updated = upserts.size - added)
}
