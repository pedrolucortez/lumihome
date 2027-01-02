package com.personalcontrol.center.core.security

import android.content.Context
import android.content.SharedPreferences
import com.personalcontrol.center.core.database.ReminderDao
import com.personalcontrol.center.core.database.ReminderEntity
import com.personalcontrol.center.core.database.WidgetConfigDao
import com.personalcontrol.center.core.database.WidgetConfigEntity
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import com.personalcontrol.center.feature.lumihome.GooglePhotosRepository
import com.personalcontrol.center.feature.lumihome.LumiHomeRepository
import com.personalcontrol.center.feature.lumihome.SmartThingsClimateRepository
import com.personalcontrol.center.integrations.muse.gadget.MuseGadgetManager
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class BackupSummary(
    val credentialsCount: Int,
    val tapoCount: Int,
    val preferencesCount: Int,
    val remindersCount: Int,
)

@Singleton
class AppBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentials: SecureCredentialStore,
    private val crypto: KeystoreCryptoManager,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val reminderDao: ReminderDao,
    private val widgetConfigDao: WidgetConfigDao,
    private val lumiHomeRepository: LumiHomeRepository,
    private val smartThingsRepository: SmartThingsClimateRepository,
    private val googlePhotosRepository: GooglePhotosRepository,
    private val weatherClient: OpenMeteoWeatherClient,
    private val syncEngine: IntegrationSyncEngine,
    private val museGadgetManager: javax.inject.Provider<MuseGadgetManager>,
) {
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun exportToBytes(password: String): Result<Pair<ByteArray, BackupSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decryptedCreds = credentials.exportAllDecrypted()
                val tapoPlain = linkedMapOf<String, String>()
                val exportedSharedPrefs = linkedMapOf<String, List<BackupPrefEntry>>()

                SHARED_PREF_NAMES.forEach { name ->
                    val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
                    val entries = mutableListOf<BackupPrefEntry>()
                    sp.all.forEach { (key, value) ->
                        if (name == "lumi_home_ui" && key.startsWith("tapo_") && value is String) {
                            crypto.decrypt(value)?.takeIf(String::isNotBlank)?.let { plain ->
                                tapoPlain[key] = plain
                            }
                        } else {
                            value.toBackupEntry(key)?.let(entries::add)
                        }
                    }
                    exportedSharedPrefs[name] = entries
                }

                val userPrefs = preferencesDataStore.exportRawPreferences()
                val reminders = reminderDao.getAllSnapshot().map { entity ->
                    BackupReminder(
                        title = entity.title,
                        description = entity.description,
                        dueDateMs = entity.dueDateMs,
                        dueTimeLabel = entity.dueTimeLabel,
                        priority = entity.priority,
                        category = entity.category,
                        isCompleted = entity.isCompleted,
                        completedAt = entity.completedAt,
                        createdAt = entity.createdAt,
                        updatedAt = entity.updatedAt,
                        remoteId = entity.remoteId,
                        remoteListId = entity.remoteListId,
                    )
                }
                val widgets = widgetConfigDao.getAllSnapshot().map { w ->
                    BackupWidgetConfig(
                        serviceType = w.serviceType,
                        isVisible = w.isVisible,
                        displayOrder = w.displayOrder,
                        updatedAt = w.updatedAt,
                    )
                }

                val payload = AppBackupPayload(
                    exportedAtMs = System.currentTimeMillis(),
                    credentials = decryptedCreds,
                    tapoCameras = tapoPlain,
                    userPreferences = userPrefs,
                    sharedPrefs = exportedSharedPrefs,
                    reminders = reminders,
                    widgets = widgets,
                )
                val encryptedBytes = AppBackupCrypto.encryptPayload(payload, password)
                val summary = BackupSummary(
                    credentialsCount = decryptedCreds.size,
                    tapoCount = tapoPlain.size,
                    preferencesCount = userPrefs.size + exportedSharedPrefs.values.sumOf { it.size },
                    remindersCount = reminders.size,
                )
                encryptedBytes to summary
            }
        }

    suspend fun importFromBytes(bytes: ByteArray, password: String): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = AppBackupCrypto.decryptPayload(bytes, password)

                credentials.importAllEncrypted(payload.credentials)
                preferencesDataStore.importRawPreferences(payload.userPreferences)

                SHARED_PREF_NAMES.forEach { name ->
                    val entries = payload.sharedPrefs[name]
                    val shouldWriteTapo = name == "lumi_home_ui"
                    if (entries != null || shouldWriteTapo) {
                        val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
                        val editor = sp.edit().clear()
                        entries?.forEach { entry -> editor.applyBackupEntry(entry) }
                        if (shouldWriteTapo) {
                            payload.tapoCameras.forEach { (key, plain) ->
                                if (key.startsWith("tapo_") && plain.isNotBlank()) {
                                    editor.putString(key, crypto.encrypt(plain))
                                }
                            }
                        }
                        editor.commit()
                    }
                }

                if (payload.reminders.isNotEmpty()) {
                    reminderDao.clearAll()
                    payload.reminders.forEach { r ->
                        reminderDao.upsert(
                            ReminderEntity(
                                id = 0L,
                                title = r.title,
                                description = r.description,
                                dueDateMs = r.dueDateMs,
                                dueTimeLabel = r.dueTimeLabel,
                                priority = r.priority,
                                category = r.category,
                                isCompleted = r.isCompleted,
                                completedAt = r.completedAt,
                                createdAt = r.createdAt,
                                updatedAt = r.updatedAt,
                                remoteId = r.remoteId,
                                remoteListId = r.remoteListId,
                            ),
                        )
                    }
                }

                if (payload.widgets.isNotEmpty()) {
                    widgetConfigDao.upsertAll(
                        payload.widgets.map { w ->
                            WidgetConfigEntity(
                                serviceType = w.serviceType,
                                isVisible = w.isVisible,
                                displayOrder = w.displayOrder,
                                updatedAt = w.updatedAt,
                            )
                        },
                    )
                }

                // Live reload without failing offline imports.
                lumiHomeRepository.reloadFromStorage()
                smartThingsRepository.reloadFromStorage()
                googlePhotosRepository.reloadFromStorage()
                museGadgetManager.get().reloadFromStorage()
                bgScope.launch { runCatching { weatherClient.reloadFromStorage() } }
                bgScope.launch { runCatching { syncEngine.syncAllConnected() } }

                BackupSummary(
                    credentialsCount = payload.credentials.size,
                    tapoCount = payload.tapoCameras.size,
                    preferencesCount = payload.userPreferences.size + payload.sharedPrefs.values.sumOf { it.size },
                    remindersCount = payload.reminders.size,
                )
            }
        }

    private fun Any?.toBackupEntry(key: String): BackupPrefEntry? = when (this) {
        is Boolean -> BackupPrefEntry(key, "bool", toString())
        is Int -> BackupPrefEntry(key, "int", toString())
        is Long -> BackupPrefEntry(key, "long", toString())
        is Float -> BackupPrefEntry(key, "float", toString())
        is String -> BackupPrefEntry(key, "string", this)
        is Set<*> -> BackupPrefEntry(key, "string_set", stringSet = filterIsInstance<String>())
        else -> null
    }

    private fun SharedPreferences.Editor.applyBackupEntry(entry: BackupPrefEntry) {
        when (entry.type) {
            "bool" -> entry.value?.toBooleanStrictOrNull()?.let { putBoolean(entry.key, it) }
            "int" -> entry.value?.toIntOrNull()?.let { putInt(entry.key, it) }
            "long" -> entry.value?.toLongOrNull()?.let { putLong(entry.key, it) }
            "float" -> entry.value?.toFloatOrNull()?.let { putFloat(entry.key, it) }
            "string" -> entry.value?.let { putString(entry.key, it) }
            "string_set" -> entry.stringSet?.let { putStringSet(entry.key, it.toSet()) }
        }
    }

    companion object {
        private val SHARED_PREF_NAMES = listOf("lumi_home_ui", "weather", "lumi_tools", "mesa_indicators", "lumi_deck")
    }
}
