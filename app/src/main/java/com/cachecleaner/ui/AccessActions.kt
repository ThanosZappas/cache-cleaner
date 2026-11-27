package com.cachecleaner.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.cachecleaner.container
import com.cachecleaner.shizuku.ShizukuState
import com.cachecleaner.system.SystemScreens

/** One place for "ask for X" actions, so Home, Categories, Schedule and Settings behave the same. */
class AccessActions(
    val requestStorage: () -> Unit,
    val requestNotifications: () -> Unit,
    val openUsageAccess: () -> Unit,
    val shizuku: (ShizukuState) -> Unit,
)

@Composable
fun rememberAccessActions(): AccessActions {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val container = context.container

    // Android 8–10 only. "Don't ask again" makes the dialog return at once, so open app settings.
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        container.access.refresh()
        if (result.values.any { !it } && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_EXTERNAL_STORAGE)
        ) {
            SystemScreens.appDetails(context)
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        container.access.refresh()
        if (!granted && activity != null && Build.VERSION.SDK_INT >= 33 &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            SystemScreens.notifications(context)
        }
    }

    return remember(context, activity) {
        AccessActions(
            requestStorage = {
                if (Build.VERSION.SDK_INT >= 30) {
                    SystemScreens.allFilesAccess(context)
                } else {
                    storageLauncher.launch(
                        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    )
                }
            },
            requestNotifications = {
                val needsRuntime = Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                if (needsRuntime) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    SystemScreens.notifications(context)
                }
            },
            openUsageAccess = { SystemScreens.usageAccess(context) },
            shizuku = { state ->
                when (state) {
                    ShizukuState.NotInstalled, ShizukuState.Outdated -> SystemScreens.shizukuGuide(context)
                    ShizukuState.NeedsPermission -> container.shizuku.requestPermission()
                    ShizukuState.NotRunning, ShizukuState.Denied, ShizukuState.Ready -> SystemScreens.shizukuApp(context)
                }
            },
        )
    }
}
