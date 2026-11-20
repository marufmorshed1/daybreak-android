package com.daybreak.alarm.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class AlarmSchedule(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int,
    val minute: Int,
    val label: String = "Alarm",
    /** Calendar day values: Sunday=1 through Saturday=7. */
    val days: List<Int> = emptyList(),
    val enabled: Boolean = true,
    val tone: String = "Dawn",
    val snoozeMinutes: Int = 9,
    val vibrate: Boolean = true,
    val gentleRise: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val timeText: String
        get() = LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("h:mm"))

    val period: String
        get() = if (hour < 12) "AM" else "PM"

    val repeatText: String
        get() = when {
            days.isEmpty() -> "Once"
            days.size == 7 -> "Every day"
            days.toSet() == setOf(2, 3, 4, 5, 6) -> "Weekdays"
            days.toSet() == setOf(1, 7) -> "Weekends"
            else -> DAY_ORDER.filter { it.first in days }.joinToString(" · ") { it.second }
        }

    fun nextEpochMillis(now: LocalDateTime = LocalDateTime.now()): Long? {
        if (!enabled) return null
        val localTime = LocalTime.of(hour, minute)
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val calendarDay = date.dayOfWeek.value % 7 + 1
            if (days.isNotEmpty() && calendarDay !in days) continue
            val candidate = date.atTime(localTime)
            if (candidate.isAfter(now)) return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        return null
    }

    companion object {
        val DAY_ORDER = listOf(2 to "M", 3 to "T", 4 to "W", 5 to "T", 6 to "F", 7 to "S", 1 to "S")
    }
}
