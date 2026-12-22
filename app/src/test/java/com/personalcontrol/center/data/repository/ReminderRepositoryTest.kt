package com.personalcontrol.center.data.repository

import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.database.ReminderDao
import com.personalcontrol.center.core.database.ReminderEntity
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.integrations.reminders.MicrosoftTodoApiClient
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderRepositoryTest {

    private val dao = mockk<ReminderDao>(relaxed = true)
    private val msClient = mockk<MicrosoftTodoApiClient>(relaxed = true)
    private val logger = mockk<AppLogger>(relaxed = true)
    private val repository = ReminderRepository(dao, msClient, logger)

    @Test
    fun save_trimsFieldsAndPersistsPriority() = runTest {
        coEvery { msClient.isConfigured() } returns false
        val entitySlot = slot<ReminderEntity>()
        coEvery { dao.upsert(capture(entitySlot)) } returns 7L

        val id = repository.save(
            Reminder(
                title = "  Testar app no A16  ",
                description = "  Validar paisagem ",
                dueTimeLabel = " 18:30 ",
                priority = ReminderPriority.URGENT,
                category = "  Dev ",
            ),
        )

        assertEquals(7L, id)
        assertEquals("Testar app no A16", entitySlot.captured.title)
        assertEquals("Validar paisagem", entitySlot.captured.description)
        assertEquals("18:30", entitySlot.captured.dueTimeLabel)
        assertEquals("URGENT", entitySlot.captured.priority)
        assertEquals("Dev", entitySlot.captured.category)
    }

    @Test
    fun toggleCompleted_syncsToMicrosoftToDoWhenLinked() = runTest {
        val completedAtSlot = slot<Long?>()
        coEvery { dao.setCompleted(1L, true, captureNullable(completedAtSlot), any()) } returns Unit
        coEvery { dao.getById(1L) } returns ReminderEntity(
            id = 1L,
            title = "Sync",
            createdAt = 1L,
            updatedAt = 1L,
            remoteId = "r-1",
            remoteListId = "l-1",
        )
        coEvery { msClient.isConfigured() } returns true
        coEvery { msClient.updateTaskCompleted("l-1", "r-1", true) } returns Result.success(Unit)

        repository.toggleCompleted(id = 1L, currentlyCompleted = false)
        assertNotNull(completedAtSlot.captured)
        coVerify(exactly = 1) { msClient.updateTaskCompleted("l-1", "r-1", true) }
    }

    @Test
    fun toggleCompleted_clearsCompletedAtWhenReopening() = runTest {
        val completedAtSlot = slot<Long?>()
        coEvery { dao.setCompleted(2L, false, captureNullable(completedAtSlot), any()) } returns Unit
        coEvery { dao.getById(2L) } returns null

        repository.toggleCompleted(id = 2L, currentlyCompleted = true)
        assertNull(completedAtSlot.captured)
    }

    @Test
    fun cleanupLegacySeedReminders_deletesOnlyKnownSeedTitles() = runTest {
        coEvery { dao.deleteLocalByTitles(any()) } returns Unit
        repository.cleanupLegacySeedReminders()
        coVerify(exactly = 1) {
            dao.deleteLocalByTitles(
                listOf(
                    "Configurar integrações em Ajustes",
                    "Revisar limites do Codex (5h / semanal)",
                ),
            )
        }
    }
}
