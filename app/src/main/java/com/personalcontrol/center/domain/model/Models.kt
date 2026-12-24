package com.personalcontrol.center.domain.model

import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.synchronization.SyncState

enum class CodexDataSource(val label: String) {
    REAL_API("API OpenAI"),
    LOCAL_JSONL("Codex CLI local"),
    CONFIGURED("Meta configurada"),
    UNAVAILABLE("Sem fonte conectada"),
}

data class CodexUsageSummary(
    val dailyUsedMinutes: Int = 0,
    val dailyLimitMinutes: Int = 300,
    val weeklyUsedMinutes: Int = 0,
    val weeklyLimitMinutes: Int = 2100,
    val dailyTokensUsed: Long = 0L,
    val dailyTokenGoal: Long = 500_000L,
    val weeklyTokensUsed: Long = 0L,
    val weeklyTokenGoal: Long = 3_000_000L,
    val dailyCostUsd: Double? = null,
    val source: CodexDataSource = CodexDataSource.UNAVAILABLE,
    val lastUpdatedMs: Long? = null,
) {
    /**
     * Minutes only exist for imported Codex CLI sessions. The OpenAI API reports tokens, never
     * the 5h/weekly time quota, so with only the API connected the time percentages are unknown
     * (shown as "—") instead of a misleading 0%.
     */
    val hasTimeUsage: Boolean
        get() = source == CodexDataSource.LOCAL_JSONL

    val dailyPercent: Float
        get() = if (dailyLimitMinutes > 0) (dailyUsedMinutes.toFloat() / dailyLimitMinutes).coerceIn(0f, 1f) else 0f

    val weeklyPercent: Float
        get() = if (weeklyLimitMinutes > 0) (weeklyUsedMinutes.toFloat() / weeklyLimitMinutes).coerceIn(0f, 1f) else 0f

    val tokenDailyPercent: Float
        get() = if (dailyTokenGoal > 0) (dailyTokensUsed.toFloat() / dailyTokenGoal).coerceIn(0f, 1f) else 0f
}

data class SpotifyPlayback(
    val trackId: String,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val albumArtUrl: String?,
    val durationMs: Long,
    val progressMs: Long,
    val isPlaying: Boolean,
    val deviceName: String?,
    val deviceVolumePercent: Int?,
    val isPremiumAccount: Boolean?,
    val syncedAt: Long,
)

data class MuseAlert(
    val id: String,
    val title: String,
    val preview: String,
    val fullDescription: String,
    val category: String,
    val source: String,
    val sourceUrl: String?,
    val createdAt: Long,
    val isRead: Boolean,
)

data class DotRecord(
    val id: String,
    val title: String,
    val summary: String,
    val transcript: String,
    val audioUrl: String?,
    val audioDurationMs: Long?,
    val tags: List<String>,
    val createdAt: Long,
    val isRead: Boolean,
)

data class CalendarEvent(
    val id: String,
    val calendarName: String,
    val title: String,
    val location: String?,
    val meetingLink: String?,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val isAllDay: Boolean,
    val isImportant: Boolean,
) {
    fun isOngoing(nowMs: Long): Boolean = nowMs in startTimeMs..endTimeMs
}

data class RedmineIssue(
    val id: Int,
    val projectName: String,
    val subject: String,
    val statusName: String,
    val priorityName: String,
    val priorityWeight: Int,
    val assignedToName: String?,
    val dueDateMs: Long?,
    val doneRatio: Int,
    val issueUrl: String?,
    val versionName: String? = null,
    val isAssignedToMe: Boolean = false,
    val hasUnreadActivity: Boolean = false,
    val isWatchedByMe: Boolean = false,
    val projectId: Int = 0,
) {
    val isUrgent: Boolean get() = priorityWeight >= 4 || priorityName.contains("Urg", ignoreCase = true) || priorityName.contains("Alt", ignoreCase = true) || priorityName.contains("High", ignoreCase = true) || priorityName.contains("Imed", ignoreCase = true)
    fun isOverdue(nowMs: Long): Boolean = dueDateMs != null && dueDateMs < nowMs
}

/** Lista do Microsoft To Do usada só para alimentar o widget Senha; não é lembrete comum. */
private const val PASSWORD_LIST_NAME = "senha"

fun Reminder.isPasswordList(): Boolean = category.equals(PASSWORD_LIST_NAME, ignoreCase = true)

/** Lembretes sem a lista de senhas: use em qualquer lugar que exiba ou envie lembretes comuns. */
fun List<Reminder>.withoutPasswordList(): List<Reminder> = filterNot { it.isPasswordList() }

data class RedmineDailyTask(
    val id: Int,
    val subject: String,
    val projectName: String,
    val statusName: String,
)

data class RedmineDailyTimeEntry(
    val id: Int?,
    val issueId: Int?,
    val issueName: String?,
    val hours: Double,
    val comments: String,
    val activityName: String? = null,
)

/** Tarefa do Redmine concluída hoje (usada no checklist de fim do dia). */
data class RedmineClosedIssue(
    val id: Int,
    val subject: String,
    val projectName: String,
    val closedAtMs: Long,
)

enum class ReminderPriority(val label: String, val sortWeight: Int) {
    URGENT("Urgente", 0),
    HIGH("Alta", 1),
    MEDIUM("Média", 2),
    LOW("Baixa", 3),
}

data class Reminder(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val dueDateMs: Long? = null,
    val dueTimeLabel: String? = null,
    val priority: ReminderPriority = ReminderPriority.MEDIUM,
    val category: String = "Pessoal",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null,
    val remoteListId: String? = null,
)

data class ServiceSyncStatus(
    val service: ServiceType,
    val state: SyncState,
    val authState: String,
    val lastSyncedAt: Long?,
    val lastError: String?,
)

data class CodexExecution(
    val id: String,
    val sessionName: String,
    val model: String,
    val startedAt: Long,
    val durationSeconds: Int,
    val inputTokens: Long?,
    val outputTokens: Long?,
    val status: String,
    val summary: String,
    val sourceType: CodexDataSource,
) {
    val totalTokens: Long?
        get() = if (inputTokens != null || outputTokens != null) {
            (inputTokens ?: 0L) + (outputTokens ?: 0L)
        } else {
            null
        }
}

data class WidgetOverviewItem(
    val service: ServiceType,
    val isVisible: Boolean,
    val syncStatus: ServiceSyncStatus,
)

data class RedmineSubtask(
    val id: Int,
    val subject: String,
    val tracker: String?,
)

data class RedmineJournal(
    val id: Int,
    val author: String,
    val notes: String,
    val createdOn: String,
)

data class RedmineCustomField(
    val name: String,
    val value: String,
)

data class RedmineRelation(
    val relatedIssueId: Int,
    val relationType: String,
    val label: String,
)

data class RedmineAttachment(
    val id: Int,
    val filename: String,
    val contentType: String?,
    val contentUrl: String,
    val fileSize: Long,
)

data class RedmineTimeActivity(
    val id: Int,
    val name: String,
    val isDefault: Boolean = false,
)

data class RedmineIssueDetail(
    val id: Int,
    val projectName: String,
    val subject: String,
    val description: String,
    val statusId: Int,
    val statusName: String,
    val priorityName: String,
    val priorityWeight: Int,
    val assignedToName: String?,
    val authorName: String?,
    val dueDateMs: Long?,
    val createdAtMs: Long,
    val estimatedHours: Double?,
    val spentHours: Double?,
    val doneRatio: Int,
    val subtasks: List<RedmineSubtask>,
    val journals: List<RedmineJournal>,
    val issueUrl: String?,
    val versionName: String? = null,
    val isAssignedToMe: Boolean = false,
    val projectId: Int = 0,
    val customFields: List<RedmineCustomField> = emptyList(),
    val relations: List<RedmineRelation> = emptyList(),
    val attachments: List<RedmineAttachment> = emptyList(),
    val hasUnreadActivity: Boolean = false,
    val isWatchedByMe: Boolean = false,
) {
    val isUrgent: Boolean
        get() = priorityWeight >= 4 || priorityName.contains("Urg", ignoreCase = true) ||
            priorityName.contains("Alt", ignoreCase = true) || priorityName.contains("High", ignoreCase = true) ||
            priorityName.contains("Imed", ignoreCase = true)

    fun isOverdue(nowMs: Long): Boolean = dueDateMs != null && dueDateMs < nowMs
}

data class DashboardSnapshot(
    val codex: CodexUsageSummary = CodexUsageSummary(),
    val spotify: SpotifyPlayback? = null,
    val museAlerts: List<MuseAlert> = emptyList(),
    val museTotalCount: Int = 0,
    val museUnreadCount: Int = 0,
    val dotRecords: List<DotRecord> = emptyList(),
    val dotUnreadCount: Int = 0,
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val redmineIssues: List<RedmineIssue> = emptyList(),
    val redmineSprintName: String? = null,
    val redmineSprintDueDate: String? = null,
    val redmineSprintClosedCount: Int = 0,
    val redmineLoggedTodayHours: Double = 0.0,
    val redmineLoggedWeekHours: Double = 0.0,
    val redmineDailyHoursGoal: Double = 8.4,
    val reminders: List<Reminder> = emptyList(),
    val syncStatuses: Map<ServiceType, ServiceSyncStatus> = emptyMap(),
)
