package com.johnchque.musicplayer.feature.library.data

import android.content.Context
import androidx.core.content.edit

class PrefsLibrarySyncState(context: Context) : LibrarySyncState {
    private val prefs = context.getSharedPreferences("library_sync", Context.MODE_PRIVATE)

    override var lastFingerprint: String?
        get() = prefs.getString(KEY_FINGERPRINT, null)
        set(value) = prefs.edit { putString(KEY_FINGERPRINT, value) }

    private companion object {
        const val KEY_FINGERPRINT = "fingerprint"
    }
}
