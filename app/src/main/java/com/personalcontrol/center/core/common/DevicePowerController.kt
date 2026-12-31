package com.personalcontrol.center.core.common

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UserPreferences
import kotlin.math.abs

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

    fun resolveTargetBrightness(
        preferences: UserPreferences,
        isIdleLocked: Boolean,
        currentHour: Int,
        idleBrightness: Float = preferences.manualBrightness,
        hasManualIdleOverride: Boolean = false,
    ): Float {
        if (isIdleLocked && hasManualIdleOverride) {
            return idleBrightness.coerceIn(0.03f, 1.0f)
        }
        val isNight = isWithinNightSchedule(currentHour, preferences.nightStartHour, preferences.nightEndHour)
        if (preferences.autoNightDimEnabled) {
            return if (isNight) {
                preferences.nightBrightness.coerceIn(0.03f, 1.0f)
            } else {
                preferences.manualBrightness.coerceIn(0.05f, 1.0f)
            }
        }
        return when (preferences.brightnessMode) {
            BrightnessMode.AUTO -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            BrightnessMode.MANUAL -> preferences.manualBrightness.coerceIn(0.05f, 1.0f)
            BrightnessMode.NIGHT_DIM -> preferences.nightBrightness.coerceIn(0.03f, 1.0f)
        }
    }

    /** Lightweight per-window brightness update that avoids touching system bars, flags, or insets. */
    fun applyWindowBrightness(activity: Activity, targetBrightness: Float) {
        val window = activity.window
        val layoutParams = window.attributes
        val current = layoutParams.screenBrightness
        val same = if (targetBrightness < 0f && current < 0f) {
            true
        } else {
            abs(current - targetBrightness) <= 0.001f
        }
        if (!same) {
            layoutParams.screenBrightness = targetBrightness
            window.attributes = layoutParams
        }
    }

    fun shouldKeepScreenOn(
        preferences: UserPreferences,
        isCharging: Boolean,
        allowScreenOffOnBattery: Boolean = false,
    ): Boolean = preferences.standByModeEnabled &&
        !preferences.ecoModeEnabled &&
        isCharging &&
        !allowScreenOffOnBattery

    /** Applies keep-screen-on flag, cutout mode, orientation lock, and immersive bars. */
    fun applyWindowChrome(
        activity: Activity,
        preferences: UserPreferences,
        allowScreenOffOnBattery: Boolean = false,
        isCharging: Boolean = false,
    ) {
        val window = activity.window

        // Keep screen on ONLY in StandBy Mode while charging so battery respects system screen timeout.
        val keepScreenOn = shouldKeepScreenOn(
            preferences = preferences,
            isCharging = isCharging,
            allowScreenOffOnBattery = allowScreenOffOnBattery,
        )
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        // Draw edge-to-edge including display cutout area
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val layoutParams = window.attributes
        val targetCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        if (layoutParams.layoutInDisplayCutoutMode != targetCutoutMode) {
            layoutParams.layoutInDisplayCutoutMode = targetCutoutMode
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

    fun applyWindowPreferences(
        activity: Activity,
        preferences: UserPreferences,
        isIdleLocked: Boolean = false,
        allowScreenOffOnBattery: Boolean = false,
        currentHour: Int = java.time.LocalTime.now().hour,
        idleBrightness: Float = 0.35f,
        hasManualIdleOverride: Boolean = false,
        isCharging: Boolean = false,
    ) {
        applyWindowChrome(activity, preferences, allowScreenOffOnBattery, isCharging)
        val targetBrightness = resolveTargetBrightness(
            preferences = preferences,
            isIdleLocked = isIdleLocked,
            currentHour = currentHour,
            idleBrightness = idleBrightness,
            hasManualIdleOverride = hasManualIdleOverride,
        )
        applyWindowBrightness(activity, targetBrightness)
    }
}
