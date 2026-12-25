package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeConfigTest {
    private fun entity(id: String, name: String) =
        HomeEntity(id, "on", JsonObject(mapOf("friendly_name" to JsonPrimitive(name))))

    private val all = listOf(
        entity("light.sala", "Luz da Sala"),
        entity("light.abajur", "Abajur"),
        entity("sensor.sala", "Umidade Sala"),
        entity("scene.modo_foco", "Modo Foco"),
        entity("script.noite", "Boa noite"),
    )

    @Test
    fun roomUsesNameUntilDevicesAreChosen() {
        assertEquals(listOf("light.sala"), roomEntities(all, "Sala", HomeConfig()).map { it.id })
        val chosen = HomeConfig(rooms = mapOf("Sala" to listOf("light.abajur")))
        assertEquals(listOf("light.abajur"), roomEntities(all, "Sala", chosen).map { it.id })
        assertTrue(roomEntities(all, "Sala", HomeConfig(rooms = mapOf("Sala" to emptyList()))).isEmpty())
    }

    @Test
    fun automaticRoomIgnoresAuxiliarySwitches() {
        val kitchen = listOf(
            entity("camera.camera_da_cozinha", "Câmera da Cozinha"),
            entity("switch.camera_da_cozinha_auto_trigger_siren", "Câmera da Cozinha Auto-trigger siren"),
            entity("switch.trilho_da_cozinha_switch_1", "Trilho da Cozinha"),
        )
        assertEquals(listOf("switch.trilho_da_cozinha_switch_1"),
            roomEntities(kitchen, "Cozinha", HomeConfig()).map { it.id })
        val chosen = HomeConfig(rooms = mapOf("Cozinha" to listOf("switch.camera_da_cozinha_auto_trigger_siren")))
        assertEquals(1, roomEntities(kitchen, "Cozinha", chosen).size)
    }

    @Test
    fun configSurvivesSerialization() {
        val config = HomeConfig(mapOf("Sala" to listOf("light.sala")),
            listOf(QuickChip("a", "Noite", "sleep", mapOf("light.sala" to "off"), "Paulo:1")))
        assertEquals(config, Json.decodeFromString<HomeConfig>(Json.encodeToString(config)))
        val old = """{"rooms":{"Sala":["light.sala"]},"scenes":{"Academia":"scene.a"},"refreshSeconds":60}"""
        assertEquals(HomeConfig(config.rooms), Json { ignoreUnknownKeys = true }.decodeFromString<HomeConfig>(old))
    }

    @Test
    fun cameraSearchCoversNeighborsExceptItself() {
        val hosts = neighborHosts("192.168.0.153")
        assertEquals(253, hosts.size)
        assertTrue("192.168.0.1" in hosts && "192.168.0.254" in hosts)
        assertFalse("192.168.0.153" in hosts)
    }

    @Test
    fun pastedDashboardLinkIsReducedToServerRoot() {
        assertEquals("https://casa.example.com", homeBaseUrl(" https://casa.example.com/home "))
        assertEquals("http://192.168.0.10:8123", homeBaseUrl("http://192.168.0.10:8123/lovelace/0?edit=1"))
        assertEquals("https://casa.example.com", homeBaseUrl("https://casa.example.com/"))
    }

    @Test
    fun urlAllowsHttpOnlyOnLocalNetwork() {
        listOf("https://casa.example.com", "http://192.168.0.10:8123", "http://homeassistant.local:8123")
            .forEach(::validateHomeUrl)
        listOf("http://casa.example.com", "http://10.0.0.1.example.com", "192.168.0.10:8123", "", "https://a:b@casa.com")
            .forEach { assertTrue(it, runCatching { validateHomeUrl(it) }.isFailure) }
    }
}
