package com.personalcontrol.center.feature.widgets

import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.WidgetCategory
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.ServiceSyncStatus
import com.personalcontrol.center.domain.model.WidgetOverviewItem
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetsOverviewFilterTest {

    private val items = ServiceType.entries.map { service ->
        WidgetOverviewItem(
            service = service,
            isVisible = service != ServiceType.MUSE,
            syncStatus = ServiceSyncStatus(
                service = service,
                state = if (service.isLocalOnly) SyncState.SYNCED else SyncState.DISCONNECTED,
                authState = if (service.isLocalOnly) "LOCAL" else "MISSING",
                lastSyncedAt = null,
                lastError = null,
            ),
        )
    }

    @Test
    fun filter_nullCategory_returnsAllSeven() {
        assertEquals(7, WidgetsFilterHelper.filter(items, null).size)
    }

    @Test
    fun filter_notifications_returnsMuseAndDot() {
        val result = WidgetsFilterHelper.filter(items, WidgetCategory.NOTIFICATIONS)
        assertEquals(listOf(ServiceType.MUSE, ServiceType.DOT), result.map { it.service })
    }

    @Test
    fun filter_music_returnsSpotifyOnly() {
        val result = WidgetsFilterHelper.filter(items, WidgetCategory.MUSIC)
        assertEquals(listOf(ServiceType.SPOTIFY), result.map { it.service })
    }
}
