package com.personalcontrol.center.feature.codex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.data.repository.CodexRepository
import com.personalcontrol.center.domain.model.CodexExecution
import com.personalcontrol.center.domain.model.CodexUsageSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CodexPeriod(val label: String) {
    TODAY("Hoje"),
    WEEK("Semana"),
}

enum class CodexStatusFilter(val label: String) {
    ALL("Todos"),
    DONE("Concluído"),
    ERROR("Erro"),
}

data class CodexDetailUiState(
    val summary: CodexUsageSummary = CodexUsageSummary(),
    val executions: List<CodexExecution> = emptyList(),
    val selectedPeriod: CodexPeriod = CodexPeriod.TODAY,
    val statusFilter: CodexStatusFilter = CodexStatusFilter.ALL,
    val selectedExecution: CodexExecution? = null,
    val showLimitsDialog: Boolean = false,
    val feedbackMessage: String? = null,
) {
    val filteredExecutions: List<CodexExecution>
        get() = when (statusFilter) {
            CodexStatusFilter.ALL -> executions
            CodexStatusFilter.DONE -> executions.filter { it.status.equals("Concluído", ignoreCase = true) }
            CodexStatusFilter.ERROR -> executions.filter { it.status.equals("Erro", ignoreCase = true) }
        }
}

@HiltViewModel
class CodexDetailViewModel @Inject constructor(
    private val repository: CodexRepository,
    private val logger: AppLogger,
) : ViewModel() {

    private val _period = MutableStateFlow(CodexPeriod.TODAY)
    private val _statusFilter = MutableStateFlow(CodexStatusFilter.ALL)
    private val _selectedExecution = MutableStateFlow<CodexExecution?>(null)
    private val _showLimitsDialog = MutableStateFlow(false)
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CodexDetailUiState> = combine(
        repository.observeSummary(),
        repository.observeExecutions(),
        _period.asStateFlow(),
        _statusFilter.asStateFlow(),
        combine(
            _selectedExecution.asStateFlow(),
            _showLimitsDialog.asStateFlow(),
            _feedback.asStateFlow(),
        ) { exec, dialog, msg -> Triple(exec, dialog, msg) },
    ) { summary, executions, period, statusFilter, extra ->
        CodexDetailUiState(
            summary = summary,
            executions = executions,
            selectedPeriod = period,
            statusFilter = statusFilter,
            selectedExecution = extra.first,
            showLimitsDialog = extra.second,
            feedbackMessage = extra.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CodexDetailUiState(),
    )

    fun selectPeriod(period: CodexPeriod) { _period.value = period }
    fun selectStatusFilter(filter: CodexStatusFilter) { _statusFilter.value = filter }
    fun selectExecution(execution: CodexExecution?) { _selectedExecution.value = execution }
    fun setLimitsDialogVisible(visible: Boolean) { _showLimitsDialog.value = visible }
    fun showFeedback(message: String) { _feedback.value = message }
    fun clearFeedback() { _feedback.value = null }

    fun saveLimits(dailyMinutes: Int, weeklyMinutes: Int) {
        viewModelScope.launch {
            repository.updateLimits(dailyMinutes, weeklyMinutes)
            _showLimitsDialog.value = false
            _feedback.value = "Limites atualizados"
        }
    }

    fun importJsonl(fileName: String, content: String) {
        viewModelScope.launch {
            repository.importJsonlSession(fileName, content)
                .onSuccess { count ->
                    logger.info("Codex", "Sessão JSONL importada: $fileName")
                    _feedback.value = "$count sessão importada de $fileName"
                }
                .onFailure { error ->
                    logger.error("Codex", "Falha ao importar JSONL", error)
                    _feedback.value = error.message ?: "Erro ao importar arquivo JSONL"
                }
        }
    }
}
