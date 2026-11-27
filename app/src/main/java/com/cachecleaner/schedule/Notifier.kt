package com.cachecleaner.schedule

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cachecleaner.MainActivity
import com.cachecleaner.R
import com.cachecleaner.clean.CleanResult
import com.cachecleaner.system.AccessChecker

class Notifier(private val context: Context, private val access: AccessChecker) {

    fun createChannel() {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(context.getString(R.string.notif_channel))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    fun scheduledCleanFinished(result: CleanResult) {
        if (!access.hasNotificationAccess()) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(summary(context, result))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }

    companion object {
        private const val CHANNEL = "scheduled_clean"
        private const val NOTIFICATION_ID = 1

        /** "Freed 1.2 GB" plus folder and failure counts when they're non-zero. */
        fun summary(context: Context, result: CleanResult): String = buildList {
            add(context.getString(R.string.freed_amount, Formatter.formatShortFileSize(context, result.freedBytes)))
            if (result.foldersDeleted > 0) {
                add(context.resources.getQuantityString(R.plurals.folders_removed, result.foldersDeleted, result.foldersDeleted))
            }
            if (result.failed > 0) {
                add(context.resources.getQuantityString(R.plurals.items_failed, result.failed, result.failed))
            }
        }.joinToString(" · ")
    }
}
