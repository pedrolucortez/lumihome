package com.personalcontrol.center.feature.deck

import android.content.Context
import android.content.SharedPreferences
import com.personalcontrol.center.integrations.deck.DeckActionType
import com.personalcontrol.center.integrations.deck.DeckMacState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class DeckButton(
    val label: String,
    val icon: String,
    val action: DeckActionType,
    /** Identificador do aplicativo ou nome do atalho. */
    val value: String? = null,
    val confirm: Boolean = false,
    val color: Int = 0xFFFFFF,
    val opacity: Float = 0.09f,
    val appIcon: String? = null,
) {
    fun needsDeviceSelection(): Boolean {
        if (action != DeckActionType.RUN_SHORTCUT) return false
        return value?.trim()?.equals("Localizar iPhone", ignoreCase = true) == true
    }
}

/** Páginas de 8 posições fixas (4 × 2); null é uma posição vazia. */
@Serializable
data class DeckLayout(
    val pages: List<List<DeckButton?>>,
    val columns: Int = COLUMNS,
    val rows: Int = ROWS,
) {

    val slots: Int get() = columns * rows
    val deckPages: Int get() = maxOf(4, pages.size)

    fun button(page: Int, slot: Int): DeckButton? = pages.getOrNull(page)?.getOrNull(slot)

    /** Há sempre uma página em branco no fim para crescer, até [MAX_PAGES]. */
    val visiblePages: Int
        get() = if (pages.last().any { it != null } && pages.size < MAX_PAGES) pages.size + 1 else pages.size

    fun with(page: Int, slot: Int, button: DeckButton?): DeckLayout {
        if (slot !in 0 until slots) return this
        return edit(page) { it[slot] = button }
    }

    /** Troca as duas posições, inclusive quando o destino está vazio. */
    fun swap(page: Int, from: Int, to: Int): DeckLayout = edit(page) {
        val moved = it[from]
        it[from] = it[to]
        it[to] = moved
    }

    private fun edit(page: Int, change: (MutableList<DeckButton?>) -> Unit): DeckLayout {
        if (page !in 0 until MAX_PAGES) return this
        val next = pages.toMutableList()
        while (next.size <= page) next += List(slots) { null }
        next[page] = next[page].toMutableList().also(change)
        return copy(pages = next).normalized()
    }

    fun moveToPage(page: Int, slot: Int, targetPage: Int, targetSlot: Int): DeckLayout {
        val button = button(page, slot) ?: return this
        if (targetPage !in 0 until deckPages) return this
        if (targetSlot !in 0 until slots) return this
        if (page == targetPage) {
            if (slot == targetSlot) return this
        }
        val displaced = button(targetPage, targetSlot)
        return with(page, slot, displaced).with(targetPage, targetSlot, button)
    }

    /** Redimensiona sem perder botões. Os excedentes ocupam posições livres nas páginas. */
    fun resize(columns: Int, rows: Int): DeckLayout? {
        if (columns !in 1..5) return null
        if (rows !in 1..4) return null
        val capacity = columns * rows
        val next = List(deckPages) { MutableList<DeckButton?>(capacity) { null } }
        val overflow = mutableListOf<DeckButton>()
        pages.forEachIndexed { page, buttons ->
            buttons.forEachIndexed { slot, button ->
                if (button != null) {
                    if (slot < capacity) next[page][slot] = button else overflow += button
                }
            }
        }
        val free = next.flatMapIndexed { page, buttons ->
            buttons.indices.filter { buttons[it] == null }.map { page to it }
        }
        if (overflow.size > free.size) return null
        overflow.forEachIndexed { index, button ->
            val (page, slot) = free[index]
            next[page][slot] = button
        }
        return copy(pages = next, columns = columns, rows = rows).normalized()
    }

    /** Completa páginas curtas e descarta as vazias do fim. */
    fun normalized(): DeckLayout {
        val safeColumns = columns.coerceIn(1, 5)
        val safeRows = rows.coerceIn(1, 4)
        val full = pages.take(MAX_PAGES).map { page -> List(safeColumns * safeRows) { page.getOrNull(it) } }
            .dropLastWhile { page -> page.all { it == null } }
        return copy(pages = full.ifEmpty { listOf(List(safeColumns * safeRows) { null }) },
            columns = safeColumns, rows = safeRows)
    }

    companion object {
        const val COLUMNS = 4
        const val ROWS = 2
        const val SLOTS = COLUMNS * ROWS
        const val MAX_PAGES = 6
        private val EMPTY_PAGE: List<DeckButton?> = List(SLOTS) { null }

        val Default = DeckLayout(listOf(
            listOf(
                DeckButton("Safari", "web", DeckActionType.OPEN_APP, "com.apple.Safari"),
                DeckButton("Terminal", "terminal", DeckActionType.OPEN_APP, "com.apple.Terminal"),
                DeckButton("VS Code", "code", DeckActionType.OPEN_APP, "com.microsoft.VSCode"),
                DeckButton("Bloquear", "lock", DeckActionType.LOCK),
                DeckButton("Play/Pause", "play", DeckActionType.PLAY_PAUSE),
                DeckButton("Mudo", "mute", DeckActionType.MUTE),
                DeckButton("Volume −", "volume_down", DeckActionType.VOLUME_DOWN),
                DeckButton("Volume +", "volume_up", DeckActionType.VOLUME_UP),
            ),
        ))

        /** Posição sob o centro do botão arrastado, ou null fora da grade. */
        fun dropSlot(from: Int, dx: Float, dy: Float, cellWidth: Float, cellHeight: Float,
                     columns: Int = COLUMNS, rows: Int = ROWS): Int? {
            if (cellWidth <= 0f) return null
            if (cellHeight <= 0f) return null
            val column = kotlin.math.floor(from % columns + 0.5f + dx / cellWidth).toInt()
            val row = kotlin.math.floor(from / columns + 0.5f + dy / cellHeight).toInt()
            return if (column in 0 until columns && row in 0 until rows) row * columns + column else null
        }
    }
}

/** Aceso quando o que o botão representa está acontecendo no Mac. */
fun DeckButton.isActive(mac: DeckMacState): Boolean = when (action) {
    DeckActionType.OPEN_APP -> value != null && value == mac.front
    DeckActionType.MUTE -> mac.muted == true
    else -> false
}

fun DeckButton.isRunning(mac: DeckMacState): Boolean =
    action == DeckActionType.OPEN_APP && value != null && value in mac.running

@Singleton
class DeckLayoutStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(read())
    val layout: StateFlow<DeckLayout> = state.asStateFlow()

    // Campo, e não variável local: o SharedPreferences guarda só referência fraca. Cobre a restauração de backup.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state.value = read() }

    init { prefs.registerOnSharedPreferenceChangeListener(listener) }

    fun update(change: (DeckLayout) -> DeckLayout) {
        state.update(change)
        prefs.edit().putString(KEY, json.encodeToString(DeckLayout.serializer(), state.value)).apply()
    }

    private fun read(): DeckLayout = prefs.getString(KEY, null)
        ?.let { runCatching { json.decodeFromString(DeckLayout.serializer(), it).normalized() }.getOrNull() }
        ?: DeckLayout.Default

    companion object {
        const val PREFS = "lumi_deck"
        private const val KEY = "layout"
    }
}
