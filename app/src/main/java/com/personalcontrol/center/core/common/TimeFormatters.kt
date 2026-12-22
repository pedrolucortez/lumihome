package com.personalcontrol.center.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object TimeFormatters {
    private val localePtBr: Locale = Locale.forLanguageTag("pt-BR")
    private val clockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", localePtBr)
    private val clockSecondsFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", localePtBr)
    private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", localePtBr)
    private val dotDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", localePtBr)
    private val weekdayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", localePtBr)
    private val weekdayShortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", localePtBr)
    private val dayNumberFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd", localePtBr)
    private val monthShortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", localePtBr)
    private val monthFullFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM", localePtBr)

    fun formatClock(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(clockFormatter)

    fun formatClockWithSeconds(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(clockSecondsFormatter)

    fun formatShortDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(shortDateFormatter)
            .replaceFirstChar { it.titlecase(localePtBr) }

    fun formatDotDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dotDateFormatter)

    fun formatWeekday(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(weekdayFormatter)
            .replaceFirstChar { it.titlecase(localePtBr) }

    fun formatWeekdayShort(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).format(weekdayShortFormatter)
            .replace(".", "")
            .replaceFirstChar { it.titlecase(localePtBr) }

    fun formatDayNumber(date: LocalDate): String = date.format(dayNumberFormatter)

    fun formatMonthShort(date: LocalDate): String =
        date.format(monthShortFormatter).replace(".", "").uppercase(localePtBr)

    fun formatMonthFull(date: LocalDate): String =
        date.format(monthFullFormatter).replaceFirstChar { it.titlecase(localePtBr) }

    fun formatRelative(timestampMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs == null || timestampMs <= 0L) return "Nunca"
        val diffSeconds = (nowMs - timestampMs) / 1000L
        val absSeconds = abs(diffSeconds)
        return when {
            absSeconds < 45L -> "agora"
            absSeconds < 3600L -> {
                val mins = (absSeconds / 60L).coerceAtLeast(1L)
                if (diffSeconds >= 0) "há ${mins}min" else "em ${mins}min"
            }
            absSeconds < 86_400L -> {
                val hours = absSeconds / 3600L
                if (diffSeconds >= 0) "há ${hours}h" else "em ${hours}h"
            }
            else -> {
                val days = absSeconds / 86_400L
                if (diffSeconds >= 0) "há ${days}d" else "em ${days}d"
            }
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        val safeSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val minutes = safeSeconds / 60L
        val seconds = safeSeconds % 60L
        return "%d:%02d".format(localePtBr, minutes, seconds)
    }

    fun formatMinutesAsHours(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatTokenCount(tokens: Long): String = when {
        tokens >= 1_000_000L -> String.format(localePtBr, "%.2fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> String.format(localePtBr, "%.1fk", tokens / 1_000.0)
        else -> tokens.toString()
    }
}
