package com.calcx.app.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/**
 * Receives the PackageInstaller session result. Declared in the manifest so
 * the system can deliver it. The result is forwarded to the callback registry.
 */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_RESULT) return
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val result = when (status) {
            PackageInstaller.STATUS_SUCCESS -> ApkInstaller.InstallResult.Success(
                intent.getStringExtra(EXTRA_PACKAGE) ?: ""
            )
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                ApkInstaller.InstallResult.Cancelled(message ?: "Installation cancelled")
            PackageInstaller.STATUS_PENDING -> ApkInstaller.InstallResult.Success(
                intent.getStringExtra(EXTRA_PACKAGE) ?: ""
            )
            else -> ApkInstaller.InstallResult.Failure(message ?: "Install failed (status $status)")
        }
        ApkInstaller.ResultRegistry.deliver(sessionId, result)
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.calcx.app.INSTALL_RESULT"
        const val EXTRA_PACKAGE = "pkg"
    }
}
