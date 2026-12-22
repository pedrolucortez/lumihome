package com.personalcontrol.center.core.common

import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightScheduleAndPomodoroTest {

    @Test
    fun `night schedule wraps around midnight accurately`() {
        assertTrue(DevicePowerController.isWithinNightSchedule(hourOfDay = 22, startHour = 22, endHour = 7))
        assertTrue(DevicePowerController.isWithinNightSchedule(hourOfDay = 23, startHour = 22, endHour = 7))
        assertTrue(DevicePowerController.isWithinNightSchedule(hourOfDay = 0, startHour = 22, endHour = 7))
        assertTrue(DevicePowerController.isWithinNightSchedule(hourOfDay = 6, startHour = 22, endHour = 7))
        assertFalse(DevicePowerController.isWithinNightSchedule(hourOfDay = 7, startHour = 22, endHour = 7))
        assertFalse(DevicePowerController.isWithinNightSchedule(hourOfDay = 14, startHour = 22, endHour = 7))
        assertFalse(DevicePowerController.isWithinNightSchedule(hourOfDay = 21, startHour = 22, endHour = 7))
    }

    @Test
    fun `open meteo wmo mapping handles clear day night rain and storm`() {
        val (clearDayLabel, clearDayKind) = OpenMeteoWeatherClient.mapWmoCode(0, isDay = true)
        assertEquals("Limpo", clearDayLabel)
        assertEquals(WeatherConditionKind.CLEAR_DAY, clearDayKind)

        val (_, clearNightKind) = OpenMeteoWeatherClient.mapWmoCode(0, isDay = false)
        assertEquals(WeatherConditionKind.CLEAR_NIGHT, clearNightKind)

        val (rainLabel, rainKind) = OpenMeteoWeatherClient.mapWmoCode(61, isDay = true)
        assertEquals("Chuva", rainLabel)
        assertEquals(WeatherConditionKind.RAIN, rainKind)

        val (stormLabel, stormKind) = OpenMeteoWeatherClient.mapWmoCode(95, isDay = false)
        assertEquals("Tempestade", stormLabel)
        assertEquals(WeatherConditionKind.STORM, stormKind)
    }

    @Test
    fun `pomodoro state formats remaining time mm ss`() {
        assertEquals("25:00", PomodoroState().formatRemaining())
        assertEquals("04:09", PomodoroState(remainingSeconds = 249).formatRemaining())
    }
}
