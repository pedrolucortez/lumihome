package com.personalcontrol.center.core.common

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UserPreferences

/**
 * Controls per-window StandBy behavior (keep screen on, per-window brightness,
 * orientation preference, and immersive system bars) without altering global
 * Android system settings and without holding a Foreground Service.
 */
object DevicePowerController {

    fun isWithinNightSchedule(
        hourOfDay: Int,
        startHour: Int = 22,
        endHour: Int = 7,
    ): Boolean = if (startHour > endHour) {
        hourOfDay >= startHour || hourOfDay < endHour
    } else if (startHour < endHour) {
        hourOfDay in startHour until endHour
    } else {
        false
    }

    fun applyWindowPreferences(
        activity: Activity,
        preferences: UserPreferences,
        isIdleLocked: Boolean = false,
        allowScreenOffOnBattery: Boolean = false,
        currentHour: Int = java.time.LocalTime.now().hour,
        idleBrightness: Float = 0.35f,
    ) {
        val window = activity.window

        // Keep screen on ONLY in StandBy Mode (not in Eco Mode and before 30-min battery timeout)
        val keepScreenOn = preferences.standByModeEnabled &&
            !preferences.ecoModeEnabled &&
            !allowScreenOffOnBattery
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        // Draw edge-to-edge including display cutout area
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val layoutParams = window.attributes
        val targetCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        var attrsChanged = false
        if (layoutParams.layoutInDisplayCutoutMode != targetCutoutMode) {
            layoutParams.layoutInDisplayCutoutMode = targetCutoutMode
            attrsChanged = true
        }

        // Per-window brightness (ultra-low during Idle Standby, optional scheduled night dim)
        val nightScheduleActive = preferences.autoNightDimEnabled &&
            isWithinNightSchedule(currentHour, preferences.nightStartHour, preferences.nightEndHour)
        val targetBrightness = when {
            isIdleLocked -> idleBrightness.coerceIn(0.03f, 0.35f)
            nightScheduleActive -> preferences.nightBrightness.coerceIn(0.03f, 0.5f)
            preferences.brightnessMode == BrightnessMode.AUTO -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            preferences.brightnessMode == BrightnessMode.MANUAL -> preferences.manualBrightness.coerceIn(0.05f, 1.0f)
            else -> preferences.nightBrightness.coerceIn(0.03f, 0.5f)
        }
        if (layoutParams.screenBrightness != targetBrightness) {
            layoutParams.screenBrightness = targetBrightness
            attrsChanged = true
        }
        if (attrsChanged) {
            window.attributes = layoutParams
        }

        // Always locked to horizontal (sensorLandscape) in all modes
        val targetOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (activity.requestedOrientation != targetOrientation) {
            activity.requestedOrientation = targetOrientation
        }

        // Immersive bars in StandBy Mode for edge-to-edge OLED StandBy aesthetics
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = false
        insetsController.isAppearanceLightNavigationBars = false
        if (preferences.standByModeEnabled) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
