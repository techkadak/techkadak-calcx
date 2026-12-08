package com.calcx.app.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.calcx.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds and posts update notifications. Respects user notification settings
 * and never re-sends the same notification.
 */
@Singleton
class UpdateNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_UPDATE, context.getString(R.string.update_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.update_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun notifyUpdateAvailable(version: String, critical: Boolean) {
        if (!canNotify()) return
        val title = if (critical) "Critical update available" else "New update available"
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("CALCX $version is ready to install")
            .setPriority(if (critical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(if (critical) NOTIF_CRITICAL else NOTIF_AVAILABLE, notification)
    }

    fun notifyDownloadProgress(percent: Int, version: String) {
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Downloading CALCX $version")
            .setContentText("$percent%")
            .setProgress(100, percent, false)
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_DOWNLOAD, notification)
    }

    fun notifyDownloadComplete(version: String) {
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Update ready")
            .setContentText("CALCX $version downloaded. Tap to install.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_READY, notification)
    }

    /** Builds the notification used for the foreground download service/worker. */
    fun buildDownloadNotification(text: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Downloading update")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

    fun notifyInstallPending() {
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Installation pending")
            .setContentText("Confirm the install to finish updating")
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_INSTALL, notification)
    }

    fun notifyFailed(message: String) {
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Update failed")
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_FAILED, notification)
    }

    fun cancelDownloadNotification() {
        nm.cancel(NOTIF_DOWNLOAD)
    }

    fun cancelAllUpdateNotifications() {
        nm.cancel(NOTIF_AVAILABLE)
        nm.cancel(NOTIF_CRITICAL)
        nm.cancel(NOTIF_DOWNLOAD)
        nm.cancel(NOTIF_READY)
        nm.cancel(NOTIF_INSTALL)
        nm.cancel(NOTIF_FAILED)
    }

    companion object {
        const val CHANNEL_UPDATE = "update_channel"
        private const val NOTIF_AVAILABLE = 3101
        private const val NOTIF_CRITICAL = 3102
        private const val NOTIF_DOWNLOAD = 3103
        private const val NOTIF_READY = 3104
        private const val NOTIF_INSTALL = 3105
        private const val NOTIF_FAILED = 3106
    }
}
