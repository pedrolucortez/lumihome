package com.personalcontrol.center.feature.lumihome

import org.junit.Assert.assertEquals
import org.junit.Test

class LumiToolsTest {
    private fun keys(vararg keys: String) = keys.fold(CalculatorState()) { state, key -> state.press(key) }

    @Test fun calculatesAndKeepsHistory() {
        val state = keys("1", "2", "4", "0", "×", "2", "=")
        assertEquals("2480", state.entry)
        assertEquals("2.480", state.history.first().result)
        assertEquals("4960", state.press("=").entry)
    }

    @Test fun supportsDecimalsAndPercent() {
        assertEquals("1,20", formatCalculator("1.20"))
        assertEquals("0.5", keys("5", "0", "%").entry)
        assertEquals("3.5", keys("1", ",", "5", "+", "2", "=").entry)
    }

    @Test fun handlesErrorsAndClear() {
        val error = keys("1", "÷", "0", "=")
        assertEquals("Erro", error.entry)
        assertEquals("7", error.press("7").entry)
        assertEquals("0", error.press("AC").entry)
    }

    @Test fun stopwatchAccumulatesAcrossPauses() {
        assertEquals(1500L, StopwatchState(accumulated = 500, startedAt = 1000).elapsed(2000))
        assertEquals("01:02:03", formatStopwatch(3_723_000))
    }
}
