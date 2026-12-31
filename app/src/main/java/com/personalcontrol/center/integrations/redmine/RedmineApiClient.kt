package com.personalcontrol.center.integrations.redmine

import com.personalcontrol.center.core.common.NotificationTonePlayer
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.database.RedmineDao
import com.personalcontrol.center.core.database.RedmineIssueEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.domain.model.RedmineDailyTask
import com.personalcontrol.center.domain.model.RedmineDailyTimeEntry
import com.personalcontrol.center.domain.model.RedmineClosedIssue
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.Parameters
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.add
import kotlinx.serialization.json.contentOrNull
import java.net.URI
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class RedmineRef(val id: Int, val name: String = "")

@Serializable
data class RedmineMembershipDto(val project: RedmineRef)

@Serializable
data class RedmineUserDto(
    val id: Int,
    val login: String? = null,
    val firstname: String? = null,
    val lastname: String? = null,
    val memberships: List<RedmineMembershipDto> = emptyList(),
)

@Serializable
data class RedmineUserResponse(val user: RedmineUserDto)

@Serializable
data class RedmineVersionDto(
    val id: Int,
    val name: String,
    val status: String = "open",
    @SerialName("due_date") val dueDate: String? = null,
    val project: RedmineRef? = null,
)

@Serializable
data class RedmineVersionsResponse(val versions: List<RedmineVersionDto> = emptyList())

@Serializable
private data class RedmineSingleVersionResponse(val version: RedmineVersionDto)

@Serializable
data class RedmineStatusDto(val id: Int, val name: String, @SerialName("is_closed") val isClosed: Boolean = false)

@Serializable
data class RedmineStatusesResponse(@SerialName("issue_statuses") val statuses: List<RedmineStatusDto> = emptyList())

@Serializable
data class RedmineChildDto(val id: Int, val subject: String? = null, val tracker: RedmineRef? = null)

@Serializable
data class RedmineJournalDto(
    val id: Int,
    val user: RedmineRef? = null,
    val notes: String? = null,
    @SerialName("created_on") val createdOn: String? = null,
)

@Serializable
data class RedmineCustomFieldDto(
    val id: Int? = null,
    val name: String,
    val value: JsonElement? = null,
)

@Serializable
data class RedmineRelationDto(
    val id: Int? = null,
    @SerialName("issue_id") val issueId: Int,
    @SerialName("issue_to_id") val issueToId: Int,
    @SerialName("relation_type") val relationType: String = "relates",
)

@Serializable
data class RedmineAttachmentDto(
    val id: Int,
    val filename: String,
    @SerialName("content_type") val contentType: String? = null,
    @SerialName("content_url") val contentUrl: String,
    val filesize: Long = 0L,
)

@Serializable
data class RedmineActivityDto(
    val id: Int,
    val name: String,
    @SerialName("is_default") val isDefault: Boolean = false,
)

@Serializable
private data class RedmineActivitiesResponse(
    @SerialName("time_entry_activities") val activities: List<RedmineActivityDto> = emptyList(),
)

@Serializable
data class RedmineProjectMemberDto(
    val id: Int? = null,
    val user: RedmineRef? = null,
)

@Serializable
private data class RedmineMembershipsResponse(
    val memberships: List<RedmineProjectMemberDto> = emptyList(),
)

@Serializable
data class RedmineTimeEntryItemDto(
    val issue: RedmineRef? = null,
    val activity: RedmineRef? = null,
    val comments: String? = null,
    val id: Int? = null,
    val hours: Double = 0.0,
    @SerialName("spent_on") val spentOn: String? = null,
    @SerialName("custom_fields") val customFields: List<RedmineCustomFieldDto> = emptyList(),
)

@Serializable
private data class RedmineTimeEntriesResponse(
    @SerialName("time_entries") val timeEntries: List<RedmineTimeEntryItemDto> = emptyList(),
    @SerialName("total_count") val totalCount: Int? = null,
)

@Serializable
data class RedmineIssueDto(
    val id: Int,
    val project: RedmineRef,
    val status: RedmineRef,
    val priority: RedmineRef,
    val author: RedmineRef? = null,
    @SerialName("assigned_to") val assignedTo: RedmineRef? = null,
    @SerialName("fixed_version") val fixedVersion: RedmineRef? = null,
    val subject: String,
    val parent: RedmineRef? = null,
    val tracker: RedmineRef? = null,
    val category: RedmineRef? = null,
    @SerialName("start_date") val startDate: String? = null,
    val description: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("created_on") val createdOn: String? = null,
    @SerialName("updated_on") val updatedOn: String? = null,
    @SerialName("closed_on") val closedOn: String? = null,
    @SerialName("estimated_hours") val estimatedHours: Double? = null,
    @SerialName("spent_hours") val spentHours: Double? = null,
    @SerialName("done_ratio") val doneRatio: Int = 0,
    val children: List<RedmineChildDto> = emptyList(),
    val journals: List<RedmineJournalDto> = emptyList(),
    @SerialName("custom_fields") val customFields: List<RedmineCustomFieldDto> = emptyList(),
    val relations: List<RedmineRelationDto> = emptyList(),
    val attachments: List<RedmineAttachmentDto> = emptyList(),
    @SerialName("allowed_statuses") val allowedStatuses: List<RedmineRef>? = null,
)

@Serializable
data class RedmineIssuesResponse(val issues: List<RedmineIssueDto> = emptyList(), @SerialName("total_count") val totalCount: Int = 0)

@Serializable
data class RedmineSingleIssueResponse(val issue: RedmineIssueDto)

@Serializable
data class RedmineSubtaskPayload(val id: Int, val subject: String, val tracker: String? = null)

@Serializable
data class RedmineJournalPayload(val id: Int, val author: String, val notes: String, val createdOn: String)

@Serializable
data class RedmineCustomFieldPayload(val name: String, val value: String)

@Serializable
data class RedmineRelationPayload(val relatedIssueId: Int, val relationType: String, val label: String)

@Serializable
data class RedmineAttachmentPayload(
    val id: Int,
    val filename: String,
    val contentType: String? = null,
    val contentUrl: String,
    val fileSize: Long = 0L,
)

@Serializable
private data class RedmineUpdateIssueBody(val issue: RedmineIssuePatch)

@Serializable
private data class RedmineIssuePatch(
    @SerialName("status_id") val statusId: Int? = null,
    val notes: String? = null,
    @SerialName("private_notes") val privateNotes: Boolean? = null,
    @SerialName("done_ratio") val doneRatio: Int? = null,
    @SerialName("assigned_to_id") val assignedToId: Int? = null,
)

@Serializable
private data class RedmineCreateIssueBody(val issue: RedmineCreateIssuePatch)

@Serializable
private data class RedmineCreateIssuePatch(
    @SerialName("project_id") val projectId: Int,
    val subject: String,
    val description: String? = null,
    @SerialName("fixed_version_id") val fixedVersionId: Int? = null,
    @SerialName("parent_issue_id") val parentIssueId: Int? = null,
    @SerialName("assigned_to_id") val assignedToId: Int? = null,
    @SerialName("tracker_id") val trackerId: Int? = null,
    @SerialName("priority_id") val priorityId: Int? = null,
    @SerialName("estimated_hours") val estimatedHours: Double? = null,
)

@Serializable
private data class RedmineProjectsResponse(val projects: List<RedmineRef> = emptyList())

@Serializable
private data class RedmineProjectResponse(val project: RedmineProjectOptions)

@Serializable
data class RedmineProjectOptions(val trackers: List<RedmineRef> = emptyList())

@Serializable
private data class RedminePrioritiesResponse(@SerialName("issue_priorities") val priorities: List<RedmineRef> = emptyList())

@Serializable
private data class RedmineUploadResponse(val upload: RedmineUpload)

@Serializable
internal data class RedmineUpload(val token: String)

data class RedmineIssueQuery(
    val projectId: Int?,
    val versionId: Int?,
    val status: String,
    val subject: String = "",
    val parentId: Int? = null,
    val mine: Boolean = false,
    val assigneeId: Int? = null,
)

data class RedmineTransferResult(val issueId: Int, val feedback: String? = null)

data class RedmineTaskInput(
    val projectId: Int,
    val subject: String,
    val description: String,
    val versionId: Int?,
    val parentId: Int?,
    val trackerId: Int?,
    val priorityId: Int?,
    val estimatedHours: Double?,
)

data class RedmineTimeInput(
    val issueId: Int,
    val date: LocalDate,
    val hours: Double,
    val comments: String,
    val activityId: Int?,
    val start: String?,
    val end: String?,
)

@Serializable
private data class RedmineTimeEntryBody(@SerialName("time_entry") val timeEntry: RedmineTimeEntryPatch)

@Serializable
private data class RedmineTimeEntryPatch(
    @SerialName("issue_id") val issueId: Int,
    val hours: Double,
    val comments: String? = null,
    @SerialName("activity_id") val activityId: Int? = null,
    @SerialName("spent_on") val spentOn: String? = null,
)

object RedmineSprintResolver {
    private val START_DATE_REGEX = Regex("""(?i)in[ií]cio\s+(\d{2})/(\d{2})/(\d{2,4})""")
    private val VERSION_NUMBER_REGEX = Regex("""(?i)vers[ãa]o\s+([\d]+(?:\.[\d]+)*)""")
    private val SPRINT_TOKEN_REGEX = Regex("""(?i)sprint\s+([\w.-]+)""")

    fun parseStartDateFromName(name: String): LocalDate? {
        val match = START_DATE_REGEX.find(name) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val rawYear = match.groupValues[3].toIntOrNull() ?: return null
        val year = if (rawYear < 100) 2000 + rawYear else rawYear
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    fun parseIsoDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    fun selectCurrentSprint(
        versions: List<RedmineVersionDto>,
        assignedIssues: List<RedmineIssueDto> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): RedmineVersionDto? {
        val openVersions = versions.filter { it.status.equals("open", ignoreCase = true) }
        if (openVersions.isEmpty()) return null

        // 1. Active window defined by start date in name and due_date
        val activeWindow = openVersions
            .mapNotNull { version ->
                val start = parseStartDateFromName(version.name)
                val due = parseIsoDate(version.dueDate)
                if (start != null && due != null && !today.isBefore(start) && !today.isAfter(due)) {
                    version to due
                } else {
                    null
                }
            }
            .minByOrNull { it.second }
            ?.first
        if (activeWindow != null) return activeWindow

        // 2. Earliest upcoming due_date >= today
        val upcoming = openVersions
            .mapNotNull { version ->
                parseIsoDate(version.dueDate)?.takeIf { !it.isBefore(today) }?.let { version to it }
            }
            .minByOrNull { it.second }
            ?.first
        if (upcoming != null) return upcoming

        // 3. Most frequent open fixed_version among issues assigned to current user
        val openById = openVersions.associateBy { it.id }
        val frequentAssignedId = assignedIssues
            .mapNotNull { it.fixedVersion?.id }
            .filter { it in openById }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        if (frequentAssignedId != null) return openById[frequentAssignedId]

        // 4. Fallback: latest due_date or first open version
        return openVersions.maxByOrNull { parseIsoDate(it.dueDate) ?: LocalDate.MIN } ?: openVersions.first()
    }

    fun shortSprintLabel(versionName: String?): String? {
        if (versionName.isNullOrBlank()) return null
        VERSION_NUMBER_REGEX.find(versionName)?.let { match ->
            return "Sprint ${match.groupValues[1]}"
        }
        SPRINT_TOKEN_REGEX.find(versionName)?.let { match ->
            return "Sprint ${match.groupValues[1]}"
        }
        return versionName.trim().take(18)
    }

    fun daysRemaining(dueDate: String?, today: LocalDate = LocalDate.now()): Int? {
        val due = parseIsoDate(dueDate) ?: return null
        return ChronoUnit.DAYS.between(today, due).toInt()
    }
}

object RedmineMapper {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun relationLabel(type: String): String = when (type.lowercase()) {
        "blocks" -> "Bloqueia"
        "blocked" -> "Bloqueada por"
        "duplicates" -> "Duplica"
        "duplicated" -> "Duplicada por"
        "precedes" -> "Precede"
        "follows" -> "Segue"
        "copied_to" -> "Copiada para"
        "copied_from" -> "Copiada de"
        else -> "Relacionada"
    }

    fun aggregateTimeEntries(
        entries: List<RedmineTimeEntryItemDto>,
        today: LocalDate = LocalDate.now(),
    ): Pair<Double, Double> {
        val todayStr = today.toString()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var todayHours = 0.0
        var weekHours = 0.0
        for (entry in entries) {
            val h = entry.hours
            if (h <= 0.0) continue
            val spentDate = RedmineSprintResolver.parseIsoDate(entry.spentOn) ?: continue
            if (spentDate.toString() == todayStr) {
                todayHours += h
            }
            if (!spentDate.isBefore(weekStart) && !spentDate.isAfter(today)) {
                weekHours += h
            }
        }
        return todayHours to weekHours
    }

    private fun extractCustomFieldValue(element: JsonElement?): String = when (element) {
        null, JsonNull -> ""
        is JsonPrimitive -> element.contentOrNull.orEmpty().trim()
        is JsonArray -> element.mapNotNull { item ->
            (item as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
        }.joinToString(", ")
        else -> ""
    }

    fun priorityWeight(name: String): Int = when {
        name.contains("Imed", ignoreCase = true) || name.contains("Immediate", ignoreCase = true) -> 5
        name.contains("Urg", ignoreCase = true) -> 4
        name.contains("Alt", ignoreCase = true) || name.contains("High", ignoreCase = true) -> 3
        name.contains("Norm", ignoreCase = true) || name.contains("Med", ignoreCase = true) -> 2
        else -> 1
    }

    fun parseDateMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDate.parse(raw).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
    }

    fun toEntity(
        dto: RedmineIssueDto,
        baseUrl: String,
        nowMs: Long = System.currentTimeMillis(),
        currentUserId: Int? = null,
        hasUnreadActivity: Boolean = false,
        isWatchedByMe: Boolean = false,
    ): RedmineIssueEntity {
        val normalizedBase = baseUrl.trimEnd('/')
        val subtasks = dto.children.map {
            RedmineSubtaskPayload(id = it.id, subject = it.subject ?: "Subtarefa #${it.id}", tracker = it.tracker?.name)
        }
        val journals = dto.journals
            .filter { !it.notes.isNullOrBlank() }
            .map {
                RedmineJournalPayload(
                    id = it.id,
                    author = it.user?.name ?: "Usuário",
                    notes = it.notes.orEmpty(),
                    createdOn = it.createdOn.orEmpty(),
                )
            }
        val customFields = dto.customFields.mapNotNull { field ->
            val value = extractCustomFieldValue(field.value)
            if (value.isBlank()) null else RedmineCustomFieldPayload(field.name, value)
        }
        val relations = dto.relations.mapNotNull { rel ->
            val otherId = if (rel.issueId == dto.id) rel.issueToId else rel.issueId
            if (otherId == dto.id) null else RedmineRelationPayload(
                relatedIssueId = otherId,
                relationType = rel.relationType,
                label = relationLabel(rel.relationType),
            )
        }
        val attachments = dto.attachments.map { att ->
            RedmineAttachmentPayload(
                id = att.id,
                filename = att.filename,
                contentType = att.contentType,
                contentUrl = att.contentUrl,
                fileSize = att.filesize,
            )
        }
        return RedmineIssueEntity(
            id = dto.id,
            projectId = dto.project.id,
            projectName = dto.project.name,
            subject = dto.subject,
            description = dto.description.orEmpty(),
            statusId = dto.status.id,
            statusName = dto.status.name,
            priorityId = dto.priority.id,
            priorityName = dto.priority.name,
            priorityWeight = priorityWeight(dto.priority.name),
            assignedToName = dto.assignedTo?.name,
            authorName = dto.author?.name,
            dueDateMs = parseDateMs(dto.dueDate),
            createdAtMs = parseDateMs(dto.createdOn) ?: nowMs,
            estimatedHours = dto.estimatedHours,
            spentHours = dto.spentHours,
            doneRatio = dto.doneRatio,
            subtasksJson = if (subtasks.isNotEmpty()) json.encodeToString(subtasks) else null,
            journalsJson = if (journals.isNotEmpty()) json.encodeToString(journals) else null,
            issueUrl = if (normalizedBase.isNotBlank()) "$normalizedBase/issues/${dto.id}" else null,
            updatedAt = nowMs,
            versionId = dto.fixedVersion?.id,
            versionName = dto.fixedVersion?.name,
            isAssignedToMe = currentUserId != null && dto.assignedTo?.id == currentUserId,
            customFieldsJson = if (customFields.isNotEmpty()) json.encodeToString(customFields) else null,
            relationsJson = if (relations.isNotEmpty()) json.encodeToString(relations) else null,
            attachmentsJson = if (attachments.isNotEmpty()) json.encodeToString(attachments) else null,
            remoteUpdatedAtMs = parseDateMs(dto.updatedOn),
            hasUnreadActivity = hasUnreadActivity,
            isWatchedByMe = isWatchedByMe,
        )
    }
}

@Singleton
class RedmineApiClient @Inject constructor(
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val redmineDao: RedmineDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val tonePlayer: NotificationTonePlayer,
) {
    @Volatile
    private var cachedUserId: Int? = null

    @Volatile
    private var cachedActivities: List<RedmineTimeActivity>? = null

    private val cachedMembersByProject = HashMap<Int, List<Pair<Int, String>>>()

    suspend fun getApiKeyHeader(): String? =
        credentials.getSecret(CredentialKeys.REDMINE_API_KEY)

    suspend fun isConfigured(): Boolean =
        !credentials.getSecret(CredentialKeys.REDMINE_BASE_URL).isNullOrBlank() &&
            !credentials.getSecret(CredentialKeys.REDMINE_API_KEY).isNullOrBlank()

    suspend fun testConnection(): Result<String> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/users/current.json") {
            header("X-Redmine-API-Key", apiKey)
        }
        if (!response.status.isSuccess()) {
            error("Redmine retornou HTTP ${response.status.value}: ${response.bodyAsText().take(120)}")
        }
        val user = response.body<RedmineUserResponse>().user
        cachedUserId = user.id
        val displayName = listOfNotNull(user.firstname, user.lastname).joinToString(" ").ifBlank { user.login ?: "OK" }
        "Conectado como $displayName"
    }

    suspend fun fetchOpenSprints(): Result<List<RedmineVersionDto>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val user = fetchCurrentUser(baseUrl, apiKey)
        cachedUserId = user.id
        val assigned = fetchAssignedOpenIssues(baseUrl, apiKey)
        fetchCandidateOpenVersions(baseUrl, apiKey, user, assigned)
    }

    // ---- Fast-tick caches (15s polling): heavy discovery is refreshed only every 10 min ----
    @Volatile private var cachedSelectedVersion: RedmineVersionDto? = null
    @Volatile private var cachedVersionPrefKey: String? = null
    @Volatile private var lastDiscoveryMs: Long = 0L
    @Volatile private var cachedWatchedIssues: List<RedmineIssueDto> = emptyList()
    @Volatile private var lastWatchedMs: Long = 0L
    @Volatile private var lastHoursMs: Long = 0L
    @Volatile private var lastHoursDate: LocalDate? = null

    /** Sprint (version) currently tracked by the live board, if already discovered. */
    fun currentSprintVersionId(): Int? = cachedSelectedVersion?.id

    fun currentSprintProjectId(): Int? = cachedSelectedVersion?.project?.id

    /** Forces the next sync to re-run sprint discovery, watchers and hours. */
    fun invalidateSyncCaches() {
        lastDiscoveryMs = 0L
        lastWatchedMs = 0L
        lastHoursMs = 0L
    }

    suspend fun syncOpenIssues(
        limit: Int = 100,
        offset: Int = 0,
        forceFull: Boolean = false,
    ): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val prefs = preferencesDataStore.preferences.first()
        val preferredVersionId = prefs.redmineSelectedVersionId
        val prefKey = "${preferredVersionId ?: "auto"}|$baseUrl"
        val nowTick = System.currentTimeMillis()
        val needsDiscovery = forceFull ||
            cachedUserId == null ||
            cachedVersionPrefKey != prefKey ||
            nowTick - lastDiscoveryMs >= DISCOVERY_TTL_MS

        if (needsDiscovery) {
            val user = fetchCurrentUser(baseUrl, apiKey)
            cachedUserId = user.id
            val assigned = fetchAssignedOpenIssues(baseUrl, apiKey)
            val candidateVersions = fetchCandidateOpenVersions(baseUrl, apiKey, user, assigned)
            cachedSelectedVersion = if (preferredVersionId != null) {
                candidateVersions.firstOrNull { it.id == preferredVersionId }
                    ?: fetchVersionById(baseUrl, apiKey, preferredVersionId)
            } else {
                RedmineSprintResolver.selectCurrentSprint(candidateVersions, assigned)
            }
            cachedVersionPrefKey = prefKey
            lastDiscoveryMs = nowTick
        }
        val userId = cachedUserId ?: error("Usuário Redmine indisponível")
        val selectedVersion = cachedSelectedVersion

        val targetSprintId = selectedVersion?.id ?: preferredVersionId
        val now = System.currentTimeMillis()
        val previousById = redmineDao.getAllSnapshot().associateBy { it.id }
        // Sprint que o quadro mostrava antes deste sync (persistido; sobrevive a reinício do processo).
        val previousBoardName = prefs.redmineActiveSprintName
        if (forceFull || needsDiscovery || now - lastWatchedMs >= SLOW_TTL_MS) {
            cachedWatchedIssues = fetchWatchedOpenIssues(baseUrl, apiKey)
            lastWatchedMs = now
        }
        val watchedIssues = cachedWatchedIssues
        val watchedIds = watchedIssues.map { it.id }.toSet()

        fun buildEntity(dto: RedmineIssueDto): RedmineIssueEntity {
            val prev = previousById[dto.id]
            val remoteUpdated = RedmineMapper.parseDateMs(dto.updatedOn)
            val isMine = dto.assignedTo?.id == userId
            val isUnread = if (previousById.isEmpty()) {
                false
            } else {
                (prev == null && isMine) ||
                    (prev?.hasUnreadActivity == true) ||
                    (remoteUpdated != null && prev?.remoteUpdatedAtMs != null && remoteUpdated > prev.remoteUpdatedAtMs)
            }
            return RedmineMapper.toEntity(
                dto = dto,
                baseUrl = baseUrl,
                nowMs = now,
                currentUserId = userId,
                hasUnreadActivity = isUnread,
                isWatchedByMe = dto.id in watchedIds,
            )
        }

        /**
         * Grava o quadro e toca o som se apareceu alguma tarefa que não estava no sync anterior.
         * Não toca no primeiro sync nem quando o quadro mudou (troca de sprint), pois nesses
         * casos todas as tarefas pareceriam "novas".
         */
        suspend fun commitBoard(issues: Collection<RedmineIssueDto>, boardName: String?) {
            redmineDao.replaceAllIssues(issues.map(::buildEntity))
            val boardWasKnown = previousById.isNotEmpty() || previousBoardName != null
            val sameBoard = previousBoardName == boardName
            val newIssues = issues.filter { it.id !in previousById }
            if (boardWasKnown && sameBoard && newIssues.isNotEmpty()) {
                // Tarefa urgente tem som próprio, para dar para distinguir sem olhar a tela.
                val hasUrgent = newIssues.any { RedmineMapper.priorityWeight(it.priority.name) >= 4 }
                tonePlayer.play(if (hasUrgent) SoundEvent.URGENT_TASK else SoundEvent.NEW_TASK)
            }
        }

        if (targetSprintId != null) {
            val allOpen = mutableListOf<RedmineIssueDto>()
            var pageOffset = offset
            val pageSize = limit.coerceIn(25, 100)
            while (allOpen.size < 300) {
                val response = httpClient.get("$baseUrl/issues.json") {
                    header("X-Redmine-API-Key", apiKey)
                    parameter("fixed_version_id", targetSprintId)
                    parameter("status_id", "open")
                    if (prefs.redmineOnlyMyIssues) {
                        parameter("assigned_to_id", "me")
                    }
                    parameter("limit", pageSize)
                    parameter("offset", pageOffset)
                    parameter("sort", "priority:desc,due_date:asc")
                }
                if (!response.status.isSuccess()) {
                    error("Redmine HTTP ${response.status.value}")
                }
                val body = response.body<RedmineIssuesResponse>()
                allOpen.addAll(body.issues)
                if (body.issues.isEmpty() || allOpen.size >= body.totalCount) break
                pageOffset += body.issues.size
            }

            val closedCount = runCatching {
                val closedResp = httpClient.get("$baseUrl/issues.json") {
                    header("X-Redmine-API-Key", apiKey)
                    parameter("fixed_version_id", targetSprintId)
                    parameter("status_id", "closed")
                    if (prefs.redmineOnlyMyIssues) {
                        parameter("assigned_to_id", "me")
                    }
                    parameter("limit", 1)
                }
                if (closedResp.status.isSuccess()) {
                    closedResp.body<RedmineIssuesResponse>().totalCount
                } else {
                    0
                }
            }.getOrDefault(0)

            val sprintName = selectedVersion?.name
                ?: allOpen.firstOrNull { it.fixedVersion != null }?.fixedVersion?.name
                ?: "Versão #$targetSprintId"
            preferencesDataStore.setRedmineActiveSprintMeta(
                name = sprintName,
                dueDate = selectedVersion?.dueDate,
                closedCount = closedCount,
            )

            val merged = LinkedHashMap<Int, RedmineIssueDto>()
            allOpen.forEach { merged[it.id] = it }
            watchedIssues.forEach { merged.putIfAbsent(it.id, it) }
            commitBoard(merged.values, sprintName)
        } else {
            val response = httpClient.get("$baseUrl/issues.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("status_id", "open")
                if (prefs.redmineOnlyMyIssues) {
                    parameter("assigned_to_id", "me")
                }
                parameter("limit", 50)
                parameter("offset", offset)
                parameter("sort", "priority:desc,due_date:asc")
            }
            if (!response.status.isSuccess()) {
                error("Redmine HTTP ${response.status.value}")
            }
            preferencesDataStore.setRedmineActiveSprintMeta(null, null, 0)
            val merged = LinkedHashMap<Int, RedmineIssueDto>()
            response.body<RedmineIssuesResponse>().issues.forEach { merged[it.id] = it }
            watchedIssues.forEach { merged.putIfAbsent(it.id, it) }
            commitBoard(merged.values, null)
        }

        // Atualiza também na virada do dia, mesmo com o cache ainda válido.
        val hoursDate = LocalDate.now()
        if (forceFull || lastHoursDate != hoursDate || now - lastHoursMs >= SLOW_TTL_MS) {
            runCatching { refreshLoggedHours(baseUrl, apiKey, hoursDate) }
        }
    }

    suspend fun fetchMyOpenDailyTasks(): Result<List<RedmineDailyTask>> = fetchDailyTasks(null)

    suspend fun fetchSprintDailyTasks(): Result<List<RedmineDailyTask>> {
        val versionId = currentSprintVersionId() ?: return Result.success(emptyList())
        return fetchDailyTasks(versionId)
    }

    private suspend fun fetchDailyTasks(versionId: Int?): Result<List<RedmineDailyTask>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val tasks = mutableListOf<RedmineDailyTask>()
        var offset = 0
        while (true) {
            val response = httpClient.get("$baseUrl/issues.json") {
                header("X-Redmine-API-Key", apiKey)
                if (versionId == null) {
                    parameter("assigned_to_id", "me")
                } else {
                    parameter("fixed_version_id", versionId)
                }
                parameter("status_id", "open")
                parameter("limit", 100)
                parameter("offset", offset)
            }
            if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
            val page = response.body<RedmineIssuesResponse>()
            tasks.addAll(page.issues.map {
                RedmineDailyTask(it.id, it.subject, it.project.name, it.status.name)
            })
            offset += page.issues.size
            if (page.issues.isEmpty()) break
            if (offset >= page.totalCount) break
        }
        tasks
    }

    suspend fun fetchTodayTimeEntries(): Result<List<RedmineDailyTimeEntry>> =
        fetchTimeEntriesForDate(LocalDate.now())

    suspend fun fetchTimeEntriesForDate(date: LocalDate = LocalDate.now()): Result<List<RedmineDailyTimeEntry>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val targetDate = date.toString()
        val entries = mutableListOf<RedmineDailyTimeEntry>()
        var offset = 0
        while (true) {
            val response = httpClient.get("$baseUrl/time_entries.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("user_id", "me")
                parameter("spent_on", targetDate)
                parameter("limit", 100)
                parameter("offset", offset)
            }
            if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
            val page = response.body<RedmineTimeEntriesResponse>()
            entries.addAll(page.timeEntries.map {
                RedmineDailyTimeEntry(it.id, it.issue?.id, it.issue?.name, it.hours, it.comments.orEmpty(), it.activity?.name)
            })
            offset += page.timeEntries.size
            if (page.timeEntries.isEmpty()) break
            if (page.totalCount != null && offset >= page.totalCount) break
            if (page.totalCount == null && page.timeEntries.size < 100) break
        }
        entries
    }

    suspend fun fetchTimeHistory(from: LocalDate, to: LocalDate, issueId: Int?): Result<List<RedmineTimeEntryItemDto>> =
        runCatching {
            val (baseUrl, apiKey) = requireCredentials()
            val entries = mutableListOf<RedmineTimeEntryItemDto>()
            val supportedInterval = supportsDemanderTimeFields(baseUrl)
            var offset = 0
            while (true) {
                val response = httpClient.get("$baseUrl/time_entries.json") {
                    header("X-Redmine-API-Key", apiKey)
                    parameter("user_id", "me")
                    parameter("from", from)
                    parameter("to", to)
                    issueId?.let { parameter("issue_id", it) }
                    parameter("sort", "spent_on:desc")
                    parameter("limit", 100)
                    parameter("offset", offset)
                }
                check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
                val page = response.body<RedmineTimeEntriesResponse>()
                entries.addAll(if (supportedInterval) page.timeEntries else page.timeEntries.map { it.copy(customFields = emptyList()) })
                offset += page.timeEntries.size
                if (page.timeEntries.isEmpty()) break
                if (offset >= (page.totalCount ?: Int.MAX_VALUE)) break
                if (page.totalCount == null && page.timeEntries.size < 100) break
            }
            entries
        }

    suspend fun saveTimeHistory(entryId: Int?, input: RedmineTimeInput): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        if (input.start != null) {
            require(supportsDemanderTimeFields(baseUrl)) { "O intervalo de horários está disponível no Redmine Demander." }
        }
        val form = FormDataContent(Parameters.build {
            if (entryId == null) append("time_entry[issue_id]", input.issueId.toString())
            append("time_entry[spent_on]", input.date.toString())
            append("time_entry[hours]", input.hours.toString())
            append("time_entry[comments]", input.comments)
            input.activityId?.let { append("time_entry[activity_id]", it.toString()) }
            // IDs dos campos de horário usados pela instância Demander.
            input.start?.let { append("time_entry[custom_field_values][1]", it) }
            input.end?.let { append("time_entry[custom_field_values][2]", it) }
        })
        val response = if (entryId == null) {
            httpClient.post("$baseUrl/time_entries.json") {
                header("X-Redmine-API-Key", apiKey)
                setBody(form)
            }
        } else {
            httpClient.put("$baseUrl/time_entries/$entryId.json") {
                header("X-Redmine-API-Key", apiKey)
                setBody(form)
            }
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        lastHoursMs = 0L
        runCatching { refreshLoggedHours(baseUrl, apiKey, LocalDate.now()) }
        fetchIssueDetail(input.issueId, cacheIfMissing = false)
        Unit
    }

    private fun supportsDemanderTimeFields(baseUrl: String) =
        URI(baseUrl).host.equals("redmine.retta.com.br", ignoreCase = true)

    private suspend fun refreshLoggedHours(baseUrl: String, apiKey: String, today: LocalDate) {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val entries = mutableListOf<RedmineTimeEntryItemDto>()
        val pageSize = 100
        var offset = 0
        while (true) {
            val response = httpClient.get("$baseUrl/time_entries.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("user_id", "me")
                parameter("from", monday.toString())
                parameter("to", today.toString())
                parameter("limit", pageSize)
                parameter("offset", offset)
            }
            if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
            val page = response.body<RedmineTimeEntriesResponse>()
            entries.addAll(page.timeEntries)
            offset += page.timeEntries.size
            if (page.timeEntries.isEmpty()) break
            if (page.totalCount != null && offset >= page.totalCount) break
            if (page.timeEntries.size < pageSize && page.totalCount == null) break
        }
        val (todayHours, weekHours) = RedmineMapper.aggregateTimeEntries(entries, today)
        preferencesDataStore.setRedmineLoggedHours(todayHours, weekHours)
        lastHoursDate = today
        lastHoursMs = System.currentTimeMillis()
    }

    /**
     * Tarefas atribuídas ao usuário que foram concluídas hoje (data local do aparelho).
     *
     * O filtro do servidor usa `updated_on` (suportado em qualquer versão do Redmine) com folga de
     * um dia; a data exata é conferida aqui pelo campo `closed_on` (ou `updated_on` como reserva).
     */
    suspend fun fetchClosedToday(): Result<List<RedmineClosedIssue>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val issues = mutableListOf<RedmineClosedIssue>()
        var offset = 0
        while (true) {
            val response = httpClient.get("$baseUrl/issues.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("status_id", "closed")
                parameter("assigned_to_id", "me")
                parameter("updated_on", ">=${today.minusDays(1)}")
                parameter("sort", "updated_on:desc")
                parameter("limit", 100)
                parameter("offset", offset)
            }
            if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
            val page = response.body<RedmineIssuesResponse>()
            issues.addAll(page.issues.mapNotNull { dto ->
                val closedMs = RedmineMapper.parseDateMs(dto.closedOn ?: dto.updatedOn) ?: return@mapNotNull null
                if (Instant.ofEpochMilli(closedMs).atZone(zone).toLocalDate() != today) return@mapNotNull null
                RedmineClosedIssue(dto.id, dto.subject, dto.project.name, closedMs)
            })
            offset += page.issues.size
            if (page.issues.isEmpty()) break
            if (offset >= page.totalCount) break
        }
        issues.sortedByDescending { it.closedAtMs }
    }

    suspend fun fetchIssueDetail(issueId: Int, cacheIfMissing: Boolean = true): Result<RedmineIssueEntity> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val existing = redmineDao.getById(issueId)
        val response = httpClient.get("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            parameter("include", "journals,children,relations,attachments")
        }
        if (!response.status.isSuccess()) {
            error("Redmine HTTP ${response.status.value}")
        }
        val entity = RedmineMapper.toEntity(
            dto = response.body<RedmineSingleIssueResponse>().issue,
            baseUrl = baseUrl,
            currentUserId = cachedUserId,
            hasUnreadActivity = false,
            isWatchedByMe = existing?.isWatchedByMe ?: false,
        )
        if (cacheIfMissing || existing != null) redmineDao.upsertIssues(listOf(entity))
        entity
    }

    private suspend fun fetchWatchedOpenIssues(baseUrl: String, apiKey: String): List<RedmineIssueDto> =
        runCatching {
            val response = httpClient.get("$baseUrl/issues.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("watcher_id", "me")
                parameter("status_id", "open")
                parameter("limit", 50)
                parameter("sort", "updated_on:desc")
            }
            if (response.status.isSuccess()) {
                response.body<RedmineIssuesResponse>().issues
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

    private suspend fun fetchCurrentUser(baseUrl: String, apiKey: String): RedmineUserDto {
        val response = httpClient.get("$baseUrl/users/current.json") {
            header("X-Redmine-API-Key", apiKey)
            parameter("include", "memberships")
        }
        if (!response.status.isSuccess()) {
            error("Redmine HTTP ${response.status.value}")
        }
        return response.body<RedmineUserResponse>().user
    }

    private suspend fun fetchAssignedOpenIssues(baseUrl: String, apiKey: String): List<RedmineIssueDto> =
        runCatching {
            val response = httpClient.get("$baseUrl/issues.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("assigned_to_id", "me")
                parameter("status_id", "open")
                parameter("limit", 50)
                parameter("sort", "updated_on:desc")
            }
            if (response.status.isSuccess()) {
                response.body<RedmineIssuesResponse>().issues
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

    private suspend fun fetchCandidateOpenVersions(
        baseUrl: String,
        apiKey: String,
        user: RedmineUserDto,
        assignedIssues: List<RedmineIssueDto>,
    ): List<RedmineVersionDto> {
        val priorityProjectIds = assignedIssues
            .filter { it.fixedVersion != null }
            .map { it.project.id }
            .distinct()
        val membershipProjectIds = user.memberships
            .map { it.project.id }
            .distinct()
            .filter { it !in priorityProjectIds }

        val datedVersions = mutableListOf<RedmineVersionDto>()
        val undatedVersions = mutableListOf<RedmineVersionDto>()

        suspend fun loadProjectVersions(projectId: Int) {
            val response = runCatching {
                httpClient.get("$baseUrl/projects/$projectId/versions.json") {
                    header("X-Redmine-API-Key", apiKey)
                }
            }.getOrNull() ?: return
            if (!response.status.isSuccess()) return
            val openVersions = runCatching {
                response.body<RedmineVersionsResponse>().versions
            }.getOrDefault(emptyList())
                .filter { it.status.equals("open", ignoreCase = true) }

            openVersions.forEach { version ->
                if (!version.dueDate.isNullOrBlank()) {
                    datedVersions.add(version)
                } else {
                    undatedVersions.add(version)
                }
            }
        }

        priorityProjectIds.forEach { loadProjectVersions(it) }
        if (datedVersions.isEmpty()) {
            membershipProjectIds.take(15).forEach { loadProjectVersions(it) }
        }

        val chosen = if (datedVersions.isNotEmpty()) datedVersions else undatedVersions
        return chosen
            .distinctBy { it.id }
            .sortedWith(
                compareBy<RedmineVersionDto> { RedmineSprintResolver.parseIsoDate(it.dueDate) ?: LocalDate.MAX }
                    .thenBy { it.name },
            )
    }

    private suspend fun fetchVersionById(baseUrl: String, apiKey: String, versionId: Int): RedmineVersionDto? =
        runCatching {
            val response = httpClient.get("$baseUrl/versions/$versionId.json") {
                header("X-Redmine-API-Key", apiKey)
            }
            if (response.status.isSuccess()) {
                response.body<RedmineSingleVersionResponse>().version
            } else {
                null
            }
        }.getOrNull()

    suspend fun fetchStatuses(): Result<List<Pair<Int, String>>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/issue_statuses.json") {
            header("X-Redmine-API-Key", apiKey)
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        response.body<RedmineStatusesResponse>().statuses.map { it.id to it.name }
    }

    suspend fun updateIssueStatus(issueId: Int, statusId: Int, statusName: String, notes: String? = null): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.put("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(RedmineUpdateIssueBody(RedmineIssuePatch(statusId = statusId, notes = notes?.takeIf(String::isNotBlank))))
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        redmineDao.updateStatus(issueId, statusId, statusName, System.currentTimeMillis())
    }

    suspend fun fetchTimeEntryActivities(): Result<List<RedmineTimeActivity>> = runCatching {
        cachedActivities?.let { return@runCatching it }
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/enumerations/time_entry_activities.json") {
            header("X-Redmine-API-Key", apiKey)
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        val list = response.body<RedmineActivitiesResponse>().activities.map {
            RedmineTimeActivity(id = it.id, name = it.name, isDefault = it.isDefault)
        }
        cachedActivities = list
        list
    }

    suspend fun fetchProjectMembers(projectId: Int): Result<List<Pair<Int, String>>> = runCatching {
        synchronized(cachedMembersByProject) {
            cachedMembersByProject[projectId]
        }?.let { return@runCatching it }
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/projects/$projectId/memberships.json") {
            header("X-Redmine-API-Key", apiKey)
            parameter("limit", 100)
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        val members = response.body<RedmineMembershipsResponse>().memberships
            .mapNotNull { it.user?.let { u -> u.id to u.name } }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        synchronized(cachedMembersByProject) {
            cachedMembersByProject[projectId] = members
        }
        members
    }

    suspend fun addComment(issueId: Int, notes: String, isPrivate: Boolean): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val clean = notes.trim()
        if (clean.isEmpty()) error("Comentário vazio")
        val response = httpClient.put("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(RedmineUpdateIssueBody(RedmineIssuePatch(notes = clean, privateNotes = if (isPrivate) true else null)))
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        fetchIssueDetail(issueId, cacheIfMissing = false)
        Unit
    }

    suspend fun updateDoneRatio(issueId: Int, doneRatio: Int): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val clamped = doneRatio.coerceIn(0, 100)
        val response = httpClient.put("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(RedmineUpdateIssueBody(RedmineIssuePatch(doneRatio = clamped)))
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        redmineDao.updateDoneRatio(issueId, clamped, System.currentTimeMillis())
    }

    suspend fun reassignIssue(issueId: Int, assigneeId: Int?, assigneeName: String?): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.put("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(RedmineUpdateIssueBody(RedmineIssuePatch(assignedToId = assigneeId)))
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        redmineDao.updateAssignee(
            id = issueId,
            assignedToName = assigneeName,
            isAssignedToMe = cachedUserId != null && assigneeId == cachedUserId,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun createIssue(
        projectId: Int,
        subject: String,
        description: String,
        fixedVersionId: Int?,
        parentIssueId: Int?,
        trackerId: Int? = null,
        priorityId: Int? = null,
        estimatedHours: Double? = null,
        cacheIfMissing: Boolean = true,
    ): Result<Int> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val cleanSubject = subject.trim()
        if (cleanSubject.isEmpty()) error("Informe um título")
        val response = httpClient.post("$baseUrl/issues.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(
                RedmineCreateIssueBody(
                    RedmineCreateIssuePatch(
                        projectId = projectId,
                        subject = cleanSubject,
                        description = description.trim().ifEmpty { null },
                        fixedVersionId = fixedVersionId,
                        parentIssueId = parentIssueId,
                        assignedToId = cachedUserId,
                        trackerId = trackerId,
                        priorityId = priorityId,
                        estimatedHours = estimatedHours,
                    ),
                ),
            )
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        val newId = response.body<RedmineSingleIssueResponse>().issue.id
        fetchIssueDetail(newId, cacheIfMissing)
        newId
    }

    suspend fun listProjects(): Result<List<RedmineRef>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val projects = mutableListOf<RedmineRef>()
        while (true) {
            val response = httpClient.get("$baseUrl/projects.json") {
                header("X-Redmine-API-Key", apiKey)
                parameter("limit", 100)
                parameter("offset", projects.size)
            }
            check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
            val page = response.body<RedmineProjectsResponse>().projects
            projects.addAll(page)
            if (page.size < 100) break
        }
        projects.distinctBy { it.id }.sortedBy { it.name.lowercase() }
    }

    suspend fun projectTrackers(projectId: Int): Result<List<RedmineRef>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/projects/$projectId.json") {
            header("X-Redmine-API-Key", apiKey)
            parameter("include", "trackers")
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        response.body<RedmineProjectResponse>().project.trackers
    }

    suspend fun projectVersions(projectId: Int): Result<List<RedmineVersionDto>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/projects/$projectId/versions.json") {
            header("X-Redmine-API-Key", apiKey)
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        response.body<RedmineVersionsResponse>().versions
    }

    suspend fun listPriorities(): Result<List<RedmineRef>> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/enumerations/issue_priorities.json") {
            header("X-Redmine-API-Key", apiKey)
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        response.body<RedminePrioritiesResponse>().priorities
    }

    suspend fun searchIssues(query: RedmineIssueQuery, offset: Int, limit: Int = 50): Result<RedmineIssuesResponse> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/issues.json") {
            header("X-Redmine-API-Key", apiKey)
            query.projectId?.let {
                parameter("project_id", it)
                parameter("subproject_id", "!*")
            }
            query.versionId?.let { parameter("fixed_version_id", it) }
            query.parentId?.let { parameter("parent_id", it) }
            if (query.mine) {
                parameter("assigned_to_id", "me")
            } else {
                query.assigneeId?.let { parameter("assigned_to_id", it) }
            }
            if (query.subject.isNotBlank()) parameter("subject", "~${query.subject}")
            parameter("status_id", query.status)
            parameter("sort", "priority:desc,updated_on:desc")
            parameter("limit", limit)
            parameter("offset", offset)
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        response.body<RedmineIssuesResponse>()
    }

    suspend fun workIssue(issueId: Int): Result<RedmineIssueDto> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.get("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            parameter("include", "children,allowed_statuses")
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        response.body<RedmineSingleIssueResponse>().issue
    }

    suspend fun updateWorkIssue(issueId: Int, subject: String, description: String): Result<Unit> =
        patchWorkIssue(issueId, buildJsonObject {
            put("subject", subject.trim())
            put("description", description)
        })

    private suspend fun patchWorkIssue(issueId: Int, patch: JsonObject): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.put("$baseUrl/issues/$issueId.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("issue", patch) })
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        fetchIssueDetail(issueId, cacheIfMissing = false)
        Unit
    }

    suspend fun attachWorkFile(issueId: Int, name: String, mimeType: String, bytes: ByteArray): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.post("$baseUrl/uploads.json") {
            header("X-Redmine-API-Key", apiKey)
            parameter("filename", name)
            contentType(ContentType.Application.OctetStream)
            setBody(bytes)
        }
        check(response.status.isSuccess()) { "Envio do arquivo: Redmine HTTP ${response.status.value}" }
        val token = response.body<RedmineUploadResponse>().upload.token
        patchWorkIssue(issueId, buildJsonObject {
            put("uploads", buildJsonArray {
                add(buildJsonObject {
                    put("token", token)
                    put("filename", name)
                    put("content_type", mimeType)
                })
            })
        }).getOrThrow()
    }

    suspend fun transferWorkIssue(issueId: Int, versionId: Int, parentId: Int?, copy: Boolean): Result<RedmineTransferResult> = runCatching {
        val source = workIssue(issueId).getOrThrow()
        val versions = projectVersions(source.project.id).getOrThrow()
        require(versionId != source.fixedVersion?.id) { "Escolha uma sprint diferente da atual." }
        require(versions.any { it.id == versionId && it.status == "open" }) { "Escolha uma sprint aberta do projeto." }
        if (parentId != null) {
            require(parentId != issueId) { "Uma tarefa não pode ser seu próprio agrupador." }
            val parent = workIssue(parentId).getOrThrow()
            require(parent.project.id == source.project.id && parent.fixedVersion?.id == versionId) {
                "O agrupador precisa pertencer ao projeto e à sprint de destino."
            }
        }
        if (!copy) {
            patchWorkIssue(issueId, buildJsonObject {
                put("fixed_version_id", versionId)
                put("parent_issue_id", parentId?.let(::JsonPrimitive) ?: JsonNull)
            }).getOrThrow()
            return@runCatching RedmineTransferResult(issueId)
        }

        val (baseUrl, apiKey) = requireCredentials()
        val clone = buildJsonObject {
            put("project_id", source.project.id)
            put("subject", source.subject)
            put("description", source.description.orEmpty())
            put("fixed_version_id", versionId)
            parentId?.let { put("parent_issue_id", it) }
            source.tracker?.let { put("tracker_id", it.id) }
            source.assignedTo?.let { put("assigned_to_id", it.id) }
            source.category?.let { put("category_id", it.id) }
            source.estimatedHours?.let { put("estimated_hours", it) }
            source.startDate?.let { put("start_date", it) }
            source.dueDate?.let { put("due_date", it) }
            put("status_id", source.status.id)
            put("priority_id", source.priority.id)
            put("done_ratio", source.doneRatio)
            val fields = source.customFields.filter { it.id != null }
            if (fields.isNotEmpty()) put("custom_fields", buildJsonArray {
                fields.forEach { field ->
                    add(buildJsonObject {
                        put("id", checkNotNull(field.id))
                        put("value", field.value ?: JsonPrimitive(""))
                    })
                }
            })
        }
        val response = httpClient.post("$baseUrl/issues.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("issue", clone) })
        }
        check(response.status.isSuccess()) { "Redmine HTTP ${response.status.value}" }
        val createdId = response.body<RedmineSingleIssueResponse>().issue.id
        val relation = linkIssues(issueId, createdId)
        val warning = if (relation.isFailure) "Cópia #$createdId criada. O Redmine não confirmou a relação com #$issueId." else null
        RedmineTransferResult(createdId, warning)
    }

    suspend fun autoMoveToInProgressIfNew(issueId: Int): Result<Boolean> = runCatching {
        val entity = redmineDao.getById(issueId) ?: return@runCatching false
        val isNew = entity.statusName.contains("novo", ignoreCase = true) ||
            entity.statusName.contains("new", ignoreCase = true)
        if (!isNew) return@runCatching false
        val statuses = fetchStatuses().getOrThrow()
        val inProgress = statuses.firstOrNull {
            it.second.contains("andamento", ignoreCase = true) ||
                it.second.contains("progress", ignoreCase = true)
        } ?: return@runCatching false
        updateIssueStatus(issueId, inProgress.first, inProgress.second, null).getOrThrow()
        true
    }

    suspend fun markIssueRead(issueId: Int) {
        redmineDao.markRead(issueId)
    }

    suspend fun linkIssues(issueId: Int, relatedId: Int): Result<Unit> = runCatching {
        require(issueId > 0 && relatedId > 0 && issueId != relatedId) { "Informe duas tarefas diferentes" }
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.post("$baseUrl/issues/$issueId/relations.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("relation", buildJsonObject {
                    put("issue_to_id", relatedId)
                    put("relation_type", "relates")
                })
            })
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        Unit
    }

    suspend fun logTimeEntry(
        issueId: Int,
        hours: Double,
        comments: String,
        activityId: Int? = null,
        spentOn: LocalDate = LocalDate.now(),
    ): Result<Unit> = runCatching {
        val (baseUrl, apiKey) = requireCredentials()
        val response = httpClient.post("$baseUrl/time_entries.json") {
            header("X-Redmine-API-Key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(
                RedmineTimeEntryBody(
                    RedmineTimeEntryPatch(
                        issueId = issueId,
                        hours = hours,
                        comments = comments.ifBlank { null },
                        activityId = activityId,
                        spentOn = spentOn.toString(),
                    ),
                ),
            )
        }
        if (!response.status.isSuccess()) error("Redmine HTTP ${response.status.value}")
        redmineDao.addSpentHours(issueId, hours, System.currentTimeMillis())
        if (spentOn == LocalDate.now()) {
            preferencesDataStore.addRedmineLoggedHours(hours)
        }
        lastHoursMs = 0L
        runCatching { refreshLoggedHours(baseUrl, apiKey, LocalDate.now()) }
    }

    private companion object {
        const val DISCOVERY_TTL_MS = 10 * 60_000L
        const val SLOW_TTL_MS = 60_000L
    }

    private suspend fun requireCredentials(): Pair<String, String> {
        val baseUrl = credentials.getSecret(CredentialKeys.REDMINE_BASE_URL)?.trimEnd('/')
            ?: error("URL do Redmine não configurada")
        val apiKey = credentials.getSecret(CredentialKeys.REDMINE_API_KEY)
            ?: error("API Key do Redmine não configurada")
        return baseUrl to apiKey
    }
}
