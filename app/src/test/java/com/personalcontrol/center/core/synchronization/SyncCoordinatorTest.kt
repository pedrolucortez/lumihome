package com.personalcontrol.center.core.synchronization

import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.database.SyncStatusEntity
import com.personalcontrol.center.core.database.WidgetConfigDao
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncCoordinatorTest {

    @Test
    fun runIsolated_errorOnOneService_doesNotBreakAnotherService() = runTest {
        val statuses = mutableMapOf<String, SyncStatusEntity>()
        val syncDao = mockk<SyncStatusDao>()
        coEvery { syncDao.upsert(any()) } answers {
            val entity = firstArg<SyncStatusEntity>()
            statuses[entity.serviceType] = entity
        }
        val widgetDao = mockk<WidgetConfigDao>(relaxed = true)
        val logger = mockk<AppLogger>(relaxed = true)
        val coordinator = SyncCoordinator(syncDao, widgetDao, logger)

        coordinator.runIsolated(ServiceType.REDMINE) {
            Result.failure(RuntimeException("Timeout 504"))
        }
        coordinator.runIsolated(ServiceType.CALENDAR) {
            Result.success(Unit)
        }

        assertEquals(SyncState.ERROR.name, statuses[ServiceType.REDMINE.name]?.state)
        assertEquals("Timeout 504", statuses[ServiceType.REDMINE.name]?.lastError)
        assertEquals(SyncState.SYNCED.name, statuses[ServiceType.CALENDAR.name]?.state)
    }
}
