package com.johnchque.musicplayer.feature.playback.data

/**
 * A short, familiar name for an audio sample MIME type (from the playing track's format), as
 * shown under the seek bar: "FLAC", "MP3", "AAC". Null when unknown. Free of Android and Media3
 * types so it can be unit tested on the JVM.
 */
fun audioCodecName(sampleMimeType: String?): String? {
    val type = sampleMimeType?.lowercase() ?: return null
    if (!type.startsWith("audio/")) return null
    return when (type) {
        "audio/flac" -> "FLAC"
        "audio/alac" -> "ALAC"
        "audio/mpeg" -> "MP3"
        "audio/mp4a-latm" -> "AAC"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        // Uncompressed PCM, as read from WAV (and AIFF) files.
        "audio/raw", "audio/wav" -> "PCM"
        else -> type.removePrefix("audio/").uppercase().ifEmpty { null }
    }
}
