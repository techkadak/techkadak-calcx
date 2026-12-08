package com.calcx.app.update

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Verifies a downloaded APK before it is installed:
 *  - SHA-256 checksum against the trusted manifest
 *  - package name + version match the manifest and the installed app
 *  - signing certificate matches the currently installed CALCX certificate
 */
@Singleton
class ApkVerifier @Inject constructor(
    @ApplicationContext private val context: Context
) {

    sealed class VerificationResult {
        data class Success(val packageName: String) : VerificationResult()
        data class Error(val message: String) : VerificationResult()
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verify(
        apkFile: File,
        manifest: UpdateManifest
    ): VerificationResult {
        if (!apkFile.exists() || apkFile.length() <= 0) {
            return VerificationResult.Error("APK file missing or empty")
        }

        // 1. File integrity
        val actualSha = sha256(apkFile)
        if (!actualSha.equals(manifest.sha256, ignoreCase = true)) {
            return VerificationResult.Error(
                "Checksum mismatch. Expected ${manifest.sha256}, got $actualSha"
            )
        }

        // 2. Installed app identity
        val installedPkg = context.packageName
        val installedVersionCode = try {
            context.packageManager.getPackageInfo(installedPkg, 0).longVersionCode.toInt()
        } catch (e: PackageManager.NameNotFoundException) {
            return VerificationResult.Error("Installed package not found")
        }

        // 3. Reject downgrade
        if (manifest.versionCode <= installedVersionCode) {
            return VerificationResult.Error("Version downgrade blocked (${manifest.versionCode} <= $installedVersionCode)")
        }

        // 4. Package name must match the installed app
        if (manifest.packageName != installedPkg) {
            return VerificationResult.Error("Package name mismatch (${manifest.packageName} vs $installedPkg)")
        }

        // 5. Signing certificate must match the installed app
        val dlCert = readSigningCertificate(apkFile)
        val installedCert = readInstalledSigningCertificate()
        if (dlCert == null || installedCert == null) {
            return VerificationResult.Error("Could not read signing certificate")
        }
        if (dlCert != installedCert) {
            return VerificationResult.Error("APK is signed by a different certificate")
        }

        // 6. Verify manifest's expected certificate if provided
        if (manifest.signingCertificateSha256.isNotBlank() &&
            manifest.signingCertificateSha256.compareTo(dlCert, ignoreCase = true) != 0
        ) {
            return VerificationResult.Error("Certificate does not match expected fingerprint")
        }

        return VerificationResult.Success(installedPkg)
    }

    private fun readInstalledSigningCertificate(): String? {
        return try {
            val pm = context.packageManager
            val info = if (android.os.Build.VERSION.SDK_INT >= 28) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)

            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
            val sigs = if (android.os.Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION") info.signatures
            }
            sigs?.firstOrNull()?.let { sha256(it.toByteArray()) }
        } catch (e: Exception) {
            null
        }
    }

    /** Read cert from a downloaded APK via PackageParser (best-effort). */
    private fun readSigningCertificate(apkFile: File): String? {
        return try {
            val pm = context.packageManager
            val pkgInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
                ?: pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            if (pkgInfo == null) return null
            @Suppress("DEPRECATION")
            val sigs = if (android.os.Build.VERSION.SDK_INT >= 28) {
                pkgInfo.signingInfo?.apkContentsSigners
            } else {
                pkgInfo.signatures
            }
            sigs?.firstOrNull()?.let { sha256(it.toByteArray()) }
        } catch (e: Exception) {
            null
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    @Suppress("unused")
    private fun signatureToHex(sig: Signature): String = sha256(sig.toByteArray())
}
