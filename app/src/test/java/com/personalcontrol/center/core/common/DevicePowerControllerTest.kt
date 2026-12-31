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
    fun resolveTargetBrightness_idleAutomaticCapsAt35Percent() {
        val prefs = UserPreferences(brightnessMode = BrightnessMode.MANUAL, manualBrightness = 0.9f)
        val result = DevicePowerController.resolveTargetBrightness(
            preferences = prefs,
            isIdleLocked = true,
            currentHour = 14,
            idleBrightness = 0.8f,
            hasManualIdleOverride = false,
        )
        assertEquals(0.35f, result, 0.0001f)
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
