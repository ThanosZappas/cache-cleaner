package com.cachecleaner.schedule

import androidx.annotation.StringRes
import com.cachecleaner.R
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class ScheduleMode { OFF, DAILY, CUSTOM }

enum class Repeat(val amount: Long, val unit: ChronoUnit, @StringRes val label: Int) {
    NONE(0, ChronoUnit.DAYS, R.string.repeat_none),
    HOURS_12(12, ChronoUnit.HOURS, R.string.repeat_12h),
    DAILY(1, ChronoUnit.DAYS, R.string.repeat_daily),
    DAYS_3(3, ChronoUnit.DAYS, R.string.repeat_3d),
    WEEKLY(7, ChronoUnit.DAYS, R.string.repeat_weekly),
    WEEKS_2(14, ChronoUnit.DAYS, R.string.repeat_2w),
    DAYS_30(30, ChronoUnit.DAYS, R.string.repeat_30d),
}

/** All fields are kept when the mode changes, so switching back restores the user's choice. */
data class ScheduleConfig(
    val mode: ScheduleMode = ScheduleMode.OFF,
    val dailyMinuteOfDay: Int = DEFAULT_MINUTE,
    /** Epoch millis of the custom one-off; 0 until the user picks one. */
    val customAt: Long = 0L,
    val repeat: Repeat = Repeat.NONE,
) {
    /** Next run strictly after [now], or null when nothing is left to run. */
    fun nextRun(now: Instant, zone: ZoneId): Instant? = when (mode) {
        ScheduleMode.OFF -> null
        ScheduleMode.DAILY -> {
            val time = LocalTime.of(dailyMinuteOfDay / 60, dailyMinuteOfDay % 60)
            val today = now.atZone(zone).toLocalDate()
            val candidate = ZonedDateTime.of(today, time, zone).toInstant()
            if (candidate.isAfter(now)) candidate else ZonedDateTime.of(today.plusDays(1), time, zone).toInstant()
        }
        ScheduleMode.CUSTOM -> {
            val start = Instant.ofEpochMilli(customAt)
            when {
                customAt == 0L -> null
                start.isAfter(now) -> start
                repeat == Repeat.NONE -> null
                else -> {
                    // Stepping in zoned time keeps day-based repeats at the same wall-clock time across DST.
                    var t = start.atZone(zone)
                    while (!t.toInstant().isAfter(now)) t = t.plus(repeat.amount, repeat.unit)
                    t.toInstant()
                }
            }
        }
    }

    companion object {
        const val DEFAULT_MINUTE = 3 * 60 // 03:00, usually while the phone charges

        /** Default for a fresh custom schedule: tomorrow at the daily time. */
        fun defaultCustomAt(now: Instant, zone: ZoneId, minuteOfDay: Int): Long =
            ZonedDateTime.of(
                now.atZone(zone).toLocalDate().plusDays(1),
                LocalTime.of(minuteOfDay / 60, minuteOfDay % 60),
                zone,
            ).toInstant().toEpochMilli()
    }
}
