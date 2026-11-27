package com.cachecleaner.system

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Permission and background-limit snapshot. Refreshed on every resume, since all can change in system settings. */
data class AccessStatus(
    val storage: Boolean,
    val usage: Boolean,
    val notifications: Boolean,
    /** Background use blocked by the user or the OS: scheduled cleans won't run. */
    val backgroundRestricted: Boolean,
)

class AccessChecker(private val context: Context) {
    private val _status = MutableStateFlow(read())
    val status: StateFlow<AccessStatus> = _status.asStateFlow()

    fun refresh() {
        _status.value = read()
    }

    private fun read() = AccessStatus(
        storage = hasStorageAccess(),
        usage = hasUsageAccess(),
        notifications = hasNotificationAccess(),
        backgroundRestricted = isBackgroundRestricted(),
    )

    fun hasStorageAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            granted(Manifest.permission.READ_EXTERNAL_STORAGE) && granted(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }

    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            granted(Manifest.permission.PACKAGE_USAGE_STATS)
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun hasNotificationAccess(): Boolean =
        (Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun isBackgroundRestricted(): Boolean {
        if (Build.VERSION.SDK_INT < 28) return false
        val restricted = context.getSystemService(ActivityManager::class.java).isBackgroundRestricted
        val bucketRestricted = Build.VERSION.SDK_INT >= 30 &&
            context.getSystemService(UsageStatsManager::class.java).appStandbyBucket ==
            UsageStatsManager.STANDBY_BUCKET_RESTRICTED
        return restricted || bucketRestricted
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
