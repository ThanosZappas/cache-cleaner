package com.cachecleaner.schedule

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.cachecleaner.data.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Scheduled cleans are a chain of one-time WorkManager jobs: each run enqueues the next one.
 * That keeps runs anchored to the chosen wall-clock time, unlike periodic work, which drifts.
 * WorkManager persists jobs and restores them after a reboot.
 */
class CleanScheduler(private val context: Context, private val settings: SettingsRepository) {
    private val workManager get() = WorkManager.getInstance(context)

    /** When the pending scheduled clean is due, in epoch millis, or null. */
    val nextRun: Flow<Long?> = workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME).map { infos ->
        infos.filter { it.state == WorkInfo.State.ENQUEUED }
            .map { it.nextScheduleTimeMillis }
            .filter { it != Long.MAX_VALUE }
            .minOrNull()
    }

    /** After the user edits the schedule: replace whatever was pending. */
    fun apply(config: ScheduleConfig) {
        val delay = delayUntilNext(config, Instant.now())
        if (delay == null) workManager.cancelUniqueWork(WORK_NAME) else enqueue(delay, ExistingWorkPolicy.REPLACE)
    }

    /** On app start: restore a lost chain, leave a pending one alone. */
    suspend fun ensureScheduled() {
        delayUntilNext(settings.current().schedule, Instant.now())?.let { enqueue(it, ExistingWorkPolicy.KEEP) }
    }

    /**
     * From inside the running worker. APPEND makes the next job wait for this one to finish;
     * REPLACE would cancel the job that is running right now.
     */
    suspend fun scheduleAfterRun() {
        // A minute of slack so a run that starts a moment early isn't scheduled again immediately.
        delayUntilNext(settings.current().schedule, Instant.now().plusSeconds(60))
            ?.let { enqueue(it, ExistingWorkPolicy.APPEND_OR_REPLACE) }
    }

    private fun delayUntilNext(config: ScheduleConfig, from: Instant): Long? =
        config.nextRun(from, ZoneId.systemDefault())?.let { Duration.between(Instant.now(), it).toMillis().coerceAtLeast(0) }

    private fun enqueue(delayMs: Long, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<CleanWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, policy, request)
    }

    private companion object {
        const val WORK_NAME = "scheduled_clean"
    }
}
