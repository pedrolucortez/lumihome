package com.personalcontrol.center.integrations.reminders

import com.personalcontrol.center.domain.model.ReminderPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicrosoftTodoMapperTest {

    @Test
    fun toEntity_mapsCompletedAndHighImportanceCorrectly() {
        val dto = MicrosoftTodoTaskDto(
            id = "ms-task-1",
            title = "Comprar café",
            status = "completed",
            importance = "high",
            body = TodoBodyDto(content = "Moído fino", contentType = "text"),
            dueDateTime = TodoDateTimeDto(dateTime = "2026-12-22T12:00:00.0000000", timeZone = "UTC"),
        )
        val entity = MicrosoftTodoMapper.toEntity(
            dto = dto,
            listId = "list-1",
            listName = "Lembretes",
            existingLocalId = 5L,
        )
        assertEquals(5L, entity.id)
        assertEquals("ms-task-1", entity.remoteId)
        assertEquals("list-1", entity.remoteListId)
        assertEquals("HIGH", entity.priority)
        assertTrue(entity.isCompleted)
        assertEquals("Moído fino", entity.description)
        assertNotNull(entity.dueDateMs)
    }

    @Test
    fun toGraphImportance_mapsPriorities() {
        assertEquals("high", MicrosoftTodoMapper.toGraphImportance(ReminderPriority.URGENT))
        assertEquals("high", MicrosoftTodoMapper.toGraphImportance(ReminderPriority.HIGH))
        assertEquals("normal", MicrosoftTodoMapper.toGraphImportance(ReminderPriority.MEDIUM))
        assertEquals("low", MicrosoftTodoMapper.toGraphImportance(ReminderPriority.LOW))
    }
}
