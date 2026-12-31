package com.personalcontrol.center.integrations.gate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GateRequestConfigTest {
    @Test
    fun formatAuthHeaderValueHandlesPrefixAndBlankToken() {
        assertEquals("Bearer my-token", GateRequestConfig.formatAuthHeaderValue("my-token", "Bearer"))
        assertEquals("Token abc", GateRequestConfig.formatAuthHeaderValue("  abc  ", "  Token "))
        assertEquals("raw-key", GateRequestConfig.formatAuthHeaderValue("raw-key", ""))
        assertNull(GateRequestConfig.formatAuthHeaderValue("   ", "Bearer"))
    }

    @Test
    fun normalizeMethodDefaultsToPost() {
        assertEquals("POST", GateRequestConfig.normalizeMethod("post"))
        assertEquals("GET", GateRequestConfig.normalizeMethod(" get "))
        assertEquals("PUT", GateRequestConfig.normalizeMethod("PUT"))
        assertEquals("POST", GateRequestConfig.normalizeMethod("DELETE"))
        assertEquals("POST", GateRequestConfig.normalizeMethod(""))
    }
}
