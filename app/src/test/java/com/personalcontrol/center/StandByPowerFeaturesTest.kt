package com.personalcontrol.center

import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.WorkSchedule
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.feature.dashboard.resolveCompactAgendaPreview
import com.personalcontrol.center.feature.redmine.RedmineFilterHelper
import com.personalcontrol.center.feature.redmine.RedmineFilters
import com.personalcontrol.center.feature.redmine.RedmineScope
import com.personalcontrol.center.feature.redmine.RedmineTaskTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class StandByPowerFeaturesTest {

    private fun utcMs(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun sampleIssue(
        id: Int,
        status: String,
        priorityWeight: Int = 2,
        isMine: Boolean = true,
        isWatched: Boolean = false,
        dueDateMs: Long? = null,
    ) = RedmineIssueDetail(
        id = id,
        projectName = "Demander",
        subject = "Task $id",
        description = "",
        statusName = status,
        statusId = if (status.contains("andamento", ignoreCase = true)) 2 else 1,
        priorityName = if (priorityWeight >= 4) "Alta" else "Normal",
        priorityWeight = priorityWeight,
        assignedToName = if (isMine) "Pedro" else "Outro",
        authorName = "Autor",
        createdAtMs = 0L,
        dueDateMs = dueDateMs,
        estimatedHours = null,
        spentHours = 0.0,
        doneRatio = 0,
        issueUrl = null,
        subtasks = emptyList(),
        journals = emptyList(),
        isAssignedToMe = isMine,
        isWatchedByMe = isWatched,
    )

    @Test
    fun redmineDefaultIntervalIs15Seconds() {
        assertEquals(15, UserPreferences.DEFAULT_SYNC_INTERVALS[ServiceType.REDMINE])
    }

    @Test
    fun redmineTabsFilterIssuesAccurately() {
        val now = 10_000L
        val issues = listOf(
            sampleIssue(1, "Em andamento", priorityWeight = 2, isMine = true),
            sampleIssue(2, "Novo", priorityWeight = 5, isMine = true),
            sampleIssue(3, "Novo", priorityWeight = 2, isMine = true, dueDateMs = 5_000L),
            sampleIssue(4, "Novo", priorityWeight = 2, isMine = false, isWatched = true),
            sampleIssue(5, "Em andamento", priorityWeight = 2, isMine = false),
        )

        assertEquals(listOf(1), RedmineFilterHelper.apply(issues, RedmineFilters(activeTab = RedmineTaskTab.IN_PROGRESS), now).map { it.id })
        assertEquals(listOf(2, 3), RedmineFilterHelper.apply(issues, RedmineFilters(activeTab = RedmineTaskTab.NEW_OPEN), now).map { it.id })
        assertEquals(listOf(2, 3), RedmineFilterHelper.apply(issues, RedmineFilters(activeTab = RedmineTaskTab.URGENT), now).map { it.id })
        assertEquals(listOf(4), RedmineFilterHelper.apply(issues, RedmineFilters(activeTab = RedmineTaskTab.WATCHED, scope = RedmineScope.WATCHED), now).map { it.id })
        assertEquals(listOf(1, 2, 3, 4, 5), RedmineFilterHelper.apply(issues, RedmineFilters(activeTab = RedmineTaskTab.SPRINT, scope = RedmineScope.ALL), now).map { it.id })
    }

    @Test
    fun workScheduleRespectsWeekdaysAndHours() {
        assertTrue(WorkSchedule.isWorkTime(utcMs(2026, 12, 22, 10, 0), 8, 18, ZoneOffset.UTC))
        assertFalse(WorkSchedule.isWorkTime(utcMs(2026, 12, 22, 18, 0), 8, 18, ZoneOffset.UTC))
        assertFalse(WorkSchedule.isWorkTime(utcMs(2026, 12, 26, 10, 0), 8, 18, ZoneOffset.UTC))
    }

    @Test
    fun endOfDayWindowTriggersOnWeekdaysAtConfiguredTime() {
        assertTrue(WorkSchedule.isEndOfDayWindow(utcMs(2026, 12, 22, 17, 45), 17, 45, ZoneOffset.UTC))
        assertFalse(WorkSchedule.isEndOfDayWindow(utcMs(2026, 12, 22, 17, 44), 17, 45, ZoneOffset.UTC))
        assertFalse(WorkSchedule.isEndOfDayWindow(utcMs(2026, 12, 27, 18, 0), 17, 45, ZoneOffset.UTC))
    }

    @Test
    fun remainingHoursRoundsUpToQuarterHoursAndClampsAtZero() {
        assertEquals(2.75, WorkSchedule.remainingHours(logged = 5.3, goal = 8.0), 0.0001)
        assertEquals(0.0, WorkSchedule.remainingHours(logged = 8.0, goal = 8.0), 0.0001)
        assertEquals(0.0, WorkSchedule.remainingHours(logged = 9.0, goal = 8.0), 0.0001)
    }

    @Test
    fun compactAgendaSkipsEndedEventsAndFallsBackToTomorrowOrFreeDay() {
        val today = LocalDate.of(2026, 12, 22)
        val dailyStart = today.atTime(8, 15).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()
        val dailyEnd = today.atTime(8, 30).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()
        val afternoonStart = today.atTime(15, 0).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()
        val afternoonEnd = today.atTime(16, 0).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()
        val tomorrowStart = today.plusDays(1).atTime(9, 0).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()
        val tomorrowEnd = today.plusDays(1).atTime(9, 30).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()

        val morningDone = CalendarEvent("1", "Work", "Daily", null, null, dailyStart, dailyEnd, false, false)
        val afternoon = CalendarEvent("2", "Work", "Review", null, null, afternoonStart, afternoonEnd, false, false)
        val tomorrow = CalendarEvent("3", "Work", "Planning", null, null, tomorrowStart, tomorrowEnd, false, false)

        val nowMs = today.atTime(14, 10).atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli()

        val withUpcoming = resolveCompactAgendaPreview(listOf(morningDone, afternoon, tomorrow), nowMs, today)
        assertEquals("Review", withUpcoming.event?.title)
        assertFalse(withUpcoming.isTomorrow)
        assertEquals(1, withUpcoming.completedTodayCount)

        val onlyTomorrow = resolveCompactAgendaPreview(listOf(morningDone, tomorrow), nowMs, today)
        assertEquals("Planning", onlyTomorrow.event?.title)
        assertTrue(onlyTomorrow.isTomorrow)
        assertEquals(1, onlyTomorrow.completedTodayCount)

        val freeRestOfDay = resolveCompactAgendaPreview(listOf(morningDone), nowMs, today)
        assertEquals(null, freeRestOfDay.event)
        assertFalse(freeRestOfDay.isTomorrow)
        assertEquals(1, freeRestOfDay.completedTodayCount)
    }
}
