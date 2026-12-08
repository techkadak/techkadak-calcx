package com.calcx.app.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Update channel the user is currently subscribed to. */
enum class UpdateChannel(val id: String, val label: String) {
    STABLE("stable", "Stable"),
    BETA("beta", "Beta"),
    DEVELOPER("developer", "Developer");

    companion object {
        fun fromId(id: String?): UpdateChannel =
            entries.firstOrNull { it.id == id } ?: STABLE
    }
}

/**
 * The state of the update flow. Each value corresponds to a genuine
 * application or platform state — never a simulated one.
 */
enum class UpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    UPDATE_RECOMMENDED,
    UPDATE_CRITICAL,
    DOWNLOAD_WAITING,
    DOWNLOADING,
    DOWNLOAD_PAUSED,
    VERIFYING,
    UPDATE_READY,
    INSTALLATION_PENDING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
data class UpdateManifest(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("app_name") val appName: String = "",
    @SerialName("package_name") val packageName: String = "",
    @SerialName("channel") val channel: String = "",
    @SerialName("version_name") val versionName: String = "",
    @SerialName("version_code") val versionCode: Int = 0,
    @SerialName("minimum_supported_version_code") val minimumSupportedVersionCode: Int = 0,
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("mandatory") val mandatory: Boolean = false,
    @SerialName("priority") val priority: Int = 0,
    @SerialName("file_size_bytes") val fileSizeBytes: Long = 0,
    @SerialName("download_url") val downloadUrl: String = "",
    @SerialName("sha256") val sha256: String = "",
    @SerialName("signing_certificate_sha256") val signingCertificateSha256: String = "",
    @SerialName("release_notes") val releaseNotes: List<String> = emptyList(),
    /** Optional phased rollout: percentage 0..100. Absent = 100. */
    @SerialName("rollout_percent") val rolloutPercent: Int? = null
)

/** Rollout eligibility for a device (deterministic, no personal data). */
object RolloutGate {
    /**
     * Deterministic bucket 0..99 from stable device/build identity.
     * A release is eligible when bucket < rolloutPercent.
     */
    fun bucket(seed: String): Int {
        var h = 0
        for (c in seed) {
            h = (h * 31 + c.code) and 0x7fffffff
        }
        return h % 100
    }

    fun isEligible(seed: String, rolloutPercent: Int?): Boolean {
        val p = rolloutPercent ?: 100
        return p >= 100 || bucket(seed) < p
    }
}

/** Fully parsed + verified manifest, plus metadata for the UI. */
data class VerifiedUpdate(
    val manifest: UpdateManifest,
    val signatureValid: Boolean = false,
    val checkedAt: Long = System.currentTimeMillis()
)

/** Result of a check-for-update operation. */
sealed class CheckResult {
    data class Available(val update: VerifiedUpdate) : CheckResult()
    data object UpToDate : CheckResult()
    data class Error(val message: String) : CheckResult()
}

/** Download progress snapshot. */
data class DownloadProgress(
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val status: UpdateStatus = UpdateStatus.DOWNLOAD_WAITING,
    val speedBytesPerSec: Double = 0.0
) {
    val fraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val percent: Int get() = (fraction * 100).toInt()
    val speedLabel: String
        get() = formatSpeed(speedBytesPerSec)

    private fun formatSpeed(bytesPerSec: Double): String {
        if (bytesPerSec <= 0) return "—"
        return when {
            bytesPerSec >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
            bytesPerSec >= 1024 -> String.format(java.util.Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
            else -> String.format(java.util.Locale.US, "%.0f B/s", bytesPerSec)
        }
    }
}

/** A single entry in local update history. */
data class UpdateHistoryEntry(
    val previousVersion: String,
    val installedVersion: String,
    val versionCode: Int,
    val channel: UpdateChannel,
    val downloadedAt: Long,
    val result: UpdateResult,
    val timestamp: Long = System.currentTimeMillis()
)

enum class UpdateResult { SUCCESS, CANCELLED, FAILED }

data class UpdateChannelInfo(
    val current: UpdateChannel,
    val availableChannels: List<UpdateChannel>
)
