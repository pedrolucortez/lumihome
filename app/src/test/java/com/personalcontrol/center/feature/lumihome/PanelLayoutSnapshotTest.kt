package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelLayoutSnapshotTest {

    @Test
    fun buildJsonSeparatesUsedAndUnusedWidgets() {
        val config = HomeConfig()
        val snapshot = PanelLayoutSnapshotBuilder.buildJson(
            config = config,
            entities = emptyList(),
            filePath = "/data/user/0/com.personalcontrol.center/files/lumi_panel_layout.json",
            includeCatalog = true,
        )

        val tabs = snapshot["tabs"]!!.jsonArray
        assertEquals(4, tabs.size)
        val used = snapshot["used_widgets"]!!.jsonArray.map { it.jsonObject["key"]!!.jsonPrimitive.content }
        val unused = snapshot["unused_widgets"]!!.jsonArray.map { it.jsonObject["key"]!!.jsonPrimitive.content }

        assertTrue("room" in used)
        assertTrue("clock" in used)
        assertTrue("home_work" in used)
        assertTrue("brazil_radio" in unused)
        assertTrue("gate" in unused)
        assertEquals(5, snapshot["grid"]!!.jsonObject["cols"]!!.jsonPrimitive.int)
        assertEquals(4, snapshot["grid"]!!.jsonObject["rows"]!!.jsonPrimitive.int)
    }

    @Test
    fun mutatorAddUpdateLinkUnlinkGlassAndRemoveWidget() {
        val initial = HomeConfig(
            tabs = listOf(LumiTabConfig("custom_lab", "Lab", "custom")),
        )

        // Add unlinked simulated device
        val addedRes = PanelLayoutMutator.addWidget(
            config = initial,
            entities = emptyList(),
            tabId = "custom_lab",
            kind = "widget",
            widgetType = "custom_static",
            widgetId = null,
            icon = "ventilador",
            displayName = "Ventilador Teste",
            colSpan = 1,
            rowSpan = 1,
            col = 2,
            row = 1,
            useLiquidGlass = true,
            colorArgb = null,
            opacity = null,
        )
        assertTrue(addedRes.isSuccess)
        val (afterAdd, addPayload) = addedRes.getOrThrow()
        val uid = addPayload["tile"]!!.jsonObject["uid"]!!.jsonPrimitive.content
        val addedTile = afterAdd.customTabLayouts["custom_lab"]!!.single()
        assertEquals("custom_static", addedTile.widget?.type)
        assertEquals("ventilador", addedTile.widget?.icon)
        assertEquals(2 to 1, addedTile.col to addedTile.row)
        assertTrue(addedTile.useLiquidGlass)

        // Link to real Home Assistant entity + move + resize
        val updatedRes = PanelLayoutMutator.updateWidget(
            config = afterAdd,
            entities = emptyList(),
            uid = uid,
            tabId = "custom_lab",
            col = 0,
            row = 0,
            colSpan = 2,
            rowSpan = 1,
            icon = "luz",
            displayName = "Luz Sala",
            linkedEntityId = "light.sala",
            unlinkToSimulated = null,
            useLiquidGlass = null,
            colorArgb = PanelLayoutMutator.parseColorArg("#2459A6"),
            opacity = 0.65f,
            resetStyle = false,
        )
        assertTrue(updatedRes.isSuccess)
        val afterLink = updatedRes.getOrThrow().first
        val linkedTile = afterLink.customTabLayouts["custom_lab"]!!.single()
        assertEquals("entity", linkedTile.widget?.type)
        assertEquals("light.sala", linkedTile.widget?.id)
        assertEquals("Luz Sala", linkedTile.widget?.displayName)
        assertEquals(2 to 1, linkedTile.colSpan to linkedTile.rowSpan)
        assertEquals(0xFF2459A6L, linkedTile.cardStyle?.color)
        assertEquals(0.65f, linkedTile.cardStyle?.opacity)

        // Unlink back to simulated device and reset style
        val unlinkedRes = PanelLayoutMutator.updateWidget(
            config = afterLink,
            entities = emptyList(),
            uid = uid,
            tabId = "custom_lab",
            col = null,
            row = null,
            colSpan = null,
            rowSpan = null,
            icon = null,
            displayName = null,
            linkedEntityId = null,
            unlinkToSimulated = true,
            useLiquidGlass = null,
            colorArgb = null,
            opacity = null,
            resetStyle = true,
        )
        assertTrue(unlinkedRes.isSuccess)
        val unlinkedTile = unlinkedRes.getOrThrow().first.customTabLayouts["custom_lab"]!!.single()
        assertEquals("custom_static", unlinkedTile.widget?.type)
        assertEquals("unlinked", unlinkedTile.widget?.id)
        assertFalse(unlinkedTile.useLiquidGlass)
        assertEquals(null, unlinkedTile.cardStyle)

        // Remove widget
        val removedRes = PanelLayoutMutator.removeWidget(
            config = unlinkedRes.getOrThrow().first,
            entities = emptyList(),
            uid = uid,
            tabId = "custom_lab",
            widgetType = null,
            displayName = null,
        )
        assertTrue(removedRes.isSuccess)
        assertTrue(removedRes.getOrThrow().first.customTabLayouts["custom_lab"]!!.isEmpty())
    }

    @Test
    fun mutatorManagesTabsAndPrefsSafely() {
        val base = HomeConfig()
        val addTab = PanelLayoutMutator.manageTab(base, "add", tabId = "escritorio", label = "Escritório", index = 1)
        assertTrue(addTab.isSuccess)
        val withTab = addTab.getOrThrow().first
        assertEquals(5, withTab.resolvedTabs().size)
        assertEquals("escritorio", withTab.resolvedTabs()[1].id)

        val renamed = PanelLayoutMutator.manageTab(withTab, "rename", tabId = "escritorio", label = "Home Office", index = null).getOrThrow().first
        assertEquals("Home Office", renamed.resolvedTabs()[1].label)

        val reordered = PanelLayoutMutator.manageTab(renamed, "reorder", tabId = "escritorio", label = null, index = 0).getOrThrow().first
        assertEquals("escritorio", reordered.resolvedTabs()[0].id)

        val removed = PanelLayoutMutator.manageTab(reordered, "remove", tabId = "escritorio", label = null, index = null).getOrThrow().first
        assertEquals(4, removed.resolvedTabs().size)

        val singleTab = HomeConfig(tabs = listOf(LumiTabConfig("painel", "Início", "painel")))
        assertTrue(PanelLayoutMutator.manageTab(singleTab, "remove", tabId = "painel", label = null, index = null).isFailure)

        val prefs = PanelLayoutMutator.updatePrefs(removed, homeTitle = "Casa Nova", hideTopTabs = true).getOrThrow()
        assertEquals("Casa Nova", prefs.first.homeTitle)
        assertTrue(prefs.first.hideTopTabs)
        assertNotNull(prefs.second["hide_top_tabs"])
        assertTrue(prefs.second["hide_top_tabs"]!!.jsonPrimitive.boolean)
    }
}
