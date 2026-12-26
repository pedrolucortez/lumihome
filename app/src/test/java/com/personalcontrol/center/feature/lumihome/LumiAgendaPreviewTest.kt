package com.personalcontrol.center.feature.lumihome

import com.personalcontrol.center.domain.model.CalendarEvent
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LumiAgendaPreviewTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val day = LocalDate.of(2026, 12, 26)
    private fun event(start: Long, end: Long, allDay: Boolean = false) = CalendarEvent(
        "1", "Calendar", "Event", null, null, start, end, allDay, false,
    )

    @Test fun includesOnlyEventsOverlappingToday() {
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(eventOccursOn(event(start, end), day, zone))
        assertTrue(eventOccursOn(event(start - 1000, start + 1000), day, zone))
        assertFalse(eventOccursOn(event(start - 1000, start), day, zone))
        assertFalse(eventOccursOn(event(end, end + 1000), day, zone))
    }

    @Test fun allDayEventsUseUtcDates() {
        val start = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertTrue(eventOccursOn(event(start, end, true), day, zone))
        assertFalse(eventOccursOn(event(start, end, true), day.minusDays(1), zone))
    }
}
