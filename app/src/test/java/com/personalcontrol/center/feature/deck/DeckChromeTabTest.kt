package com.personalcontrol.center.feature.deck

import com.personalcontrol.center.integrations.deck.DeckActionType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckChromeTabTest {
    @Test
    fun `guia preserva perfil e endereco`() {
        val tab = DeckChromeTab("https://redmine.example.org/issues", "Profile 1")
        assertTrue(tab.valid())
        assertEquals(tab, DeckChromeTab.read(Json.encodeToString(DeckChromeTab.serializer(), tab)))
    }

    @Test
    fun `guia exige perfil e endereco web sem credenciais`() {
        assertFalse(DeckChromeTab("https://example.org", "").valid())
        assertFalse(DeckChromeTab("file:///tmp/file", "Default").valid())
        assertFalse(DeckChromeTab("javascript:alert(1)", "Default").valid())
        assertFalse(DeckChromeTab("https://user:password@example.org", "Default").valid())
        assertTrue(DeckChromeTab("http://localhost:8080", "Default").valid())
    }

    @Test
    fun `favorito preserva identificador e perfil`() {
        val bookmark = DeckChromeTab(profile = "Profile 2", bookmarkId = "42")
        assertTrue(bookmark.valid())
        assertFalse(bookmark.copy(profile = "").valid())
        assertEquals(bookmark, DeckChromeTab.read(Json.encodeToString(DeckChromeTab.serializer(), bookmark)))
    }

    @Test
    fun `atalho antigo de localizar pede selecao do dispositivo`() {
        val button = DeckButton("Localizar iPhone", "location", DeckActionType.RUN_SHORTCUT, "Localizar iPhone")
        assertTrue(button.needsDeviceSelection())
        assertFalse(button.copy(action = DeckActionType.LOCATE_DEVICE).needsDeviceSelection())
        assertFalse(button.copy(value = "Outro atalho").needsDeviceSelection())
    }
}
