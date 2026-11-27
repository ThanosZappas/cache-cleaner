package com.cachecleaner.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.cachecleaner.shizuku.ShizukuManager

/** Intents for system and OEM settings pages. Each has fallbacks; OEMs move these around. */
object SystemScreens {
    const val SHIZUKU_GUIDE = "https://shizuku.rikka.app/guide/setup/"

    val isXiaomi: Boolean
        get() = listOf(Build.MANUFACTURER, Build.BRAND).any {
            it.equals("xiaomi", true) || it.equals("redmi", true) || it.equals("poco", true)
        }

    fun allFilesAccess(context: Context) {
        if (Build.VERSION.SDK_INT < 30) return appDetails(context)
        context.openFirst(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, context.packageUri),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
            appDetailsIntent(context),
        )
    }

    fun usageAccess(context: Context) = context.openFirst(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, context.packageUri),
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        appDetailsIntent(context),
    )

    fun notifications(context: Context) = context.openFirst(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        appDetailsIntent(context),
    )

    fun appDetails(context: Context) = context.openFirst(appDetailsIntent(context))

    fun shizukuGuide(context: Context) = context.openFirst(Intent(Intent.ACTION_VIEW, SHIZUKU_GUIDE.toUri()))

    fun shizukuApp(context: Context) = context.openFirst(
        context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE),
        Intent(Intent.ACTION_VIEW, SHIZUKU_GUIDE.toUri()),
    )

    /** MIUI / HyperOS "Autostart" list; without it, jobs may not be restored after a reboot. */
    fun xiaomiAutostart(context: Context) = context.openFirst(
        Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        appDetailsIntent(context),
    )

    /** MIUI / HyperOS per-app battery saver ("No restrictions"). */
    fun xiaomiBattery(context: Context) = context.openFirst(
        Intent().setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            .putExtra("package_name", context.packageName)
            .putExtra("package_label", context.applicationInfo.loadLabel(context.packageManager)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        appDetailsIntent(context),
    )

    private fun appDetailsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.packageUri)

    private val Context.packageUri get() = "package:$packageName".toUri()

    /** Starts the first intent that works. OEM screens may be missing or not exported. */
    private fun Context.openFirst(vararg intents: Intent?) {
        for (intent in intents.filterNotNull()) {
            try {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }
}
