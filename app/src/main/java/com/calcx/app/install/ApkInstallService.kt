package com.calcx.app.install

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.calcx.app.R

/**
 * Foreground service that provides a stable notification context while the
 * install session is being committed. Keeps the process alive so the system
 * confirmation flow completes.
 */
class ApkInstallService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification())
        return START_NOT_STICKY
    }

    private fun buildNotification() = NotificationCompat.Builder(this, "update")
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("Preparing update")
        .setContentText("Confirming installation…")
        .setOngoing(true)
        .build()

    companion object {
        private const val NOTIF_ID = 4002
    }
}
