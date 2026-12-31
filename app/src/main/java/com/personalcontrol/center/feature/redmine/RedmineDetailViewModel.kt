package com.personalcontrol.center.feature.redmine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.data.repository.RedmineRepository
import com.personalcontrol.center.domain.model.RedmineDailyTask
import com.personalcontrol.center.domain.model.RedmineDailyTimeEntry
import com.personalcontrol.center.domain.model.RedmineClosedIssue
import com.personalcontrol.center.domain.model.RedmineAttachment
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import com.personalcontrol.center.integrations.redmine.RedmineVersionDto
import com.personalcontrol.center.integrations.redmine.DemanderWorkMcp
import com.personalcontrol.center.integrations.redmine.WorkMovideskTicket
import com.personalcontrol.center.integrations.redmine.RedmineIssueQuery
import com.personalcontrol.center.integrations.redmine.RedmineTaskInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RedmineDailyHoursState(
    val selectedDate: java.time.LocalDate = java.time.LocalDate.now(),
    val entries: List<RedmineDailyTimeEntry> = emptyList(),
    val openTasks: List<RedmineDailyTask> = emptyList(),
    val sprintTasks: List<RedmineDailyTask> = emptyList(),
    val closedToday: List<RedmineClosedIssue> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

enum class RedmineDueFilter(val label: String) {
    ALL("Prazo"),
    OVERDUE("Atrasadas"),
    NEXT_7_DAYS("Próx. 7d"),
}

enum class RedmineScope(val label: String) {
    MINE("Minhas"),
    WATCHED("Observando"),
    ALL("Toda sprint"),
}

enum class RedmineTaskTab(val label: String) {
    ALL("Todas"),
    IN_PROGRESS("Em andamento"),
    NEW_OPEN("Novas"),
    URGENT("Urgentes"),
    WATCHED("Observando"),
    SPRINT("Toda sprint"),
}

sealed interface RedmineDetailDialog {
    data object Status : RedmineDetailDialog
    data object Time : RedmineDetailDialog
    data object TimeHistory : RedmineDetailDialog
    data object Comment : RedmineDetailDialog
    data object DoneRatio : RedmineDetailDialog
    data object Reassign : RedmineDetailDialog
    data object CreateIssue : RedmineDetailDialog
    data object EditIssue : RedmineDetailDialog
    data object WorkBoard : RedmineDetailDialog
    data object TransferIssue : RedmineDetailDialog
    data object Movidesk : RedmineDetailDialog
    data object SprintPicker : RedmineDetailDialog
    data object AiAnalyze : RedmineDetailDialog
    data class Attachment(val attachment: RedmineAttachment) : RedmineDetailDialog
}

data class RedmineFilters(
    val scope: RedmineScope = RedmineScope.MINE,
    val activeTab: RedmineTaskTab = RedmineTaskTab.ALL,
    val searchQuery: String = "",
    val status: String? = null,
    val priority: String? = null,
    val project: String? = null,
    val assignee: String? = null,
    val due: RedmineDueFilter = RedmineDueFilter.ALL,
)

object RedmineFilterHelper {
    private fun isInProgress(issue: RedmineIssueDetail): Boolean =
        issue.statusName.contains("andamento", ignoreCase = true) ||
            issue.statusName.contains("progress", ignoreCase = true)

    fun matchesTab(issue: RedmineIssueDetail, tab: RedmineTaskTab, scope: RedmineScope, nowMs: Long): Boolean =
        when (tab) {
            RedmineTaskTab.ALL -> when (scope) {
                RedmineScope.MINE -> issue.isAssignedToMe
                RedmineScope.WATCHED -> issue.isWatchedByMe
                RedmineScope.ALL -> true
            }
            RedmineTaskTab.IN_PROGRESS -> (issue.isAssignedToMe || scope == RedmineScope.ALL) && isInProgress(issue)
            RedmineTaskTab.NEW_OPEN -> (issue.isAssignedToMe || scope == RedmineScope.ALL) && !isInProgress(issue)
            RedmineTaskTab.URGENT -> (issue.isAssignedToMe || scope == RedmineScope.ALL) && (issue.isUrgent || issue.isOverdue(nowMs))
            RedmineTaskTab.WATCHED -> issue.isWatchedByMe
            RedmineTaskTab.SPRINT -> true
        }

    fun apply(
        issues: List<RedmineIssueDetail>,
        filters: RedmineFilters,
        nowMs: Long = System.currentTimeMillis(),
    ): List<RedmineIssueDetail> {
        val q = filters.searchQuery.trim().removePrefix("#").lowercase()
        return issues.filter { issue ->
            val okScope = matchesTab(issue, filters.activeTab, filters.scope, nowMs)
            val okSearch = q.isEmpty() ||
                issue.id.toString().contains(q) ||
                issue.subject.lowercase().contains(q) ||
                issue.projectName.lowercase().contains(q)
            val okStatus = filters.status == null || issue.statusName == filters.status
            val okPriority = filters.priority == null || issue.priorityName == filters.priority
            val okProject = filters.project == null || issue.projectName == filters.project
            val okAssignee = filters.assignee == null || (issue.assignedToName ?: "Sem responsável") == filters.assignee
            val okDue = when (filters.due) {
                RedmineDueFilter.ALL -> true
                RedmineDueFilter.OVERDUE -> issue.isOverdue(nowMs)
                RedmineDueFilter.NEXT_7_DAYS -> issue.dueDateMs != null && issue.dueDateMs in nowMs..(nowMs + 7 * 86_400_000L)
            }
            okScope && okSearch && okStatus && okPriority && okProject && okAssignee && okDue
        }
    }
}

private data class RedmineMetaBundle(
    val statuses: List<Pair<Int, String>>,
    val activities: List<RedmineTimeActivity>,
    val members: List<Pair<Int, String>>,
    val openSprints: List<RedmineVersionDto>,
    val isLoadingMembers: Boolean,
    val apiKeyHeader: String?,
)

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

private data class RedmineUiChrome(
    val activeDialog: RedmineDetailDialog?,
    val isRefreshing: Boolean,
    val feedbackMessage: String?,
    val prefs: UserPreferences,
    val activeTimer: ActiveRedmineTimer?,
    val pendingTimerStop: PendingTimerStop?,
)

data class RedmineDetailUiState(
    val allIssues: List<RedmineIssueDetail> = emptyList(),
    val filters: RedmineFilters = RedmineFilters(),
    val selectedIssueId: Int? = null,
    val availableStatuses: List<Pair<Int, String>> = emptyList(),
    val timeActivities: List<RedmineTimeActivity> = emptyList(),
    val projectMembers: List<Pair<Int, String>> = emptyList(),
    val openSprints: List<RedmineVersionDto> = emptyList(),
    val isLoadingMembers: Boolean = false,
    val activeDialog: RedmineDetailDialog? = null,
    val isRefreshing: Boolean = false,
    val feedbackMessage: String? = null,
    val sprintName: String? = null,
    val sprintDueDate: String? = null,
    val sprintClosedCount: Int = 0,
    val selectedVersionId: Int? = null,
    val loggedTodayHours: Double = 0.0,
    val loggedWeekHours: Double = 0.0,
    val dailyHoursGoal: Double = 8.0,
    val apiKeyHeader: String? = null,
    val onlyMyIssues: Boolean = true,
    val activeTimer: ActiveRedmineTimer? = null,
    val pendingTimerStop: PendingTimerStop? = null,
    val remoteIssue: RedmineIssueDetail? = null,
) {
    val filteredIssues: List<RedmineIssueDetail>
        get() = RedmineFilterHelper.apply(allIssues, filters)
    val selectedIssue: RedmineIssueDetail?
        get() = allIssues.firstOrNull { it.id == selectedIssueId } ?: remoteIssue?.takeIf { it.id == selectedIssueId }
    fun countForTab(tab: RedmineTaskTab, nowMs: Long): Int =
        allIssues.count { RedmineFilterHelper.matchesTab(it, tab, if (tab == RedmineTaskTab.SPRINT) RedmineScope.ALL else RedmineScope.MINE, nowMs) }
    val statusOptions: List<String> get() = allIssues.map { it.statusName }.distinct().sorted()
    val priorityOptions: List<String> get() = allIssues.map { it.priorityName }.distinct()
    val projectOptions: List<String> get() = allIssues.map { it.projectName }.distinct().sorted()
    val assigneeOptions: List<String> get() = allIssues.map { it.assignedToName ?: "Sem responsável" }.distinct().sorted()
}

@HiltViewModel
class RedmineDetailViewModel @Inject constructor(
    private val repository: RedmineRepository,
    private val syncEngine: IntegrationSyncEngine,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val timerController: RedmineTimerController,
    private val demanderMcp: DemanderWorkMcp,
) : ViewModel() {

    private val _dailyHours = MutableStateFlow(RedmineDailyHoursState())
    val dailyHours = _dailyHours.asStateFlow()
    private var dailyHoursJob: kotlinx.coroutines.Job? = null

    suspend fun fetchTimeHistory(from: java.time.LocalDate, to: java.time.LocalDate, issueId: Int?) =
        repository.fetchTimeHistory(from, to, issueId)

    suspend fun saveTimeHistory(entryId: Int?, input: com.personalcontrol.center.integrations.redmine.RedmineTimeInput) =
        repository.saveTimeHistory(entryId, input).onSuccess {
            refreshSelectedIssue(input.issueId)
            loadDailyHours(_dailyHours.value.selectedDate)
        }

    fun selectDailyHoursDate(date: java.time.LocalDate) {
        _dailyHours.value = _dailyHours.value.copy(selectedDate = date)
        loadDailyHours(date)
    }

    fun loadDailyHours(date: java.time.LocalDate = _dailyHours.value.selectedDate) {
        dailyHoursJob?.cancel()
        dailyHoursJob = viewModelScope.launch {
            _dailyHours.value = _dailyHours.value.copy(selectedDate = date, isLoading = true, error = null)
            val entries = repository.fetchTimeEntriesForDate(date)
            val closed = repository.fetchClosedToday()
            val open = repository.fetchMyOpenDailyTasks()
            val sprint = repository.fetchSprintDailyTasks()
            _dailyHours.value = RedmineDailyHoursState(
                selectedDate = date,
                entries = entries.getOrDefault(emptyList()),
                openTasks = open.getOrDefault(emptyList()),
                sprintTasks = sprint.getOrDefault(emptyList()),
                closedToday = closed.getOrDefault(emptyList()),
                isLoading = false,
                error = entries.exceptionOrNull()?.message ?: closed.exceptionOrNull()?.message ?: open.exceptionOrNull()?.message ?: sprint.exceptionOrNull()?.message,
            )
        }
    }

    private val _filters = MutableStateFlow(RedmineFilters())
    private val _selectedId = MutableStateFlow<Int?>(null)
    private val _remoteIssue = MutableStateFlow<RedmineIssueDetail?>(null)
    private val _statuses = MutableStateFlow<List<Pair<Int, String>>>(emptyList())
    private val _activities = MutableStateFlow<List<RedmineTimeActivity>>(emptyList())
    private val _members = MutableStateFlow<List<Pair<Int, String>>>(emptyList())
    private val _openSprints = MutableStateFlow<List<RedmineVersionDto>>(emptyList())
    private val _isLoadingMembers = MutableStateFlow(false)
    private val _apiKeyHeader = MutableStateFlow<String?>(null)
    private val _activeDialog = MutableStateFlow<RedmineDetailDialog?>(null)
    private val _isRefreshing = MutableStateFlow(false)
    private val _feedback = MutableStateFlow<String?>(null)

    private val metaFlow = combine(
        combine(_statuses.asStateFlow(), _activities.asStateFlow(), _members.asStateFlow()) { s, a, m -> Triple(s, a, m) },
        combine(_openSprints.asStateFlow(), _isLoadingMembers.asStateFlow(), _apiKeyHeader.asStateFlow()) { o, l, k -> Triple(o, l, k) },
    ) { left, right ->
        RedmineMetaBundle(
            statuses = left.first,
            activities = left.second,
            members = left.third,
            openSprints = right.first,
            isLoadingMembers = right.second,
            apiKeyHeader = right.third,
        )
    }

    private val chromeFlow = combine(
        combine(
            _activeDialog.asStateFlow(),
            _isRefreshing.asStateFlow(),
            _feedback.asStateFlow(),
            preferencesDataStore.preferences,
        ) { dialog, refreshing, msg, prefs -> Quad(dialog, refreshing, msg, prefs) },
        timerController.active,
        timerController.pendingStop,
    ) { base, timer, pendingStop ->
        RedmineUiChrome(base.a, base.b, base.c, base.d, timer, pendingStop)
    }

    val uiState: StateFlow<RedmineDetailUiState> = combine(
        repository.observeIssues(),
        _filters.asStateFlow(),
        combine(_selectedId, _remoteIssue) { id, detail -> id to detail },
        metaFlow,
        chromeFlow,
    ) { issues, filters, selection, meta, chrome ->
        val prefs = chrome.prefs
        RedmineDetailUiState(
            allIssues = issues,
            filters = filters,
            selectedIssueId = selection.first,
            remoteIssue = selection.second,
            availableStatuses = meta.statuses,
            timeActivities = meta.activities,
            projectMembers = meta.members,
            openSprints = meta.openSprints,
            isLoadingMembers = meta.isLoadingMembers,
            activeDialog = chrome.activeDialog,
            isRefreshing = chrome.isRefreshing,
            feedbackMessage = chrome.feedbackMessage,
            sprintName = prefs.redmineActiveSprintName,
            sprintDueDate = prefs.redmineActiveSprintDueDate,
            sprintClosedCount = prefs.redmineSprintClosedCount,
            selectedVersionId = prefs.redmineSelectedVersionId,
            loggedTodayHours = prefs.redmineLoggedTodayHours,
            loggedWeekHours = prefs.redmineLoggedWeekHours,
            dailyHoursGoal = prefs.redmineDailyHoursGoal,
            apiKeyHeader = meta.apiKeyHeader,
            onlyMyIssues = prefs.redmineOnlyMyIssues,
            activeTimer = chrome.activeTimer,
            pendingTimerStop = chrome.pendingTimerStop,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RedmineDetailUiState(),
    )

    fun clearSelectedIssue() {
        _selectedId.value = null
    }

    fun applyInitialIssue(issueId: Int?) {
        if (issueId != null) {
            selectIssue(issueId)
        } else {
            _selectedId.value = null
        }
    }

    fun selectTab(tab: RedmineTaskTab) {
        val mappedScope = when (tab) {
            RedmineTaskTab.WATCHED -> RedmineScope.WATCHED
            RedmineTaskTab.SPRINT -> RedmineScope.ALL
            else -> RedmineScope.MINE
        }
        _filters.value = _filters.value.copy(activeTab = tab, scope = mappedScope)
        if (tab == RedmineTaskTab.SPRINT && uiState.value.onlyMyIssues) {
            viewModelScope.launch(Dispatchers.IO) {
                preferencesDataStore.setRedmineOnlyMyIssues(false)
                if (syncEngine.isConfigured(ServiceType.REDMINE)) {
                    _isRefreshing.value = true
                    syncEngine.syncService(ServiceType.REDMINE)
                    _isRefreshing.value = false
                }
            }
        } else if (mappedScope == RedmineScope.MINE && !uiState.value.onlyMyIssues) {
            viewModelScope.launch(Dispatchers.IO) {
                preferencesDataStore.setRedmineOnlyMyIssues(true)
            }
        }
    }

    fun selectIssue(id: Int) {
        _selectedId.value = id
        _remoteIssue.value = null
        viewModelScope.launch(Dispatchers.IO) {
            repository.markIssueRead(id)
            refreshSelectedIssue(id)
        }
    }

    fun openRelatedIssue(relatedId: Int) = selectIssue(relatedId)

    private suspend fun refreshSelectedIssue(id: Int) {
        if (_selectedId.value != id) return
        if (!syncEngine.isConfigured(ServiceType.REDMINE)) return
        repository.refreshIssueDetail(id, cacheIfMissing = false)
            .onSuccess { if (_selectedId.value == id) _remoteIssue.value = it }
            .onFailure { if (_selectedId.value == id) _feedback.value = "Não foi possível atualizar #$id" }
    }

    fun setSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun selectScope(scope: RedmineScope) {
        _filters.value = _filters.value.copy(scope = scope)
        if (scope == RedmineScope.ALL && uiState.value.onlyMyIssues) {
            viewModelScope.launch(Dispatchers.IO) {
                preferencesDataStore.setRedmineOnlyMyIssues(false)
                if (syncEngine.isConfigured(ServiceType.REDMINE)) {
                    _isRefreshing.value = true
                    syncEngine.syncService(ServiceType.REDMINE)
                    _isRefreshing.value = false
                }
            }
        } else if (scope == RedmineScope.MINE && !uiState.value.onlyMyIssues) {
            viewModelScope.launch(Dispatchers.IO) {
                preferencesDataStore.setRedmineOnlyMyIssues(true)
            }
        }
    }

    fun toggleOnlyMineFilter() {
        val nextScope = if (_filters.value.scope == RedmineScope.MINE) RedmineScope.ALL else RedmineScope.MINE
        selectScope(nextScope)
    }

    fun cycleStatusFilter() = cycleOption(_filters.value.status, uiState.value.statusOptions) {
        _filters.value = _filters.value.copy(status = it)
    }

    fun cyclePriorityFilter() = cycleOption(_filters.value.priority, uiState.value.priorityOptions) {
        _filters.value = _filters.value.copy(priority = it)
    }

    fun cycleProjectFilter() = cycleOption(_filters.value.project, uiState.value.projectOptions) {
        _filters.value = _filters.value.copy(project = it)
    }

    fun cycleAssigneeFilter() = cycleOption(_filters.value.assignee, uiState.value.assigneeOptions) {
        _filters.value = _filters.value.copy(assignee = it)
    }

    fun cycleDueFilter() {
        val all = RedmineDueFilter.entries
        val next = all[(all.indexOf(_filters.value.due) + 1) % all.size]
        _filters.value = _filters.value.copy(due = next)
    }

    fun clearFilters() {
        _filters.value = RedmineFilters(scope = _filters.value.scope)
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            if (!syncEngine.isConfigured(ServiceType.REDMINE)) {
                _feedback.value = "Configure URL e API Key do Redmine em Ajustes"
            } else {
                syncEngine.syncService(ServiceType.REDMINE)
                    .onSuccess { _feedback.value = "Tarefas sincronizadas" }
                    .onFailure { _feedback.value = it.message ?: "Falha ao sincronizar Redmine" }
            }
            _isRefreshing.value = false
        }
    }

    fun openSprintPicker() {
        _activeDialog.value = RedmineDetailDialog.SprintPicker
        viewModelScope.launch(Dispatchers.IO) {
            if (syncEngine.isConfigured(ServiceType.REDMINE)) {
                repository.fetchOpenSprints().onSuccess { _openSprints.value = it }
            }
        }
    }

    fun selectSprint(versionId: Int?) {
        _activeDialog.value = null
        viewModelScope.launch(Dispatchers.IO) {
            preferencesDataStore.setRedmineSelectedVersionId(versionId)
            _isRefreshing.value = true
            syncEngine.syncService(ServiceType.REDMINE)
                .onSuccess { _feedback.value = "Sprint atualizada" }
                .onFailure { _feedback.value = it.message ?: "Erro ao trocar sprint" }
            _isRefreshing.value = false
        }
    }

    fun openStatusDialog() {
        _activeDialog.value = RedmineDetailDialog.Status
        loadStatuses()
    }

    fun loadStatuses() {
        viewModelScope.launch(Dispatchers.IO) {
            if (syncEngine.isConfigured(ServiceType.REDMINE) && _statuses.value.isEmpty()) {
                repository.fetchStatuses().onSuccess { _statuses.value = it }
            }
        }
    }

    fun openTimeHistory() { _activeDialog.value = RedmineDetailDialog.TimeHistory }

    fun openTimeDialog() {
        _activeDialog.value = RedmineDetailDialog.Time
        loadTimeActivities()
    }

    fun loadTimeActivities() {
        viewModelScope.launch(Dispatchers.IO) {
            if (syncEngine.isConfigured(ServiceType.REDMINE) && _activities.value.isEmpty()) {
                repository.fetchTimeEntryActivities().onSuccess { _activities.value = it }
            }
        }
    }

    fun openCommentDialog() { _activeDialog.value = RedmineDetailDialog.Comment }
    fun openDoneRatioDialog() { _activeDialog.value = RedmineDetailDialog.DoneRatio }
    fun linkIssues(issueId: Int, relatedId: Int, onSuccess: () -> Unit) {
        if (issueId <= 0 || relatedId <= 0 || issueId == relatedId) {
            _feedback.value = "Informe duas tarefas diferentes"
            return
        }
        viewModelScope.launch {
            repository.linkIssues(issueId, relatedId)
                .onSuccess {
                    _feedback.value = "Tarefas vinculadas"
                    repository.refreshIssueDetail(issueId)
                    onSuccess()
                }
                .onFailure { _feedback.value = it.message ?: "Erro ao vincular tarefas" }
        }
    }

    fun openEditIssue() { _activeDialog.value = RedmineDetailDialog.EditIssue }
    fun openWorkBoard() { _activeDialog.value = RedmineDetailDialog.WorkBoard }
    fun openTransferIssue() { _activeDialog.value = RedmineDetailDialog.TransferIssue }
    fun openMovidesk() { _activeDialog.value = RedmineDetailDialog.Movidesk }

    internal suspend fun mcpConfigured() = demanderMcp.isConfigured()
    internal suspend fun saveMcpKey(key: String) = demanderMcp.saveKey(key)
    internal suspend fun movideskTicket(id: Int) = demanderMcp.ticket(id)
    internal suspend fun linkMovideskTicket(ticket: WorkMovideskTicket, issueId: Int) =
        runCatching {
            repository.workIssue(issueId).getOrThrow()
            demanderMcp.linkTicket(ticket, issueId).getOrThrow()
        }
    internal suspend fun suggestWorkSprint() = demanderMcp.suggestedSprint()
    internal suspend fun mcpIssueHistory(issueId: Int) = demanderMcp.issueHistory(issueId)

    fun currentWorkProject() = repository.currentSprintProjectId()
        ?: uiState.value.allIssues.firstOrNull { it.versionName == uiState.value.sprintName }?.projectId
        ?: uiState.value.allIssues.firstOrNull()?.projectId

    fun currentWorkVersion() = uiState.value.selectedVersionId ?: repository.currentSprintVersionId()

    suspend fun listProjects() = repository.listProjects()
    suspend fun workProjectMembers(projectId: Int) = repository.fetchProjectMembers(projectId)
    suspend fun listPriorities() = repository.listPriorities()
    suspend fun projectTrackers(projectId: Int) = repository.projectTrackers(projectId)
    suspend fun projectVersions(projectId: Int) = repository.projectVersions(projectId)
    suspend fun searchIssues(query: RedmineIssueQuery, offset: Int = 0) = repository.searchIssues(query, offset)
    suspend fun countWorkIssues(query: RedmineIssueQuery) = repository.countWorkIssues(query)
    suspend fun workIssue(issueId: Int) = repository.workIssue(issueId)
    suspend fun updateWorkIssue(issueId: Int, subject: String, description: String) =
        repository.updateWorkIssue(issueId, subject, description).onSuccess { refreshSelectedIssue(issueId) }
    suspend fun createWorkIssue(input: RedmineTaskInput) = repository.createWorkIssue(input)
    suspend fun attachWorkFile(issueId: Int, name: String, mimeType: String, bytes: ByteArray) =
        repository.attachWorkFile(issueId, name, mimeType, bytes).onSuccess { refreshSelectedIssue(issueId) }
    suspend fun transferWorkIssue(issueId: Int, versionId: Int, parentId: Int?, copy: Boolean) =
        repository.transferWorkIssue(issueId, versionId, parentId, copy)
    suspend fun listWorkStatuses() = repository.fetchStatuses()
    suspend fun moveWorkStatus(issueId: Int, statusId: Int, statusName: String) =
        repository.updateStatus(issueId, statusId, statusName, null)

    fun openWorkIssue(issueId: Int) {
        closeDialog()
        openRelatedIssue(issueId)
    }

    fun openCreateIssueDialog() { _activeDialog.value = RedmineDetailDialog.CreateIssue }
    fun openAiAnalyzeDialog() { _activeDialog.value = RedmineDetailDialog.AiAnalyze }

    fun openReassignDialog(projectId: Int) {
        _activeDialog.value = RedmineDetailDialog.Reassign
        viewModelScope.launch(Dispatchers.IO) {
            if (!syncEngine.isConfigured(ServiceType.REDMINE) || projectId <= 0) return@launch
            _isLoadingMembers.value = true
            repository.fetchProjectMembers(projectId)
                .onSuccess { _members.value = it }
            _isLoadingMembers.value = false
        }
    }

    fun openAttachment(attachment: RedmineAttachment) {
        _activeDialog.value = RedmineDetailDialog.Attachment(attachment)
        viewModelScope.launch(Dispatchers.IO) {
            if (_apiKeyHeader.value == null) {
                _apiKeyHeader.value = repository.getApiKeyHeader()
            }
        }
    }

    fun closeDialog() { _activeDialog.value = null }
    fun clearFeedback() { _feedback.value = null }

    fun submitStatusUpdate(issueId: Int, statusId: Int, statusName: String, notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateStatus(issueId, statusId, statusName, notes)
                .onSuccess {
                    closeDialog()
                    _feedback.value = "Status atualizado para $statusName"
                    refreshSelectedIssue(issueId)
                }
                .onFailure { _feedback.value = it.message ?: "Erro ao atualizar status" }
        }
    }

    fun submitComment(issueId: Int, notes: String, isPrivate: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.addComment(issueId, notes, isPrivate)
                .onSuccess {
                    closeDialog()
                    _feedback.value = if (isPrivate) "Nota privada adicionada" else "Comentário publicado"
                    refreshSelectedIssue(issueId)
                }
                .onFailure { _feedback.value = it.message ?: "Erro ao enviar comentário" }
        }
    }

    fun submitDoneRatio(issueId: Int, doneRatio: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateDoneRatio(issueId, doneRatio)
                .onSuccess {
                    closeDialog()
                    _feedback.value = "Progresso atualizado para $doneRatio%"
                    refreshSelectedIssue(issueId)
                }
                .onFailure { _feedback.value = it.message ?: "Erro ao atualizar progresso" }
        }
    }

    fun submitReassign(issueId: Int, assigneeId: Int?, assigneeName: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.reassignIssue(issueId, assigneeId, assigneeName)
                .onSuccess {
                    closeDialog()
                    _feedback.value = "Atribuída para ${assigneeName ?: "—"}"
                    refreshSelectedIssue(issueId)
                }
                .onFailure { _feedback.value = it.message ?: "Erro ao reatribuir tarefa" }
        }
    }

    fun submitTimeEntry(
        issueId: Int,
        hoursText: String,
        comments: String,
        activityId: Int?,
        spentOn: java.time.LocalDate = java.time.LocalDate.now(),
        onSuccess: () -> Unit = {},
        onFailure: () -> Unit = {},
    ) {
        val hours = hoursText.replace(",", ".").toDoubleOrNull()
        if (hours == null || hours <= 0.0) {
            _feedback.value = "Informe um valor de horas válido"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.logTime(issueId, hours, comments, activityId, spentOn)
                .onSuccess {
                    closeDialog()
                    val dateSuffix = if (spentOn == java.time.LocalDate.now()) {
                        ""
                    } else {
                        val fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
                        " em ${spentOn.format(fmt)}"
                    }
                    _feedback.value = "${hours}h registradas$dateSuffix na tarefa #$issueId"
                    refreshSelectedIssue(issueId)
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onSuccess()
                        loadDailyHours(_dailyHours.value.selectedDate)
                    }
                }
                .onFailure {
                    _feedback.value = it.message ?: "Erro ao registrar horas"
                    kotlinx.coroutines.withContext(Dispatchers.Main) { onFailure() }
                }
        }
    }

    /** Liga o cronômetro desta tarefa, ou abre a confirmação para parar e registrar as horas. */
    fun toggleTimer(issue: RedmineIssueDetail) {
        viewModelScope.launch {
            when (timerController.toggle(TimerTarget(issue.id, issue.subject))) {
                TimerToggleResult.STARTED -> _feedback.value = "Cronômetro iniciado em #${issue.id}"
                TimerToggleResult.STOP_REQUESTED, TimerToggleResult.SWITCH_REQUESTED -> Unit
            }
        }
    }

    fun confirmTimerStop(hours: Double, activityId: Int?) {
        val issueId = timerController.pendingStop.value?.timer?.issueId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            timerController.confirmStop(hours, activityId)
                .onSuccess { _feedback.value = "${RedmineTimerMath.formatHours(hours)}h registradas na tarefa #$issueId" }
                .onFailure {
                    _feedback.value = (it.message ?: "Erro ao registrar horas") + " — o cronômetro continua ligado"
                }
        }
    }

    fun discardTimerStop() {
        viewModelScope.launch(Dispatchers.IO) {
            timerController.discardStop()
            _feedback.value = "Cronômetro descartado"
        }
    }

    fun cancelTimerStop() = timerController.cancelStop()

    private fun cycleOption(current: String?, options: List<String>, update: (String?) -> Unit) {
        if (options.isEmpty()) return
        val next = when (current) {
            null -> options.first()
            else -> {
                val idx = options.indexOf(current)
                if (idx < 0 || idx == options.lastIndex) null else options[idx + 1]
            }
        }
        update(next)
    }
}
