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
    @SerialName("release_notes") val releaseNotes: List<String> = emptyList()
)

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
    val status: UpdateStatus = UpdateStatus.DOWNLOAD_WAITING
) {
    val fraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val percent: Int get() = (fraction * 100).toInt()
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
