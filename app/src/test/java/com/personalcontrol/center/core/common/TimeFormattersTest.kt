package com.personalcontrol.center.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormattersTest {

    @Test
    fun formatDurationMs_formatsMinutesAndSeconds() {
        assertEquals("0:00", TimeFormatters.formatDurationMs(0L))
        assertEquals("0:45", TimeFormatters.formatDurationMs(45_000L))
        assertEquals("3:07", TimeFormatters.formatDurationMs(187_000L))
        assertEquals("0:00", TimeFormatters.formatDurationMs(-5_000L))
    }

    @Test
    fun formatMinutesAsHours_formatsCorrectly() {
        assertEquals("45m", TimeFormatters.formatMinutesAsHours(45))
        assertEquals("5h", TimeFormatters.formatMinutesAsHours(300))
        assertEquals("1h 30m", TimeFormatters.formatMinutesAsHours(90))
        assertEquals("0m", TimeFormatters.formatMinutesAsHours(-10))
    }

    @Test
    fun formatRelative_handlesPastAndFuture() {
        val now = 1_000_000_000L
        assertEquals("Nunca", TimeFormatters.formatRelative(null, now))
        assertEquals("agora", TimeFormatters.formatRelative(now - 10_000L, now))
        assertEquals("há 5min", TimeFormatters.formatRelative(now - 5 * 60_000L, now))
        assertEquals("há 2h", TimeFormatters.formatRelative(now - 2 * 3_600_000L, now))
        assertEquals("em 3h", TimeFormatters.formatRelative(now + 3 * 3_600_000L, now))
    }
}
