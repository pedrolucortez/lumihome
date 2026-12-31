package com.personalcontrol.center.feature.redmine

import com.personalcontrol.center.integrations.redmine.unwrapWorkPayload
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class RedmineWorkFlowsTest {

    @Test
    fun `historical entry calculates duration and keeps the chosen date`() {
        val entry = parseRedmineTimeInput(41, "2026-12-18", "", " Revisão ", 7, "09:10", "10:40")

        assertEquals(LocalDate.of(2026, 12, 18), entry.date)
        assertEquals(1.5, entry.hours, 0.001)
        assertEquals("09:10", entry.start)
        assertEquals("10:40", entry.end)
        assertEquals("Revisão", entry.comments)
        assertEquals(7, entry.activityId)
    }

    @Test
    fun `editing a comment preserves hours that differ from the interval`() {
        val entry = parseRedmineTimeInput(41, "2026-12-18", "1,25", "Revisão", null, "09:10", "10:40")
        assertEquals(1.25, entry.hours, 0.001)
    }

    @Test
    fun `partial or inverted intervals never generate an entry`() {
        assertThrows(IllegalArgumentException::class.java) {
            parseRedmineTimeInput(41, "2026-12-18", "", "", null, "09:10", "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseRedmineTimeInput(41, "2026-12-18", "", "", null, "18:00", "09:00")
        }
    }

    @Test
    fun `rejects non-finite duration and invalid dates`() {
        assertThrows(IllegalArgumentException::class.java) {
            parseRedmineTimeInput(41, "2026-12-18", "NaN", "", null, "", "")
        }
        assertThrows(IllegalStateException::class.java) {
            parseRedmineTimeInput(41, "2026-02-30", "1", "", null, "", "")
        }
    }

    @Test
    fun `recognizes a Movidesk ticket from ID or contextualization link`() {
        assertEquals(534631, parseMovideskTicketId("#534631"))
        assertEquals(534631, parseMovideskTicketId("Ticket https://atendimento.demander.com.br/Ticket/Edit/534631?source=app"))
        assertNull(parseMovideskTicketId("https://other.example/Ticket/Edit/534631"))
        assertNull(parseMovideskTicketId("https://atendimento.demander.com.br/Ticket/Edit/534631abc"))
    }

    @Test
    fun `unwraps both structured and text-only tool envelopes`() {
        val ticket = Json.parseToJsonElement("""[{"id":534631,"redmineIssueId":196507}]""")
        val nested = Json.parseToJsonElement("""{"result":"[{\"id\":534631,\"redmineIssueId\":196507}]"}""")
        assertEquals(ticket, unwrapWorkPayload(nested))
        assertEquals(ticket, unwrapWorkPayload(ticket))
    }
}
