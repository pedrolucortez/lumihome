package com.personalcontrol.center.feature.redmine

import org.junit.Assert.assertEquals
import org.junit.Test

class RedmineTimerMathTest {
    private val minute = 60_000L

    @Test
    fun roundsUpToQuarterHoursWithAMinimum() {
        assertEquals(0.25, RedmineTimerMath.roundedHours(0), 0.0)
        assertEquals(0.25, RedmineTimerMath.roundedHours(40_000), 0.0)
        assertEquals(0.25, RedmineTimerMath.roundedHours(15 * minute), 0.0)
        assertEquals(0.5, RedmineTimerMath.roundedHours(16 * minute), 0.0)
        assertEquals(0.75, RedmineTimerMath.roundedHours(45 * minute), 0.0)
        assertEquals(1.0, RedmineTimerMath.roundedHours(60 * minute), 0.0)
        assertEquals(2.25, RedmineTimerMath.roundedHours(130 * minute), 0.0)
    }

    @Test
    fun negativeElapsedNeverProducesNegativeHours() {
        assertEquals(0.25, RedmineTimerMath.roundedHours(-5 * minute), 0.0)
    }

    @Test
    fun formatsHoursWithoutTrailingZeros() {
        assertEquals("1", RedmineTimerMath.formatHours(1.0))
        assertEquals("0.5", RedmineTimerMath.formatHours(0.5))
        assertEquals("0.25", RedmineTimerMath.formatHours(0.25))
        assertEquals("1.75", RedmineTimerMath.formatHours(1.75))
    }

    @Test
    fun formatsElapsedTime() {
        assertEquals("0m", RedmineTimerMath.formatElapsed(20_000))
        assertEquals("12m", RedmineTimerMath.formatElapsed(12 * minute))
        assertEquals("1h05m", RedmineTimerMath.formatElapsed(65 * minute))
    }
}
