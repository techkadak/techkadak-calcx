package com.calcx.app.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the background update check. Called on app startup and whenever
 * the check frequency setting changes.
 */
@Singleton
class UpdateScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun schedulePeriodicCheck(frequencyMinutes: Int = 240) {
        val safeFreq = frequencyMinutes.coerceIn(60, 24 * 60 * 7)
        val request = PeriodicWorkRequestBuilder<PeriodicUpdateCheckWorker>(
            safeFreq.toLong(), TimeUnit.MINUTES
        ).setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    companion object {
        const val WORK_NAME = "calcx_periodic_check"
    }
}
