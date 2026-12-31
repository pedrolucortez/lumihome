package com.personalcontrol.center.data.repository

import com.personalcontrol.center.core.database.RedmineDao
import com.personalcontrol.center.core.database.RedmineIssueEntity
import com.personalcontrol.center.domain.model.RedmineAttachment
import com.personalcontrol.center.domain.model.RedmineClosedIssue
import com.personalcontrol.center.domain.model.RedmineCustomField
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.domain.model.RedmineJournal
import com.personalcontrol.center.domain.model.RedmineRelation
import com.personalcontrol.center.domain.model.RedmineSubtask
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import com.personalcontrol.center.integrations.redmine.RedmineIssueQuery
import com.personalcontrol.center.integrations.redmine.RedmineTaskInput
import com.personalcontrol.center.integrations.redmine.RedmineApiClient
import com.personalcontrol.center.integrations.redmine.RedmineAttachmentPayload
import com.personalcontrol.center.integrations.redmine.RedmineCustomFieldPayload
import com.personalcontrol.center.integrations.redmine.RedmineJournalPayload
import com.personalcontrol.center.integrations.redmine.RedmineRelationPayload
import com.personalcontrol.center.integrations.redmine.RedmineSubtaskPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.LocalDate
import com.personalcontrol.center.integrations.redmine.RedmineTimeInput
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RedmineRepository @Inject constructor(
    private val redmineDao: RedmineDao,
    private val apiClient: RedmineApiClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeIssues(): Flow<List<RedmineIssueDetail>> =
        redmineDao.observeIssues().map { list -> list.map { it.toDetail() } }

    suspend fun syncIssues(): Result<Unit> = apiClient.syncOpenIssues(forceFull = true)

    suspend fun fetchOpenSprints() = apiClient.fetchOpenSprints()

    suspend fun fetchSprintDailyTasks() = apiClient.fetchSprintDailyTasks()

    suspend fun fetchMyOpenDailyTasks() = apiClient.fetchMyOpenDailyTasks()

    suspend fun fetchTodayTimeEntries() = apiClient.fetchTodayTimeEntries()

    suspend fun fetchTimeEntriesForDate(date: LocalDate = LocalDate.now()) =
        apiClient.fetchTimeEntriesForDate(date)

    suspend fun fetchTimeHistory(from: LocalDate, to: LocalDate, issueId: Int?) =
        apiClient.fetchTimeHistory(from, to, issueId)

    suspend fun saveTimeHistory(entryId: Int?, input: RedmineTimeInput) =
        apiClient.saveTimeHistory(entryId, input)

    suspend fun fetchClosedToday(): Result<List<RedmineClosedIssue>> = apiClient.fetchClosedToday()

    fun currentSprintVersionId(): Int? = apiClient.currentSprintVersionId()

    fun currentSprintProjectId(): Int? = apiClient.currentSprintProjectId()

    suspend fun refreshIssueDetail(issueId: Int, cacheIfMissing: Boolean = true): Result<RedmineIssueDetail> =
        apiClient.fetchIssueDetail(issueId, cacheIfMissing).map { it.toDetail() }

    suspend fun fetchStatuses(): Result<List<Pair<Int, String>>> = apiClient.fetchStatuses()

    suspend fun fetchTimeEntryActivities(): Result<List<RedmineTimeActivity>> =
        apiClient.fetchTimeEntryActivities()

    suspend fun fetchProjectMembers(projectId: Int): Result<List<Pair<Int, String>>> =
        apiClient.fetchProjectMembers(projectId)

    suspend fun updateStatus(issueId: Int, statusId: Int, statusName: String, notes: String?): Result<Unit> =
        apiClient.updateIssueStatus(issueId, statusId, statusName, notes)

    suspend fun addComment(issueId: Int, notes: String, isPrivate: Boolean): Result<Unit> =
        apiClient.addComment(issueId, notes, isPrivate)

    suspend fun updateDoneRatio(issueId: Int, doneRatio: Int): Result<Unit> =
        apiClient.updateDoneRatio(issueId, doneRatio)

    suspend fun reassignIssue(issueId: Int, assigneeId: Int?, assigneeName: String?): Result<Unit> =
        apiClient.reassignIssue(issueId, assigneeId, assigneeName)

    suspend fun createIssue(
        projectId: Int,
        subject: String,
        description: String,
        fixedVersionId: Int?,
        parentIssueId: Int?,
    ): Result<Int> = apiClient.createIssue(projectId, subject, description, fixedVersionId, parentIssueId)

    suspend fun listProjects() = apiClient.listProjects()
    suspend fun listPriorities() = apiClient.listPriorities()
    suspend fun projectTrackers(projectId: Int) = apiClient.projectTrackers(projectId)
    suspend fun projectVersions(projectId: Int) = apiClient.projectVersions(projectId)
    suspend fun searchIssues(query: RedmineIssueQuery, offset: Int) = apiClient.searchIssues(query, offset)
    suspend fun countWorkIssues(query: RedmineIssueQuery) =
        apiClient.searchIssues(query, offset = 0, limit = 1).map { it.totalCount }
    suspend fun workIssue(issueId: Int) = apiClient.workIssue(issueId)
    suspend fun updateWorkIssue(issueId: Int, subject: String, description: String) =
        apiClient.updateWorkIssue(issueId, subject, description)
    suspend fun createWorkIssue(input: RedmineTaskInput): Result<Int> = runCatching {
        val parent = input.parentId?.let { apiClient.workIssue(it).getOrThrow() }
        if (parent != null) {
            require(parent.project.id == input.projectId) { "O agrupador precisa pertencer ao projeto selecionado." }
            if (input.versionId != null) {
                require(parent.fixedVersion?.id == input.versionId) { "O agrupador precisa pertencer à sprint selecionada." }
            }
        }
        apiClient.createIssue(
            input.projectId, input.subject, input.description, input.versionId ?: parent?.fixedVersion?.id, input.parentId,
            input.trackerId, input.priorityId, input.estimatedHours, cacheIfMissing = false,
        ).getOrThrow()
    }
    suspend fun attachWorkFile(issueId: Int, name: String, mimeType: String, bytes: ByteArray) =
        apiClient.attachWorkFile(issueId, name, mimeType, bytes)
    suspend fun transferWorkIssue(issueId: Int, versionId: Int, parentId: Int?, copy: Boolean) =
        apiClient.transferWorkIssue(issueId, versionId, parentId, copy)

    suspend fun linkIssues(issueId: Int, relatedId: Int): Result<Unit> =
        apiClient.linkIssues(issueId, relatedId)

    suspend fun logTime(
        issueId: Int,
        hours: Double,
        comments: String,
        activityId: Int? = null,
        spentOn: LocalDate = LocalDate.now(),
    ): Result<Unit> = apiClient.logTimeEntry(issueId, hours, comments, activityId, spentOn)

    suspend fun autoMoveToInProgressIfNew(issueId: Int): Result<Boolean> =
        apiClient.autoMoveToInProgressIfNew(issueId)

    suspend fun markIssueRead(issueId: Int) = apiClient.markIssueRead(issueId)

    suspend fun getApiKeyHeader(): String? = apiClient.getApiKeyHeader()

    private fun RedmineIssueEntity.toDetail(): RedmineIssueDetail {
        val subtasks = subtasksJson?.let { raw ->
            runCatching {
                json.decodeFromString<List<RedmineSubtaskPayload>>(raw).map {
                    RedmineSubtask(it.id, it.subject, it.tracker)
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        val journals = journalsJson?.let { raw ->
            runCatching {
                json.decodeFromString<List<RedmineJournalPayload>>(raw).map {
                    RedmineJournal(it.id, it.author, it.notes, it.createdOn)
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        val customFields = customFieldsJson?.let { raw ->
            runCatching {
                json.decodeFromString<List<RedmineCustomFieldPayload>>(raw).map {
                    RedmineCustomField(it.name, it.value)
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        val relations = relationsJson?.let { raw ->
            runCatching {
                json.decodeFromString<List<RedmineRelationPayload>>(raw).map {
                    RedmineRelation(it.relatedIssueId, it.relationType, it.label)
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        val attachments = attachmentsJson?.let { raw ->
            runCatching {
                json.decodeFromString<List<RedmineAttachmentPayload>>(raw).map {
                    RedmineAttachment(it.id, it.filename, it.contentType, it.contentUrl, it.fileSize)
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        return RedmineIssueDetail(
            id = id,
            projectName = projectName,
            subject = subject,
            description = description,
            statusId = statusId,
            statusName = statusName,
            priorityName = priorityName,
            priorityWeight = priorityWeight,
            assignedToName = assignedToName,
            authorName = authorName,
            dueDateMs = dueDateMs,
            createdAtMs = createdAtMs,
            estimatedHours = estimatedHours,
            spentHours = spentHours,
            doneRatio = doneRatio,
            subtasks = subtasks,
            journals = journals,
            issueUrl = issueUrl,
            versionName = versionName,
            isAssignedToMe = isAssignedToMe,
            projectId = projectId,
            customFields = customFields,
            relations = relations,
            attachments = attachments,
            hasUnreadActivity = hasUnreadActivity,
            isWatchedByMe = isWatchedByMe,
        )
    }
}
