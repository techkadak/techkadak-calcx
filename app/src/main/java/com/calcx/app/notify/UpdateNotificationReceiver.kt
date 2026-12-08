package com.calcx.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Handles notification actions: cancel a download, pause, or open update center.
 */
@AndroidEntryPoint
class UpdateNotificationReceiver : BroadcastReceiver() {

    @Inject lateinit var downloadManager: com.calcx.app.update.UpdateDownloadManager

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> downloadManager.cancelDownload()
            ACTION_OPEN_UPDATE_CENTER -> {
                val open = Intent(context, com.calcx.app.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_update_center", true)
                }
                context.startActivity(open)
            }
        }
    }

    companion object {
        const val ACTION_CANCEL_DOWNLOAD = "com.calcx.app.ACTION_CANCEL_DOWNLOAD"
        const val ACTION_OPEN_UPDATE_CENTER = "com.calcx.app.ACTION_OPEN_UPDATE_CENTER"
    }
}
