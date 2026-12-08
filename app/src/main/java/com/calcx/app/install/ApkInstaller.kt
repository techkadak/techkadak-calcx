package com.calcx.app.install

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.calcx.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Installs a verified APK using Android's official PackageInstaller session API
 * (or falls back to the system install intent on older API levels). It never
 * bypasses the user confirmation, never uninstalls the current app and never
 * clears application data.
 */
@Singleton
class ApkInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) {

    sealed class InstallResult {
        data class Success(val packageName: String) : InstallResult()
        data class Failure(val message: String) : InstallResult()
        data class Cancelled(val message: String) : InstallResult()
    }

    /**
     * In-memory registry that bridges the manifest-declared [InstallResultReceiver]
     * to the caller that initiated the installation.
     */
    object ResultRegistry {
        private val callbacks = ConcurrentHashMap<Int, (InstallResult) -> Unit>()

        fun register(sessionId: Int, callback: (InstallResult) -> Unit) {
            callbacks[sessionId] = callback
        }

        fun deliver(sessionId: Int, result: InstallResult) {
            callbacks.remove(sessionId)?.invoke(result)
        }

        fun unregister(sessionId: Int) {
            callbacks.remove(sessionId)
        }
    }

    fun isInstallCapable(): Boolean {
        return if (Build.VERSION.SDK_INT >= 26) {
            true
        } else {
            context.packageManager.canRequestPackageInstalls()
        }
    }

    /**
     * Launch the official install flow for a verified APK.
     */
    fun install(apkFile: File, onResult: (InstallResult) -> Unit) {
        if (!apkFile.exists()) {
            onResult(InstallResult.Failure("APK file not found"))
            return
        }
        if (Build.VERSION.SDK_INT >= 26) {
            installViaSession(apkFile, onResult)
        } else {
            installViaIntent(apkFile, onResult)
        }
    }

    private fun installViaSession(apkFile: File, onResult: (InstallResult) -> Unit) {
        try {
            val pm = context.packageManager
            val installer = pm.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(BuildConfig.APPLICATION_ID)
                setInstallFlags(PackageInstaller.SessionParams.INSTALL_FLAG_KEEP_DATA)
            }
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            try {
                session.openWrite("calcx.apk", 0, apkFile.length()).use { out ->
                    FileInputStream(apkFile).use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                        }
                    }
                    session.fsync(out)
                }
            } finally {
                session.close()
            }

            ResultRegistry.register(sessionId, onResult)

            val intent = Intent(context, InstallResultReceiver::class.java).apply {
                action = InstallResultReceiver.ACTION_INSTALL_RESULT
                putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
                putExtra(InstallResultReceiver.EXTRA_PACKAGE, BuildConfig.APPLICATION_ID)
            }
            val pending = android.app.PendingIntent.getBroadcast(
                context,
                sessionId,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                    android.app.PendingIntent.FLAG_IMMUTABLE
            )
            // This shows the official Android system confirmation dialog.
            session.commit(pending.intentSender)
        } catch (e: Exception) {
            onResult(InstallResult.Failure("Install failed: ${e.message}"))
        }
    }

    private fun installViaIntent(apkFile: File, onResult: (InstallResult) -> Unit) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = uri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            onResult(InstallResult.Failure("Could not launch installer: ${e.message}"))
        }
    }
}
