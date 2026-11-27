package com.cachecleaner.schedule

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cachecleaner.clean.Category
import com.cachecleaner.container

class CleanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val c = applicationContext.container
        try {
            val settings = c.settings.current()
            c.shizuku.awaitBinder()
            val scan = c.engine.scan()
            // APKs and empty folders need the user's confirmation, which a background run can't ask for.
            val result = c.engine.clean(scan, settings.enabled - Category.needsConfirmation)
            if (settings.notifyOnScheduledClean) c.notifier.scheduledCleanFinished(result)
        } finally {
            c.scheduler.scheduleAfterRun()
        }
        return Result.success()
    }
}
