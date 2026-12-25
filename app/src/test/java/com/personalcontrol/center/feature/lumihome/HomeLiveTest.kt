package com.personalcontrol.center.feature.lumihome

import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLiveTest {
    private fun obj(raw: String) = Json.parseToJsonElement(raw).jsonObject
    private val start = applyEntityEvent(emptyMap(),
        obj("""{"a":{"light.a":{"s":"off","a":{"friendly_name":"A","brightness":10},"c":"x","lc":1},"switch.b":{"s":"on","a":{}}}}"""))

    @Test
    fun eventsAddChangeAndRemoveEntities() {
        assertEquals("A", start.getValue("light.a").name)
        val event = obj("""{"c":{"light.a":{"+":{"s":"on","a":{"effect":"none"}},"-":{"a":["brightness"]}}},"r":["switch.b"]}""")
        val next = applyEntityEvent(start, event)
        assertEquals(setOf("light.a"), next.keys)
        assertEquals("on", next.getValue("light.a").state)
        assertEquals(setOf("friendly_name", "effect"), next.getValue("light.a").attributes.keys)
        assertEquals(setOf("light.a"), changedStates(event))
    }

    @Test
    fun attributeOnlyChangeDoesNotConfirmState() {
        val event = obj("""{"c":{"light.a":{"+":{"a":{"brightness":50}}},"light.nova":{"+":{"s":"on"}}}}""")
        assertFalse("light.a" in changedStates(event))
        val next = applyEntityEvent(start, event)
        assertEquals("off", next.getValue("light.a").state)
        assertFalse("light.nova" in next)
    }

    @Test
    fun socketMatchesRepliesAndReleasesOnClose() = runBlocking {
        lateinit var socket: HomeSocket
        socket = HomeSocket { raw ->
            val sent = obj(raw)
            if (sent.getValue("type").jsonPrimitive.content == "ping") socket.complete(sent.getValue("id").jsonPrimitive.int, sent)
            else socket.close()
        }
        assertEquals("ping", socket.request("ping")?.get("type")?.jsonPrimitive?.content)
        assertNull(async { socket.request("call_service") }.await())
        val silent = HomeSocket { }
        assertNull(silent.request("ping", timeoutMs = 20))
    }

    @Test
    fun chipGroupsActionsIntoFewCommands() {
        val commands = chipCommands(linkedMapOf("light.a" to "off", "switch.b" to "off", "fan.c" to "on",
            "cover.d" to "off", "cover.e" to "on", "scene.f" to "run", "automation.g" to "run", "lock.h" to "off"))
        assertEquals(listOf(
            HomeCommand("homeassistant", "turn_off", listOf("light.a", "switch.b")),
            HomeCommand("homeassistant", "turn_on", listOf("fan.c")),
            HomeCommand("cover", "close_cover", listOf("cover.d")),
            HomeCommand("cover", "open_cover", listOf("cover.e")),
            HomeCommand("scene", "turn_on", listOf("scene.f")),
            HomeCommand("automation", "trigger", listOf("automation.g")),
        ), commands)
    }

    @Test
    fun neverUsedSceneIsAvailable() {
        val none = JsonObject(emptyMap())
        assertTrue(HomeEntity("scene.a", "unknown", none).available)
        assertFalse(HomeEntity("scene.a", "unavailable", none).available)
        assertFalse(HomeEntity("light.a", "unknown", none).available)
    }
}
