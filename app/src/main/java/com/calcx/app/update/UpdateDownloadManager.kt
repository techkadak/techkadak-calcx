package com.calcx.app.update

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orchestrates APK downloads through WorkManager. Handles enqueueing, resuming
 * interrupted downloads, cancellation and network policies.
 */
@Singleton
class UpdateDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val workManager = WorkManager.getInstance(context)

    fun enqueueDownload(
        manifest: UpdateManifest,
        wifiOnly: Boolean,
        allowMobileData: Boolean
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()

        val data = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_URL, manifest.downloadUrl)
            .putString(UpdateDownloadWorker.KEY_SHA256, manifest.sha256)
            .putLong(UpdateDownloadWorker.KEY_SIZE, manifest.fileSizeBytes)
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, manifest.versionCode)
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, manifest.versionName)
            .putBoolean("wifi_only", wifiOnly)
            .putBoolean("allow_mobile_data", allowMobileData)
            .build()

        val request = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            UpdateDownloadWorker.UNIQUE_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun schedulePeriodicCheck(frequencyMinutes: Int) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = androidx.work.PeriodicWorkRequestBuilder<PeriodicUpdateCheckWorker>(
            frequencyMinutes.toLong(),
            TimeUnit.MINUTES
        ).setConstraints(constraints).build()
        workManager.enqueueUniquePeriodicWork(
            "calcx_periodic_check",
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelDownload() {
        workManager.cancelUniqueWork(UpdateDownloadWorker.UNIQUE_WORK)
    }

    fun isDownloadRunning(): Boolean {
        return try {
            val infos = workManager.getWorkInfosForUniqueWork(UpdateDownloadWorker.UNIQUE_WORK).get()
            infos.any {
                it.state == androidx.work.WorkInfo.State.RUNNING ||
                    it.state == androidx.work.WorkInfo.State.ENQUEUED
            }
        } catch (e: Exception) {
            false
        }
    }
}
