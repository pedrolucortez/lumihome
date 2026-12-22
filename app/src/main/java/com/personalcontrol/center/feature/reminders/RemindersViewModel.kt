package com.personalcontrol.center.feature.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.data.repository.ReminderRepository
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ReminderFilter(val label: String) {
    ALL("Todos"),
    PENDING("Pendentes"),
    COMPLETED("Concluídos"),
}

data class RemindersUiState(
    val reminders: List<Reminder> = emptyList(),
    val filter: ReminderFilter = ReminderFilter.ALL,
    val isAppleSynced: Boolean = false,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
    syncStatusDao: SyncStatusDao,
    private val syncEngine: IntegrationSyncEngine,
) : ViewModel() {

    private val _filter = MutableStateFlow(ReminderFilter.ALL)
    private val _feedback = MutableStateFlow<String?>(null)

    init {
        refreshNow()
    }

    fun refreshNow() {
        viewModelScope.launch(Dispatchers.IO) {
            syncEngine.syncService(ServiceType.REMINDERS)
        }
    }

    val uiState: StateFlow<RemindersUiState> = combine(
        reminderRepository.observeAll(),
        syncStatusDao.observeAll(),
        _filter,
        _feedback,
    ) { allReminders, syncStatuses, filter, feedback ->
        val reminderAuthState = syncStatuses
            .firstOrNull { it.serviceType == ServiceType.REMINDERS.name }
            ?.authState
        val isAppleSynced = reminderAuthState != null &&
            !reminderAuthState.equals("LOCAL", ignoreCase = true) &&
            !reminderAuthState.equals("MISSING", ignoreCase = true)

        RemindersUiState(
            reminders = allReminders.sortedWith(
                compareBy<Reminder> { it.isCompleted }
                    .thenBy { it.priority.sortWeight },
            ),
            filter = filter,
            isAppleSynced = isAppleSynced,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RemindersUiState(),
    )

    fun setFilter(filter: ReminderFilter) {
        _filter.value = filter
    }

    fun toggleReminder(reminder: Reminder) {
        viewModelScope.launch {
            reminderRepository.toggleCompleted(reminder.id, reminder.isCompleted)
        }
    }

    fun addReminder(
        title: String,
        timeLabel: String,
        priority: ReminderPriority,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            reminderRepository.save(
                Reminder(
                    id = 0L,
                    title = clean,
                    description = "",
                    dueDateMs = System.currentTimeMillis(),
                    dueTimeLabel = timeLabel.trim().ifEmpty { "Hoje" },
                    priority = priority,
                ),
            )
            _feedback.value = "Lembrete criado: $clean"
        }
    }

    fun addVoiceReminder(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            reminderRepository.save(
                Reminder(
                    id = 0L,
                    title = clean,
                    description = "Criado por voz",
                    dueDateMs = System.currentTimeMillis(),
                    dueTimeLabel = "Hoje",
                    priority = ReminderPriority.MEDIUM,
                ),
            )
            _feedback.value = "Lembrete por voz criado: $clean"
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            reminderRepository.delete(id)
        }
    }

    fun showFeedback(message: String) {
        _feedback.value = message
    }

    fun clearFeedback() {
        _feedback.value = null
    }
}
