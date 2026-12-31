package com.personalcontrol.center.feature.dashboard

import com.personalcontrol.center.domain.model.CalendarEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class MesaUpcomingEventTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val holiday = event("holiday", "2026-12-31T00:00:00Z", "2027-01-01T00:00:00Z", allDay = true)

    @Test
    fun `an all-day holiday does not hide the next appointment`() {
        val meeting = event("meeting", "2027-01-04T15:00:00Z", "2027-01-04T16:00:00Z")
        val later = event("later", "2027-01-05T15:00:00Z", "2027-01-05T16:00:00Z")

        assertEquals(meeting, nextMesaEvent(listOf(holiday, later, meeting), ms("2026-12-31T14:00:00Z"), zone))
    }

    @Test
    fun `an all-day event stays visible until midnight in the device zone`() {
        assertEquals(holiday, nextMesaEvent(listOf(holiday), ms("2027-01-01T02:30:00Z"), zone))
        assertNull(nextMesaEvent(listOf(holiday), ms("2027-01-01T03:00:00Z"), zone))
    }

    private fun event(id: String, starts: String, ends: String, allDay: Boolean = false) = CalendarEvent(
        id = id,
        calendarName = "Agenda",
        title = id,
        location = null,
        meetingLink = null,
        startTimeMs = ms(starts),
        endTimeMs = ms(ends),
        isAllDay = allDay,
        isImportant = false,
    )

    private fun ms(value: String) = Instant.parse(value).toEpochMilli()
}
