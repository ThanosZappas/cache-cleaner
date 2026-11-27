package com.cachecleaner

import android.app.Application
import com.cachecleaner.clean.CleanEngine
import com.cachecleaner.data.SettingsRepository
import com.cachecleaner.schedule.CleanScheduler
import com.cachecleaner.schedule.Notifier
import com.cachecleaner.shizuku.ShizukuManager
import com.cachecleaner.system.AccessChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hand-wired dependencies; one instance per process. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsRepository(app)
    val access = AccessChecker(app)
    val shizuku = ShizukuManager(app)
    val engine = CleanEngine(app, access, shizuku)
    val scheduler = CleanScheduler(app, settings)
    val notifier = Notifier(app, access)
}
