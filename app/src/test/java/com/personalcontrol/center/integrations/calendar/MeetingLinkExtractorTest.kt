package com.personalcontrol.center.integrations.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeetingLinkExtractorTest {

    @Test
    fun extract_findsGoogleMeetTeamsAndZoomLinks() {
        assertEquals(
            "https://meet.google.com/abc-defg-hij",
            MeetingLinkExtractor.extract("Reunião em https://meet.google.com/abc-defg-hij.", null),
        )
        assertEquals(
            "https://teams.microsoft.com/l/meetup-join/123",
            MeetingLinkExtractor.extract(null, "https://teams.microsoft.com/l/meetup-join/123"),
        )
        assertEquals(
            "https://us02web.zoom.us/j/987654321",
            MeetingLinkExtractor.extract("Link: https://us02web.zoom.us/j/987654321)", null),
        )
    }

    @Test
    fun extract_returnsNullWhenNoMeetingLinkPresent() {
        assertNull(MeetingLinkExtractor.extract("Almoço no centro", "Av. Paulista"))
    }
}
