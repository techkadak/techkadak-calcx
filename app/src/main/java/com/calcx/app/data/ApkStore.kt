package com.calcx.app.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores downloaded APK files and temporary .part files in a cache location
 * controlled by the app. Only fully verified APKs are moved to the final path.
 */
@Singleton
class ApkStore @Inject constructor(@ApplicationContext context: Context) {

    private val root: File = File(context.cacheDir, "update").apply { mkdirs() }

    /** Directory for partial downloads (.part). */
    val partialDir: File get() = File(root, "partial").apply { mkdirs() }

    /** Directory for verified, install-ready APKs. */
    val readyDir: File get() = File(root, "ready").apply { mkdirs() }

    fun partialFile(versionCode: Int): File = File(partialDir, "calcx-$versionCode.apk.part")

    fun readyFile(versionCode: Int): File = File(readyDir, "calcx-$versionCode.apk")

    fun availableBytes(): Long = root.usableSpace

    fun clearTemporary() {
        partialDir.listFiles()?.forEach { it.delete() }
        // Keep ready APKs; only clear partial fragments.
    }

    fun clearAll() {
        root.listFiles()?.forEach { it.deleteRecursively() }
    }
}
