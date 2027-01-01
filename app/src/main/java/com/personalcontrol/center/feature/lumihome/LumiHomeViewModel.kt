package com.personalcontrol.center.feature.lumihome

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.AmbientNoisePlayer
import com.personalcontrol.center.core.common.AmbientSound
import com.personalcontrol.center.core.common.BrazilRadioCategory
import com.personalcontrol.center.core.common.BrazilRadioPlayer
import com.personalcontrol.center.core.common.BrazilRadioStation
import com.personalcontrol.center.data.repository.DashboardRepository
import com.personalcontrol.center.data.repository.RedmineRepository
import com.personalcontrol.center.data.repository.ReminderRepository
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import com.personalcontrol.center.integrations.news.RssNewsClient
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.core.common.IdleModeController
import com.personalcontrol.center.core.common.ScreenLocker
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.integrations.quotes.MarketQuotesClient
import com.personalcontrol.center.integrations.recipes.RecipeItem
import com.personalcontrol.center.integrations.recipes.RecipesClient
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import com.personalcontrol.center.integrations.spotify.SpotifyLyricsClient
import com.personalcontrol.center.integrations.spotify.TrackLyricsState
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.core.security.AppBackupManager
import com.personalcontrol.center.core.security.BackupSummary
import com.personalcontrol.center.core.security.KeystoreCryptoManager
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.integrations.muse.gadget.MuseGadgetManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LumiRoutine(val id: String, val name: String, val time: String = "")

@HiltViewModel
class LumiHomeViewModel @Inject constructor(
    private val home: LumiHomeRepository,
    val googlePhotos: GooglePhotosRepository,
    private val smartThings: SmartThingsClimateRepository,
    dashboard: DashboardRepository,
    private val reminders: ReminderRepository,
    private val weatherClient: OpenMeteoWeatherClient,
    private val spotify: SpotifyApiClient,
    private val localSpotify: SpotifyLocalMediaBridge,
    private val spotifyLyricsClient: SpotifyLyricsClient,
    private val userPreferences: UserPreferencesDataStore,
    private val idleModeController: IdleModeController,
    private val quotesClient: MarketQuotesClient,
    private val recipesClient: RecipesClient,
    private val crypto: KeystoreCryptoManager,
    private val backupManager: AppBackupManager,
    val oauthManager: OAuthCallbackManager,
    val museGadget: MuseGadgetManager,
    val pomodoro: com.personalcontrol.center.core.common.PomodoroController,
    private val redmineRepository: RedmineRepository,
    private val rssNewsClient: RssNewsClient,
    private val ambientNoisePlayer: AmbientNoisePlayer,
    private val brazilRadioPlayer: BrazilRadioPlayer,
    val tools: LumiToolsController,
    val appUpdater: com.personalcontrol.center.core.update.AppUpdateManager,
    private val gateApiClient: com.personalcontrol.center.integrations.gate.GateApiClient,
    @ApplicationContext context: Context,
) : ViewModel() {
    val smartThingsState = smartThings.state
    val connection = combine(home.state, smartThings.state) { homeState, smart ->
        homeState.copy(entities = homeState.entities + smart.entities)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeConnection())
    val config = home.config
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val live = merge(home.live, smartThings.live)
    /** Última foto de cada câmera, para o cartão não abrir vazio. */
    val cameraShots = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()
    private val cameraShotLocks = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()
    private val cameraShotTimes = java.util.concurrent.ConcurrentHashMap<String, Long>()
    val snapshot = dashboard.observeDashboard().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardSnapshot())
    val userPrefs = userPreferences.preferences.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())
    val quotes = quotesClient.state
    val recipes = recipesClient.state
    val weather = weatherClient.state
    val rssNews = rssNewsClient.state
    val ambientNoise = ambientNoisePlayer.state
    val brazilRadio = brazilRadioPlayer.state
    val appUpdateState = appUpdater.state
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("lumi_home_ui", Context.MODE_PRIVATE)
    private val photoFrameDir = File(appContext.filesDir, "photo_frame")
    private val _localFramePhotos = MutableStateFlow<List<String>>(emptyList())
    val localFramePhotos = _localFramePhotos.asStateFlow()
    private val _profile = MutableStateFlow(prefs.getString("profile", "Pedro") ?: "Pedro")
    val profile = _profile.asStateFlow()
    private val _profilePhoto = MutableStateFlow<ImageBitmap?>(null)
    val profilePhoto = _profilePhoto.asStateFlow()
    private val _tapoCameras = MutableStateFlow<List<TapoCamera>>(emptyList())
    val tapoCamerasState = _tapoCameras.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            photoFrameDir.mkdirs()
            _profilePhoto.value = loadProfilePhoto()
            _localFramePhotos.value = loadLocalFramePhotos()
            _tapoCameras.value = loadTapoCamerasFromStorage()
        }
    }
    private fun todayKey() = "habits_" + java.time.LocalDate.now()
    private val _habits = MutableStateFlow(prefs.getStringSet(todayKey(), emptySet()).orEmpty().toSet())
    val habits = _habits.asStateFlow()
    private val _routines = MutableStateFlow(listOf("Pedro", "Paulo").associateWith { loadRoutines(it) })
    val routines = _routines.asStateFlow()
    private val _routineDone = MutableStateFlow(loadRoutineDone())
    val routineDone = _routineDone.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    private fun loadRoutines(profile: String): List<LumiRoutine> {
        val saved = prefs.getString("routines_$profile", null)
        if (saved != null) return runCatching {
            val array = JSONArray(saved)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                LumiRoutine(item.getString("id"), item.getString("name"), item.optString("time"))
            }
        }.getOrDefault(emptyList())
        return listOf("Meditação 10 min", "500 ml de Água", "Pausa sem telas", "Leitura 20 págs", "Organizar mesa", "Modo Dormir")
            .mapIndexed { index, name -> LumiRoutine("default_$index", name) }
    }

    private fun loadRoutineDone(): Set<String> =
        prefs.getStringSet("routine_done_${java.time.LocalDate.now()}", emptySet()).orEmpty().toSet()

    fun saveRoutine(profile: String, id: String?, name: String, time: String) {
        if (profile !in setOf("Pedro", "Paulo") || name.isBlank()) return
        val list = _routines.value[profile].orEmpty().toMutableList()
        if (id == null) list.add(LumiRoutine(UUID.randomUUID().toString(), name.trim(), time))
        else {
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return
            list[index] = LumiRoutine(id, name.trim(), time)
        }
        persistRoutines(profile, list)
    }

    fun deleteRoutine(profile: String, id: String) {
        if (profile !in setOf("Pedro", "Paulo")) return
        persistRoutines(profile, _routines.value[profile].orEmpty().filterNot { it.id == id })
    }

    private fun persistRoutines(profile: String, list: List<LumiRoutine>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().put("id", it.id).put("name", it.name).put("time", it.time)) }
        prefs.edit().putString("routines_$profile", array.toString()).apply()
        _routines.value = _routines.value + (profile to list)
    }

    fun toggleRoutine(profile: String, id: String) {
        val key = "routine_done_${java.time.LocalDate.now()}"
        val done = loadRoutineDone().toMutableSet()
        val entry = "$profile:$id"
        if (!done.add(entry)) done.remove(entry)
        prefs.edit().putStringSet(key, done).apply()
        _routineDone.value = done
    }

    private fun completeRoutine(profile: String, id: String) {
        if ("$profile:$id" !in loadRoutineDone()) toggleRoutine(profile, id)
    }

    fun selectProfile(name: String) {
        _profile.value = name
        prefs.edit().putString("profile", name).apply()
    }

    fun toggleHabit(name: String) {
        val key = todayKey()
        val updated = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        if (!updated.add(name)) updated.remove(name)
        _habits.value = updated
        prefs.edit().putStringSet(key, updated).apply()
    }

    fun reloadUiPrefsFromStorage() {
        _profile.value = prefs.getString("profile", "Pedro") ?: "Pedro"
        _habits.value = prefs.getStringSet(todayKey(), emptySet()).orEmpty().toSet()
        _routines.value = listOf("Pedro", "Paulo").associateWith { loadRoutines(it) }
        _routineDone.value = loadRoutineDone()
        viewModelScope.launch(Dispatchers.IO) {
            _profilePhoto.value = loadProfilePhoto()
            _localFramePhotos.value = loadLocalFramePhotos()
            _tapoCameras.value = loadTapoCamerasFromStorage()
        }
    }

    private fun loadProfilePhoto(): ImageBitmap? {
        val b64 = prefs.getString("profile_avatar_b64", null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    fun setProfilePhoto(uri: android.net.Uri) = viewModelScope.launch(Dispatchers.IO) {
        val saved: Result<ImageBitmap> = runCatching {
            val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream)
            } ?: error("Imagem inválida")
            val side = minOf(raw.width, raw.height).coerceAtLeast(1)
            val x = (raw.width - side) / 2
            val y = (raw.height - side) / 2
            val square = android.graphics.Bitmap.createBitmap(raw, x, y, side, side)
            val scaled = if (side != 192) {
                android.graphics.Bitmap.createScaledBitmap(square, 192, 192, true)
            } else {
                square
            }
            val out = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
            val b64 = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
            prefs.edit().putString("profile_avatar_b64", b64).apply()
            val bmp = scaled.asImageBitmap()
            if (square !== raw && square !== scaled) square.recycle()
            if (raw !== scaled) raw.recycle()
            bmp
        }
        saved.onSuccess { bmp ->
            _profilePhoto.value = bmp
            notify("Foto de perfil atualizada")
        }.onFailure {
            notify("Não foi possível carregar a imagem")
        }
    }

    fun clearProfilePhoto() {
        prefs.edit().remove("profile_avatar_b64").apply()
        _profilePhoto.value = null
        notify("Foto de perfil removida")
    }

    private fun loadLocalFramePhotos(): List<String> {
        val raw = prefs.getString("photo_frame_paths", null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                array.optString(i).takeIf { it.isNotBlank() && File(it).exists() }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistLocalFramePhotos(paths: List<String>) {
        val array = JSONArray()
        paths.forEach { array.put(it) }
        prefs.edit().putString("photo_frame_paths", array.toString()).apply()
        _localFramePhotos.value = paths
    }

    fun addFramePhotos(uris: List<Uri>) = viewModelScope.launch(Dispatchers.IO) {
        if (uris.isEmpty()) return@launch
        photoFrameDir.mkdirs()
        val added = mutableListOf<String>()
        for (uri in uris) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (longest / sample > 1440) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: error("Imagem inválida")
                val targetFile = File(photoFrameDir, "frame_${UUID.randomUUID()}.jpg")
                targetFile.outputStream().use { out ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                decoded.recycle()
                added += targetFile.absolutePath
            }
        }
        if (added.isNotEmpty()) {
            persistLocalFramePhotos(_localFramePhotos.value + added)
            notify(if (added.size == 1) "1 foto adicionada à moldura" else "${added.size} fotos adicionadas à moldura")
        } else {
            notify("Não foi possível importar as fotos selecionadas")
        }
    }

    fun removeFramePhoto(path: String) = viewModelScope.launch(Dispatchers.IO) {
        runCatching { File(path).delete() }
        persistLocalFramePhotos(_localFramePhotos.value.filterNot { it == path })
    }

    fun clearFramePhotos() = viewModelScope.launch(Dispatchers.IO) {
        runCatching { photoFrameDir.listFiles()?.forEach { it.delete() } }
        persistLocalFramePhotos(emptyList())
        notify("Fotos da moldura removidas")
    }

    fun refreshNews(feed: String = rssNewsClient.state.value.feed, force: Boolean = false) =
        viewModelScope.launch { rssNewsClient.refresh(feed, force) }

    fun toggleAmbientSound(sound: AmbientSound? = null) = ambientNoisePlayer.toggle(sound)
    fun selectAmbientSound(sound: AmbientSound) = ambientNoisePlayer.selectSound(sound)
    fun nextAmbientStation() = ambientNoisePlayer.nextStation()
    fun setAmbientVolume(volume: Float) = ambientNoisePlayer.setVolume(volume)

    fun ensureBrazilRadioLoaded() = brazilRadioPlayer.ensureLoaded()
    fun selectBrazilRadioCategory(category: BrazilRadioCategory, force: Boolean = false) =
        brazilRadioPlayer.selectCategory(category, force)
    fun searchBrazilRadio(query: String) = brazilRadioPlayer.search(query)
    fun playBrazilRadioStation(station: BrazilRadioStation) = brazilRadioPlayer.playStation(station)
    fun toggleBrazilRadio() = brazilRadioPlayer.togglePlayPause()
    fun nextBrazilRadioStation() = brazilRadioPlayer.nextStation()
    fun previousBrazilRadioStation() = brazilRadioPlayer.previousStation()
    fun toggleBrazilRadioFavorite(station: BrazilRadioStation) = brazilRadioPlayer.toggleFavorite(station)
    fun setBrazilRadioVolume(volume: Float) = brazilRadioPlayer.setVolume(volume)

    fun checkForAppUpdate() = appUpdater.checkForUpdatesAsync(manual = true)
    fun installAvailableUpdate() = appUpdater.installAvailableAsync()
    fun setAutoUpdateEnabled(enabled: Boolean) = appUpdater.setAutoUpdateEnabled(enabled)
    fun openInstallPermissionSettings() = appUpdater.openInstallPermissionSettings()

    suspend fun openGate(): Result<String> = gateApiClient.openGate()

    fun logRedmineQuickTime(issueId: Int, hours: Double, comment: String = "Lançamento rápido pelo painel") =
        viewModelScope.launch {
            redmineRepository.logTime(issueId, hours, comment)
                .onSuccess {
                    val label = if (hours == 0.5) "30 min" else if (hours == 1.0) "1h" else "${hours}h"
                    notify("+$label lançado na #$issueId")
                }
                .onFailure { notify(it.message ?: "Falha ao lançar horas no Redmine") }
        }

    fun openSpotifyUri(rawUri: String) {
        val uriStr = rawUri.trim()
        if (uriStr.isEmpty()) {
            openSpotifyApp()
            return
        }
        val parsed = runCatching { Uri.parse(uriStr) }.getOrNull() ?: run {
            notify("Link do Spotify inválido")
            return
        }
        val targeted = Intent(Intent.ACTION_VIEW, parsed).apply {
            setPackage("com.spotify.music")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { appContext.startActivity(targeted) }.isSuccess ||
            runCatching {
                appContext.startActivity(
                    Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
        if (!opened) notify("Não foi possível abrir no Spotify")
    }

    suspend fun exportBackup(password: String): Result<Pair<ByteArray, BackupSummary>> =
        backupManager.exportToBytes(password)

    suspend fun importBackup(bytes: ByteArray, password: String): Result<BackupSummary> =
        backupManager.importFromBytes(bytes, password).onSuccess { reloadUiPrefsFromStorage() }

    fun clearMessage() { _message.value = null }
    fun createReminder(title: String, date: LocalDate, time: LocalTime?) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            try {
                reminders.save(Reminder(
                    title = clean,
                    dueDateMs = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    dueTimeLabel = time?.format(DateTimeFormatter.ofPattern("HH:mm")),
                    priority = ReminderPriority.MEDIUM,
                ))
                notify("Lembrete criado: $clean")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                notify("Não foi possível criar o lembrete.")
            }
        }
    }

    fun notify(text: String) { _message.value = text }
    val weatherPlace = weatherClient.place
    suspend fun searchPlaces(query: String) = weatherClient.searchPlaces(query)
    fun setWeatherPlace(place: com.personalcontrol.center.integrations.weather.WeatherPlace?) =
        viewModelScope.launch { weatherClient.setPlace(place) }
    fun refreshWeather() = viewModelScope.launch { weatherClient.refresh(force = true) }
    fun refreshQuotes(force: Boolean = false) = viewModelScope.launch { quotesClient.refresh(force) }
    fun loadDailyRecipe(force: Boolean = false) = viewModelScope.launch { recipesClient.loadFeatured(force) }
    fun searchRecipes(query: String) = viewModelScope.launch { recipesClient.search(query) }
    fun selectRecipe(recipe: RecipeItem) = recipesClient.selectRecipe(recipe)
    fun savePostIt(text: String) = viewModelScope.launch { userPreferences.setScratchpadText(text) }
    fun toggleReminder(reminder: Reminder) = viewModelScope.launch {
        reminders.toggleCompleted(reminder.id, reminder.isCompleted)
    }
    fun enterRestMode() = idleModeController.enterIdleNow()
    fun setManualBrightness(value: Float) = viewModelScope.launch {
        userPreferences.setManualBrightnessWithMode(value.coerceIn(0.05f, 1f))
    }
    fun refresh() = viewModelScope.launch { home.refresh() }
    suspend fun savedUrl() = home.savedUrl()

    fun updateConfig(change: (HomeConfig) -> HomeConfig) = home.updateConfig(change)

    /** [onResult] recebe a mensagem de erro ou nulo quando conectou. */
    fun connectSmartThings(token: String, onResult: (String?) -> Unit) = viewModelScope.launch {
        val result = smartThings.configure(token)
        onResult(result.exceptionOrNull()?.let { it.message ?: "Falha no SmartThings" })
        result.onSuccess { notify("SmartThings conectado (PAT 24h)") }
    }

    /** Starts SmartThings OAuth 2.0 flow; [onResult] receives (authorizeUrl, error). */
    fun beginSmartThingsOAuth(
        clientId: String,
        clientSecret: String,
        redirectUri: String,
        onResult: (String?, String?) -> Unit,
    ) = viewModelScope.launch {
        val result = smartThings.beginOAuth(clientId, clientSecret, redirectUri)
        onResult(result.getOrNull(), result.exceptionOrNull()?.let { it.message ?: "Falha ao iniciar OAuth" })
    }

    fun completeSmartThingsOAuth(rawCodeOrUrl: String, onResult: (String?) -> Unit) = viewModelScope.launch {
        val result = smartThings.completeOAuth(rawCodeOrUrl)
        onResult(result.exceptionOrNull()?.let { it.message ?: "Falha ao concluir OAuth" })
        result.onSuccess { notify("SmartThings conectado via OAuth 2.0") }
    }

    fun forceRefreshSmartThingsToken(onResult: (String?) -> Unit) = viewModelScope.launch {
        val result = smartThings.forceRefreshToken()
        onResult(result.exceptionOrNull()?.let { it.message ?: "Falha ao renovar token" })
        result.onSuccess { notify("Token SmartThings renovado") }
    }

    fun refreshSmartThings() = viewModelScope.launch { smartThings.refresh() }
    fun disconnectSmartThings() = viewModelScope.launch { smartThings.disconnect() }

    fun configure(url: String, token: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        val result = home.configure(url, token)
        onResult(result.isSuccess)
        result.onSuccess { notify("Home Assistant conectado") }
            .onFailure { notify(it.message ?: "Falha na conexão") }
    }

    fun disconnect() = viewModelScope.launch { home.disconnect(); notify("Conexão removida") }

    private val debouncedJobs = mutableMapOf<String, kotlinx.coroutines.Job>()

    fun command(domain: String, service: String, id: String, extra: JsonObject = buildJsonObject {}) = viewModelScope.launch {
        sendEntityCommand(domain, service, id, extra)
    }

    /** Agrupa mudanças contínuas (ex.: brilho, cor, volume) para não inundar o servidor. */
    fun commandDebounced(
        key: String,
        domain: String,
        service: String,
        id: String,
        extra: JsonObject,
        delayMs: Long = 180L,
    ) {
        debouncedJobs[key]?.cancel()
        debouncedJobs[key] = viewModelScope.launch {
            kotlinx.coroutines.delay(delayMs)
            sendEntityCommand(domain, service, id, extra)
        }
    }

    private suspend fun sendEntityCommand(domain: String, service: String, id: String, extra: JsonObject) {
        val smartEntity = smartThings.state.value.entities.firstOrNull { it.id == id }
        val result = if (smartEntity != null) smartThings.command(smartEntity, service, extra)
            else if (id.startsWith("climate.smartthings_")) Result.failure(IllegalStateException("SmartThings desconectado."))
            else home.service(domain, service, listOf(id), extra)
        result.onFailure { notify(it.message ?: "Falha no comando") }
    }

    private val _climateTargets = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** Temperatura escolhida e ainda não confirmada pelo aparelho. */
    val climateTargets = _climateTargets.asStateFlow()
    private val climateJobs = mutableMapOf<String, kotlinx.coroutines.Job>()

    /** Junta toques seguidos em um único comando. */
    fun adjustTemperature(entity: HomeEntity, step: Int) {
        setTemperature(entity, entity.nextTarget(_climateTargets.value[entity.id] ?: entity.temperature ?: return, step))
    }

    fun setTemperature(entity: HomeEntity, target: Float) {
        val id = entity.id
        _climateTargets.value += id to target
        climateJobs[id]?.cancel()
        climateJobs[id] = viewModelScope.launch {
            kotlinx.coroutines.delay(900)
            val extra = buildJsonObject { put("temperature", target) }
            val result = if (smartThings.state.value.entities.any { it.id == id })
                smartThings.command(entity, "set_temperature", extra)
                else home.service("climate", "set_temperature", listOf(id), extra)
            ensureActive()
            result.onFailure { notify(it.message ?: "Não foi possível mudar a temperatura") }
                .onSuccess {
                    kotlinx.coroutines.withTimeoutOrNull(35_000) {
                        connection.first { live -> live.entities.any { it.id == id && it.temperature == target } }
                    }
                }
            _climateTargets.value -= id
        }
    }

    /** Liga ou desliga vários dispositivos com um único comando. */
    fun switchAll(entities: List<HomeEntity>, on: Boolean) = viewModelScope.launch {
        home.service("homeassistant", if (on) "turn_on" else "turn_off", entities.map { it.id })
            .onFailure { notify(it.message ?: "Falha no comando") }
    }

    fun runChip(chip: QuickChip) = viewModelScope.launch {
        chip.routine?.let { key ->
            val profile = key.substringBefore(':')
            val id = key.substringAfter(':')
            if (_routines.value[profile].orEmpty().any { it.id == id }) completeRoutine(profile, id)
        }
        if (chip.actions.isEmpty()) { notify("${chip.name}: rotina concluída"); return@launch }
        val known = connection.value.entities.associateBy { it.id }
        if (!connection.value.connected) { notify("Home Assistant desconectado"); return@launch }
        val ready = chip.actions.filterKeys { known[it]?.available == true }
        val missing = chip.actions.size - ready.size
        if (ready.isEmpty()) { notify("${chip.name}: dispositivos indisponíveis"); return@launch }
        val failures = chipCommands(ready).map { async { home.service(it.domain, it.service, it.ids) } }.awaitAll()
            .mapNotNull { it.exceptionOrNull() }
        notify(when {
            failures.isNotEmpty() -> "${chip.name}: ${failures.first().message}"
            missing > 0 -> "${chip.name} executado · $missing indisponível(is)"
            else -> "${chip.name} executado"
        })
    }

    private var groupJob: kotlinx.coroutines.Job? = null

    /** Aciona todos os vínculos do widget e, se configurado, bloqueia a tela depois que os comandos terminam. */
    fun runDeviceGroup(widget: PanelWidget, label: String) {
        if (groupJob?.isActive == true) return
        groupJob = viewModelScope.launch {
            val problem = runGroupActions(groupActions(widget.binding(), connection.value.entities))
            if (!widget.lockScreen) {
                problem?.let { notify("$label: $it") }
                return@launch
            }
            if (problem != null) {
                // Dá tempo de ler: quem está saindo precisa saber que algo pode ter ficado ligado.
                notify("$label: $problem. Bloqueando a tela…")
                kotlinx.coroutines.delay(4_000)
            }
            if (!ScreenLocker.lock(appContext)) notify("Não foi possível bloquear a tela. Verifique a autorização.")
        }
    }

    /** Retorna a descrição do problema ou nulo quando tudo foi aceito. */
    private suspend fun runGroupActions(actions: Map<String, String>): String? {
        if (actions.isEmpty()) return null
        val known = connection.value.entities.associateBy { it.id }
        val ready = actions.filterKeys { known[it]?.available == true }
        val missing = actions.size - ready.size
        if (ready.isEmpty()) return "dispositivos indisponíveis"
        val smart = smartThings.state.value.entities.associateBy { it.id }
        val (cloud, local) = ready.entries.partition { it.key in smart }
        val results = kotlinx.coroutines.withTimeoutOrNull(15_000) {
            val localJobs = groupCommands(local.associate { it.key to it.value })
                .map { async { home.service(it.domain, it.service, it.ids) } }
            val cloudJobs = cloud.map { (id, action) ->
                async { smartThings.command(smart.getValue(id), if (action == "on") "turn_on" else "turn_off", buildJsonObject {}) }
            }
            (localJobs + cloudJobs).awaitAll()
        } ?: return "os dispositivos demoraram para responder"
        val failure = results.firstNotNullOfOrNull { it.exceptionOrNull() }
        return when {
            failure != null -> (failure.message ?: "falha no comando").trimEnd('.')
            missing == 1 -> "1 dispositivo indisponível"
            missing > 1 -> "$missing dispositivos indisponíveis"
            else -> null
        }
    }

    fun toggle(entity: HomeEntity) {
        if (!entity.available) { notify("Dispositivo indisponível"); return }
        val service = if (entity.domain == "scene" || entity.domain == "script") "turn_on"
            else if (entity.on || (entity.domain == "climate" && entity.state != "off")) "turn_off" else "turn_on"
        val domain = if (entity.domain == "switch" || entity.domain == "light" || entity.domain == "automation" ||
            entity.domain == "scene" || entity.domain == "script" || entity.domain == "climate" ||
            entity.domain == "fan" || entity.domain == "humidifier") entity.domain else return
        command(domain, service, entity.id)
    }

    fun hasMediaNotificationAccess(): Boolean = localSpotify.hasNotificationAccess()

    fun openMediaNotificationAccessSettings() {
        if (!localSpotify.openNotificationAccessSettings()) {
            notify("Não foi possível abrir as configurações de notificações")
        }
    }

    fun spotify(action: SpotifyControlAction) = viewModelScope.launch {
        val result = localSpotify.controlLocal(action)
        if (result.isFailure) {
            if (spotify.isConfigured()) spotify.sendControl(action).onFailure { notify("Falha ao controlar Spotify") }
            else notify("Spotify indisponível")
        } else if (!localSpotify.hasActiveSession() && !localSpotify.hasNotificationAccess() && !spotify.isConfigured()) {
            notify("Ative o Acesso a notificações para ver a música e controlar o Spotify")
        }
    }

    /** Comandos no formato usado pelo cartão do Painel. */
    fun spotifyControl(action: String) {
        when (action) {
            "tocar" -> spotify(SpotifyControlAction.PLAY)
            "pausar" -> spotify(SpotifyControlAction.PAUSE)
            "próxima faixa" -> spotify(SpotifyControlAction.NEXT)
            "faixa anterior" -> spotify(SpotifyControlAction.PREVIOUS)
        }
    }

    fun openSpotifyApp() {
        if (!localSpotify.openSpotifyApp()) notify("Spotify não encontrado neste aparelho")
    }

    fun seekSpotify(positionMs: Long) = viewModelScope.launch {
        if (localSpotify.hasActiveSession() && localSpotify.seekTo(positionMs).isSuccess) return@launch
        if (spotify.isConfigured()) spotify.seekTo(positionMs).onFailure { notify("Não foi possível avançar a faixa") }
        else notify("Sessão Spotify indisponível")
    }

    suspend fun fetchLyrics(
        trackName: String,
        artistName: String,
        albumName: String,
        durationMs: Long,
    ): TrackLyricsState = spotifyLyricsClient.fetchLyrics(trackName, artistName, albumName, durationMs)

    fun setMusicLyricsEnabled(enabled: Boolean) = viewModelScope.launch {
        userPreferences.setRestMusicLyricsEnabled(enabled)
    }

    /** Foto atual da câmera, já reduzida e decodificada fora da thread da interface. */
    suspend fun cameraShot(id: String): androidx.compose.ui.graphics.ImageBitmap? {
        val lock = cameraShotLocks.getOrPut(id) { kotlinx.coroutines.sync.Mutex() }
        return lock.withLock {
            val last = cameraShotTimes[id]
            if (last != null && android.os.SystemClock.elapsedRealtime() - last < 2_000L) {
                return@withLock cameraShots[id]
            }
            val bytes = home.cameraImage(id) ?: return@withLock null
            withContext(Dispatchers.Default) { decodeShot(bytes) }?.also {
                cameraShots[id] = it
                cameraShotTimes[id] = android.os.SystemClock.elapsedRealtime()
            }
        }
    }
    suspend fun cameraStream(id: String) = home.cameraStream(id)

    private fun loadTapoCamerasFromStorage(): List<TapoCamera> = (0..1).mapNotNull { index ->
        prefs.getString("tapo_$index", null)?.let(crypto::decrypt)?.let { TapoCamera.decode(it) }
    }

    fun tapoCameras(): List<TapoCamera> = _tapoCameras.value

    fun saveTapo(index: Int, camera: TapoCamera?) {
        if (index !in 0..1) return
        viewModelScope.launch(Dispatchers.IO) {
            if (camera == null) prefs.edit().remove("tapo_$index").apply()
            else prefs.edit().putString("tapo_$index", crypto.encrypt(camera.encode())).apply()
            _tapoCameras.value = loadTapoCamerasFromStorage()
        }
    }

    fun tapoCamera(index: Int): TapoCamera? =
        prefs.getString("tapo_$index", null)?.let(crypto::decrypt)?.let { TapoCamera.decode(it) }

    fun voiceCommand(raw: String): String? {
        val text = raw.lowercase().trim()
        val match = connection.value.entities.firstOrNull {
            it.available && it.domain in setOf("light", "switch", "scene", "script") &&
                text.contains(it.name.lowercase())
        } ?: return "Comando não reconhecido. Diga o nome do dispositivo ou da cena."
        if (match.domain in setOf("scene", "script")) toggle(match)
        else if ("desligar" in text || "apagar" in text) command(match.domain, "turn_off", match.id)
        else if ("ligar" in text || "acender" in text) command(match.domain, "turn_on", match.id)
        else return "Diga ligar ou desligar e o nome do dispositivo."
        return null
    }
}
