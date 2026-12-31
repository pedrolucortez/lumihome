package com.personalcontrol.center.core.common

import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePowerControllerTest {

    @Test
    fun resolveTargetBrightness_manualModeUsesManualValue() {
        val prefs = UserPreferences(
            brightnessMode = BrightnessMode.MANUAL,
            manualBrightness = 0.85f,
            autoNightDimEnabled = false,
        )
        val result = DevicePowerController.resolveTargetBrightness(
            preferences = prefs,
            isIdleLocked = false,
            currentHour = 14,
            idleBrightness = 0.35f,
        )
        assertEquals(0.85f, result, 0.0001f)
    }

    @Test
    fun resolveTargetBrightness_autoModeReturnsOverrideNone() {
        val prefs = UserPreferences(
            brightnessMode = BrightnessMode.AUTO,
            autoNightDimEnabled = false,
        )
        val result = DevicePowerController.resolveTargetBrightness(
            preferences = prefs,
            isIdleLocked = false,
            currentHour = 14,
            idleBrightness = 0.35f,
        )
        assertEquals(-1f, result, 0.0001f)
    }

    @Test
    fun resolveTargetBrightness_nightScheduleDimsDuringNightHours() {
        val prefs = UserPreferences(
            brightnessMode = BrightnessMode.MANUAL,
            manualBrightness = 0.9f,
            autoNightDimEnabled = true,
            nightBrightness = 0.16f,
            nightStartHour = 22,
            nightEndHour = 7,
        )
        val nightResult = DevicePowerController.resolveTargetBrightness(
            preferences = prefs,
            isIdleLocked = false,
            currentHour = 23,
            idleBrightness = 0.35f,
        )
        assertEquals(0.16f, nightResult, 0.0001f)
    }

    @Test
    fun resolveTargetBrightness_idleRespectsConfiguredDayBrightnessWithoutCap() {
        val manualPrefs = UserPreferences(
            brightnessMode = BrightnessMode.MANUAL,
            manualBrightness = 0.9f,
            autoNightDimEnabled = false,
        )
        assertEquals(
            0.9f,
            DevicePowerController.resolveTargetBrightness(
                preferences = manualPrefs,
                isIdleLocked = true,
                currentHour = 14,
                idleBrightness = 0.8f,
                hasManualIdleOverride = false,
            ),
            0.0001f,
        )

        val autoPrefs = UserPreferences(
            brightnessMode = BrightnessMode.AUTO,
            autoNightDimEnabled = false,
        )
        assertEquals(
            -1f,
            DevicePowerController.resolveTargetBrightness(
                preferences = autoPrefs,
                isIdleLocked = true,
                currentHour = 14,
                hasManualIdleOverride = false,
            ),
            0.0001f,
        )
    }

    @Test
    fun resolveTargetBrightness_customDayNightScheduleAppliesInBothModes() {
        val prefs = UserPreferences(
            brightnessMode = BrightnessMode.AUTO,
            manualBrightness = 0.85f,
            nightBrightness = 0.22f,
            autoNightDimEnabled = true,
            nightStartHour = 20,
            nightEndHour = 6,
        )
        // Daytime in panel and rest mode
        assertEquals(0.85f, DevicePowerController.resolveTargetBrightness(prefs, isIdleLocked = false, currentHour = 10), 0.0001f)
        assertEquals(0.85f, DevicePowerController.resolveTargetBrightness(prefs, isIdleLocked = true, currentHour = 10), 0.0001f)
        // Nighttime in panel and rest mode
        assertEquals(0.22f, DevicePowerController.resolveTargetBrightness(prefs, isIdleLocked = false, currentHour = 21), 0.0001f)
        assertEquals(0.22f, DevicePowerController.resolveTargetBrightness(prefs, isIdleLocked = true, currentHour = 2), 0.0001f)
    }

    @Test
    fun resolveTargetBrightness_idleManualOverrideAllowsFullRange() {
        val prefs = UserPreferences(brightnessMode = BrightnessMode.MANUAL, manualBrightness = 0.9f)
        val result = DevicePowerController.resolveTargetBrightness(
            preferences = prefs,
            isIdleLocked = true,
            currentHour = 14,
            idleBrightness = 0.82f,
            hasManualIdleOverride = true,
        )
        assertEquals(0.82f, result, 0.0001f)
    }

    @Test
    fun shouldKeepScreenOn_onlyWhenChargingInStandByWithoutEco() {
        val standByPrefs = UserPreferences(standByModeEnabled = true, ecoModeEnabled = false)
        assertFalse(
            DevicePowerController.shouldKeepScreenOn(standByPrefs, isCharging = false, allowScreenOffOnBattery = false),
        )
        assertTrue(
            DevicePowerController.shouldKeepScreenOn(standByPrefs, isCharging = true, allowScreenOffOnBattery = false),
        )
        assertFalse(
            DevicePowerController.shouldKeepScreenOn(
                UserPreferences(standByModeEnabled = true, ecoModeEnabled = true),
                isCharging = true,
            ),
        )
        assertFalse(
            DevicePowerController.shouldKeepScreenOn(
                UserPreferences(standByModeEnabled = false, ecoModeEnabled = false),
                isCharging = true,
            ),
        )
    }
}
