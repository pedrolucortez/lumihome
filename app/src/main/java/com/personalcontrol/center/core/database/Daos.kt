package com.personalcontrol.center.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WidgetConfigDao {
    @Query("SELECT * FROM widgets ORDER BY displayOrder ASC")
    fun observeAll(): Flow<List<WidgetConfigEntity>>

    @Query("SELECT * FROM widgets ORDER BY displayOrder ASC")
    suspend fun getAllSnapshot(): List<WidgetConfigEntity>

    @Upsert
    suspend fun upsertAll(items: List<WidgetConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(items: List<WidgetConfigEntity>)

    @Query("UPDATE widgets SET isVisible = :visible, updatedAt = :updatedAt WHERE serviceType = :serviceType")
    suspend fun setVisible(serviceType: String, visible: Boolean, updatedAt: Long)
}

@Dao
interface CodexDao {
    @Query("SELECT * FROM codex_usage")
    fun observeUsage(): Flow<List<CodexUsageEntity>>

    @Query("SELECT * FROM codex_executions ORDER BY startedAt DESC LIMIT :limit")
    fun observeExecutions(limit: Int = 50): Flow<List<CodexExecutionEntity>>

    @Upsert
    suspend fun upsertUsage(items: List<CodexUsageEntity>)

    @Upsert
    suspend fun upsertExecutions(items: List<CodexExecutionEntity>)

    @Query("DELETE FROM codex_executions WHERE updatedAt < :olderThanMs")
    suspend fun pruneExecutions(olderThanMs: Long)
}

@Dao
interface SpotifyDao {
    @Query("SELECT * FROM spotify_playback WHERE id = 1")
    fun observePlayback(): Flow<SpotifyPlaybackEntity?>

    @Upsert
    suspend fun upsertPlayback(item: SpotifyPlaybackEntity)

    @Query("DELETE FROM spotify_playback")
    suspend fun clear()
}

@Dao
interface MuseDao {
    @Query("SELECT * FROM muse_alerts ORDER BY createdAt DESC LIMIT :limit")
    fun observeAlerts(limit: Int = 100): Flow<List<MuseAlertEntity>>

    @Query("SELECT COUNT(*) FROM muse_alerts")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM muse_alerts WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Upsert
    suspend fun upsertAlerts(items: List<MuseAlertEntity>)

    @Query("UPDATE muse_alerts SET isRead = :isRead, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setRead(id: String, isRead: Boolean, updatedAt: Long)
}

@Dao
interface DotDao {
    @Query("SELECT * FROM dot_records ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecords(limit: Int = 100): Flow<List<DotRecordEntity>>

    @Query("SELECT COUNT(*) FROM dot_records WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Upsert
    suspend fun upsertRecords(items: List<DotRecordEntity>)

    @Query("UPDATE dot_records SET isRead = :isRead, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setRead(id: String, isRead: Boolean, updatedAt: Long)

    @Query("UPDATE dot_records SET audioUrl = :audioUrl, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setAudioUrl(id: String, audioUrl: String, updatedAt: Long)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendar_events WHERE endTimeMs >= :fromMs ORDER BY startTimeMs ASC")
    fun observeUpcoming(fromMs: Long): Flow<List<CalendarEventEntity>>

    @Upsert
    suspend fun upsertEvents(items: List<CalendarEventEntity>)

    @Query("DELETE FROM calendar_events")
    suspend fun clearEventCache()

    @Transaction
    suspend fun replaceEventCache(items: List<CalendarEventEntity>) {
        clearEventCache()
        upsertEvents(items)
    }
}

@Dao
interface RedmineDao {
    @Query("SELECT * FROM redmine_issues ORDER BY priorityWeight DESC, dueDateMs ASC")
    fun observeIssues(): Flow<List<RedmineIssueEntity>>

    @Upsert
    suspend fun upsertIssues(items: List<RedmineIssueEntity>)

    @Query("DELETE FROM redmine_issues")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAllIssues(items: List<RedmineIssueEntity>) {
        clearAll()
        if (items.isNotEmpty()) upsertIssues(items)
    }

    @Query("SELECT * FROM redmine_issues")
    suspend fun getAllSnapshot(): List<RedmineIssueEntity>

    @Query("SELECT * FROM redmine_issues WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): RedmineIssueEntity?

    @Query("UPDATE redmine_issues SET statusId = :statusId, statusName = :statusName, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Int, statusId: Int, statusName: String, updatedAt: Long)

    @Query("UPDATE redmine_issues SET spentHours = COALESCE(spentHours, 0) + :hoursToAdd, updatedAt = :updatedAt WHERE id = :id")
    suspend fun addSpentHours(id: Int, hoursToAdd: Double, updatedAt: Long)

    @Query("UPDATE redmine_issues SET doneRatio = :doneRatio, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateDoneRatio(id: Int, doneRatio: Int, updatedAt: Long)

    @Query("UPDATE redmine_issues SET assignedToName = :assignedToName, isAssignedToMe = :isAssignedToMe, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAssignee(id: Int, assignedToName: String?, isAssignedToMe: Boolean, updatedAt: Long)

    @Query("UPDATE redmine_issues SET hasUnreadActivity = 0 WHERE id = :id")
    suspend fun markRead(id: Int)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, CASE priority WHEN 'URGENT' THEN 0 WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 ELSE 3 END ASC, COALESCE(dueDateMs, 9223372036854775807) ASC, createdAt DESC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Upsert
    suspend fun upsert(item: ReminderEntity): Long

    @Query("UPDATE reminders SET isCompleted = :completed, completedAt = :completedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean, completedAt: Long?, updatedAt: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE remoteId = :remoteId LIMIT 1")
    suspend fun findByRemoteId(remoteId: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE remoteId IS NOT NULL AND remoteListId = :listId")
    suspend fun findRemoteByListId(listId: String): List<ReminderEntity>

    @Query("UPDATE reminders SET remoteId = :remoteId, remoteListId = :remoteListId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun attachRemoteIds(id: Long, remoteId: String, remoteListId: String, updatedAt: Long)

    @Query("DELETE FROM reminders WHERE remoteId IS NULL AND title IN (:titles)")
    suspend fun deleteLocalByTitles(titles: List<String>)

    @Query("SELECT COUNT(*) FROM reminders")
    suspend fun count(): Int

    @Query("SELECT * FROM reminders")
    suspend fun getAllSnapshot(): List<ReminderEntity>

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface SyncStatusDao {
    @Query("SELECT * FROM sync_status")
    fun observeAll(): Flow<List<SyncStatusEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(items: List<SyncStatusEntity>)

    @Upsert
    suspend fun upsert(item: SyncStatusEntity)
}
