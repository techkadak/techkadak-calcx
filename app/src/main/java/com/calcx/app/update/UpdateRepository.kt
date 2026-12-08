package com.calcx.app.update

import com.calcx.app.BuildConfig
import android.os.Build
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central orchestrator for the update flow. Tracks the UI status and ties
 * together checking, downloading, verification, installation and history.
 *
 * Google Play and direct APK mechanics are kept isolated: when running the
 * play build, the Play in-app update manager is used and the direct download
 * path is never touched.
 */
@Singleton
class UpdateRepository @Inject constructor(
    private val checker: UpdateChecker,
    private val settings: UpdateSettingsRepository,
    private val historyRepo: UpdateHistoryRepository
) {

    private val _status = MutableStateFlow(UpdateStatus.IDLE)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    private val _latest = MutableStateFlow<UpdateManifest?>(null)
    val latest: StateFlow<UpdateManifest?> = _latest.asStateFlow()

    private val _progress = MutableStateFlow(DownloadProgress())
    val progress: StateFlow<DownloadProgress> = _progress.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _lastCheck = MutableStateFlow(0L)
    val lastCheck: StateFlow<Long> = _lastCheck.asStateFlow()

    val currentChannel: Flow<UpdateChannel> = settings.channel

    val aggregateStatus: StateFlow<UpdateStatus> = _status
    val aggregateLatest: StateFlow<UpdateManifest?> = _latest

    val isPlayBuild: Boolean = BuildConfig.PLAY_DISTRIBUTION

    /** Check for updates. Returns a [CheckResult]. */
    suspend fun checkForUpdates(channel: UpdateChannel = UpdateChannel.STABLE): CheckResult {
        if (_status.value == UpdateStatus.CHECKING) return CheckResult.Error("Already checking")
        _status.value = UpdateStatus.CHECKING
        _lastError.value = null
        _lastCheck.value = System.currentTimeMillis()
        settings.setLastCheck()

        if (isPlayBuild) {
            // Play builds never check the direct manifest; Play API handles this.
            _status.value = UpdateStatus.UP_TO_DATE
            return CheckResult.UpToDate
        }

        val outcome = checker.check(channel)
        if (outcome.error != null) {
            _status.value = UpdateStatus.FAILED
            _lastError.value = outcome.error
            return CheckResult.Error(outcome.error)
        }
        if (!outcome.signatureValid) {
            _status.value = UpdateStatus.FAILED
            _lastError.value = "Update manifest signature invalid"
            return CheckResult.Error("Update manifest signature invalid")
        }

        val manifest = outcome.manifest ?: return CheckResult.Error("No manifest")
        _latest.value = manifest

        // Persist last-known manifest for the What's New flow.
        runCatching {
            settings.setLastManifestJson(
                kotlinx.serialization.json.Json { prettyPrint = true }
                    .encodeToString(UpdateManifest.serializer(), manifest)
            )
        }

        // Phased rollout gate: deterministic per-device bucket.
        val seed = BuildConfig.APPLICATION_ID + "#" + manifest.versionCode + "#" + Build.FINGERPRINT
        if (!RolloutGate.isEligible(seed, manifest.rolloutPercent)) {
            _status.value = UpdateStatus.UP_TO_DATE
            return CheckResult.UpToDate
        }

        val installed = BuildConfig.VERSION_CODE
        return if (manifest.versionCode <= installed) {
            _status.value = UpdateStatus.UP_TO_DATE
            CheckResult.UpToDate
        } else {
            _status.value = when {
                manifest.mandatory -> UpdateStatus.UPDATE_CRITICAL
                manifest.priority >= 2 -> UpdateStatus.UPDATE_RECOMMENDED
                else -> UpdateStatus.UPDATE_AVAILABLE
            }
            CheckResult.Available(VerifiedUpdate(manifest, signatureValid = true))
        }
    }

    /** Mark the current status as idle / success. */
    fun setStatus(newStatus: UpdateStatus) {
        _status.value = newStatus
        if (newStatus == UpdateStatus.FAILED) {
            _lastError.value = "Update failed"
        }
    }

    fun setProgress(p: DownloadProgress) {
        _progress.value = p
    }

    fun setError(message: String?) {
        _lastError.value = message
        if (message != null) _status.value = UpdateStatus.FAILED
    }

    fun clearError() {
        _lastError.value = null
    }

    /** Reset to idle and drop stale state. */
    fun reset() {
        _status.value = UpdateStatus.IDLE
        _progress.value = DownloadProgress()
        _lastError.value = null
    }

    suspend fun observeHistory(): List<UpdateHistoryEntity> = historyRepo.observeAll()
}
