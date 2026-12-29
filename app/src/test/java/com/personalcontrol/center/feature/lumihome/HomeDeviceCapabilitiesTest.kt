package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDeviceCapabilitiesTest {
    private fun entity(id: String, state: String, attrsJson: String = "{}"): HomeEntity =
        HomeEntity(id, state, Json.parseToJsonElement(attrsJson).jsonObject)

    @Test
    fun tuyaRgbCctLightCapabilities() {
        val light = entity(
            "light.tuya_led",
            "on",
            """{
                "friendly_name": "Fita LED",
                "supported_color_modes": ["color_temp", "hs"],
                "color_mode": "hs",
                "brightness": 128,
                "color_temp_kelvin": 4000,
                "min_color_temp_kelvin": 2700,
                "max_color_temp_kelvin": 6500,
                "hs_color": [210, 80],
                "effect_list": ["Reading", "Party", "Night"],
                "effect": "none"
            }""",
        )
        val caps = light.lightCapabilities()
        assertTrue(caps.supportsBrightness)
        assertTrue(caps.supportsColor)
        assertTrue(caps.supportsColorTemp)
        assertTrue(caps.preferHsCommand)
        assertEquals(50, caps.brightnessPct)
        assertEquals(4000, caps.kelvin)
        assertEquals(2700, caps.minKelvin)
        assertEquals(6500, caps.maxKelvin)
        assertEquals(210f to 80f, caps.hsColor)
        assertEquals(listOf("Reading", "Party", "Night"), caps.effects)
        assertNotNull(caps.displayRgb)
        assertEquals("50% · Cor", light.deviceStatusSummary())
    }

    @Test
    fun cctOnlyDimmableAndOnOffLights() {
        val cct = entity(
            "light.cct",
            "on",
            """{"supported_color_modes":["color_temp"],"color_mode":"color_temp","brightness":255,"color_temp":250,"min_mireds":154,"max_mireds":370}""",
        )
        val cctCaps = cct.lightCapabilities()
        assertTrue(cctCaps.supportsBrightness)
        assertTrue(cctCaps.supportsColorTemp)
        assertFalse(cctCaps.supportsColor)
        assertEquals(100, cctCaps.brightnessPct)
        assertEquals(4000, cctCaps.kelvin)
        assertEquals(2702, cctCaps.minKelvin)
        assertEquals(6493, cctCaps.maxKelvin)
        assertEquals("100% · 4000K", cct.deviceStatusSummary())

        val dimmer = entity(
            "light.dimmer",
            "on",
            """{"supported_color_modes":["brightness"],"brightness":64}""",
        )
        val dimmerCaps = dimmer.lightCapabilities()
        assertTrue(dimmerCaps.supportsBrightness)
        assertFalse(dimmerCaps.supportsColor)
        assertFalse(dimmerCaps.supportsColorTemp)
        assertEquals(25, dimmerCaps.brightnessPct)
        assertEquals("25%", dimmer.deviceStatusSummary())

        val onOff = entity("light.simples", "off", """{"supported_color_modes":["onoff"]}""")
        val onOffCaps = onOff.lightCapabilities()
        assertFalse(onOffCaps.supportsBrightness)
        assertFalse(onOffCaps.supportsColor)
        assertFalse(onOffCaps.supportsColorTemp)
        assertEquals("Desligada", onOff.deviceStatusSummary())
    }

    @Test
    fun climateCapabilitiesAndSummary() {
        val ac = entity(
            "climate.quarto",
            "cool",
            """{
                "temperature": 22,
                "current_temperature": 26.5,
                "min_temp": 16,
                "max_temp": 30,
                "target_temp_step": 1,
                "hvac_modes": ["off", "cool", "heat", "dry", "fan_only", "auto"],
                "hvac_action": "cooling",
                "fan_mode": "low",
                "fan_modes": ["auto", "low", "medium", "high"],
                "swing_mode": "vertical",
                "swing_modes": ["off", "vertical", "horizontal"],
                "preset_mode": "eco",
                "preset_modes": ["none", "eco", "boost"]
            }""",
        )
        val caps = ac.climateCapabilities()
        assertEquals(22f, caps.targetTemp)
        assertEquals(26.5f, caps.ambientTemp)
        assertEquals(16f..30f, caps.limits)
        assertEquals(6, caps.hvacModes.size)
        assertEquals("cooling", caps.hvacAction)
        assertEquals(listOf("auto", "low", "medium", "high"), caps.fanModes)
        assertEquals("vertical", caps.swingMode)
        assertEquals("eco", caps.presetMode)
        assertTrue(ac.isActiveDevice)
        assertEquals("22° · Resfriar", ac.deviceStatusSummary())
        assertEquals("19° · Resfriar", ac.deviceStatusSummary(pendingTemp = 19f))
    }

    @Test
    fun fanCoverMediaSwitchLockHumidifierVacuumCapabilities() {
        val fan = entity(
            "fan.sala",
            "on",
            """{"percentage":66,"percentage_step":33.3,"oscillating":true,"direction":"forward","preset_modes":["normal","nature"]}""",
        )
        val fanCaps = fan.fanCapabilities()
        assertTrue(fanCaps.supportsSpeed)
        assertTrue(fanCaps.supportsOscillate)
        assertTrue(fanCaps.supportsDirection)
        assertEquals("66% · Oscilando", fan.deviceStatusSummary())

        val cover = entity("cover.cortina", "open", """{"current_position":70,"supported_features":15}""")
        val coverCaps = cover.coverCapabilities()
        assertTrue(coverCaps.supportsPosition)
        assertTrue(coverCaps.supportsStop)
        assertFalse(coverCaps.supportsTilt)
        assertEquals("Aberta · 70%", cover.deviceStatusSummary())
        assertTrue(cover.isActiveDevice)

        val media = entity(
            "media_player.tv",
            "playing",
            """{"media_title":"Série","volume_level":0.42,"is_volume_muted":false,"source":"HDMI 1","source_list":["HDMI 1","Netflix"]}""",
        )
        val mediaCaps = media.mediaPlayerCapabilities()
        assertEquals(42, mediaCaps.volumePct)
        assertTrue(mediaCaps.supportsVolumeSet)
        assertTrue(mediaCaps.supportsMute)
        assertEquals("Série", media.deviceStatusSummary())

        val plug = entity("switch.tomada", "on", """{"device_class":"outlet","current_power_w":123.4,"voltage":127,"today_energy_kwh":1.5}""")
        val metrics = plug.switchMetrics()
        assertTrue(metrics.isOutlet)
        assertEquals(123.4f, metrics.powerWatts)
        assertEquals("123 W", plug.deviceStatusSummary())

        val lock = entity("lock.porta", "locked", "{}")
        assertFalse(lock.isActiveDevice)
        assertEquals("Trancada", lock.deviceStatusSummary())

        val hum = entity("humidifier.quarto", "on", """{"humidity":55,"current_humidity":40,"min_humidity":30,"max_humidity":80,"available_modes":["auto","sleep"]}""")
        assertEquals("Alvo 55%", hum.deviceStatusSummary())
        assertEquals(55, hum.humidifierCapabilities().humidity)

        val vac = entity("vacuum.robo", "cleaning", """{"battery_level":82,"fan_speed":"high","fan_speed_list":["low","high"]}""")
        assertTrue(vac.isActiveDevice)
        assertEquals("Limpando · 82%", vac.deviceStatusSummary())
    }

    @Test
    fun colorConversionsAndRoundTrip() {
        val warm = kelvinToRgb(2700)
        val cool = kelvinToRgb(6500)
        assertTrue("Warm should favor red over blue: $warm", warm.first > warm.third)
        assertTrue("Cool should have strong blue: $cool", cool.third >= 240)
        assertEquals("Quente", kelvinLabel(2700))
        assertEquals("Suave", kelvinLabel(3500))
        assertEquals("Neutro", kelvinLabel(4500))
        assertEquals("Frio", kelvinLabel(6500))

        assertEquals(Triple(255, 0, 0), hsvToRgb(0f, 100f))
        assertEquals(Triple(0, 255, 0), hsvToRgb(120f, 100f))
        assertEquals(Triple(0, 0, 255), hsvToRgb(240f, 100f))

        val (h, s) = rgbToHs(0, 128, 255)
        assertEquals(210f, h, 1.5f)
        assertEquals(100f, s, 0.5f)
        val rgbBack = hsvToRgb(h, s)
        assertEquals(0, rgbBack.first)
        assertEquals(128, rgbBack.second)
        assertEquals(255, rgbBack.third)
    }

    @Test
    fun payloadBuildersProduceExpectedHaJson() {
        assertEquals(100, lightBrightnessPayload(140)["brightness_pct"]?.jsonPrimitive?.int)
        assertEquals(1, lightBrightnessPayload(0)["brightness_pct"]?.jsonPrimitive?.int)
        assertEquals(3000, lightColorTempPayload(3000)["color_temp_kelvin"]?.jsonPrimitive?.int)

        val hsPayload = lightColorPayload(120f, 75f, preferHs = true)
        assertEquals(listOf(120, 75), hsPayload["hs_color"]?.jsonArray?.map { it.jsonPrimitive.int })
        assertNull(hsPayload["rgb_color"])

        val rgbPayload = lightColorPayload(240f, 100f, preferHs = false)
        assertEquals(listOf(0, 0, 255), rgbPayload["rgb_color"]?.jsonArray?.map { it.jsonPrimitive.int })
        assertNull(rgbPayload["hs_color"])

        assertEquals("Rainbow", lightEffectPayload("Rainbow")["effect"]?.jsonPrimitive?.content)
    }

    @Test
    fun unavailableEntityReportsProperSummary() {
        val offline = HomeEntity("light.off", "unavailable", JsonObject(emptyMap()))
        assertFalse(offline.isActiveDevice)
        assertEquals("Indisponível", offline.deviceStatusSummary())
    }
}
