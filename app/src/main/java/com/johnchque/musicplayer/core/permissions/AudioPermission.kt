package com.johnchque.musicplayer.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** The permission that lets this app read audio files: READ_MEDIA_AUDIO from Android 13, the storage permission before. */
val AUDIO_PERMISSION: String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

@Stable
class AudioPermissionState internal constructor(private val context: Context) {
    var isGranted by mutableStateOf(context.hasAudioPermission())
        private set

    /** True once the user has denied the request in this session; the UI then offers Settings too. */
    var wasDenied by mutableStateOf(false)
        private set

    internal var launcher: ManagedActivityResultLauncher<String, Boolean>? = null

    fun request() {
        launcher?.launch(AUDIO_PERMISSION)
    }

    /** Opens this app's system settings page, for when the user has permanently denied access. */
    fun openAppSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    internal fun onResult(granted: Boolean) {
        isGranted = granted
        wasDenied = !granted
    }

    internal fun refresh() {
        isGranted = context.hasAudioPermission()
    }
}

/** Tracks READ_MEDIA_AUDIO, re-checking on every resume so a grant made in Settings is picked up. */
@Composable
fun rememberAudioPermissionState(): AudioPermissionState {
    val context = LocalContext.current
    val state = remember { AudioPermissionState(context) }
    state.launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), state::onResult)
    LifecycleResumeEffect(state) {
        state.refresh()
        onPauseOrDispose {}
    }
    return state
}

private fun Context.hasAudioPermission() =
    ContextCompat.checkSelfPermission(this, AUDIO_PERMISSION) == PackageManager.PERMISSION_GRANTED
