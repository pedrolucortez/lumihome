package com.personalcontrol.center.integrations.muse.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseCloudApiTest {
    @Test
    fun normalizeRefreshTokenStripsOnlyHatchPrefix() {
        assertEquals("abc123", MuseCloudApi.normalizeRefreshToken("abc123"))
        assertEquals("abc123", MuseCloudApi.normalizeRefreshToken("hatch_refresh:abc123"))
        assertEquals("abc123", MuseCloudApi.normalizeRefreshToken("hatch_refresh:hatch_refresh:abc123"))
        assertEquals("v1:abc:def", MuseCloudApi.normalizeRefreshToken("hatch_refresh:v1:abc:def"))
        assertEquals("v1:abc:def", MuseCloudApi.normalizeRefreshToken("v1:abc:def"))
        assertEquals("abc", MuseCloudApi.normalizeRefreshToken("  hatch_refresh:abc  "))
    }

    @Test
    fun extractSafeErrorDetailParsesJsonAndTruncatesPlainText() {
        val jsonError = """{"error_title":"Unauthorized","backend_error_code":"token_revoked"}"""
        val parsed = MuseCloudApi.extractSafeErrorDetail(jsonError)
        assertTrue(parsed != null && parsed.contains("Unauthorized") && parsed.contains("token_revoked"))

        val detailError = """{"detail":"invalid refresh token"}"""
        assertEquals("invalid refresh token", MuseCloudApi.extractSafeErrorDetail(detailError))

        val longPlain = "error ".repeat(40)
        val truncated = MuseCloudApi.extractSafeErrorDetail(longPlain)
        assertTrue(truncated != null && truncated.endsWith("…") && truncated.length <= 161)

        assertNull(MuseCloudApi.extractSafeErrorDetail("   \n  "))
    }
}
