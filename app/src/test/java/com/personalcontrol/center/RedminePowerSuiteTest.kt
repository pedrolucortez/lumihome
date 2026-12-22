package com.personalcontrol.center

import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.domain.model.RedmineJournal
import com.personalcontrol.center.domain.model.RedmineSubtask
import com.personalcontrol.center.feature.redmine.RedmineAiAnalysisMode
import com.personalcontrol.center.feature.redmine.RedmineAiPromptBuilder
import com.personalcontrol.center.feature.redmine.RedmineFilterHelper
import com.personalcontrol.center.feature.redmine.RedmineFilters
import com.personalcontrol.center.feature.redmine.RedmineScope
import com.personalcontrol.center.integrations.redmine.RedmineAttachmentDto
import com.personalcontrol.center.integrations.redmine.RedmineCustomFieldDto
import com.personalcontrol.center.integrations.redmine.RedmineIssueDto
import com.personalcontrol.center.integrations.redmine.RedmineMapper
import com.personalcontrol.center.integrations.redmine.RedmineRef
import com.personalcontrol.center.integrations.redmine.RedmineRelationDto
import com.personalcontrol.center.integrations.redmine.RedmineSprintResolver
import com.personalcontrol.center.integrations.redmine.RedmineTimeEntryItemDto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RedminePowerSuiteTest {

    @Test
    fun `daysRemaining calculates positive and negative offsets`() {
        val today = LocalDate.of(2026, 12, 22)
        assertEquals(15, RedmineSprintResolver.daysRemaining("2027-01-06", today))
        assertEquals(-2, RedmineSprintResolver.daysRemaining("2026-12-20", today))
    }

    @Test
    fun `aggregateTimeEntries splits today and current week totals`() {
        val wednesday = LocalDate.of(2026, 12, 23)
        val entries = listOf(
            RedmineTimeEntryItemDto(id = 1, hours = 2.5, spentOn = "2026-12-23"),
            RedmineTimeEntryItemDto(id = 2, hours = 1.5, spentOn = "2026-12-23"),
            RedmineTimeEntryItemDto(id = 3, hours = 4.0, spentOn = "2026-12-21"), // Monday
            RedmineTimeEntryItemDto(id = 4, hours = 8.0, spentOn = "2026-12-18"), // Last week
        )
        val (todayH, weekH) = RedmineMapper.aggregateTimeEntries(entries, wednesday)
        assertEquals(4.0, todayH, 0.001)
        assertEquals(8.0, weekH, 0.001)
    }

    @Test
    fun `toEntity serializes customFields relations and attachments`() {
        val dto = RedmineIssueDto(
            id = 203164,
            project = RedmineRef(41, "Demander"),
            status = RedmineRef(1, "Novo"),
            priority = RedmineRef(5, "Imediatamente"),
            assignedTo = RedmineRef(7, "Pedro"),
            subject = "Ajustar grade",
            updatedOn = "2026-12-22T12:00:00Z",
            customFields = listOf(
                RedmineCustomFieldDto(name = "Módulo", value = JsonPrimitive("Android")),
                RedmineCustomFieldDto(name = "Tags", value = JsonArray(listOf(JsonPrimitive("PDV"), JsonPrimitive("Urgente")))),
            ),
            relations = listOf(
                RedmineRelationDto(issueId = 203164, issueToId = 203240, relationType = "blocks"),
            ),
            attachments = listOf(
                RedmineAttachmentDto(id = 9, filename = "print.png", contentType = "image/png", contentUrl = "https://redmine.retta.com.br/attachments/9", filesize = 1024L),
            ),
        )
        val entity = RedmineMapper.toEntity(dto, "https://redmine.retta.com.br/", currentUserId = 7, hasUnreadActivity = true, isWatchedByMe = true)
        assertNotNull(entity.customFieldsJson)
        assertTrue(entity.customFieldsJson!!.contains("Android"))
        assertTrue(entity.customFieldsJson!!.contains("PDV, Urgente"))
        assertTrue(entity.relationsJson!!.contains("Bloqueia"))
        assertTrue(entity.relationsJson!!.contains("203240"))
        assertTrue(entity.attachmentsJson!!.contains("print.png"))
        assertTrue(entity.hasUnreadActivity)
        assertTrue(entity.isWatchedByMe)
        assertNotNull(entity.remoteUpdatedAtMs)
    }

    @Test
    fun `RedmineFilterHelper applies scope and search query`() {
        val mine = sampleDetail(id = 101, subject = "Sync offline", assignedToMe = true, watched = false)
        val watched = sampleDetail(id = 102, subject = "API auth", assignedToMe = false, watched = true)
        val other = sampleDetail(id = 103, subject = "Layout antigo", assignedToMe = false, watched = false)
        val all = listOf(mine, watched, other)

        assertEquals(listOf(101), RedmineFilterHelper.apply(all, RedmineFilters(scope = RedmineScope.MINE)).map { it.id })
        assertEquals(listOf(102), RedmineFilterHelper.apply(all, RedmineFilters(scope = RedmineScope.WATCHED)).map { it.id })
        assertEquals(listOf(101, 102, 103), RedmineFilterHelper.apply(all, RedmineFilters(scope = RedmineScope.ALL)).map { it.id })
        assertEquals(listOf(102), RedmineFilterHelper.apply(all, RedmineFilters(scope = RedmineScope.ALL, searchQuery = "#102")).map { it.id })
        assertEquals(listOf(101), RedmineFilterHelper.apply(all, RedmineFilters(scope = RedmineScope.ALL, searchQuery = "offline")).map { it.id })
    }

    @Test
    fun `RedmineAiPromptBuilder produces focused prompts for all modes`() {
        val issue = sampleDetail(id = 555, subject = "Corrigir sync", assignedToMe = true, watched = false)
        RedmineAiAnalysisMode.entries.forEach { mode ->
            val prompt = RedmineAiPromptBuilder.build(issue, mode)
            assertTrue(prompt.contains("#555"))
            assertTrue(prompt.contains("Corrigir sync"))
        }
    }

    private fun sampleDetail(
        id: Int,
        subject: String,
        assignedToMe: Boolean,
        watched: Boolean,
    ) = RedmineIssueDetail(
        id = id,
        projectName = "Demander",
        subject = subject,
        description = "Desc",
        statusId = 1,
        statusName = "Novo",
        priorityName = "Alta",
        priorityWeight = 3,
        assignedToName = "Pedro",
        authorName = "Ana",
        dueDateMs = null,
        createdAtMs = 1L,
        estimatedHours = 2.0,
        spentHours = 0.5,
        doneRatio = 20,
        subtasks = listOf(RedmineSubtask(99, "Sub", null)),
        journals = listOf(RedmineJournal(1, "Ana", "Nota", "")),
        issueUrl = null,
        isAssignedToMe = assignedToMe,
        isWatchedByMe = watched,
    )
}
