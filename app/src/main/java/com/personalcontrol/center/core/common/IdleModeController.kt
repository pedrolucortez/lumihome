package com.personalcontrol.center.core.common

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks user inactivity and charging state to:
 * - Enter an ultra-low-power AMOLED standby clock after 1 hour without interaction.
 * - Release FLAG_KEEP_SCREEN_ON after 30 minutes on battery so the screen turns off.
 */
@Singleton
class IdleModeController @Inject constructor() {
    private val _isIdleLocked = MutableStateFlow(false)
    val isIdleLocked: StateFlow<Boolean> = _isIdleLocked.asStateFlow()

    private val _isCharging = MutableStateFlow(false)
    val isCharging: StateFlow<Boolean> = _isCharging.asStateFlow()

    private val _allowScreenOffOnBattery = MutableStateFlow(false)
    val allowScreenOffOnBattery: StateFlow<Boolean> = _allowScreenOffOnBattery.asStateFlow()

    @Volatile private var lastInteractionElapsedMs: Long = SystemClock.elapsedRealtime()
    @Volatile private var lockedAtElapsedMs: Long = 0L

    fun updateChargingState(charging: Boolean) {
        _isCharging.value = charging
        if (charging) {
            _allowScreenOffOnBattery.value = false
        }
    }

    fun recordInteraction() {
        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
        _allowScreenOffOnBattery.value = false
    }

    fun enterIdleNow() {
        lockedAtElapsedMs = SystemClock.elapsedRealtime()
        _isIdleLocked.value = true
    }

    fun wakeUp(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (!_isIdleLocked.value) return false
        // Guard against the button release event immediately dismissing the overlay.
        if (now - lockedAtElapsedMs < WAKE_DEBOUNCE_MS) return false
        _isIdleLocked.value = false
        _allowScreenOffOnBattery.value = false
        lastInteractionElapsedMs = now
        return true
    }

    fun checkIdleTimeout(
        idleTimeoutMs: Long = DEFAULT_IDLE_TIMEOUT_MS,
        batteryScreenOffMs: Long = BATTERY_SCREEN_OFF_MS,
    ) {
        val elapsed = SystemClock.elapsedRealtime() - lastInteractionElapsedMs
        if (!_isCharging.value && elapsed >= batteryScreenOffMs) {
            _allowScreenOffOnBattery.value = true
        }
        if (!_isIdleLocked.value && elapsed >= idleTimeoutMs) {
            enterIdleNow()
        }
    }

    fun remainingBatteryMinutes(): Int {
        if (_isCharging.value) return -1
        val elapsed = SystemClock.elapsedRealtime() - lastInteractionElapsedMs
        val remainingMs = (BATTERY_SCREEN_OFF_MS - elapsed).coerceAtLeast(0L)
        return (remainingMs / 60_000L).toInt()
    }

    companion object {
        const val BATTERY_SCREEN_OFF_MS = 1_800_000L // 30 minutes
        const val DEFAULT_IDLE_TIMEOUT_MS = 3_600_000L // 1 hour
        private const val WAKE_DEBOUNCE_MS = 600L
    }
}
