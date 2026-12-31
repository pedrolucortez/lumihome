package com.personalcontrol.center.core.datastore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestClockPreferencesTest {

    @Test
    fun colorPaletteContainsBrancoBegeAndAtLeast17Colors() {
        val colors = RestAnalogClockColor.entries
        assertTrue("Expected at least 17 clock colors, got ${colors.size}", colors.size >= 17)
        assertTrue(colors.contains(RestAnalogClockColor.BRANCO))
        assertTrue(colors.contains(RestAnalogClockColor.BEGE))
    }

    @Test
    fun lightBackgroundsUseDarkHandsAndDigitalInk() {
        val lightColors = listOf(
            RestAnalogClockColor.BRANCO,
            RestAnalogClockColor.BEGE,
            RestAnalogClockColor.CREME,
            RestAnalogClockColor.LAVANDA,
            RestAnalogClockColor.MENTA,
        )
        for (swatch in lightColors) {
            assertNotEquals(
                "${swatch.name} should not use white analog hands",
                0xFFFFFFFF,
                swatch.handArgb,
            )
            assertNotEquals(
                "${swatch.name} should not use white digital ink",
                0xFFFFFFFF,
                swatch.digitalInkArgb,
            )
        }
    }

    @Test
    fun clockTypographyEnumsAreOrderedAndPopulated() {
        assertTrue(RestClockFont.entries.size >= 10)

        val scales = RestClockScale.entries.map { it.factor }
        assertEquals(scales.sorted(), scales)
        assertEquals(scales.size, scales.distinct().size)

        val weights = RestClockWeight.entries.map { it.weightValue }
        assertEquals(weights.sorted(), weights)
        assertEquals(weights.size, weights.distinct().size)
    }

    @Test
    fun blackClockUsesWhiteNumeralsAndBeigeHands() {
        val black = RestAnalogClockColor.PRETO
        assertEquals(0xFF000000, black.bgArgb)
        assertEquals(0xFFFFFFFF, black.numeralArgb)
        assertEquals(0xFFEADBC8, black.handArgb)
        assertEquals(0xFFFFFFFF, black.digitalInkArgb)
    }

    @Test
    fun userPreferencesDefaultsMatchExpectedClockSettings() {
        val prefs = UserPreferences()
        assertEquals(RestClockFont.FREDOKA, prefs.restClockFont)
        assertEquals(RestClockScale.NORMAL, prefs.restClockScale)
        assertEquals(RestClockWeight.BOLD, prefs.restClockWeight)
    }
}
