package com.johnchque.musicplayer.feature.library.domain

/** An artist in the library. [name] is null for songs without an artist tag. */
data class Artist(
    val name: String?,
    val songCount: Int,
    val albumCount: Int,
)
