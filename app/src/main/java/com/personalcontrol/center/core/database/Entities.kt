package com.personalcontrol.center.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "widgets")
data class WidgetConfigEntity(
    @PrimaryKey val serviceType: String,
    val isVisible: Boolean,
    val displayOrder: Int,
    val updatedAt: Long,
)

@Entity(tableName = "codex_usage")
data class CodexUsageEntity(
    @PrimaryKey val id: String,
    val periodType: String, // DAILY or WEEKLY
    val usedMinutes: Int,
    val limitMinutes: Int,
    val tokensUsed: Long,
    val tokenLimit: Long,
    val costUsd: Double?,
    val sourceType: String, // REAL_API, LOCAL_JSONL, CONFIGURED
    val updatedAt: Long,
)

@Entity(tableName = "codex_executions")
data class CodexExecutionEntity(
    @PrimaryKey val id: String,
    val sessionName: String,
    val model: String,
    val startedAt: Long,
    val durationSeconds: Int,
    val inputTokens: Long?,
    val outputTokens: Long?,
    val status: String,
    val summary: String,
    val sourceType: String,
    val updatedAt: Long,
)

@Entity(tableName = "spotify_playback")
data class SpotifyPlaybackEntity(
    @PrimaryKey val id: Int = 1,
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

@Entity(tableName = "muse_alerts")
data class MuseAlertEntity(
    @PrimaryKey val id: String,
    val title: String,
    val preview: String,
    val fullDescription: String,
    val category: String,
    val source: String,
    val sourceUrl: String?,
    val metadataJson: String?,
    val createdAt: Long,
    val isRead: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "dot_records")
data class DotRecordEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val transcript: String,
    val audioUrl: String?,
    val audioDurationMs: Long?,
    val tagsCsv: String,
    val createdAt: Long,
    val isRead: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey val id: String,
    val calendarId: String,
    val calendarName: String,
    val title: String,
    val description: String?,
    val location: String?,
    val meetingLink: String?,
    val attendeesCount: Int,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val isAllDay: Boolean,
    val isImportant: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "redmine_issues")
data class RedmineIssueEntity(
    @PrimaryKey val id: Int,
    val projectId: Int,
    val projectName: String,
    val subject: String,
    val description: String,
    val statusId: Int,
    val statusName: String,
    val priorityId: Int,
    val priorityName: String,
    val priorityWeight: Int,
    val assignedToName: String?,
    val authorName: String?,
    val dueDateMs: Long?,
    val createdAtMs: Long,
    val estimatedHours: Double?,
    val spentHours: Double?,
    val doneRatio: Int,
    val subtasksJson: String?,
    val journalsJson: String?,
    val issueUrl: String?,
    val updatedAt: Long,
    val versionId: Int? = null,
    val versionName: String? = null,
    val isAssignedToMe: Boolean = false,
    val customFieldsJson: String? = null,
    val relationsJson: String? = null,
    val attachmentsJson: String? = null,
    val remoteUpdatedAtMs: Long? = null,
    val hasUnreadActivity: Boolean = false,
    val isWatchedByMe: Boolean = false,
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val dueDateMs: Long? = null,
    val dueTimeLabel: String? = null,
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH, URGENT
    val category: String = "Pessoal",
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,
    val remoteListId: String? = null,
)

@Entity(tableName = "sync_status")
data class SyncStatusEntity(
    @PrimaryKey val serviceType: String,
    val state: String, // SYNCED, SYNCING, DISCONNECTED, ERROR, STALE, AWAITING_AUTH
    val authState: String, // CONNECTED, MISSING, EXPIRED, LOCAL
    val lastSyncedAt: Long?,
    val nextSyncAt: Long?,
    val lastError: String?,
    val updatedAt: Long,
)
