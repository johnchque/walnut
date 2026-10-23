package com.johnchque.musicplayer.feature.playback.data

import androidx.media3.common.Player

/** The app's view of Media3's repeat modes, in the order the repeat button cycles through them. */
enum class RepeatMode(val media3Mode: @Player.RepeatMode Int) {
    Off(Player.REPEAT_MODE_OFF),
    All(Player.REPEAT_MODE_ALL),
    One(Player.REPEAT_MODE_ONE);

    fun next(): RepeatMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromMedia3(mode: @Player.RepeatMode Int): RepeatMode = entries.firstOrNull { it.media3Mode == mode } ?: Off
    }
}
