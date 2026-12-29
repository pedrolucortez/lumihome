package com.personalcontrol.center.feature.muse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.data.repository.MuseRepository
import com.personalcontrol.center.domain.model.MuseAlert
import com.personalcontrol.center.integrations.muse.MuseWebhookClient
import com.personalcontrol.center.integrations.muse.gadget.MuseGadgetManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MuseFilter(val label: String) {
    ALL("Todos"),
    UNREAD("Não lidos"),
}

data class MuseAlertsUiState(
    val allAlerts: List<MuseAlert> = emptyList(),
    val filter: MuseFilter = MuseFilter.ALL,
    val selectedAlertId: String? = null,
    val isSending: Boolean = false,
    val feedbackMessage: String? = null,
    val activeModel: String = "muse-spark-1.3",
) {
    val unreadCount: Int get() = allAlerts.count { !it.isRead }
    val filteredAlerts: List<MuseAlert>
        get() = when (filter) {
            MuseFilter.ALL -> allAlerts
            MuseFilter.UNREAD -> allAlerts.filter { !it.isRead }
        }
    val selectedAlert: MuseAlert?
        get() = filteredAlerts.firstOrNull { it.id == selectedAlertId }
            ?: filteredAlerts.firstOrNull()
}

@HiltViewModel
class MuseAlertsViewModel @Inject constructor(
    private val repository: MuseRepository,
    private val museClient: MuseWebhookClient,
    private val museGadgetManager: MuseGadgetManager,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val logger: AppLogger,
) : ViewModel() {

    private val _filter = MutableStateFlow(MuseFilter.ALL)
    private val _selectedId = MutableStateFlow<String?>(null)
    private val _isSending = MutableStateFlow(false)
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MuseAlertsUiState> = combine(
        repository.observeAlerts(),
        _filter.asStateFlow(),
        _selectedId.asStateFlow(),
        combine(_isSending.asStateFlow(), _feedback.asStateFlow(), preferencesDataStore.preferences) { s, f, p ->
            Triple(s, f, p.museModel)
        },
    ) { alerts, filter, selectedId, extra ->
        MuseAlertsUiState(
            allAlerts = alerts,
            filter = filter,
            selectedAlertId = selectedId,
            isSending = extra.first,
            feedbackMessage = extra.second,
            activeModel = extra.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MuseAlertsUiState(),
    )

    fun selectFilter(filter: MuseFilter) { _filter.value = filter }
    fun selectAlert(id: String) { _selectedId.value = id }
    fun showFeedback(message: String) { _feedback.value = message }
    fun clearFeedback() { _feedback.value = null }

    fun toggleRead(alert: MuseAlert) {
        viewModelScope.launch {
            repository.setRead(alert.id, !alert.isRead)
        }
    }

    fun markAllRead() {
        val unreadIds = uiState.value.allAlerts.filter { !it.isRead }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllRead(unreadIds)
        }
    }

    fun sendMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            _feedback.value = null
            if (museGadgetManager.isConnected()) {
                museGadgetManager.sendChat(clean)
                    .onSuccess {
                        logger.info("Muse", "Mensagem enviada via Muse Gadget")
                    }
                    .onFailure { err ->
                        logger.error("Muse", "Falha ao enviar via Muse Gadget", err)
                        _feedback.value = err.message ?: "Falha ao enviar para Muse Gadget"
                    }
                _isSending.value = false
                return@launch
            }
            val history = uiState.value.allAlerts
                .filter { it.id.startsWith("muse_u_") || it.id.startsWith("muse_a_") }
                .sortedBy { it.createdAt }
                .takeLast(8)
                .map { item ->
                    val role = if (item.id.startsWith("muse_u_")) "user" else "assistant"
                    role to item.fullDescription
                }
            museClient.sendChatMessage(clean, history)
                .onSuccess { reply ->
                    _selectedId.value = reply.id
                    logger.info("Muse", "Resposta recebida (${reply.category})")
                }
                .onFailure { err ->
                    logger.error("Muse", "Falha ao enviar para Meta Muse API", err)
                    _feedback.value = err.message ?: "Falha ao chamar Meta Muse API"
                }
            _isSending.value = false
        }
    }
}
