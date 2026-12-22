package com.personalcontrol.center.feature.dashboard

import com.personalcontrol.center.core.common.ServiceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutHelperTest {

    @Test
    fun partitionForLandscape_allSevenWidgets_keepsExactOrderFourAndThree() {
        val (top, bottom) = DashboardLayoutHelper.partitionForLandscape(ServiceType.entries.toSet())
        assertEquals(
            listOf(ServiceType.CODEX, ServiceType.SPOTIFY, ServiceType.MUSE, ServiceType.DOT),
            top,
        )
        assertEquals(
            listOf(ServiceType.CALENDAR, ServiceType.REDMINE, ServiceType.REMINDERS),
            bottom,
        )
    }

    @Test
    fun partitionForLandscape_sixWidgets_balancesThreeAndThree() {
        val subset = ServiceType.entries.filter { it != ServiceType.DOT }.toSet()
        val (top, bottom) = DashboardLayoutHelper.partitionForLandscape(subset)
        assertEquals(3, top.size)
        assertEquals(3, bottom.size)
    }

    @Test
    fun partitionForLandscape_emptyWidgets_returnsEmptyRows() {
        val (top, bottom) = DashboardLayoutHelper.partitionForLandscape(emptySet())
        assertTrue(top.isEmpty())
        assertTrue(bottom.isEmpty())
    }
}
