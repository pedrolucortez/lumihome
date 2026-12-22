package com.personalcontrol.center

import com.personalcontrol.center.core.common.ChatGptAppLauncher
import com.personalcontrol.center.core.common.PomodoroPreset
import com.personalcontrol.center.core.common.PomodoroState
import com.personalcontrol.center.core.design.extractDominantColorFromPixels
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.withoutPasswordList
import com.personalcontrol.center.feature.dashboard.findImminentMeeting
import com.personalcontrol.center.integrations.gmail.GmailAlertSnapshot
import com.personalcontrol.center.integrations.gmail.GmailNotificationItem
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardUxEnhancementsTest {

    @Test
    fun `extractDominantColorFromPixels returns vibrant accent for green pixels`() {
        val green = 0xFF1DB954.toInt()
        val pixels = IntArray(24) { green }
        val color = extractDominantColorFromPixels(pixels)
        assertNotNull(color)
        assertTrue(color!!.green > color.red && color.green > color.blue)
    }

    @Test
    fun `extractDominantColorFromPixels returns null for pure black or gray`() {
        val pixels = intArrayOf(0xFF000000.toInt(), 0xFF111111.toInt(), 0xFF888888.toInt(), 0xFFFFFFFF.toInt())
        assertNull(extractDominantColorFromPixels(pixels))
    }

    @Test
    fun `findImminentMeeting matches meeting 3 min away with link`() {
        val now = 1_700_000_000_000L
        val soon = CalendarEvent(
            id = "soon",
            calendarName = "Trabalho",
            title = "Daily",
            location = null,
            meetingLink = "https://meet.google.com/abc-defg-hij",
            startTimeMs = now + 180_000L,
            endTimeMs = now + 1_080_000L,
            isAllDay = false,
            isImportant = true,
        )
        val later = CalendarEvent(
            id = "later",
            calendarName = "Trabalho",
            title = "Review",
            location = null,
            meetingLink = "https://meet.google.com/xyz-uvwx-rst",
            startTimeMs = now + 1_200_000L,
            endTimeMs = now + 3_000_000L,
            isAllDay = false,
            isImportant = false,
        )
        val noLink = CalendarEvent(
            id = "nolink",
            calendarName = "Pessoal",
            title = "Cafe",
            location = null,
            meetingLink = null,
            startTimeMs = now + 60_000L,
            endTimeMs = now + 600_000L,
            isAllDay = false,
            isImportant = false,
        )
        assertEquals("soon", findImminentMeeting(listOf(later, noLink, soon), now)?.id)
        assertNull(findImminentMeeting(listOf(later, noLink), now))
    }

    @Test
    fun `buildDailySummaryPrompt never includes the senha list`() {
        val prompt = ChatGptAppLauncher.buildDailySummaryPrompt(
            events = emptyList(),
            issues = emptyList(),
            reminders = listOf(
                Reminder(title = "Pagar boleto", category = "Pessoal"),
                Reminder(title = "segredo-123", category = "senha"),
                Reminder(title = "outro-segredo", category = "Senha"),
            ),
        )
        assertTrue(prompt.contains("Pagar boleto"))
        assertTrue(!prompt.contains("segredo-123"))
        assertTrue(!prompt.contains("outro-segredo"))
    }

    @Test
    fun `withoutPasswordList removes only the senha list`() {
        val all = listOf(
            Reminder(title = "a", category = "Trabalho"),
            Reminder(title = "b", category = "SENHA"),
        )
        assertEquals(listOf("a"), all.withoutPasswordList().map { it.title })
    }

    @Test
    fun `buildDailySummaryPrompt includes weather and gmail when available`() {
        val prompt = ChatGptAppLauncher.buildDailySummaryPrompt(
            events = emptyList(),
            issues = listOf(
                RedmineIssue(
                    id = 42,
                    projectName = "PCC",
                    subject = "Ajustar painel",
                    statusName = "Em andamento",
                    priorityName = "Alta",
                    priorityWeight = 4,
                    assignedToName = "Pedro",
                    dueDateMs = null,
                    doneRatio = 50,
                    issueUrl = null,
                    isAssignedToMe = true,
                ),
            ),
            reminders = listOf(Reminder(title = "Revisar PR")),
            weather = WeatherSnapshot(
                city = "Natal",
                tempC = 30,
                feelsLikeC = 32,
                minTempC = 24,
                maxTempC = 33,
                conditionLabel = "Limpo",
                conditionKind = WeatherConditionKind.CLEAR_DAY,
                updatedAtMs = 1L,
            ),
            gmail = GmailAlertSnapshot(
                items = listOf(
                    GmailNotificationItem(
                        key = "k1",
                        sender = "Equipe",
                        subject = "Deploy agendado",
                        snippet = "",
                        receivedAtMs = 1L,
                    ),
                ),
                unreadCount = 1,
            ),
        )
        assertTrue(prompt.contains("30°"))
        assertTrue(prompt.contains("Natal"))
        assertTrue(prompt.contains("Deploy agendado"))
        assertTrue(prompt.contains("#42"))
    }

    @Test
    fun `pomodoro suggestedLogHours maps preset duration`() {
        assertEquals(0.5, PomodoroState(preset = PomodoroPreset.FOCUS_25).suggestedLogHours(), 0.001)
        assertEquals(1.0, PomodoroState(preset = PomodoroPreset.FOCUS_50).suggestedLogHours(), 0.001)
    }

    @Test
    fun `buildSprintPriorityPrompt and buildNextMeetingPrompt include context`() {
        val sprintPrompt = ChatGptAppLauncher.buildSprintPriorityPrompt(
            listOf(
                RedmineIssue(
                    id = 101,
                    projectName = "PCC",
                    subject = "Corrigir sync",
                    statusName = "Novo",
                    priorityName = "Imediatamente",
                    priorityWeight = 5,
                    assignedToName = "Pedro",
                    dueDateMs = null,
                    doneRatio = 0,
                    issueUrl = null,
                    isAssignedToMe = true,
                ),
            ),
        )
        assertTrue(sprintPrompt.contains("#101"))
        assertTrue(sprintPrompt.contains("Corrigir sync"))

        val now = 1_700_000_000_000L
        val meetPrompt = ChatGptAppLauncher.buildNextMeetingPrompt(
            listOf(
                CalendarEvent(
                    id = "m1",
                    calendarName = "Trabalho",
                    title = "Planning",
                    location = null,
                    meetingLink = null,
                    startTimeMs = now + 600_000L,
                    endTimeMs = now + 2_400_000L,
                    isAllDay = false,
                    isImportant = true,
                ),
            ),
            now,
        )
        assertTrue(meetPrompt.contains("Planning"))
    }
}
