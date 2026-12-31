package com.personalcontrol.center.feature.redmine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RedmineDailyDateFormatTest {

    @Test
    fun formatsRelativeAndAbsoluteDatesInPortuguese() {
        val today = LocalDate.of(2026, 12, 31)

        val todayLabel = formatDailyHoursDateLabel(today, today)
        assertTrue("Expected Hoje prefix, got: $todayLabel", todayLabel.startsWith("Hoje · "))
        assertTrue(todayLabel.endsWith("31/12"))

        val yesterdayLabel = formatDailyHoursDateLabel(today.minusDays(1), today)
        assertTrue("Expected Ontem prefix, got: $yesterdayLabel", yesterdayLabel.startsWith("Ontem · "))
        assertTrue(yesterdayLabel.endsWith("30/12"))

        val twoDaysAgoLabel = formatDailyHoursDateLabel(today.minusDays(2), today)
        assertTrue("Expected Anteontem prefix, got: $twoDaysAgoLabel", twoDaysAgoLabel.startsWith("Anteontem · "))
        assertTrue(twoDaysAgoLabel.endsWith("29/12"))

        val olderLabel = formatDailyHoursDateLabel(LocalDate.of(2026, 12, 20), today)
        assertTrue("Expected 20/12/2026 in label, got: $olderLabel", olderLabel.endsWith("20/12/2026"))

        assertEquals("20/12/2026", formatDailyHoursShortDate(LocalDate.of(2026, 12, 20)))
    }
}
