package com.personalcontrol.center.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceHelperTest {

    @Test
    fun generate_producesValidUrlSafePkcePair() {
        val pair = PkceHelper.generate()
        assertTrue(pair.codeVerifier.length >= 43)
        assertTrue(pair.state.isNotBlank())
        assertFalse(pair.codeVerifier.contains("+"))
        assertFalse(pair.codeVerifier.contains("/"))
        assertFalse(pair.codeVerifier.contains("="))
        assertEquals(PkceHelper.challengeFor(pair.codeVerifier), pair.codeChallenge)
    }

    @Test
    fun challengeFor_matchesRfc7636Vector() {
        // RFC 7636 Appendix B test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expected = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expected, PkceHelper.challengeFor(verifier))
    }
}
