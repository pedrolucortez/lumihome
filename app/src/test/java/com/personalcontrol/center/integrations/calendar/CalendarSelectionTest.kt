package com.personalcontrol.center.integrations.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarSelectionTest {
    @Test
    fun `stale native calendar identifiers do not hide visible calendars`() {
        val visible = setOf("local_2", "local_4")
        assertEquals(visible, selectVisibleCalendars(setOf("local_1", "legacy@example.com"), visible))
    }

    @Test
    fun `a still visible selection retains the existing filter`() {
        val visible = setOf("local_2", "local_4")
        assertEquals(setOf("local_4"), selectVisibleCalendars(setOf("local_1", "local_4"), visible))
    }
}
