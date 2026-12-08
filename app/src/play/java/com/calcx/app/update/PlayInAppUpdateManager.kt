package com.calcx.app.update

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Google Play In-App Updates integration. Only used in the play build.
 * Supports flexible and immediate updates, resume, progress and cancellation.
 */
class PlayInAppUpdateManager(private val context: Context) {

    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context)
    private val _status = MutableStateFlow(PlayStatus.IDLE)
    val status: StateFlow<PlayStatus> = _status.asStateFlow()
    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    enum class PlayStatus { IDLE, CHECKING, AVAILABLE, DOWNLOADING, DOWNLOADED, INSTALL_CONFIRMED, COMPLETED, FAILED }

    private val listener = object : InstallStateUpdatedListener {
        override fun onStateUpdate(state: InstallState) {
            when (state.installStatus()) {
                InstallStatus.DOWNLOADING -> {
                    _status.value = PlayStatus.DOWNLOADING
                    _progress.value = state.bytesDownloaded().toFloat() / state.totalBytesToDownload()
                }
                InstallStatus.DOWNLOADED -> _status.value = PlayStatus.DOWNLOADED
                InstallStatus.INSTALLING -> _status.value = PlayStatus.INSTALL_CONFIRMED
                InstallStatus.INSTALLED -> _status.value = PlayStatus.COMPLETED
                InstallStatus.FAILED -> _status.value = PlayStatus.FAILED
                else -> {}
            }
        }
    }

    fun registerListener() {
        appUpdateManager.registerListener(listener)
    }

    fun unregisterListener() {
        appUpdateManager.unregisterListener(listener)
    }

    suspend fun checkForUpdate(): Boolean {
        _status.value = PlayStatus.CHECKING
        val info = appUpdateManager.appUpdateInfo.await()
        val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
        _status.value = if (available) PlayStatus.AVAILABLE else PlayStatus.IDLE
        return available
    }

    /** Start a flexible update if one is available. */
    suspend fun startFlexibleUpdate(): Boolean {
        val info = appUpdateManager.appUpdateInfo.await()
        if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return false
        appUpdateManager.startUpdateFlowForResult(
            info,
            AppUpdateType.FLEXIBLE,
            context as Activity,
            REQUEST_CODE_FLEXIBLE
        )
        _status.value = PlayStatus.DOWNLOADING
        return true
    }

    suspend fun startImmediateUpdate(): Boolean {
        val info = appUpdateManager.appUpdateInfo.await()
        if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return false
        appUpdateManager.startUpdateFlowForResult(
            info,
            AppUpdateType.IMMEDIATE,
            context as Activity,
            REQUEST_CODE_IMMEDIATE
        )
        _status.value = PlayStatus.DOWNLOADING
        return true
    }

    /** Call in onResume to resume a flexible update / trigger install completion. */
    suspend fun onResume() {
        val info = appUpdateManager.appUpdateInfo.await()
        if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
            appUpdateManager.startUpdateFlowForResult(info, AppUpdateType.IMMEDIATE, context as Activity, REQUEST_CODE_IMMEDIATE)
        } else if (info.installStatus() == InstallStatus.DOWNLOADED) {
            appUpdateManager.completeUpdate().await()
            _status.value = PlayStatus.COMPLETED
        }
    }

    fun cancelUpdate() {
        // AppUpdateManager exposes no public cancelUpdate API on this version;
        // we reset local state and let the next check re-evaluate.
        _status.value = PlayStatus.IDLE
        _progress.value = 0f
    }

    companion object {
        const val REQUEST_CODE_FLEXIBLE = 2001
        const val REQUEST_CODE_IMMEDIATE = 2002
    }
}
