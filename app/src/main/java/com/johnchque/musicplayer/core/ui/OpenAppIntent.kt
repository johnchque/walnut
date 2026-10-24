package com.johnchque.musicplayer.core.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.johnchque.musicplayer.MainActivity

/**
 * Opens the app the way its launcher icon does: brings the existing screen to the front if the
 * app is open, rather than stacking a second copy on top that back would then reveal.
 * For the widget and the media notification.
 */
fun openAppPendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
    context,
    0,
    Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setClass(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)
