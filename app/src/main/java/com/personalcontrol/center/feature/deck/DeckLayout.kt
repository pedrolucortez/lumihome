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
)

/** Páginas de 8 posições fixas (4 × 2); null é uma posição vazia. */
@Serializable
data class DeckLayout(val pages: List<List<DeckButton?>>) {

    fun button(page: Int, slot: Int): DeckButton? = pages.getOrNull(page)?.getOrNull(slot)

    /** Há sempre uma página em branco no fim para crescer, até [MAX_PAGES]. */
    val visiblePages: Int
        get() = if (pages.last().any { it != null } && pages.size < MAX_PAGES) pages.size + 1 else pages.size

    fun with(page: Int, slot: Int, button: DeckButton?): DeckLayout = edit(page) { it[slot] = button }

    /** Troca as duas posições, inclusive quando o destino está vazio. */
    fun swap(page: Int, from: Int, to: Int): DeckLayout = edit(page) {
        val moved = it[from]
        it[from] = it[to]
        it[to] = moved
    }

    private fun edit(page: Int, change: (MutableList<DeckButton?>) -> Unit): DeckLayout {
        if (page !in 0 until MAX_PAGES) return this
        val next = pages.toMutableList()
        while (next.size <= page) next += EMPTY_PAGE
        next[page] = next[page].toMutableList().also(change)
        return DeckLayout(next).normalized()
    }

    /** Completa páginas curtas e descarta as vazias do fim. */
    fun normalized(): DeckLayout {
        val full = pages.take(MAX_PAGES).map { page -> List(SLOTS) { page.getOrNull(it) } }
            .dropLastWhile { page -> page.all { it == null } }
        return DeckLayout(full.ifEmpty { listOf(EMPTY_PAGE) })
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
        fun dropSlot(from: Int, dx: Float, dy: Float, cellWidth: Float, cellHeight: Float): Int? {
            if (cellWidth <= 0f || cellHeight <= 0f) return null
            val column = kotlin.math.floor(from % COLUMNS + 0.5f + dx / cellWidth).toInt()
            val row = kotlin.math.floor(from / COLUMNS + 0.5f + dy / cellHeight).toInt()
            return if (column in 0 until COLUMNS && row in 0 until ROWS) row * COLUMNS + column else null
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
