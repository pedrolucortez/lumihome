package com.personalcontrol.center.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.common.TonePreset
import com.personalcontrol.center.core.security.BackupPrefEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences",
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val preferences: Flow<UserPreferences> = context.userPrefsDataStore.data.map { prefs ->
        val visibleNames = prefs[Keys.VISIBLE_WIDGETS]
        val visibleSet = if (visibleNames == null) {
            ServiceType.entries.toSet()
        } else {
            visibleNames.mapNotNull { name ->
                ServiceType.entries.firstOrNull { it.name == name }
            }.toSet()
        }

        val intervals = UserPreferences.DEFAULT_SYNC_INTERVALS.mapValues { (service, defaultValue) ->
            val saved = prefs[Keys.syncIntervalKey(service)]
            if (service == ServiceType.REDMINE && saved == 180) defaultValue else saved ?: defaultValue
        }

        UserPreferences(
            themeStyle = prefs[Keys.APP_THEME_STYLE]
                ?.let { saved -> AppThemeStyle.entries.firstOrNull { it.name == saved } }
                ?: AppThemeStyle.INDUSTRIAL_OLED,
            mesaWallpaper = prefs[Keys.MESA_WALLPAPER]?.let { saved -> MesaWallpaper.entries.firstOrNull { it.name == saved } } ?: MesaWallpaper.ORIGINAL,
            mesaAccent = prefs[Keys.MESA_ACCENT]?.let { saved -> MesaAccent.entries.firstOrNull { it.name == saved } } ?: MesaAccent.GREEN,
            idleTimeout = prefs[Keys.IDLE_TIMEOUT]
                ?.let { saved -> IdleTimeout.entries.firstOrNull { it.name == saved } }
                ?: IdleTimeout.ONE_HOUR,
            restRandomEnabled = prefs[Keys.REST_RANDOM_ENABLED] ?: false,
            restChangeInterval = prefs[Keys.REST_CHANGE_INTERVAL]
                ?.let { saved -> RestChangeInterval.entries.firstOrNull { it.name == saved } }
                ?: RestChangeInterval.FIVE_MINUTES,
            restRandomBackgrounds = prefs[Keys.REST_RANDOM_BACKGROUNDS]
                ?.mapNotNull { name -> RestBackground.entries.firstOrNull { it.name == name } }
                ?.toSet()?.takeIf { it.isNotEmpty() } ?: RestBackground.entries.toSet(),
            restDisplayMode = prefs[Keys.REST_DISPLAY_MODE]
                ?.let { saved -> RestDisplayMode.entries.firstOrNull { it.name == saved } }
                ?: RestDisplayMode.BACKGROUND,
            restClockStyle = prefs[Keys.REST_CLOCK_STYLE]
                ?.let { saved -> RestClockStyle.entries.firstOrNull { it.name == saved } }
                ?: RestClockStyle.DIGITAL,
            restAnalogClockColor = prefs[Keys.REST_ANALOG_CLOCK_COLOR]
                ?.let { saved -> RestAnalogClockColor.entries.firstOrNull { it.name == saved } }
                ?: RestAnalogClockColor.AZUL,
            restClockFont = prefs[Keys.REST_CLOCK_FONT]
                ?.let { saved -> RestClockFont.entries.firstOrNull { it.name == saved } }
                ?: RestClockFont.FREDOKA,
            restClockScale = prefs[Keys.REST_CLOCK_SCALE]
                ?.let { saved -> RestClockScale.entries.firstOrNull { it.name == saved } }
                ?: RestClockScale.NORMAL,
            restClockWeight = prefs[Keys.REST_CLOCK_WEIGHT]
                ?.let { saved -> RestClockWeight.entries.firstOrNull { it.name == saved } }
                ?: RestClockWeight.BOLD,
            restMusicLyricsEnabled = prefs[Keys.REST_MUSIC_LYRICS_ENABLED] ?: true,
            restTimeSize = prefs[Keys.REST_TIME_SIZE]
                ?.let { saved -> RestTimeSize.entries.firstOrNull { it.name == saved } }
                ?: RestTimeSize.LARGE,
            restBackground = prefs[Keys.REST_BACKGROUND]
                ?.let { saved -> RestBackground.entries.firstOrNull { it.name == saved } }
                ?: RestBackground.DESK,
            standByModeEnabled = prefs[Keys.STANDBY_MODE] ?: true,
            ecoModeEnabled = prefs[Keys.ECO_MODE] ?: false,
            darkModeEnabled = prefs[Keys.DARK_MODE] ?: true,
            brightnessMode = prefs[Keys.BRIGHTNESS_MODE]
                ?.let { saved -> BrightnessMode.entries.firstOrNull { it.name == saved } }
                ?: BrightnessMode.AUTO,
            manualBrightness = prefs[Keys.MANUAL_BRIGHTNESS] ?: 0.72f,
            nightBrightness = prefs[Keys.NIGHT_BRIGHTNESS] ?: 0.18f,
            autoNightDimEnabled = prefs[Keys.AUTO_NIGHT_DIM] ?: false,
            nightStartHour = (prefs[Keys.NIGHT_START_HOUR] ?: 22).coerceIn(0, 23),
            nightEndHour = (prefs[Keys.NIGHT_END_HOUR] ?: 7).coerceIn(0, 23),
            oledBurnInProtection = prefs[Keys.OLED_PROTECTION] ?: true,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            lockLandscapeInStandBy = prefs[Keys.LOCK_LANDSCAPE] ?: true,
            uiScale = prefs[Keys.UI_SCALE]
                ?.let { saved -> UiScale.entries.firstOrNull { it.name == saved } }
                ?: UiScale.STANDARD,
            allowMobileDataSync = prefs[Keys.ALLOW_MOBILE_DATA] ?: true,
            codexDailyLimitMinutes = prefs[Keys.CODEX_DAILY_LIMIT_MIN] ?: 300,
            codexWeeklyLimitMinutes = prefs[Keys.CODEX_WEEKLY_LIMIT_MIN] ?: 2100,
            codexDailyTokenGoal = prefs[Keys.CODEX_DAILY_TOKEN_GOAL] ?: 500_000L,
            codexWeeklyTokenGoal = prefs[Keys.CODEX_WEEKLY_TOKEN_GOAL] ?: 3_000_000L,
            visibleWidgets = visibleSet,
            selectedCalendarIds = prefs[Keys.SELECTED_CALENDAR_IDS] ?: emptySet(),
            selectedTodoListId = prefs[Keys.SELECTED_TODO_LIST_ID],
            redmineSelectedVersionId = prefs[Keys.REDMINE_SELECTED_VERSION_ID],
            redmineOnlyMyIssues = prefs[Keys.REDMINE_ONLY_MY_ISSUES] ?: true,
            redmineActiveSprintName = prefs[Keys.REDMINE_ACTIVE_SPRINT_NAME],
            redmineActiveSprintDueDate = prefs[Keys.REDMINE_ACTIVE_SPRINT_DUE_DATE],
            redmineSprintClosedCount = prefs[Keys.REDMINE_SPRINT_CLOSED_COUNT] ?: 0,
            redmineLoggedTodayHours = prefs[Keys.REDMINE_LOGGED_TODAY_HOURS] ?: 0.0,
            redmineLoggedWeekHours = prefs[Keys.REDMINE_LOGGED_WEEK_HOURS] ?: 0.0,
            redmineDailyHoursGoal = prefs[Keys.REDMINE_DAILY_HOURS_GOAL] ?: 8.4,
            museModel = prefs[Keys.MUSE_MODEL] ?: "muse-spark-1.3",
            dotModel = prefs[Keys.DOT_MODEL] ?: "gpt-4o-mini",
            syncIntervalsSeconds = intervals,
            scratchpadText = prefs[Keys.SCRATCHPAD_TEXT].orEmpty(),
            autoWorkNightModeEnabled = prefs[Keys.AUTO_WORK_NIGHT] ?: true,
            endOfDayHour = prefs[Keys.END_OF_DAY_HOUR] ?: 17,
            endOfDayMinute = prefs[Keys.END_OF_DAY_MINUTE] ?: 45,
            endOfDayDismissedDate = prefs[Keys.END_OF_DAY_DISMISSED],
            soundTones = SoundEvent.entries.mapNotNull { event ->
                val saved = prefs[Keys.soundToneKey(event)] ?: return@mapNotNull null
                TonePreset.entries.firstOrNull { it.name == saved }?.let { event to it }
            }.toMap(),
            redmineTimerIssueId = prefs[Keys.REDMINE_TIMER_ISSUE_ID],
            redmineTimerSubject = prefs[Keys.REDMINE_TIMER_SUBJECT],
            redmineTimerStartedMs = prefs[Keys.REDMINE_TIMER_STARTED_MS],
        )
    }

    suspend fun setThemeStyle(style: AppThemeStyle) = context.userPrefsDataStore.edit {
        it[Keys.APP_THEME_STYLE] = style.name
    }

    suspend fun setMesaWallpaper(wallpaper: MesaWallpaper) = context.userPrefsDataStore.edit {
        it[Keys.MESA_WALLPAPER] = wallpaper.name
    }

    suspend fun setMesaAccent(accent: MesaAccent) = context.userPrefsDataStore.edit {
        it[Keys.MESA_ACCENT] = accent.name
    }

    suspend fun setIdleTimeout(timeout: IdleTimeout) = context.userPrefsDataStore.edit {
        it[Keys.IDLE_TIMEOUT] = timeout.name
    }

    suspend fun setRestDisplayMode(mode: RestDisplayMode) = context.userPrefsDataStore.edit {
        it[Keys.REST_DISPLAY_MODE] = mode.name
    }

    suspend fun setRestClockStyle(style: RestClockStyle) = context.userPrefsDataStore.edit {
        it[Keys.REST_CLOCK_STYLE] = style.name
    }

    suspend fun setRestAnalogClockColor(color: RestAnalogClockColor) = context.userPrefsDataStore.edit {
        it[Keys.REST_ANALOG_CLOCK_COLOR] = color.name
    }

    suspend fun setRestClockFont(font: RestClockFont) = context.userPrefsDataStore.edit {
        it[Keys.REST_CLOCK_FONT] = font.name
    }

    suspend fun setRestClockScale(scale: RestClockScale) = context.userPrefsDataStore.edit {
        it[Keys.REST_CLOCK_SCALE] = scale.name
    }

    suspend fun setRestClockWeight(weight: RestClockWeight) = context.userPrefsDataStore.edit {
        it[Keys.REST_CLOCK_WEIGHT] = weight.name
    }

    suspend fun setRestMusicLyricsEnabled(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.REST_MUSIC_LYRICS_ENABLED] = enabled
    }

    suspend fun setRestTimeSize(size: RestTimeSize) = context.userPrefsDataStore.edit {
        it[Keys.REST_TIME_SIZE] = size.name
    }

    suspend fun setRestRandomEnabled(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.REST_RANDOM_ENABLED] = enabled
    }

    suspend fun setRestChangeInterval(interval: RestChangeInterval) = context.userPrefsDataStore.edit {
        it[Keys.REST_CHANGE_INTERVAL] = interval.name
    }

    suspend fun setRestRandomBackgrounds(backgrounds: Set<RestBackground>) = context.userPrefsDataStore.edit {
        if (backgrounds.isNotEmpty()) it[Keys.REST_RANDOM_BACKGROUNDS] = backgrounds.map { bg -> bg.name }.toSet()
    }

    suspend fun setRestBackground(background: RestBackground) = context.userPrefsDataStore.edit {
        it[Keys.REST_BACKGROUND] = background.name
    }

    suspend fun setStandByMode(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.STANDBY_MODE] = enabled
        if (enabled) it[Keys.ECO_MODE] = false
    }

    suspend fun setEcoMode(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.ECO_MODE] = enabled
        if (enabled) it[Keys.STANDBY_MODE] = false
    }

    suspend fun setBrightnessMode(mode: BrightnessMode) = context.userPrefsDataStore.edit {
        it[Keys.BRIGHTNESS_MODE] = mode.name
    }

    suspend fun setManualBrightness(value: Float) = context.userPrefsDataStore.edit {
        it[Keys.MANUAL_BRIGHTNESS] = value.coerceIn(0.05f, 1.0f)
    }

    /** Atomically switches to manual mode and persists brightness in a single DataStore transaction. */
    suspend fun setManualBrightnessWithMode(value: Float) = context.userPrefsDataStore.edit {
        it[Keys.BRIGHTNESS_MODE] = BrightnessMode.MANUAL.name
        it[Keys.MANUAL_BRIGHTNESS] = value.coerceIn(0.05f, 1.0f)
    }

    suspend fun setNightBrightness(value: Float) = context.userPrefsDataStore.edit {
        it[Keys.NIGHT_BRIGHTNESS] = value.coerceIn(0.03f, 1.0f)
    }

    suspend fun setNightStartHour(hour: Int) = context.userPrefsDataStore.edit {
        it[Keys.NIGHT_START_HOUR] = hour.coerceIn(0, 23)
    }

    suspend fun setNightEndHour(hour: Int) = context.userPrefsDataStore.edit {
        it[Keys.NIGHT_END_HOUR] = hour.coerceIn(0, 23)
    }

    suspend fun setOledProtection(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.OLED_PROTECTION] = enabled
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.ANIMATIONS_ENABLED] = enabled
    }

    suspend fun setLockLandscape(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.LOCK_LANDSCAPE] = enabled
    }

    suspend fun setUiScale(scale: UiScale) = context.userPrefsDataStore.edit {
        it[Keys.UI_SCALE] = scale.name
    }

    suspend fun setWidgetVisible(service: ServiceType, visible: Boolean) =
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.VISIBLE_WIDGETS]
                ?.toMutableSet()
                ?: ServiceType.entries.map(ServiceType::name).toMutableSet()
            if (visible) current.add(service.name) else current.remove(service.name)
            prefs[Keys.VISIBLE_WIDGETS] = current
        }

    suspend fun setCodexLimits(dailyMinutes: Int, weeklyMinutes: Int) =
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.CODEX_DAILY_LIMIT_MIN] = dailyMinutes.coerceAtLeast(30)
            prefs[Keys.CODEX_WEEKLY_LIMIT_MIN] = weeklyMinutes.coerceAtLeast(60)
        }

    suspend fun setAllowMobileDataSync(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.ALLOW_MOBILE_DATA] = enabled
    }

    suspend fun toggleSelectedCalendarId(id: String) = context.userPrefsDataStore.edit {
        val selected = it[Keys.SELECTED_CALENDAR_IDS].orEmpty()
        it[Keys.SELECTED_CALENDAR_IDS] = if (id in selected) selected - id else selected + id
    }

    suspend fun setSelectedTodoListId(listId: String?) = context.userPrefsDataStore.edit {
        if (listId.isNullOrBlank()) {
            it.remove(Keys.SELECTED_TODO_LIST_ID)
        } else {
            it[Keys.SELECTED_TODO_LIST_ID] = listId
        }
    }

    suspend fun setRedmineSelectedVersionId(versionId: Int?) = context.userPrefsDataStore.edit {
        if (versionId == null) {
            it.remove(Keys.REDMINE_SELECTED_VERSION_ID)
        } else {
            it[Keys.REDMINE_SELECTED_VERSION_ID] = versionId
        }
    }

    suspend fun setRedmineOnlyMyIssues(onlyMine: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.REDMINE_ONLY_MY_ISSUES] = onlyMine
    }

    suspend fun setRedmineActiveSprintMeta(name: String?, dueDate: String?, closedCount: Int) =
        context.userPrefsDataStore.edit { prefs ->
            if (name.isNullOrBlank()) {
                prefs.remove(Keys.REDMINE_ACTIVE_SPRINT_NAME)
            } else {
                prefs[Keys.REDMINE_ACTIVE_SPRINT_NAME] = name
            }
            if (dueDate.isNullOrBlank()) {
                prefs.remove(Keys.REDMINE_ACTIVE_SPRINT_DUE_DATE)
            } else {
                prefs[Keys.REDMINE_ACTIVE_SPRINT_DUE_DATE] = dueDate
            }
            prefs[Keys.REDMINE_SPRINT_CLOSED_COUNT] = closedCount.coerceAtLeast(0)
        }

    suspend fun setRedmineLoggedHours(todayHours: Double, weekHours: Double) =
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.REDMINE_LOGGED_TODAY_HOURS] = todayHours.coerceAtLeast(0.0)
            prefs[Keys.REDMINE_LOGGED_WEEK_HOURS] = weekHours.coerceAtLeast(0.0)
        }

    suspend fun addRedmineLoggedHours(hoursDelta: Double) =
        context.userPrefsDataStore.edit { prefs ->
            val today = (prefs[Keys.REDMINE_LOGGED_TODAY_HOURS] ?: 0.0) + hoursDelta
            val week = (prefs[Keys.REDMINE_LOGGED_WEEK_HOURS] ?: 0.0) + hoursDelta
            prefs[Keys.REDMINE_LOGGED_TODAY_HOURS] = today.coerceAtLeast(0.0)
            prefs[Keys.REDMINE_LOGGED_WEEK_HOURS] = week.coerceAtLeast(0.0)
        }

    suspend fun setMuseModel(model: String) = context.userPrefsDataStore.edit {
        it[Keys.MUSE_MODEL] = model.trim().ifBlank { "muse-spark-1.3" }
    }

    suspend fun setDotModel(model: String) = context.userPrefsDataStore.edit {
        it[Keys.DOT_MODEL] = model.trim().ifBlank { "gpt-4o-mini" }
    }

    suspend fun setAutoNightDim(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.AUTO_NIGHT_DIM] = enabled
    }

    suspend fun setSyncInterval(service: ServiceType, seconds: Int) =
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.syncIntervalKey(service)] = seconds.coerceAtLeast(0)
        }

    suspend fun setScratchpadText(text: String) = context.userPrefsDataStore.edit {
        it[Keys.SCRATCHPAD_TEXT] = text.take(4_000)
    }

    suspend fun setAutoWorkNightMode(enabled: Boolean) = context.userPrefsDataStore.edit {
        it[Keys.AUTO_WORK_NIGHT] = enabled
    }

    suspend fun setEndOfDayTime(hour: Int, minute: Int) = context.userPrefsDataStore.edit {
        it[Keys.END_OF_DAY_HOUR] = hour.coerceIn(0, 23)
        it[Keys.END_OF_DAY_MINUTE] = minute.coerceIn(0, 59)
    }

    suspend fun setEndOfDayDismissedDate(isoDate: String) = context.userPrefsDataStore.edit {
        it[Keys.END_OF_DAY_DISMISSED] = isoDate
    }

    suspend fun setSoundTone(event: SoundEvent, tone: TonePreset) = context.userPrefsDataStore.edit {
        it[Keys.soundToneKey(event)] = tone.name
    }

    suspend fun setRedmineTimer(issueId: Int, subject: String, startedMs: Long) =
        context.userPrefsDataStore.edit {
            it[Keys.REDMINE_TIMER_ISSUE_ID] = issueId
            it[Keys.REDMINE_TIMER_SUBJECT] = subject.take(200)
            it[Keys.REDMINE_TIMER_STARTED_MS] = startedMs
        }

    suspend fun clearRedmineTimer() = context.userPrefsDataStore.edit {
        it.remove(Keys.REDMINE_TIMER_ISSUE_ID)
        it.remove(Keys.REDMINE_TIMER_SUBJECT)
        it.remove(Keys.REDMINE_TIMER_STARTED_MS)
    }

    suspend fun exportRawPreferences(): List<BackupPrefEntry> {
        val raw = context.userPrefsDataStore.data.first().asMap()
        return raw.mapNotNull { (key, value) ->
            when (value) {
                is Boolean -> BackupPrefEntry(key.name, "bool", value.toString())
                is Int -> BackupPrefEntry(key.name, "int", value.toString())
                is Long -> BackupPrefEntry(key.name, "long", value.toString())
                is Float -> BackupPrefEntry(key.name, "float", value.toString())
                is Double -> BackupPrefEntry(key.name, "double", value.toString())
                is String -> BackupPrefEntry(key.name, "string", value)
                is Set<*> -> BackupPrefEntry(key.name, "string_set", stringSet = value.filterIsInstance<String>())
                else -> null
            }
        }
    }

    suspend fun importRawPreferences(entries: List<BackupPrefEntry>) {
        if (entries.isEmpty()) return
        context.userPrefsDataStore.edit { prefs ->
            entries.forEach { entry ->
                when (entry.type) {
                    "bool" -> entry.value?.toBooleanStrictOrNull()?.let { prefs[booleanPreferencesKey(entry.key)] = it }
                    "int" -> entry.value?.toIntOrNull()?.let { prefs[intPreferencesKey(entry.key)] = it }
                    "long" -> entry.value?.toLongOrNull()?.let { prefs[longPreferencesKey(entry.key)] = it }
                    "float" -> entry.value?.toFloatOrNull()?.let { prefs[floatPreferencesKey(entry.key)] = it }
                    "double" -> entry.value?.toDoubleOrNull()?.let { prefs[doublePreferencesKey(entry.key)] = it }
                    "string" -> entry.value?.let { prefs[stringPreferencesKey(entry.key)] = it }
                    "string_set" -> entry.stringSet?.let { prefs[stringSetPreferencesKey(entry.key)] = it.toSet() }
                }
            }
        }
    }

    private object Keys {
        val REDMINE_TIMER_ISSUE_ID = intPreferencesKey("redmine_timer_issue_id")
        val REDMINE_TIMER_SUBJECT = stringPreferencesKey("redmine_timer_subject")
        val REDMINE_TIMER_STARTED_MS = longPreferencesKey("redmine_timer_started_ms")
        val SCRATCHPAD_TEXT = stringPreferencesKey("scratchpad_text")
        val AUTO_WORK_NIGHT = booleanPreferencesKey("auto_work_night_mode")
        val END_OF_DAY_HOUR = intPreferencesKey("end_of_day_hour")
        val END_OF_DAY_MINUTE = intPreferencesKey("end_of_day_minute")
        val END_OF_DAY_DISMISSED = stringPreferencesKey("end_of_day_dismissed_date")
        val MESA_WALLPAPER = stringPreferencesKey("mesa_wallpaper")
        val MESA_ACCENT = stringPreferencesKey("mesa_accent")
        val APP_THEME_STYLE = stringPreferencesKey("app_theme_style")
        val IDLE_TIMEOUT = stringPreferencesKey("idle_timeout")
        val REST_DISPLAY_MODE = stringPreferencesKey("rest_display_mode")
        val REST_CLOCK_STYLE = stringPreferencesKey("rest_clock_style")
        val REST_ANALOG_CLOCK_COLOR = stringPreferencesKey("rest_analog_clock_color")
        val REST_CLOCK_FONT = stringPreferencesKey("rest_clock_font")
        val REST_CLOCK_SCALE = stringPreferencesKey("rest_clock_scale")
        val REST_CLOCK_WEIGHT = stringPreferencesKey("rest_clock_weight")
        val REST_MUSIC_LYRICS_ENABLED = booleanPreferencesKey("rest_music_lyrics_enabled")
        val REST_TIME_SIZE = stringPreferencesKey("rest_time_size")
        val REST_RANDOM_ENABLED = booleanPreferencesKey("rest_random_enabled")
        val REST_CHANGE_INTERVAL = stringPreferencesKey("rest_change_interval")
        val REST_RANDOM_BACKGROUNDS = stringSetPreferencesKey("rest_random_backgrounds")
        val REST_BACKGROUND = stringPreferencesKey("rest_background")
        val STANDBY_MODE = booleanPreferencesKey("standby_mode_enabled")
        val ECO_MODE = booleanPreferencesKey("eco_mode_enabled")
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled")
        val BRIGHTNESS_MODE = stringPreferencesKey("brightness_mode")
        val MANUAL_BRIGHTNESS = floatPreferencesKey("manual_brightness")
        val NIGHT_BRIGHTNESS = floatPreferencesKey("night_brightness")
        val AUTO_NIGHT_DIM = booleanPreferencesKey("auto_night_dim_enabled")
        val NIGHT_START_HOUR = intPreferencesKey("night_start_hour")
        val NIGHT_END_HOUR = intPreferencesKey("night_end_hour")
        val OLED_PROTECTION = booleanPreferencesKey("oled_burn_in_protection")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val LOCK_LANDSCAPE = booleanPreferencesKey("lock_landscape_in_standby")
        val UI_SCALE = stringPreferencesKey("ui_scale")
        val ALLOW_MOBILE_DATA = booleanPreferencesKey("allow_mobile_data_sync")
        val CODEX_DAILY_LIMIT_MIN = intPreferencesKey("codex_daily_limit_minutes")
        val CODEX_WEEKLY_LIMIT_MIN = intPreferencesKey("codex_weekly_limit_minutes")
        val CODEX_DAILY_TOKEN_GOAL = longPreferencesKey("codex_daily_token_goal")
        val CODEX_WEEKLY_TOKEN_GOAL = longPreferencesKey("codex_weekly_token_goal")
        val VISIBLE_WIDGETS = stringSetPreferencesKey("visible_widgets")
        val SELECTED_CALENDAR_IDS = stringSetPreferencesKey("selected_calendar_ids")
        val SELECTED_TODO_LIST_ID = stringPreferencesKey("selected_todo_list_id")
        val REDMINE_SELECTED_VERSION_ID = intPreferencesKey("redmine_selected_version_id")
        val REDMINE_ONLY_MY_ISSUES = booleanPreferencesKey("redmine_only_my_issues")
        val REDMINE_ACTIVE_SPRINT_NAME = stringPreferencesKey("redmine_active_sprint_name")
        val REDMINE_ACTIVE_SPRINT_DUE_DATE = stringPreferencesKey("redmine_active_sprint_due_date")
        val REDMINE_SPRINT_CLOSED_COUNT = intPreferencesKey("redmine_sprint_closed_count")
        val REDMINE_LOGGED_TODAY_HOURS = doublePreferencesKey("redmine_logged_today_hours")
        val REDMINE_LOGGED_WEEK_HOURS = doublePreferencesKey("redmine_logged_week_hours")
        val REDMINE_DAILY_HOURS_GOAL = doublePreferencesKey("redmine_daily_hours_goal")
        val MUSE_MODEL = stringPreferencesKey("muse_model")
        val DOT_MODEL = stringPreferencesKey("dot_model")

        fun soundToneKey(event: SoundEvent) =
            stringPreferencesKey("sound_tone_${event.name.lowercase()}")

        fun syncIntervalKey(service: ServiceType) =
            intPreferencesKey("sync_interval_${service.name.lowercase()}")
    }
}
