package com.personalcontrol.center.integrations.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.personalcontrol.center.core.database.CalendarDao
import com.personalcontrol.center.core.database.CalendarEventEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

object MeetingLinkExtractor {
    private val meetingRegex = Regex(
        pattern = """https?://(?:meet\.google\.com|teams\.microsoft\.com|[\w.-]*zoom\.us)/\S+""",
        option = RegexOption.IGNORE_CASE,
    )

    fun extract(description: String?, location: String?): String? {
        val sources = listOfNotNull(location, description)
        for (source in sources) {
            val match = meetingRegex.find(source)?.value?.trimEnd('.', ',', ';', ')', '>')
            if (!match.isNullOrBlank()) return match
        }
        return null
    }
}

/**
 * Reads calendars and upcoming events directly from Android's native CalendarContract
 * provider — 100% free, offline-friendly, and automatically reflects the user's
 * Google Calendar synced on the device without needing Google Cloud or API keys.
 */
@Singleton
class LocalCalendarProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val calendarDao: CalendarDao,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun fetchLocalCalendars(): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasPermission()) error("Permissão READ_CALENDAR não concedida")
            val projection = arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.VISIBLE,
            )
            val result = mutableListOf<Pair<String, String>>()
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val displayName = cursor.getString(1) ?: "Agenda"
                    val account = cursor.getString(2).orEmpty()
                    val label = if (account.isNotBlank() && !displayName.contains("@")) {
                        "$displayName (${account.substringBefore("@")})"
                    } else {
                        displayName
                    }
                    result.add("local_$id" to label)
                }
            }
            result
        }
    }

    suspend fun syncUpcomingEvents(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasPermission()) error("Permissão READ_CALENDAR não concedida")
            val now = System.currentTimeMillis()
            val windowStart = now - 3L * 86_400_000L
            val windowEnd = now + 30L * 86_400_000L

            val selectedLocalIds = preferencesDataStore.preferences.first()
                .selectedCalendarIds
                .filter { it.startsWith("local_") }
                .mapNotNull { it.removePrefix("local_").toLongOrNull() }
                .toSet()

            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, windowStart)
            ContentUris.appendId(builder, windowEnd)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.DESCRIPTION,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
            )

            val entities = mutableListOf<CalendarEventEntity>()
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    val calendarId = cursor.getLong(1)
                    if (selectedLocalIds.isNotEmpty() && calendarId !in selectedLocalIds) continue

                    val calendarName = cursor.getString(2) ?: "Agenda"
                    val title = cursor.getString(3)?.takeIf(String::isNotBlank) ?: "Sem título"
                    val description = cursor.getString(4)
                    val location = cursor.getString(5)
                    val beginMs = cursor.getLong(6)
                    val endMs = cursor.getLong(7).coerceAtLeast(beginMs)
                    val isAllDay = cursor.getInt(8) == 1
                    val meetingLink = MeetingLinkExtractor.extract(description, location)

                    entities.add(
                        CalendarEventEntity(
                            id = "local_${calendarId}_${eventId}_$beginMs",
                            calendarId = "local_$calendarId",
                            calendarName = calendarName,
                            title = title,
                            description = description,
                            location = location,
                            meetingLink = meetingLink,
                            attendeesCount = 0,
                            startTimeMs = beginMs,
                            endTimeMs = endMs,
                            isAllDay = isAllDay,
                            isImportant = !meetingLink.isNullOrBlank(),
                            updatedAt = now,
                        ),
                    )
                    if (entities.size >= 120) break
                }
            }
            calendarDao.upsertEvents(entities)
            calendarDao.pruneExpired(now - 3L * 86_400_000L)
        }
    }
}
