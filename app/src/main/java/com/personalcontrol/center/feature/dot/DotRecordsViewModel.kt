package com.personalcontrol.center.feature.dot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.data.repository.DotRepository
import com.personalcontrol.center.data.repository.ReminderRepository
import com.personalcontrol.center.domain.model.DotRecord
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.integrations.dot.DotBackendClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DotFilter(val label: String) {
    ALL("Todos"),
    UNREAD("Não lidos"),
}

data class DotRecordsUiState(
    val allRecords: List<DotRecord> = emptyList(),
    val filter: DotFilter = DotFilter.ALL,
    val selectedRecordId: String? = null,
    val feedbackMessage: String? = null,
    val isSending: Boolean = false,
    val isSynthesizingAudio: Boolean = false,
    val savedReminderRecordIds: Set<String> = emptySet(),
    val activeModel: String = "gpt-4o-mini",
) {
    val unreadCount: Int get() = allRecords.count { !it.isRead }
    val filteredRecords: List<DotRecord>
        get() = when (filter) {
            DotFilter.ALL -> allRecords
            DotFilter.UNREAD -> allRecords.filter { !it.isRead }
        }
    val selectedRecord: DotRecord?
        get() = filteredRecords.firstOrNull { it.id == selectedRecordId }
            ?: filteredRecords.firstOrNull()
}

@HiltViewModel
class DotRecordsViewModel @Inject constructor(
    private val repository: DotRepository,
    private val dotClient: DotBackendClient,
    private val reminderRepository: ReminderRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    val audioPlayer: DotAudioPlayerController,
    private val logger: AppLogger,
) : ViewModel() {

    private val _filter = MutableStateFlow(DotFilter.ALL)
    private val _selectedId = MutableStateFlow<String?>(null)
    private val _feedback = MutableStateFlow<String?>(null)
    private val _isSending = MutableStateFlow(false)
    private val _isSynthesizing = MutableStateFlow(false)
    private val _savedReminders = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<DotRecordsUiState> = combine(
        repository.observeRecords(),
        _filter.asStateFlow(),
        _selectedId.asStateFlow(),
        combine(_feedback.asStateFlow(), _isSending.asStateFlow(), _isSynthesizing.asStateFlow()) { f, s, a ->
            Triple(f, s, a)
        },
        combine(_savedReminders.asStateFlow(), preferencesDataStore.preferences) { sr, p ->
            sr to p.dotModel
        },
    ) { records, filter, selectedId, status, extra ->
        DotRecordsUiState(
            allRecords = records,
            filter = filter,
            selectedRecordId = selectedId,
            feedbackMessage = status.first,
            isSending = status.second,
            isSynthesizingAudio = status.third,
            savedReminderRecordIds = extra.first,
            activeModel = extra.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DotRecordsUiState(),
    )

    fun selectFilter(filter: DotFilter) { _filter.value = filter }
    fun selectRecord(id: String) { _selectedId.value = id }
    fun showFeedback(message: String) { _feedback.value = message }
    fun clearFeedback() { _feedback.value = null }

    fun toggleRead(record: DotRecord) {
        viewModelScope.launch {
            repository.setRead(record.id, !record.isRead)
        }
    }

    fun sendMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            _feedback.value = null
            val history = uiState.value.allRecords
                .filter { it.id.startsWith("dot_") }
                .sortedBy { it.createdAt }
                .takeLast(3)
                .flatMap { rec ->
                    val parts = rec.transcript.split("\n\nDot:")
                    if (parts.size == 2) {
                        val u = parts[0].removePrefix("Você:").trim()
                        val a = parts[1].trim()
                        listOf("user" to u, "assistant" to a)
                    } else {
                        listOf("assistant" to rec.summary)
                    }
                }
            dotClient.sendChatMessage(clean, history)
                .onSuccess { entity ->
                    _selectedId.value = entity.id
                    logger.info("Dot", "Resposta recebida (${entity.tagsCsv})")
                }
                .onFailure { err ->
                    logger.error("Dot", "Falha ao enviar para OpenAI ChatGPT API", err)
                    _feedback.value = err.message ?: "Falha ao chamar OpenAI API"
                }
            _isSending.value = false
        }
    }

    fun speakOrTogglePlay(record: DotRecord) {
        val existingUrl = record.audioUrl?.takeIf(String::isNotBlank)
        if (existingUrl != null) {
            audioPlayer.togglePlay(record.id, existingUrl)
            return
        }
        if (_isSynthesizing.value) return
        viewModelScope.launch {
            _isSynthesizing.value = true
            val replyOnly = record.transcript.substringAfter("\n\nDot:", record.summary).trim()
            dotClient.synthesizeSpeech(record.id, replyOnly.ifBlank { record.summary })
                .onSuccess { uri ->
                    audioPlayer.togglePlay(record.id, uri)
                }
                .onFailure { err ->
                    logger.error("Dot", "Erro TTS OpenAI", err)
                    _feedback.value = err.message ?: "Falha ao gerar áudio TTS"
                }
            _isSynthesizing.value = false
        }
    }

    fun saveToReminders(record: DotRecord) {
        if (record.id in _savedReminders.value) return
        viewModelScope.launch {
            reminderRepository.save(
                Reminder(
                    title = record.title,
                    description = record.summary,
                    dueTimeLabel = "Hoje",
                    priority = ReminderPriority.MEDIUM,
                    category = "Dot",
                ),
            )
            _savedReminders.value = _savedReminders.value + record.id
            _feedback.value = "Salvo em Lembretes"
        }
    }

    fun importExportJson(content: String) {
        viewModelScope.launch {
            repository.importChatGptExport(content)
                .onSuccess { count ->
                    logger.info("Dot", "$count registros importados do export oficial ChatGPT")
                    _feedback.value = "$count conversa(s) importada(s)"
                }
                .onFailure { error ->
                    logger.error("Dot", "Erro ao importar export ChatGPT", error)
                    _feedback.value = error.message ?: "Falha ao ler conversations.json"
                }
        }
    }

    override fun onCleared() {
        audioPlayer.release()
        super.onCleared()
    }
}
