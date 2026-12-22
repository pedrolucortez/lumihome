package com.personalcontrol.center.integrations.redmine

import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.feature.redmine.RedmineDueFilter
import com.personalcontrol.center.feature.redmine.RedmineFilterHelper
import com.personalcontrol.center.feature.redmine.RedmineFilters
import com.personalcontrol.center.feature.redmine.RedmineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RedmineMapperAndFilterTest {

    @Test
    fun toEntity_mapsRealSubtasksAndJournalsWithoutInventingSteps() {
        val dto = RedmineIssueDto(
            id = 42,
            project = RedmineRef(1, "Core"),
            status = RedmineRef(2, "Em andamento"),
            priority = RedmineRef(4, "Urgente"),
            subject = "Corrigir sync",
            children = emptyList(),
            journals = listOf(
                RedmineJournalDto(1, RedmineRef(9, "Pedro"), "", "2026-12-21T10:00:00Z"),
                RedmineJournalDto(2, RedmineRef(9, "Pedro"), "Aplicado retry exponencial", "2026-12-21T11:00:00Z"),
            ),
        )
        val entity = RedmineMapper.toEntity(dto, "https://redmine.example.com/")
        assertEquals("https://redmine.example.com/issues/42", entity.issueUrl)
        assertNull(entity.subtasksJson)
        assertTrue(entity.journalsJson!!.contains("Aplicado retry exponencial"))
        assertEquals(4, entity.priorityWeight)
        assertFalse(entity.isAssignedToMe)
    }

    @Test
    fun toEntity_mapsFixedVersionAndAssignedToMe() {
        val dto = RedmineIssueDto(
            id = 203240,
            project = RedmineRef(41, "Demander - Evolução do produto"),
            status = RedmineRef(1, "Novo"),
            priority = RedmineRef(5, "5 - Imediatamente"),
            assignedTo = RedmineRef(184, "Severino Reis"),
            fixedVersion = RedmineRef(1034, "Demander versão 5.37 - Início 14/12/26 publicação 06/01/27"),
            subject = "Preferência de qtde linhas de estoque",
        )
        val entity = RedmineMapper.toEntity(dto, "https://redmine.example.com", currentUserId = 184)
        assertEquals(1034, entity.versionId)
        assertEquals("Demander versão 5.37 - Início 14/12/26 publicação 06/01/27", entity.versionName)
        assertTrue(entity.isAssignedToMe)
    }

    @Test
    fun sprintResolver_parsesStartDateSelectsActiveSprintAndFormatsLabel() {
        val v537 = RedmineVersionDto(
            id = 1034,
            name = "Demander versão 5.37 - Início 14/12/26 publicação 06/01/27",
            status = "open",
            dueDate = "2027-01-06",
        )
        val v538 = RedmineVersionDto(
            id = 1052,
            name = "Demander versão 5.38 - Início 04/01/27 publicação 27/01/27",
            status = "open",
            dueDate = "2027-01-27",
        )
        val v539 = RedmineVersionDto(
            id = 1053,
            name = "Demander versão 5.39 - Início 25/01/27 publicação 17/02/27",
            status = "open",
            dueDate = "2027-02-17",
        )
        val v540 = RedmineVersionDto(
            id = 1054,
            name = "Demander versão 5.40 - Início 15/02/27 publicação 10/03/27",
            status = "open",
            dueDate = "2027-03-10",
        )
        val versions = listOf(v537, v538, v539, v540)

        assertEquals(
            LocalDate.of(2026, 12, 14),
            RedmineSprintResolver.parseStartDateFromName(v537.name),
        )
        assertEquals(
            1034,
            RedmineSprintResolver.selectCurrentSprint(versions, today = LocalDate.of(2026, 12, 21))?.id,
        )
        assertEquals(
            1052,
            RedmineSprintResolver.selectCurrentSprint(versions, today = LocalDate.of(2027, 1, 10))?.id,
        )
        assertEquals(
            "Sprint 5.37",
            RedmineSprintResolver.shortSprintLabel(v537.name),
        )
    }

    @Test
    fun filterHelper_filtersByOverdueProjectAndOnlyMine() {
        val now = 1_000_000_000L
        val issues = listOf(
            RedmineIssueDetail(1, "App", "Atrasada", "", 1, "Aberta", "Urgente", 4, "Pedro", null, now - 10_000L, now, null, null, 20, emptyList(), emptyList(), null, "Sprint 5.37", true),
            RedmineIssueDetail(2, "App", "No prazo", "", 1, "Aberta", "Normal", 2, "Ana", null, now + 86_400_000L, now, null, null, 50, emptyList(), emptyList(), null, "Sprint 5.37", false),
            RedmineIssueDetail(3, "Web", "Atrasada web", "", 2, "Fechada", "Alta", 3, "Pedro", null, now - 5_000L, now, null, null, 100, emptyList(), emptyList(), null, "Sprint 5.37", true),
        )

        val overdueApp = RedmineFilterHelper.apply(
            issues,
            RedmineFilters(project = "App", due = RedmineDueFilter.OVERDUE),
            now,
        )
        assertEquals(listOf(1), overdueApp.map { it.id })

        val onlyMine = RedmineFilterHelper.apply(
            issues,
            RedmineFilters(scope = RedmineScope.MINE),
            now,
        )
        assertEquals(listOf(1, 3), onlyMine.map { it.id })
    }
}
