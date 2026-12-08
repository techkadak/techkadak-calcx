package com.calcx.app.update

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.calcx.app.data.ApkStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that downloads the APK in the background. Writes to a
 * temporary ".part" file and only moves it to the final location after the
 * entire download completed and verification succeeded. Supports resumable
 * downloads when the server accepts HTTP range requests and the existing
 * partial file has been validated.
 */
@HiltWorker
class UpdateDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val store: ApkStore,
    private val client: OkHttpClient,
    private val verifier: ApkVerifier,
    private val notificationManager: com.calcx.app.notify.UpdateNotificationManager,
    private val repository: UpdateRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        setForeground(createForegroundInfo())

        val url = inputData.getString(KEY_URL) ?: return Result.failure()
        val expectedSha = inputData.getString(KEY_SHA256) ?: return Result.failure()
        val expectedSize = inputData.getLong(KEY_SIZE, -1L)
        val versionCode = inputData.getInt(KEY_VERSION_CODE, 0)
        val versionName = inputData.getString(KEY_VERSION_NAME) ?: ""

        repository.setStatus(UpdateStatus.DOWNLOADING)

        val result = downloadApk(url, expectedSha, expectedSize, versionCode, versionName)
        return when (result) {
            DownloadResult.Success -> {
                repository.setStatus(UpdateStatus.UPDATE_READY)
                notificationManager.notifyDownloadComplete(versionName)
                Result.success()
            }
            is DownloadResult.Failure -> {
                repository.setError(result.message)
                notificationManager.notifyFailed(result.message)
                Result.failure()
            }
            DownloadResult.Retry -> Result.retry()
        }
    }

    private suspend fun downloadApk(
        url: String,
        expectedSha: String,
        expectedSize: Long,
        versionCode: Int,
        versionName: String
    ): DownloadResult = withContext(Dispatchers.IO) {
        val partial = store.partialFile(versionCode)
        val ready = store.readyFile(versionCode)

        // Already downloaded and verified?
        if (ready.exists() && ready.length() == expectedSize) {
            if (verifier.sha256(ready).equals(expectedSha, ignoreCase = true)) {
                return@withContext DownloadResult.Success
            } else {
                ready.delete()
            }
        }

        // Storage check
        if (store.availableBytes() < expectedSize + (4L * 1024 * 1024)) {
            return@withContext DownloadResult.Failure("Insufficient storage")
        }

        // Resume if partial exists and is valid length
        val startByte = if (partial.exists()) partial.length() else 0L

        try {
            val request = Request.Builder()
                .url(url)
                .apply {
                    if (startByte > 0) header("Range", "bytes=$startByte-")
                }
                .build()

            client.newCall(request).execute().use { resp ->
                if (resp.code == 416) {
                    // Range request not satisfied — restart from zero and delete stale partial
                    partial.delete()
                    return@withContext retryFromZero(url, expectedSha, expectedSize, versionCode, versionName, partial)
                }
                if (!resp.isSuccessful) {
                    return@withContext if (resp.code >= 500 || resp.code == 429) {
                        DownloadResult.Retry
                    } else {
                        DownloadResult.Failure("Download failed (HTTP ${resp.code})")
                    }
                }

                val body = resp.body ?: return@withContext DownloadResult.Failure("Empty response body")
                val input = body.byteStream()
                // Use append mode for resumed downloads
                val appendStream = java.io.FileOutputStream(partial, true)
                val drainBuf = ByteArray(64 * 1024)
                var downloaded = startByte
                var lastNotify = 0L
                var lastBytes = startByte
                var lastTs = System.currentTimeMillis()
                var speed = 0.0

                input.use {
                    appendStream.use { out ->
                        while (true) {
                            val n = input.read(drainBuf)
                            if (n < 0) break
                            out.write(drainBuf, 0, n)
                            downloaded += n
                            if (downloaded - lastNotify > 256 * 1024) {
                                lastNotify = downloaded
                                val now = System.currentTimeMillis()
                                val elapsed = (now - lastTs).coerceAtLeast(1) / 1000.0
                                speed = (downloaded - lastBytes) / elapsed
                                lastBytes = downloaded
                                lastTs = now
                                val progress = DownloadProgress(
                                    downloadedBytes = downloaded,
                                    totalBytes = expectedSize,
                                    status = UpdateStatus.DOWNLOADING,
                                    speedBytesPerSec = speed
                                )
                                repository.setProgress(progress)
                                notificationManager.notifyDownloadProgress(progress.percent, versionName)
                                setProgress(
                                    Data.Builder().putInt("percent", progress.percent).build()
                                )
                            }
                        }
                    }
                }
            }

            // Verify checksum
            val actualSha = verifier.sha256(partial)
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                partial.delete()
                return@withContext DownloadResult.Failure("Checksum mismatch after download")
            }

            // Finalize: move partial -> ready
            if (ready.exists()) ready.delete()
            val moved = partial.renameTo(ready)
            if (!moved) {
                partial.copyTo(ready, overwrite = true)
                partial.delete()
            }

            DownloadResult.Success

        } catch (e: IOException) {
            DownloadResult.Retry
        } catch (e: Exception) {
            DownloadResult.Failure(e.message ?: "Download failed")
        }
    }

    private suspend fun retryFromZero(
        url: String,
        expectedSha: String,
        expectedSize: Long,
        versionCode: Int,
        versionName: String,
        partial: File
    ): DownloadResult {
        return downloadApk(url, expectedSha, expectedSize, versionCode, versionName)
    }

    private fun createForegroundInfo(): ForegroundInfo =
        androidx.work.ForegroundInfo(
            4001,
            notificationManager.buildDownloadNotification("Downloading update")
        )

    private sealed class DownloadResult {
        data object Success : DownloadResult()
        data object Retry : DownloadResult()
        data class Failure(val message: String) : DownloadResult()
    }

    companion object {
        const val KEY_URL = "url"
        const val KEY_SHA256 = "sha256"
        const val KEY_SIZE = "size"
        const val KEY_VERSION_CODE = "versionCode"
        const val KEY_VERSION_NAME = "versionName"

        const val UNIQUE_WORK = "calcx_update_download"
        const val REPOSITORY = "calcx_update"
    }
}
