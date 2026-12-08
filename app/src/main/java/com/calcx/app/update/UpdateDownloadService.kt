package com.calcx.app.update

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.work.Data
import com.calcx.app.data.ApkStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Entry point for a download started from the UI while the app is in the
 * background. It starts the foreground component, enqueues the download via
 * WorkManager and stops itself immediately after.
 */
@AndroidEntryPoint
class UpdateDownloadService : Service() {

    @Inject lateinit var downloadManager: UpdateDownloadManager
    @Inject lateinit var store: ApkStore
    @Inject lateinit var notificationManager: com.calcx.app.notify.UpdateNotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, notificationManager.buildDownloadNotification("Starting download…"))

        val url = intent?.getStringExtra(EXTRA_URL)
        val sha = intent?.getStringExtra(EXTRA_SHA256)
        val size = intent?.getLongExtra(EXTRA_SIZE, -1L) ?: -1L
        val code = intent?.getIntExtra(EXTRA_VERSION_CODE, 0) ?: 0
        val name = intent?.getStringExtra(EXTRA_VERSION_NAME) ?: ""

        if (url != null && sha != null && size > 0) {
            val manifest = UpdateManifest(
                versionName = name,
                versionCode = code,
                downloadUrl = url,
                sha256 = sha,
                fileSizeBytes = size,
                packageName = applicationContext.packageName
            )
            downloadManager.enqueueDownload(manifest, wifiOnly = false, allowMobileData = true)
        }

        stopSelf()
        return START_NOT_STICKY
    }

    companion object {
        private const val NOTIF_ID = 4001
        const val EXTRA_URL = "url"
        const val EXTRA_SHA256 = "sha"
        const val EXTRA_SIZE = "size"
        const val EXTRA_VERSION_CODE = "code"
        const val EXTRA_VERSION_NAME = "name"
    }
}
