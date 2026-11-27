package com.cachecleaner

import com.cachecleaner.schedule.Repeat
import com.cachecleaner.schedule.ScheduleConfig
import com.cachecleaner.schedule.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ScheduleConfigTest {
    private val zone = ZoneId.of("Europe/Athens")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant()

    @Test fun offHasNoRun() {
        assertNull(ScheduleConfig().nextRun(at("2026-11-27T10:00"), zone))
    }

    @Test fun dailyLaterToday() {
        val cfg = ScheduleConfig(mode = ScheduleMode.DAILY, dailyMinuteOfDay = 18 * 60)
        assertEquals(at("2026-11-27T18:00"), cfg.nextRun(at("2026-11-27T10:00"), zone))
    }

    @Test fun dailyAlreadyPassedGoesToTomorrow() {
        val cfg = ScheduleConfig(mode = ScheduleMode.DAILY, dailyMinuteOfDay = 3 * 60)
        assertEquals(at("2026-11-28T03:00"), cfg.nextRun(at("2026-11-27T03:00"), zone))
    }

    @Test fun dailyKeepsWallClockAcrossDst() {
        // Athens leaves summer time on 2026-10-25 at 04:00.
        val cfg = ScheduleConfig(mode = ScheduleMode.DAILY, dailyMinuteOfDay = 3 * 60)
        assertEquals(at("2026-10-26T03:00"), cfg.nextRun(at("2026-10-25T12:00"), zone))
    }

    @Test fun customFutureOneOff() {
        val start = at("2026-12-01T09:30")
        val cfg = ScheduleConfig(mode = ScheduleMode.CUSTOM, customAt = start.toEpochMilli())
        assertEquals(start, cfg.nextRun(at("2026-11-27T10:00"), zone))
    }

    @Test fun customPastOneOffIsDone() {
        val cfg = ScheduleConfig(mode = ScheduleMode.CUSTOM, customAt = at("2026-11-01T09:30").toEpochMilli())
        assertNull(cfg.nextRun(at("2026-11-27T10:00"), zone))
    }

    @Test fun customRepeatStepsPastNow() {
        val cfg = ScheduleConfig(
            mode = ScheduleMode.CUSTOM,
            customAt = at("2026-11-01T09:30").toEpochMilli(),
            repeat = Repeat.WEEKLY,
        )
        assertEquals(at("2026-11-29T09:30"), cfg.nextRun(at("2026-11-27T10:00"), zone))
    }

    @Test fun customRepeat12Hours() {
        val cfg = ScheduleConfig(
            mode = ScheduleMode.CUSTOM,
            customAt = at("2026-11-27T01:00").toEpochMilli(),
            repeat = Repeat.HOURS_12,
        )
        assertEquals(at("2026-11-27T13:00"), cfg.nextRun(at("2026-11-27T10:00"), zone))
    }

    @Test fun unsetCustomHasNoRun() {
        assertNull(ScheduleConfig(mode = ScheduleMode.CUSTOM).nextRun(at("2026-11-27T10:00"), zone))
    }
}
