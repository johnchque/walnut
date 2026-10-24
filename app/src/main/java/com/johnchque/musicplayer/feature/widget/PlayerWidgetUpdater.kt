package com.johnchque.musicplayer.feature.widget

import android.content.Context
import androidx.media3.common.Player
import com.johnchque.musicplayer.feature.playback.data.albumArtUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Pushes playback changes to the home screen widget from the playback service: song changes and
 * play/pause only, never the position, so it costs nothing while a song plays.
 */
class PlayerWidgetUpdater(
    private val context: Context,
    private val scope: CoroutineScope,
) : Player.Listener {

    private var last: WidgetState? = null

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_MEDIA_METADATA_CHANGED,
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_PLAYBACK_STATE_CHANGED,
            )
        ) {
            show(stateOf(player))
        }
    }

    /** Shows the widget as paused; call when the service stops. */
    fun onServiceStopped() {
        last?.let { show(it.copy(isPlaying = false)) }
    }

    private fun show(state: WidgetState) {
        if (state == last) return
        last = state
        scope.launch { PlayerWidget.show(context, state) }
    }

    private fun stateOf(player: Player): WidgetState {
        val item = player.currentMediaItem ?: return WidgetState()
        val metadata = item.mediaMetadata
        return WidgetState(
            title = metadata.title?.toString(),
            artist = metadata.artist?.toString(),
            artworkUri = metadata.albumArtUri,
            isPlaying = player.playWhenReady &&
                player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED,
        )
    }
}
