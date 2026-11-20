package com.daybreak.alarm.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class AlarmScheduleTest {
    @Test
    fun oneTimeAlarmUsesTodayWhenItsTimeIsStillAhead() {
        val now = LocalDateTime.of(2026, 11, 23, 6, 50)
        val alarm = AlarmSchedule(hour = 7, minute = 0)

        assertEquals(expected(now, 0, 7, 0), alarm.nextEpochMillis(now))
    }

    @Test
    fun oneTimeAlarmMovesToTomorrowAfterItsTimePasses() {
        val now = LocalDateTime.of(2026, 11, 23, 7, 1)
        val alarm = AlarmSchedule(hour = 7, minute = 0)

        assertEquals(expected(now, 1, 7, 0), alarm.nextEpochMillis(now))
    }

    @Test
    fun recurringAlarmUsesTheNextMatchingWeekday() {
        // Monday, after this week's alarm time.
        val now = LocalDateTime.of(2026, 11, 23, 8, 0)
        val weekdays = AlarmSchedule(hour = 7, minute = 0, days = listOf(2, 3, 4, 5, 6))

        assertEquals(expected(now, 1, 7, 0), weekdays.nextEpochMillis(now))
    }

    @Test
    fun disabledAlarmHasNoNextOccurrence() {
        val now = LocalDateTime.of(2026, 11, 23, 6, 50)
        val disabled = AlarmSchedule(hour = 7, minute = 0, enabled = false)

        assertEquals(null, disabled.nextEpochMillis(now))
    }

    private fun expected(now: LocalDateTime, daysAhead: Long, hour: Int, minute: Int): Long =
        now.toLocalDate().plusDays(daysAhead).atTime(LocalTime.of(hour, minute))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
