package com.personalcontrol.center.feature.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightLogicTest {

    @Test
    fun `matches ignores accents, case and extra words`() {
        assertTrue(SpotlightLogic.matches(SpotlightAction.SETTINGS, "configurações"))
        assertTrue(SpotlightLogic.matches(SpotlightAction.SETTINGS, "AJUSTES"))
        assertTrue(SpotlightLogic.matches(SpotlightAction.SETTINGS, "config"))
        assertFalse(SpotlightLogic.matches(SpotlightAction.SETTINGS, "spotify"))
    }

    @Test
    fun `multiple terms must all match the same action`() {
        assertTrue(SpotlightLogic.matches(SpotlightAction.CHATGPT_APP, "app chatgpt"))
        assertTrue(SpotlightLogic.matches(SpotlightAction.REMINDERS, "lembretes"))
        assertFalse(SpotlightLogic.matches(SpotlightAction.REMINDERS, "lembretes spotify"))
    }

    @Test
    fun `query is used to filter the available shortcuts`() {
        val results = SpotlightAction.entries
            .filter { SpotlightLogic.matches(it, "chatgpt") }
            .map { it.name }
        assertTrue(results.contains("CHATGPT_APP"))
        assertTrue(results.contains("DOT"))
    }

    @Test
    fun `splitCapture keeps the first line as title and the rest as body`() {
        val (title, body) = SpotlightLogic.splitCapture("Comprar pão\nLeite\nOvos")!!
        assertEquals("Comprar pão", title)
        assertEquals("Leite\nOvos", body)
    }

    @Test
    fun `splitCapture preserves overflow from a long first line`() {
        val longLine = "a".repeat(130)
        val (title, body) = SpotlightLogic.splitCapture(longLine, titleLimit = 120)!!
        assertEquals(120, title.length)
        assertTrue(body.contains("a".repeat(10)))
    }

    @Test
    fun `splitCapture returns null for blank text`() {
        assertNull(SpotlightLogic.splitCapture("   \n  "))
    }

    @Test
    fun `appendDictation joins partial text without losing either side`() {
        assertEquals("Lembrar de", SpotlightLogic.appendDictation("Lembrar de", " "))
        assertEquals("Lembrar de comprar pão", SpotlightLogic.appendDictation("Lembrar de", "comprar pão"))
        assertEquals("comprar pão", SpotlightLogic.appendDictation("  ", " comprar pão "))
    }

    @Test
    fun `vertical swipe opens in both directions once past threshold`() {
        assertFalse(SpotlightLogic.isSpotlightSwipe(20f, 44f))
        assertTrue(SpotlightLogic.isSpotlightSwipe(44f, 44f))
        assertTrue(SpotlightLogic.isSpotlightSwipe(-45f, 44f))
    }
}
