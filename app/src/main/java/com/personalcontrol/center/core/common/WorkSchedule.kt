package com.personalcontrol.center.core.common

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Work vs. Night/Personal schedule helper (weekdays 08–18 = Trabalho by default). */
object WorkSchedule {
    fun isWorkTime(
        nowMs: Long,
        startHour: Int = 8,
        endHour: Int = 18,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone)
        if (dt.dayOfWeek == DayOfWeek.SATURDAY || dt.dayOfWeek == DayOfWeek.SUNDAY) return false
        return dt.hour in startHour until endHour
    }

    fun isWeekday(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val d = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone).dayOfWeek
        return d != DayOfWeek.SATURDAY && d != DayOfWeek.SUNDAY
    }

    /** True once the configured end-of-day time is reached on a weekday. */
    fun isEndOfDayWindow(
        nowMs: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone)
        if (!isWeekday(nowMs, zone)) return false
        val minutesNow = dt.hour * 60 + dt.minute
        return minutesNow >= hour * 60 + minute && dt.hour < 23
    }

    /** Hours still missing to reach the daily goal, rounded UP to 15-min blocks. */
    fun remainingHours(logged: Double, goal: Double): Double {
        val missing = (goal - logged).coerceAtLeast(0.0)
        if (missing <= 0.0) return 0.0
        return kotlin.math.ceil(missing * 4.0) / 4.0
    }
}
