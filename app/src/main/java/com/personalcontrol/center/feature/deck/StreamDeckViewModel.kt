package com.personalcontrol.center.feature.deck

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.integrations.deck.DeckClient
import com.personalcontrol.center.integrations.deck.DeckListItem
import com.personalcontrol.center.integrations.deck.DeckActionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado do diálogo de pareamento. */
data class PairingProgress(val busy: Boolean = false, val error: String? = null)

@HiltViewModel
class StreamDeckViewModel @Inject constructor(
    private val client: DeckClient,
    private val store: DeckLayoutStore,
) : ViewModel() {
    val layout = store.layout
    val connection = client.connection
    val macsNearby = client.macsNearby()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private var messageJob: Job? = null

    private val _pairing = MutableStateFlow<PairingProgress?>(null)
    val pairing = _pairing.asStateFlow()

    fun press(button: DeckButton) {
        if (button.action == DeckActionType.INFO) return
        viewModelScope.launch { client.perform(button.action, button.value)?.let(::show) }
    }

    fun save(page: Int, slot: Int, button: DeckButton?) = store.update { it.with(page, slot, button) }
    fun move(page: Int, from: Int, to: Int) = store.update { it.swap(page, from, to) }
    fun moveToPage(page: Int, slot: Int, targetPage: Int, targetSlot: Int) =
        store.update { it.moveToPage(page, slot, targetPage, targetSlot) }

    fun resize(columns: Int, rows: Int): Boolean {
        val resized = layout.value.resize(columns, rows) ?: return false
        store.update { resized }
        return true
    }

    suspend fun loadIcons() {
        val ids = layout.value.pages.flatten().filterNotNull()
            .filter { it.action == com.personalcontrol.center.integrations.deck.DeckActionType.OPEN_APP }
            .filter { it.appIcon == null }.mapNotNull { it.value }.distinct()
        for (id in ids) {
            val icon = client.list("icon:$id")?.firstOrNull()?.icon ?: continue
            store.update { current ->
                current.copy(pages = current.pages.map { page ->
                    page.map { button ->
                        if (button?.action == com.personalcontrol.center.integrations.deck.DeckActionType.OPEN_APP) {
                            if (button.value == id) button.copy(appIcon = icon) else button
                        } else button
                    }
                })
            }
        }
    }

    suspend fun options(what: String): List<DeckListItem>? = client.list(what)

    fun retry() = client.retryNow()
    fun unpair() { viewModelScope.launch { client.unpair() } }

    fun openPairing() { _pairing.value = PairingProgress() }
    fun closePairing() { _pairing.value = null }
    fun pair(host: String, port: Int, code: String) {
        if (_pairing.value?.busy == true) return
        _pairing.value = PairingProgress(busy = true)
        viewModelScope.launch {
            val error = client.pair(host, port, code)
            // Se o diálogo foi fechado no meio, não o reabre.
            if (_pairing.value != null) _pairing.value = error?.let { PairingProgress(error = it) }
            if (error == null) show("Mac pareado")
        }
    }

    private fun show(text: String) {
        messageJob?.cancel()
        _message.value = text
        messageJob = viewModelScope.launch {
            delay(3_500)
            _message.value = null
        }
    }
}
