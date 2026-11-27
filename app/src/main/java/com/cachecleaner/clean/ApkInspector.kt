package com.cachecleaner.clean

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

/**
 * An APK in Download counts as obsolete when its app is already installed at the same or a
 * newer version, or when the file can't be parsed (broken or truncated download).
 *
 * Installed apps are visible through the launcher <queries> entry in the manifest, not
 * QUERY_ALL_PACKAGES. An APK for an app without a launcher icon looks "not installed" and is kept.
 */
class ApkInspector(private val pm: PackageManager) {

    fun isObsolete(apk: File): Boolean {
        // A download still in progress would look like a broken APK.
        if (System.currentTimeMillis() - apk.lastModified() < FRESH_MS) return false
        val archive = archiveInfo(apk) ?: return true
        val installed = installedInfo(archive.packageName) ?: return false
        return PackageInfoCompat.getLongVersionCode(installed) >=
            PackageInfoCompat.getLongVersionCode(archive)
    }

    private fun archiveInfo(apk: File): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apk.path, 0)
        }
    }.getOrNull()

    private fun installedInfo(packageName: String): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
    }.getOrNull()

    private companion object {
        const val FRESH_MS = 10 * 60 * 1000L
    }
}
