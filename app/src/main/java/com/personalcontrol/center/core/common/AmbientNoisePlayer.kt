package com.personalcontrol.center.core.common

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

enum class AmbientSound(val id: String, val label: String) {
    BOUTIQUE("boutique", "Boutique"),
    SPA("spa", "Spa / Zen"),
    CAFE("cafe", "Café"),
    RAIN("rain", "Chuva"),
    NATURE("nature", "Natureza"),
    FIRE("fire", "Lareira"),
}

data class AmbientStreamStation(
    val name: String,
    val url: String,
)

data class AmbientNoiseState(
    val playing: Boolean = false,
    val loading: Boolean = false,
    val sound: AmbientSound = AmbientSound.BOUTIQUE,
    val volume: Float = 0.55f,
    val stationName: String? = null,
    val error: String? = null,
)

/** Pure JSON parser for SomaFM and Radio-Browser public API responses (unit-testable on JVM). */
object AmbientStreamParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val playlistSuffixRegex = Regex("""\.(?:pls|m3u8?|asx|xspf)(?:\?.*)?$""", RegexOption.IGNORE_CASE)

    fun parseSomaFmChannels(rawJson: String, channelId: String): List<AmbientStreamStation> {
        val fallbackTitle = when (channelId) {
            "groovesalad" -> "SomaFM · Groove Salad"
            "dronezone" -> "SomaFM · Drone Zone"
            "lush" -> "SomaFM · Lush"
            else -> "SomaFM · $channelId"
        }
        val titleFromApi = runCatching {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val channels = root["channels"]?.jsonArray ?: return@runCatching null
            channels.firstOrNull {
                it.jsonObject["id"]?.jsonPrimitive?.content.equals(channelId, ignoreCase = true)
            }?.jsonObject?.get("title")?.jsonPrimitive?.content?.takeIf(String::isNotBlank)
                ?.let { "SomaFM · $it" }
        }.getOrNull() ?: fallbackTitle

        return listOf(
            AmbientStreamStation(titleFromApi, "https://ice1.somafm.com/$channelId-128-mp3"),
            AmbientStreamStation(titleFromApi, "https://ice2.somafm.com/$channelId-128-mp3"),
            AmbientStreamStation(titleFromApi, "https://ice4.somafm.com/$channelId-128-mp3"),
        )
    }

    fun parseRadioBrowserStations(rawJson: String): List<AmbientStreamStation> = runCatching {
        val array = json.parseToJsonElement(rawJson).jsonArray
        data class Candidate(val station: AmbientStreamStation, val clicks: Int, val isPlaylist: Boolean)
        array.mapNotNull { element ->
            val obj = element.jsonObject
            val lastCheckOk = obj["lastcheckok"]?.jsonPrimitive?.intOrNull ?: 1
            if (lastCheckOk == 0) return@mapNotNull null

            val resolved = obj["url_resolved"]?.jsonPrimitive?.content?.trim().orEmpty()
            val rawUrl = obj["url"]?.jsonPrimitive?.content?.trim().orEmpty()
            val url = resolved.ifBlank { rawUrl }
            if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
                return@mapNotNull null
            }

            val name = obj["name"]?.jsonPrimitive?.content?.trim()
                ?.takeIf(String::isNotBlank)
                ?.take(48)
                ?: "Rádio ambiente"
            val clicks = obj["clickcount"]?.jsonPrimitive?.intOrNull ?: 0
            val isPlaylist = playlistSuffixRegex.containsMatchIn(url)
            Candidate(AmbientStreamStation(name, url), clicks, isPlaylist)
        }
            .sortedWith(compareBy<Candidate> { it.isPlaylist }.thenByDescending { it.clicks })
            .distinctBy { it.station.url }
            .map { it.station }
            .take(15)
    }.getOrDefault(emptyList())
}

/**
 * Plays real, calm, ad-free ambient streams via Media3 ExoPlayer:
 * - SomaFM official channels for Boutique (Groove Salad), Spa / Zen (Drone Zone), and Café (Lush).
 * - Radio-Browser public API for Rain, Nature, and Fireplace live soundscapes.
 */
@Singleton
class AmbientNoisePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var loadJob: Job? = null
    private val stationCache = mutableMapOf<AmbientSound, List<AmbientStreamStation>>()
    private var currentStations: List<AmbientStreamStation> = emptyList()
    private var currentIndex: Int = 0
    private var consecutiveErrors: Int = 0

    private val _state = MutableStateFlow(AmbientNoiseState())
    val state: StateFlow<AmbientNoiseState> = _state.asStateFlow()

    fun toggle(sound: AmbientSound? = null) {
        val current = _state.value
        val targetSound = sound ?: current.sound
        if (current.playing && (sound == null || sound == current.sound)) {
            stop()
        } else {
            consecutiveErrors = 0
            playCategory(targetSound)
        }
    }

    fun selectSound(sound: AmbientSound) {
        if (_state.value.sound == sound && _state.value.playing) return
        _state.update { it.copy(sound = sound, error = null) }
        if (_state.value.playing) {
            consecutiveErrors = 0
            playCategory(sound)
        }
    }

    fun nextStation() {
        val list = currentStations
        if (list.size <= 1) return
        consecutiveErrors = 0
        currentIndex = (currentIndex + 1) % list.size
        startStation(list[currentIndex])
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        scope.launch {
            player?.volume = clamped
        }
    }

    fun stop() {
        loadJob?.cancel()
        loadJob = null
        consecutiveErrors = 0
        _state.update { it.copy(playing = false, loading = false, error = null) }
        scope.launch {
            runCatching {
                player?.stop()
                player?.clearMediaItems()
            }
        }
    }

    private fun playCategory(sound: AmbientSound) {
        loadJob?.cancel()
        _state.update { it.copy(sound = sound, playing = true, loading = true, error = null) }
        loadJob = scope.launch {
            try {
                val stations = stationCache[sound]?.takeIf { it.isNotEmpty() }
                    ?: fetchStations(sound).also { fetched ->
                        if (fetched.isNotEmpty()) stationCache[sound] = fetched
                    }
                if (stations.isEmpty()) {
                    _state.update {
                        it.copy(playing = false, loading = false, error = "Sem streams disponíveis")
                    }
                    return@launch
                }
                currentStations = stations
                currentIndex = 0
                startStation(stations.first())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(playing = false, loading = false, error = "Falha ao conectar áudio")
                }
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val built = ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        built.volume = _state.value.volume
        built.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        if (_state.value.playing) {
                            _state.update { it.copy(loading = true) }
                        }
                    }
                    Player.STATE_READY -> {
                        consecutiveErrors = 0
                        _state.update { it.copy(loading = false, error = null) }
                    }
                    Player.STATE_ENDED -> {
                        if (_state.value.playing && currentStations.size > 1) {
                            nextStation()
                        }
                    }
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!_state.value.playing) return
                consecutiveErrors += 1
                if (currentStations.size > 1 && consecutiveErrors < minOf(currentStations.size, MAX_FAILOVER_RETRIES)) {
                    currentIndex = (currentIndex + 1) % currentStations.size
                    startStation(currentStations[currentIndex])
                } else {
                    _state.update {
                        it.copy(playing = false, loading = false, error = "Stream indisponível")
                    }
                }
            }
        })
        player = built
        return built
    }

    private fun startStation(station: AmbientStreamStation) {
        scope.launch {
            val exo = ensurePlayer()
            _state.update {
                it.copy(
                    playing = true,
                    loading = true,
                    stationName = station.name,
                    error = null,
                )
            }
            exo.volume = _state.value.volume
            exo.setMediaItem(MediaItem.fromUri(station.url))
            exo.prepare()
            exo.playWhenReady = true
        }
    }

    private suspend fun fetchStations(sound: AmbientSound): List<AmbientStreamStation> = withContext(Dispatchers.IO) {
        when (sound) {
            AmbientSound.BOUTIQUE -> fetchSomaFm("groovesalad")
            AmbientSound.SPA -> fetchSomaFm("dronezone")
            AmbientSound.CAFE -> fetchSomaFm("lush")
            AmbientSound.RAIN -> fetchRadioBrowser(tag = "rain", nameFallback = "rain")
            AmbientSound.NATURE -> fetchRadioBrowser(tag = "nature", nameFallback = "nature")
            AmbientSound.FIRE -> fetchRadioBrowser(tag = "fireplace", nameFallback = "fireplace")
        }
    }

    private suspend fun fetchSomaFm(channelId: String): List<AmbientStreamStation> {
        val raw = runCatching {
            val resp = httpClient.get(SOMAFM_CHANNELS_URL) {
                header(HttpHeaders.UserAgent, USER_AGENT)
            }
            if (resp.status.isSuccess()) resp.bodyAsText() else ""
        }.getOrDefault("")
        return AmbientStreamParser.parseSomaFmChannels(raw, channelId)
    }

    private suspend fun fetchRadioBrowser(tag: String, nameFallback: String): List<AmbientStreamStation> {
        for (mirror in RADIO_BROWSER_MIRRORS) {
            val byTag = runCatching {
                val resp = httpClient.get(mirror) {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("tag", tag)
                    parameter("hidebroken", "true")
                    parameter("lastcheckok", "1")
                    parameter("order", "clickcount")
                    parameter("reverse", "true")
                    parameter("limit", "15")
                }
                if (resp.status.isSuccess()) AmbientStreamParser.parseRadioBrowserStations(resp.bodyAsText())
                else emptyList()
            }.getOrDefault(emptyList())
            if (byTag.isNotEmpty()) return byTag

            val byName = runCatching {
                val resp = httpClient.get(mirror) {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("name", nameFallback)
                    parameter("hidebroken", "true")
                    parameter("lastcheckok", "1")
                    parameter("order", "clickcount")
                    parameter("reverse", "true")
                    parameter("limit", "15")
                }
                if (resp.status.isSuccess()) AmbientStreamParser.parseRadioBrowserStations(resp.bodyAsText())
                else emptyList()
            }.getOrDefault(emptyList())
            if (byName.isNotEmpty()) return byName
        }
        return emptyList()
    }

    companion object {
        private const val SOMAFM_CHANNELS_URL = "https://api.somafm.com/channels.json"
        private const val USER_AGENT = "LumiHome/1.0"
        private const val MAX_FAILOVER_RETRIES = 4
        private val RADIO_BROWSER_MIRRORS = listOf(
            "https://de1.api.radio-browser.info/json/stations/search",
            "https://at1.api.radio-browser.info/json/stations/search",
        )
    }
}
