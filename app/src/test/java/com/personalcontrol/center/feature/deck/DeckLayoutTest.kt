package com.personalcontrol.center.feature.deck

import com.personalcontrol.center.integrations.deck.DeckActionType
import com.personalcontrol.center.integrations.deck.DeckMacState
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckLayoutTest {
    private val button = DeckButton("Foco", "bolt", DeckActionType.RUN_SHORTCUT, "Modo foco", confirm = true)

    @Test
    fun `layout padrao ocupa as oito posicoes e sobrevive a gravacao`() {
        assertEquals(8, DeckLayout.Default.pages.single().filterNotNull().size)
        val layout = DeckLayout.Default.with(0, 2, null).with(1, 5, button)
        val json = Json.encodeToString(DeckLayout.serializer(), layout)
        assertEquals(layout, Json.decodeFromString(DeckLayout.serializer(), json))
    }

    @Test
    fun `pagina nova nasce ao usar a pagina em branco e some quando esvazia`() {
        assertEquals(2, DeckLayout.Default.visiblePages)
        val grown = DeckLayout.Default.with(1, 5, button)
        assertEquals(2, grown.pages.size)
        assertEquals(3, grown.visiblePages)
        assertEquals(button, grown.button(1, 5))
        assertEquals(DeckLayout.Default, grown.with(1, 5, null))
    }

    @Test
    fun `limite de paginas e pagina unica vazia`() {
        val full = (0 until DeckLayout.MAX_PAGES).fold(DeckLayout.Default) { layout, page -> layout.with(page, 0, button) }
        assertEquals(DeckLayout.MAX_PAGES, full.visiblePages)
        assertEquals(full, full.with(DeckLayout.MAX_PAGES, 0, button))
        val empty = (0 until DeckLayout.SLOTS).fold(DeckLayout.Default) { layout, slot -> layout.with(0, slot, null) }
        assertEquals(1, empty.visiblePages)
    }

    @Test
    fun `arrastar troca as posicoes inclusive com vazio`() {
        val swapped = DeckLayout.Default.swap(0, 0, 7)
        assertEquals("Volume +", swapped.button(0, 0)?.label)
        assertEquals("Safari", swapped.button(0, 7)?.label)
        val toEmpty = DeckLayout.Default.with(0, 7, null).swap(0, 0, 7)
        assertNull(toEmpty.button(0, 0))
    }

    @Test
    fun `grade pode crescer e reduzir sem perder botoes`() {
        val expanded = DeckLayout.Default.resize(5, 4)!!
        assertEquals(20, expanded.slots)
        val compact = expanded.resize(2, 2)!!
        assertEquals(8, compact.pages.flatten().filterNotNull().size)
        assertEquals(2, compact.pages.size)
        assertNull(DeckLayout.Default.resize(1, 1))
        assertNull(DeckLayout.Default.resize(6, 4))
        val lastSlot = expanded.with(3, 19, button)
        assertEquals(button, lastSlot.button(3, 19))
        assertEquals(20, lastSlot.pages[3].size)
    }

    @Test
    fun `mover entre paginas preserva o botao deslocado`() {
        val layout = DeckLayout.Default.with(1, 0, button)
        val moved = layout.moveToPage(0, 0, 1, 0)
        assertEquals(button, moved.button(0, 0))
        assertEquals("Safari", moved.button(1, 0)?.label)
    }

    @Test
    fun `layout antigo usa grade padrao e mantem os botoes`() {
        val json = """{"pages":[[{"label":"Safari","icon":"web","action":"open_app","value":"com.apple.Safari"}]]}"""
        val layout = Json.decodeFromString(DeckLayout.serializer(), json).normalized()
        assertEquals(8, layout.slots)
        assertEquals(4, layout.deckPages)
        assertEquals("Safari", layout.button(0, 0)?.label)
    }

    @Test
    fun `soltar cai na celula sob o centro do botao`() {
        assertEquals(0, DeckLayout.dropSlot(0, 40f, 0f, 100f, 100f))
        assertEquals(1, DeckLayout.dropSlot(0, 60f, 0f, 100f, 100f))
        assertEquals(6, DeckLayout.dropSlot(0, 200f, 100f, 100f, 100f))
        assertNull(DeckLayout.dropSlot(0, -60f, 0f, 100f, 100f))
        assertNull(DeckLayout.dropSlot(7, 0f, 60f, 100f, 100f))
    }

    @Test
    fun `estado do Mac acende o aplicativo da frente e o mudo`() {
        val mac = DeckMacState(muted = true, front = "com.apple.Safari", running = listOf("com.apple.Safari", "com.apple.Terminal"))
        val (safari, terminal, code) = DeckLayout.Default.pages.first().filterNotNull()
        assertTrue(safari.isActive(mac))
        assertFalse(terminal.isActive(mac))
        assertTrue(terminal.isRunning(mac))
        assertFalse(code.isRunning(mac))
        assertTrue(DeckLayout.Default.button(0, 5)!!.isActive(mac))
    }

    @Test
    fun `endereco manual aceita porta opcional`() {
        assertEquals("192.168.0.10" to 47800, parseDeckAddress("192.168.0.10"))
        assertEquals("mac.local" to 5000, parseDeckAddress("mac.local:5000"))
        assertNull(parseDeckAddress(""))
        assertNull(parseDeckAddress("host:99999"))
        assertNull(parseDeckAddress("http://x"))
    }
}
