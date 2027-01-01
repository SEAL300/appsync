package com.appsync.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.appsync.app.MainActivity
import com.appsync.app.R

object SyncNotifier {
    const val CHANNEL_TRANSFERS = "appsync_transfers"
    const val CHANNEL_RESULTS = "appsync_results"
    private const val RESULT_ID = 2001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TRANSFERS, "Sharing and transfers", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while AppSync is sharing this device or moving apps"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RESULTS, "Results", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when apps were installed, received, sent or saved"
            }
        )
    }

    fun contentIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    /** "Installed 3 apps" etc. Only meant for when the app isn't on screen. */
    fun postResult(context: Context, text: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_RESULTS)
            .setSmallIcon(R.drawable.ic_stat_sync)
            .setContentTitle("AppSync")
            .setContentText(text)
            .setContentIntent(contentIntent(context))
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(RESULT_ID, notification) }
    }

    /** Shows a tappable notification when Android requires user confirmation while AppSync is in the background. */
    fun postInstallConfirmation(
        context: Context,
        confirmationIntent: Intent,
        sessionId: Int,
        packageName: String?
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val pendingIntent = PendingIntent.getActivity(
            context,
            sessionId,
            confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val label = packageName?.takeIf { it.isNotBlank() }?.let { "Tap to confirm installing $it" }
            ?: "Tap to confirm app installation"
        val notification = NotificationCompat.Builder(context, CHANNEL_RESULTS)
            .setSmallIcon(R.drawable.ic_stat_sync)
            .setContentTitle("AppSync · Action required")
            .setContentText(label)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { manager.notify(INSTALL_PROMPT_BASE_ID + (sessionId and 0xFFFF), notification) }
    }

    private const val INSTALL_PROMPT_BASE_ID = 3000
}
