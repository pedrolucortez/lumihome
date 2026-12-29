package com.personalcontrol.center.integrations.muse.gadget

import com.personalcontrol.center.feature.lumihome.HomeEntity
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class MuseHomeStatesFilterTest {

    private fun entity(id: String, friendlyName: String, state: String = "on") = HomeEntity(
        id = id,
        state = state,
        attributes = buildJsonObject { put("friendly_name", friendlyName) },
    )

    @Test
    fun queryMatchesFriendlyNameAccentInsensitive() {
        val all = listOf(
            entity("switch.trilho_do_escritorio", "Trilho do Escritório", "off"),
            entity("light.lampada_quarto", "Lâmpada Quarto", "on"),
            entity("climate.ar_sala", "Ar Sala", "cool"),
        )
        val res1 = MuseHomeStatesFilter.filter(all, query = "escritorio")
        assertEquals(1, res1.totalMatched)
        assertEquals("switch.trilho_do_escritorio", res1.items.first().id)

        val res2 = MuseHomeStatesFilter.filter(all, query = "lampada")
        assertEquals(1, res2.totalMatched)
        assertEquals("light.lampada_quarto", res2.items.first().id)
    }

    @Test
    fun queryMatchesEntityIdWithUnderscores() {
        val all = listOf(
            entity("light.trilho_da_sala", "Spot Principal"),
            entity("switch.tomada_cozinha", "Tomada"),
        )
        val res = MuseHomeStatesFilter.filter(all, query = "trilho da sala")
        assertEquals(1, res.totalMatched)
        assertEquals("light.trilho_da_sala", res.items.first().id)
    }

    @Test
    fun domainAndExactIdFiltersWork() {
        val all = listOf(
            entity("light.sala", "Luz Sala"),
            entity("switch.sala", "Interruptor Sala"),
            entity("climate.sala", "Ar Sala", "off"),
        )
        val lights = MuseHomeStatesFilter.filter(all, domain = "light")
        assertEquals(listOf("light.sala"), lights.items.map { it.id })

        val combined = MuseHomeStatesFilter.filter(all, query = "sala", domain = "switch")
        assertEquals(listOf("switch.sala"), combined.items.map { it.id })

        val exact = MuseHomeStatesFilter.filter(all, entityId = "climate.sala", domain = "light")
        assertEquals(listOf("climate.sala"), exact.items.map { it.id })
    }

    @Test
    fun resultsAreCappedAt50WithTotalMatchedReported() {
        val all = List(288) { i -> entity("sensor.s_$i", "Sensor $i", "ok") }
        val res = MuseHomeStatesFilter.filter(all)
        assertEquals(288, res.totalMatched)
        assertEquals(50, res.items.size)
    }
}
