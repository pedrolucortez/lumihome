package com.personalcontrol.center.integrations.calendar

import com.personalcontrol.center.core.database.CalendarDao
import com.personalcontrol.center.core.database.CalendarEventEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.security.PendingOAuthSession
import com.personalcontrol.center.core.security.PkceHelper
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.encodeURLQueryComponent
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GoogleTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
private data class CalendarListResponse(val items: List<CalendarListEntryDto> = emptyList())

@Serializable
private data class CalendarListEntryDto(val id: String, val summary: String, val primary: Boolean = false)

@Serializable
private data class EventsResponse(val items: List<GoogleEventDto> = emptyList(), val nextPageToken: String? = null)

@Serializable
private data class GoogleEventDate(val dateTime: String? = null, val date: String? = null)

@Serializable
private data class GoogleAttendee(val email: String? = null)

@Serializable
private data class GoogleEventDto(
    val id: String,
    val summary: String? = null,
    val description: String? = null,
    val location: String? = null,
    val hangoutLink: String? = null,
    val start: GoogleEventDate? = null,
    val end: GoogleEventDate? = null,
    val attendees: List<GoogleAttendee> = emptyList(),
)

@Singleton
class GoogleCalendarApiClient @Inject constructor(
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val oauthManager: OAuthCallbackManager,
    private val calendarDao: CalendarDao,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    suspend fun isConfigured(): Boolean = credentials.hasSecret(CredentialKeys.GOOGLE_ACCESS_TOKEN)

    suspend fun buildAuthorizeUrl(clientId: String): String {
        val cleanId = clientId.trim()
        credentials.putSecret(CredentialKeys.GOOGLE_CLIENT_ID, cleanId)
        val pkce = PkceHelper.generate()
        oauthManager.registerSession(
            state = pkce.state,
            session = PendingOAuthSession(
                provider = "google",
                clientId = cleanId,
                codeVerifier = pkce.codeVerifier,
                redirectUri = OAuthCallbackManager.GOOGLE_REDIRECT_URI,
            ),
        )
        val scopes = "https://www.googleapis.com/auth/calendar.readonly https://www.googleapis.com/auth/calendar.calendarlist.readonly"
        return "https://accounts.google.com/o/oauth2/v2/auth" +
            "?client_id=${cleanId.encodeURLQueryComponent()}" +
            "&response_type=code" +
            "&redirect_uri=${OAuthCallbackManager.GOOGLE_REDIRECT_URI.encodeURLQueryComponent()}" +
            "&code_challenge_method=S256" +
            "&code_challenge=${pkce.codeChallenge.encodeURLQueryComponent()}" +
            "&state=${pkce.state.encodeURLQueryComponent()}" +
            "&access_type=offline" +
            "&prompt=consent" +
            "&scope=${scopes.encodeURLQueryComponent()}"
    }

    suspend fun exchangeCode(code: String, session: PendingOAuthSession): Result<Unit> = runCatching {
        val response = httpClient.submitForm(
            url = "https://oauth2.googleapis.com/token",
            formParameters = Parameters.build {
                append("grant_type", "authorization_code")
                append("code", code)
                append("redirect_uri", session.redirectUri)
                append("client_id", session.clientId)
                append("code_verifier", session.codeVerifier)
            },
        )
        if (!response.status.isSuccess()) {
            error("Google OAuth HTTP ${response.status.value}: ${response.bodyAsText().take(120)}")
        }
        val token = response.body<GoogleTokenResponse>()
        credentials.putSecret(CredentialKeys.GOOGLE_ACCESS_TOKEN, token.accessToken)
        token.refreshToken?.let { credentials.putSecret(CredentialKeys.GOOGLE_REFRESH_TOKEN, it) }
    }

    private suspend fun refreshAccessToken(): Boolean {
        val clientId = credentials.getSecret(CredentialKeys.GOOGLE_CLIENT_ID) ?: return false
        val refreshToken = credentials.getSecret(CredentialKeys.GOOGLE_REFRESH_TOKEN) ?: return false
        val response = runCatching {
            httpClient.submitForm(
                url = "https://oauth2.googleapis.com/token",
                formParameters = Parameters.build {
                    append("grant_type", "refresh_token")
                    append("refresh_token", refreshToken)
                    append("client_id", clientId)
                },
            )
        }.getOrNull() ?: return false
        if (!response.status.isSuccess()) return false
        val token = runCatching { response.body<GoogleTokenResponse>() }.getOrNull() ?: return false
        credentials.putSecret(CredentialKeys.GOOGLE_ACCESS_TOKEN, token.accessToken)
        return true
    }

    suspend fun fetchCalendarList(): Result<List<Pair<String, String>>> = runCatching {
        val response = calendarGet("https://www.googleapis.com/calendar/v3/users/me/calendarList")
        response.body<CalendarListResponse>().items.map { it.id to it.summary }
    }

    suspend fun testConnection(): Result<String> = fetchCalendarList().map { list ->
        "Conectado • ${list.size} calendário(s) disponível(is)"
    }

    suspend fun syncUpcomingEvents(): Result<Unit> = runCatching {
        val selected = preferencesDataStore.preferences.first().selectedCalendarIds
            .filterNot { it.startsWith("local_") }
        val targetCalendars = selected.ifEmpty { listOf("primary") }
        val now = Instant.now()
        val timeMin = now.minusSeconds(3 * 86_400L).toString()
        val timeMax = now.plusSeconds(30 * 86_400L).toString()
        val collected = mutableListOf<CalendarEventEntity>()

        for (calId in targetCalendars) {
            val encodedId = calId.encodeURLQueryComponent()
            var pageToken: String? = null
            do {
                val response = calendarGet("https://www.googleapis.com/calendar/v3/calendars/$encodedId/events") {
                    parameter("singleEvents", "true")
                    parameter("orderBy", "startTime")
                    parameter("timeMin", timeMin)
                    parameter("timeMax", timeMax)
                    parameter("maxResults", 100)
                    pageToken?.let { parameter("pageToken", it) }
                }
                val page = response.body<EventsResponse>()
                pageToken = page.nextPageToken
                for (event in page.items) {
                    val startMs = parseGoogleDate(event.start) ?: continue
                    val endMs = parseGoogleDate(event.end) ?: (startMs + 3_600_000L)
                    collected.add(
                        CalendarEventEntity(
                            id = "${calId}_${event.id}",
                            calendarId = calId,
                            calendarName = if (calId == "primary") "Principal" else calId.substringBefore("@"),
                            title = event.summary ?: "Sem título",
                            description = event.description,
                            location = event.location,
                            meetingLink = event.hangoutLink,
                            attendeesCount = event.attendees.size,
                            startTimeMs = startMs,
                            endTimeMs = endMs,
                            isAllDay = event.start?.date != null && event.start.dateTime == null,
                            isImportant = event.attendees.size >= 4 || !event.hangoutLink.isNullOrBlank(),
                            updatedAt = now.toEpochMilli(),
                        ),
                    )
                }
            } while (!pageToken.isNullOrBlank())
        }
        calendarDao.replaceEventCache(collected)
    }

    private suspend fun calendarGet(url: String, configure: HttpRequestBuilder.() -> Unit = {}): HttpResponse {
        suspend fun request(token: String) = httpClient.get(url) {
            header(HttpHeaders.Authorization, "Bearer $token")
            configure()
        }
        var response = request(validToken())
        if (response.status == HttpStatusCode.Unauthorized) {
            check(refreshAccessToken()) { "Sessão do Google Agenda expirada. Conecte sua conta novamente." }
            response = request(validToken())
        }
        check(response.status.isSuccess()) { "Google Calendar HTTP ${response.status.value}" }
        return response
    }

    private suspend fun validToken(): String =
        credentials.getSecret(CredentialKeys.GOOGLE_ACCESS_TOKEN)
            ?: error("Google Calendar não autenticado")

    private fun parseGoogleDate(date: GoogleEventDate?): Long? {
        if (date == null) return null
        date.dateTime?.let { dt ->
            return runCatching { Instant.parse(dt).toEpochMilli() }.getOrNull()
        }
        date.date?.let { d ->
            return runCatching {
                LocalDate.parse(d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
        }
        return null
    }
}
