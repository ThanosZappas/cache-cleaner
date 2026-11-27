package com.cachecleaner

import android.app.Application
import android.content.Context
import kotlinx.coroutines.launch

class CacheCleanerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannel()
        container.shizuku.start()
        // Recreates the scheduled clean if the chain was lost (e.g. app was force-stopped).
        container.appScope.launch { container.scheduler.ensureScheduled() }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as CacheCleanerApp).container
