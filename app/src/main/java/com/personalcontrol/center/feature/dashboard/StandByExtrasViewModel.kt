package com.personalcontrol.center.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.data.repository.RedmineRepository
import com.personalcontrol.center.data.repository.ReminderRepository
import com.personalcontrol.center.domain.model.RedmineClosedIssue
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.Reminder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class StandByExtrasUiState(
    val feedback: String? = null,
)

/** Tarefas concluídas hoje no Redmine, carregadas ao abrir o checklist de fim do dia. */
data class ClosedTodayState(
    val isLoading: Boolean = false,
    val issues: List<RedmineClosedIssue> = emptyList(),
    val hasError: Boolean = false,
)

@HiltViewModel
class StandByExtrasViewModel @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore,
    private val reminderRepository: ReminderRepository,
    private val redmineRepository: RedmineRepository,
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    /** Local editable scratchpad text, persisted with debounce to DataStore. */
    private val _scratchpad = MutableStateFlow("")
    val scratchpad: StateFlow<String> = _scratchpad.asStateFlow()

    private val _closedToday = MutableStateFlow(ClosedTodayState())
    val closedToday: StateFlow<ClosedTodayState> = _closedToday.asStateFlow()

    val uiState: StateFlow<StandByExtrasUiState> = _feedback
        .map { StandByExtrasUiState(feedback = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), StandByExtrasUiState())

    init {
        viewModelScope.launch {
            _scratchpad.value = preferencesDataStore.preferences.first().scratchpadText
            @OptIn(FlowPreview::class)
            _scratchpad.drop(1).debounce(600L).collect { preferencesDataStore.setScratchpadText(it) }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    /** Busca no Redmine as tarefas concluídas hoje; mantém a lista anterior enquanto recarrega. */
    fun loadClosedToday() {
        viewModelScope.launch {
            _closedToday.update { it.copy(isLoading = true, hasError = false) }
            redmineRepository.fetchClosedToday()
                .onSuccess { list -> _closedToday.value = ClosedTodayState(issues = list) }
                .onFailure { _closedToday.update { it.copy(isLoading = false, hasError = true) } }
        }
    }

    // ---------------- Scratchpad ----------------
    fun updateScratchpad(text: String) {
        _scratchpad.value = text.take(4_000)
    }

    fun appendScratchpad(spoken: String) {
        val current = _scratchpad.value
        _scratchpad.value = if (current.isBlank()) spoken.trim() else "${current.trimEnd()}\n${spoken.trim()}"
    }

    fun clearScratchpad() {
        _scratchpad.value = ""
    }

    private fun scratchTitleAndBody(): Pair<String, String>? {
        val text = _scratchpad.value.trim()
        if (text.isEmpty()) return null
        val firstLine = text.lineSequence().first().trim().take(120)
        val rest = text.lineSequence().drop(1).joinToString("\n").trim()
        return firstLine to rest
    }

    fun scratchpadToReminder() {
        val (title, body) = scratchTitleAndBody() ?: return
        viewModelScope.launch(Dispatchers.IO) {
            reminderRepository.save(Reminder(title = title, description = body))
            _feedback.value = "Lembrete criado"
            _scratchpad.value = ""
        }
    }

    /** Captura do Spotlight: acrescenta o texto ao Post-it sem substituir o que já estava lá. */
    fun saveQuickNote(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = _scratchpad.value.trimEnd()
        _scratchpad.value = if (current.isBlank()) clean else "$current\n\n$clean"
        _feedback.value = "Nota salva no Post-it"
    }

    /** Captura do Spotlight: cria uma tarefa no Redmine usando o projeto mais frequente. */
    fun quickCaptureToRedmine(text: String, knownIssues: List<RedmineIssue>) {
        val (title, body) = SpotlightLogic.splitCapture(text) ?: return
        val projectId = knownIssues.filter { it.projectId > 0 }
            .groupingBy { it.projectId }.eachCount()
            .maxByOrNull { it.value }?.key
        if (projectId == null) {
            _feedback.value = "Nenhum projeto Redmine conhecido para criar a tarefa"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val sprintId = redmineRepository.currentSprintVersionId()
                ?: preferencesDataStore.preferences.first().redmineSelectedVersionId
            redmineRepository.createIssue(projectId, title, body, sprintId, null)
                .onSuccess { id ->
                    _feedback.value = "Tarefa #$id criada no Redmine"
                    redmineRepository.syncIssues()
                }
                .onFailure { _feedback.value = it.message ?: "Falha ao criar tarefa" }
        }
    }

    fun scratchpadToRedmine(issues: List<RedmineIssue>) {
        val (title, body) = scratchTitleAndBody() ?: return
        val projectId = issues.filter { it.projectId > 0 }
            .groupingBy { it.projectId }.eachCount()
            .maxByOrNull { it.value }?.key
        if (projectId == null) {
            _feedback.value = "Nenhum projeto Redmine conhecido para criar a tarefa"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val sprintId = redmineRepository.currentSprintVersionId()
                ?: preferencesDataStore.preferences.first().redmineSelectedVersionId
            redmineRepository.createIssue(projectId, title, body, sprintId, null)
                .onSuccess { id ->
                    _feedback.value = "Tarefa #$id criada no Redmine"
                    _scratchpad.value = ""
                    redmineRepository.syncIssues()
                }
                .onFailure { _feedback.value = it.message ?: "Falha ao criar tarefa" }
        }
    }

    // ---------------- End of day ----------------
    fun dismissEndOfDayForToday() {
        viewModelScope.launch {
            preferencesDataStore.setEndOfDayDismissedDate(LocalDate.now().toString())
        }
    }
}
