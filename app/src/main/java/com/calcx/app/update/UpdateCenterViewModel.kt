package com.calcx.app.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.calcx.app.BuildConfig
import com.calcx.app.data.ApkStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UpdateCenterUiState(
    val status: UpdateStatus = UpdateStatus.IDLE,
    val installedVersion: String = BuildConfig.VERSION_NAME,
    val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    val latest: UpdateManifest? = null,
    val progress: DownloadProgress = DownloadProgress(),
    val lastError: String? = null,
    val lastCheck: Long = 0L,
    val channel: UpdateChannel = UpdateChannel.STABLE,
    val wifiOnly: Boolean = true,
    val mobileDataAllowed: Boolean = false,
    val autoCheck: Boolean = true,
    val notifyEnabled: Boolean = true,
    val checkFrequencyMinutes: Int = 240,
    val isPlayBuild: Boolean = false,
    val installCapable: Boolean = true,
    val downloadRunning: Boolean = false,
    val history: List<UpdateHistoryEntity> = emptyList()
)

@HiltViewModel
class UpdateCenterViewModel @Inject constructor(
    private val repository: UpdateRepository,
    private val settings: UpdateSettingsRepository,
    private val channelManager: UpdateChannelManager,
    private val downloadManager: UpdateDownloadManager,
    private val installer: com.calcx.app.install.ApkInstaller,
    private val verifier: ApkVerifier,
    private val historyRepo: UpdateHistoryRepository,
    private val notificationManager: com.calcx.app.notify.UpdateNotificationManager,
    private val store: ApkStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdateCenterUiState())
    val uiState: StateFlow<UpdateCenterUiState> = _uiState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.aggregateStatus.collect { value -> patch { s -> s.copy(status = value) } }
        }
        viewModelScope.launch {
            repository.aggregateLatest.collect { value -> patch { s -> s.copy(latest = value) } }
        }
        viewModelScope.launch {
            repository.progress.collect { value -> patch { s -> s.copy(progress = value) } }
        }
        viewModelScope.launch {
            repository.lastError.collect { value -> patch { s -> s.copy(lastError = value) } }
        }
        viewModelScope.launch {
            settings.lastCheck.collect { value -> patch { s -> s.copy(lastCheck = value) } }
        }
        viewModelScope.launch {
            settings.channel.collect { value -> patch { s -> s.copy(channel = value) } }
        }
        viewModelScope.launch {
            settings.wifiOnly.collect { value -> patch { s -> s.copy(wifiOnly = value) } }
        }
        viewModelScope.launch {
            settings.mobileDataAllowed.collect { value -> patch { s -> s.copy(mobileDataAllowed = value) } }
        }
        viewModelScope.launch {
            settings.autoCheck.collect { value -> patch { s -> s.copy(autoCheck = value) } }
        }
        viewModelScope.launch {
            settings.notifyEnabled.collect { value -> patch { s -> s.copy(notifyEnabled = value) } }
        }
        viewModelScope.launch {
            settings.checkFrequencyMinutes.collect { value -> patch { s -> s.copy(checkFrequencyMinutes = value) } }
        }
        viewModelScope.launch {
            patch { s -> s.copy(history = historyRepo.observeAll()) }
        }
    }

    private inline fun patch(transform: (UpdateCenterUiState) -> UpdateCenterUiState) {
        _uiState.value = transform(_uiState.value)
    }

    fun checkForUpdates() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.checkForUpdates(_uiState.value.channel)
            _isBusy.value = false
        }
    }

    fun startDownload() {
        val latest = _uiState.value.latest ?: return
        val state = _uiState.value
        if (!state.wifiOnly && !state.mobileDataAllowed && state.wifiOnly) {
            // keep as is; download on wifi only
        }
        downloadManager.enqueueDownload(
            latest,
            wifiOnly = state.wifiOnly,
            allowMobileData = state.mobileDataAllowed
        )
        repository.setStatus(UpdateStatus.DOWNLOAD_WAITING)
        notificationManager.notifyDownloadProgress(0, latest.versionName)
    }

    fun cancelDownload() {
        downloadManager.cancelDownload()
        repository.setStatus(UpdateStatus.CANCELLED)
        notificationManager.cancelDownloadNotification()
    }

    /** Verify + install the downloaded APK via the official installer. */
    fun installUpdate() {
        val latest = _uiState.value.latest ?: return
        viewModelScope.launch {
            repository.setStatus(UpdateStatus.VERIFYING)
            // Find ready APK from the download store
            val ready = store.readyFile(latest.versionCode)
            if (!ready.exists()) {
                repository.setError("Downloaded APK not found")
                return@launch
            }
            val verification = verifier.verify(ready, latest)
            when (verification) {
                is ApkVerifier.VerificationResult.Error -> {
                    repository.setError(verification.message)
                }
                is ApkVerifier.VerificationResult.Success -> {
                    repository.setStatus(UpdateStatus.INSTALLATION_PENDING)
                    notificationManager.notifyInstallPending()
                    installer.install(ready) { result ->
                        when (result) {
                            is com.calcx.app.install.ApkInstaller.InstallResult.Success -> {
                                repository.setStatus(UpdateStatus.COMPLETED)
                                viewModelScope.launch {
                                    historyRepo.record(
                                        previousVersion = BuildConfig.VERSION_NAME,
                                        installedVersion = latest.versionName,
                                        versionCode = latest.versionCode,
                                        channel = _uiState.value.channel,
                                        result = UpdateResult.SUCCESS
                                    )
                                }
                            }
                            is com.calcx.app.install.ApkInstaller.InstallResult.Cancelled -> {
                                repository.setStatus(UpdateStatus.CANCELLED)
                                viewModelScope.launch {
                                    historyRepo.record(
                                        previousVersion = BuildConfig.VERSION_NAME,
                                        installedVersion = latest.versionName,
                                        versionCode = latest.versionCode,
                                        channel = _uiState.value.channel,
                                        result = UpdateResult.CANCELLED
                                    )
                                }
                            }
                            is com.calcx.app.install.ApkInstaller.InstallResult.Failure -> {
                                repository.setError(result.message)
                                viewModelScope.launch {
                                    historyRepo.record(
                                        previousVersion = BuildConfig.VERSION_NAME,
                                        installedVersion = latest.versionName,
                                        versionCode = latest.versionCode,
                                        channel = _uiState.value.channel,
                                        result = UpdateResult.FAILED
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun setWifiOnly(value: Boolean) {
        viewModelScope.launch { settings.setWifiOnly(value) }
    }

    fun setMobileDataAllowed(value: Boolean) {
        viewModelScope.launch { settings.setMobileDataAllowed(value) }
    }

    fun setAutoCheck(value: Boolean) {
        viewModelScope.launch {
            settings.setAutoCheck(value)
            if (value) {
                downloadManager.schedulePeriodicCheck(_uiState.value.checkFrequencyMinutes)
            }
        }
    }

    fun setNotifyEnabled(value: Boolean) {
        viewModelScope.launch { settings.setNotifyEnabled(value) }
    }

    fun setChannel(channel: UpdateChannel) {
        viewModelScope.launch {
            channelManager.switchTo(channel)
            if (channel != _uiState.value.channel) {
                repository.reset()
                checkForUpdates()
            }
        }
    }

    fun setCheckFrequency(minutes: Int) {
        viewModelScope.launch {
            settings.setCheckFrequencyMinutes(minutes)
            downloadManager.schedulePeriodicCheck(minutes)
        }
    }

    fun clearError() {
        repository.clearError()
    }

    fun clearTemporaryFiles() {
        viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                store.clearTemporary()
            }
        }
    }

    fun resetFlow() {
        repository.reset()
    }
}
