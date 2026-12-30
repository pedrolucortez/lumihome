package com.personalcontrol.center.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleQrEncoderTest {

    @Test
    fun formatWifiPayload_escapesSpecialCharacters() {
        val payload = SimpleQrEncoder.formatWifiPayload(
            ssid = "Casa;5G:Top",
            password = "p\\a,s\"s",
            security = "WPA",
        )
        assertEquals("WIFI:T:WPA;S:Casa\\;5G\\:Top;P:p\\\\a\\,s\\\"s;;", payload)
    }

    @Test
    fun formatWifiPayload_openNetworkOmitsPassword() {
        val payload = SimpleQrEncoder.formatWifiPayload(
            ssid = "Visitantes",
            password = "ignored",
            security = "nopass",
        )
        assertEquals("WIFI:T:nopass;S:Visitantes;P:;;", payload)
    }

    @Test
    fun encode_selectsExpectedMatrixSizesForShortAndLongPayloads() {
        val shortQr = SimpleQrEncoder.encode("HI")
        assertEquals(21, shortQr.size) // Version 1

        val wifiQr = SimpleQrEncoder.encode(SimpleQrEncoder.formatWifiPayload("MinhaRede5G", "SenhaSegura123"))
        assertTrue(wifiQr.size in listOf(25, 29, 33)) // Version 2..4

        val longQr = SimpleQrEncoder.encode("A".repeat(160))
        assertEquals(49, longQr.size) // Version 8 (multi-block)
    }

    @Test
    fun encode_drawsFinderPatternsAndSeparators() {
        val qr = SimpleQrEncoder.encode("WIFI:T:WPA;S:Lumi;P:12345678;;")
        val n = qr.size

        fun assertFinder(left: Int, top: Int) {
            // Outer 7x7 dark border
            for (i in 0..6) {
                assertTrue(qr.get(left + i, top))
                assertTrue(qr.get(left + i, top + 6))
                assertTrue(qr.get(left, top + i))
                assertTrue(qr.get(left + 6, top + i))
            }
            // Center 3x3 dark square
            for (dy in 2..4) {
                for (dx in 2..4) {
                    assertTrue(qr.get(left + dx, top + dy))
                }
            }
        }

        assertFinder(0, 0)
        assertFinder(n - 7, 0)
        assertFinder(0, n - 7)

        // Separator around top-left finder
        for (i in 0..7) {
            assertFalse(qr.get(7, i))
            assertFalse(qr.get(i, 7))
        }
        // Dark module is always at (8, n - 8)
        assertTrue(qr.get(8, n - 8))
    }
}
