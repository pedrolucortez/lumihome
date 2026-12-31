package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLinksTest {
    private fun entity(id: String, state: String = "off", name: String = id.substringAfter('.')) =
        HomeEntity(id, state, JsonObject(mapOf("friendly_name" to JsonPrimitive(name))))

    private fun binding(vararg ids: String, lock: Boolean = false) =
        WidgetBinding(ids.associateWith(::defaultLinkAction), lock)

    @Test
    fun groupTurnsEverythingOffWhenAnythingIsOn() {
        val all = listOf(entity("light.a", "on"), entity("switch.b"), entity("climate.c"))
        val group = binding("light.a", "switch.b", "climate.c")
        assertEquals(setOf("off"), groupActions(group, all).values.toSet())
        assertEquals(3, groupActions(group, all).size)
        assertEquals(setOf("on"), groupActions(group, all.map { it.copy(state = "off") }).values.toSet())
    }

    @Test
    fun groupNeverUnlocksAndRunsScenesOnlyWhenTurningOn() {
        val group = binding("light.a", "lock.porta", "scene.cinema")
        assertEquals(
            mapOf("light.a" to "on", "scene.cinema" to "run"),
            groupActions(group, listOf(entity("light.a"), entity("lock.porta", "unlocked"))),
        )
        assertEquals(
            mapOf("light.a" to "off", "lock.porta" to "off"),
            groupActions(group, listOf(entity("light.a", "on"))),
        )
        assertEquals(mapOf("lock.porta" to "off"), groupActions(binding("lock.porta"), emptyList()))
        assertEquals(listOf(HomeCommand("lock", "lock", listOf("lock.porta"))), groupCommands(mapOf("lock.porta" to "off")))
    }

    @Test
    fun lockScreenUsesTheActionChosenForEachDevice() {
        val leaving = WidgetBinding(
            mapOf("light.a" to "off", "light.varanda" to "on", "script.sair" to "run", "lock.porta" to "on"),
            lockScreen = true,
        )
        assertEquals(
            mapOf("light.a" to "off", "light.varanda" to "on", "script.sair" to "run", "lock.porta" to "off"),
            groupActions(leaving, listOf(entity("light.a"))),
        )
    }

    @Test
    fun widgetTypeFollowsTheLinksAndSurvivesStorage() {
        val base = PanelWidget("custom_static", "unlinked")
        assertEquals("custom_static", base.bound("luz", null, WidgetBinding()).type)
        val single = base.bound("luz", "Sala", binding("light.a"))
        assertEquals("entity" to "light.a", single.type to single.id)

        val group = single.bound("luz", "Sala", binding("light.a", "light.b", lock = true))
        assertEquals(DEVICE_GROUP, group.type)
        assertEquals(group, Json.decodeFromString<PanelWidget>(Json.encodeToString(PanelWidget.serializer(), group)))
        assertEquals(binding("light.a", "light.b", lock = true), group.binding())
        assertEquals(DEVICE_GROUP, base.bound("cadeado", null, WidgetBinding(lockScreen = true)).type)
        assertTrue(group.bound("luz", null, binding("light.b")).links.isEmpty())
        // Layouts salvos por versões anteriores não têm os campos novos.
        assertEquals(PanelWidget("entity", "light.a"), Json.decodeFromString<PanelWidget>("""{"type":"entity","id":"light.a"}"""))
    }

    @Test
    fun filtersByRoomTypeAndState() {
        val all = listOf(
            entity("light.teto", "on", "Teto da Sala"),
            entity("light.led", "off", "Fita"),
            entity("climate.ar", "cool", "Ar Escritório"),
            entity("lock.porta", "locked", "Porta Sala"),
        )
        val byRoom = devicesByRoom(all, HomeConfig(rooms = mapOf("Sala" to listOf("light.led"))))
        fun ids(filter: DeviceFilter, query: String = "", selected: Set<String> = emptySet()) =
            filterDevices(all, byRoom, filter, query, selected).map { it.id }

        assertEquals(listOf("light.led", "lock.porta"), ids(DeviceFilter(room = "Sala")))
        assertEquals(listOf("climate.ar"), ids(DeviceFilter(room = "Escritório")))
        assertEquals(listOf("light.teto"), ids(DeviceFilter(room = NO_ROOM)))
        assertEquals(listOf("light.led"), ids(DeviceFilter(room = "Sala", type = "light")))
        assertEquals(listOf("light.teto", "climate.ar"), ids(DeviceFilter(onlyActive = true)))
        assertEquals(listOf("lock.porta"), ids(DeviceFilter(onlySelected = true), selected = setOf("lock.porta")))
        assertEquals(listOf("climate.ar"), ids(DeviceFilter(), query = "escritorio"))
    }
}
