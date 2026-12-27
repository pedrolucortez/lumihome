package com.personalcontrol.center.feature.lumihome

import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherDay
import com.personalcontrol.center.integrations.weather.WeatherHour
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class LumiWeatherTextTest {
    private fun weather(codes: List<Int> = List(6) { 0 }) = WeatherSnapshot(
        city = "Rafael Godeiro", tempC = 28, feelsLikeC = 31, minTempC = 22, maxTempC = 34, conditionLabel = "Limpo",
        conditionKind = WeatherConditionKind.CLEAR_DAY, updatedAtMs = 0, gustKmh = 23, uvIndex = 7.0, uvProtectionUntil = "16:00",
        hourly = codes.mapIndexed { i, code -> WeatherHour("2026-12-26T${16 + i}:00", 28 - i, code, i < 2) },
        daily = listOf(WeatherDay("2026-12-26", 22, 34, 0, sunrise = "2026-12-26T05:17", sunset = "2026-12-26T17:40")),
    )

    @Test
    fun sunsetAppearsBetweenItsHours() {
        val columns = hourColumns(weather())
        assertEquals(listOf("Agora", "17:00", "17:40", "18:00"), columns.take(4).map { it.label })
        assertEquals("Pôr do sol", columns[2].value)
        assertEquals(1, columns.count { it.event })
    }

    @Test
    fun summaryFollowsForecast() {
        assertEquals("Céu limpo nas próximas horas. Rajadas de até 23 km/h hoje.", weatherSummary(weather()))
        assertEquals("Chuva prevista por volta das 18:00. Rajadas de até 23 km/h hoje.", weatherSummary(weather(listOf(0, 0, 61, 0))))
    }

    @Test
    fun metricsText() {
        assertEquals("NE", windDirection(50))
        assertEquals("N", windDirection(350))
        assertEquals("Use proteção solar até as 16:00.", uvAdvice(weather(), LocalTime.of(10, 0)))
        assertEquals("Sem necessidade de proteção agora.", uvAdvice(weather(), LocalTime.of(22, 0)))
        assertEquals("Sem necessidade de proteção agora.", uvAdvice(weather().copy(uvIndex = 0.0), LocalTime.of(2, 0)))
        assertEquals("0 mm", millimeters(0.0))
        assertEquals("2,4 mm", millimeters(2.4))
        assertEquals(.5f, sunProgress("06:00", "18:00", LocalTime.NOON)!!, .001f)
        assertNull(sunProgress("06:00", "18:00", LocalTime.of(20, 0)))
    }
}
