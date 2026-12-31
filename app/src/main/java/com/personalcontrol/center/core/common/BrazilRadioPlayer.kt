package com.personalcontrol.center.core.common

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

enum class BrazilRadioCategory(
    val id: String,
    val label: String,
    val apiTag: String?,
) {
    POPULAR("popular", "Populares", null),
    FAVORITES("favorites", "Favoritas", null),
    NEWS("news", "Notícias", "news"),
    MPB("mpb", "MPB", "mpb"),
    SERTANEJO("sertanejo", "Sertanejo", "sertanejo"),
    POP_ROCK("rock", "Pop/Rock", "rock"),
    SPORTS("sports", "Esportes", "sport"),
    LOUNGE("lounge", "Lounge", "lounge"),
}

data class BrazilRadioStation(
    val id: String,
    val name: String,
    val url: String,
    val favicon: String = "",
    val state: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val clicks: Int = 0,
)

data class BrazilRadioState(
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val loadingList: Boolean = false,
    val category: BrazilRadioCategory = BrazilRadioCategory.POPULAR,
    val stations: List<BrazilRadioStation> = emptyList(),
    val favorites: List<BrazilRadioStation> = emptyList(),
    val currentStation: BrazilRadioStation? = null,
    val nowPlayingTitle: String? = null,
    val searchQuery: String = "",
    val volume: Float = 0.85f,
    val error: String? = null,
) {
    fun isFavorite(station: BrazilRadioStation): Boolean =
        favorites.any { it.id == station.id || it.url == station.url }
}

/** Pure parser and persistence helper for Brazilian Radio-Browser API data (JVM unit-testable, R8-safe). */
object BrazilRadioParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val legacyPlaylistRegex = Regex("""\.(?:pls|m3u|asx|xspf)(?:\?.*)?$""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")

    fun parseStations(
        rawJson: String,
        filterForeignLanguage: Boolean = false,
    ): List<BrazilRadioStation> = runCatching {
        val array = json.parseToJsonElement(rawJson).jsonArray
        data class Candidate(val station: BrazilRadioStation, val isLegacyPlaylist: Boolean)
        val candidates = array.mapNotNull { element ->
            val obj = element.jsonObject
            val lastCheckOk = obj["lastcheckok"]?.jsonPrimitive?.intOrNull ?: 1
            if (lastCheckOk == 0) return@mapNotNull null

            val language = obj["language"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().lowercase()
            if (filterForeignLanguage && language.isNotEmpty()) {
                val isPortuguese = language.contains("portug") ||
                    language.contains("brasil") ||
                    language.contains("brazil") ||
                    Regex("""\bpt\b""").containsMatchIn(language)
                if (!isPortuguese) return@mapNotNull null
            }

            val resolved = obj["url_resolved"]?.jsonPrimitive?.content?.trim().orEmpty()
            val rawUrl = obj["url"]?.jsonPrimitive?.content?.trim().orEmpty()
            val url = resolved.ifBlank { rawUrl }
            if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
                return@mapNotNull null
            }

            val name = obj["name"]?.jsonPrimitive?.content
                ?.replace(whitespaceRegex, " ")
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?.take(54)
                ?: return@mapNotNull null

            val rawFavicon = obj["favicon"]?.jsonPrimitive?.content?.trim().orEmpty()
            val favicon = rawFavicon.takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()

            val state = obj["state"]?.jsonPrimitive?.content
                ?.replace(whitespaceRegex, " ")
                ?.trim()
                ?.take(28)
                .orEmpty()

            val tags = obj["tags"]?.jsonPrimitive?.content
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinctBy { it.lowercase() }
                ?.take(3)
                ?.joinToString(" · ")
                .orEmpty()

            val bitrate = (obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0)
            val clicks = (obj["clickcount"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0)
            val id = obj["stationuuid"]?.jsonPrimitive?.content?.trim()?.takeIf(String::isNotBlank) ?: url

            val isLegacyPlaylist = legacyPlaylistRegex.containsMatchIn(url)
            Candidate(
                station = BrazilRadioStation(
                    id = id,
                    name = name,
                    url = url,
                    favicon = favicon,
                    state = state,
                    tags = tags,
                    bitrate = bitrate,
                    clicks = clicks,
                ),
                isLegacyPlaylist = isLegacyPlaylist,
            )
        }

        val sorted = candidates.sortedWith(
            compareBy<Candidate> { it.isLegacyPlaylist }
                .thenByDescending { it.station.clicks }
                .thenByDescending { it.station.bitrate },
        )

        val seenUrls = HashSet<String>()
        val seenNames = HashSet<String>()
        val result = ArrayList<BrazilRadioStation>(30)
        for (candidate in sorted) {
            val st = candidate.station
            val normName = st.name.lowercase()
            if (seenUrls.add(st.url) && seenNames.add(normName)) {
                result.add(st)
                if (result.size >= 30) break
            }
        }
        result
    }.getOrDefault(emptyList())

    fun serializeStations(list: List<BrazilRadioStation>): String =
        buildJsonArray {
            list.forEach { st -> add(stationToJson(st)) }
        }.toString()

    fun deserializeStations(raw: String?): List<BrazilRadioStation> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = json.parseToJsonElement(raw) as? JsonArray ?: return@runCatching emptyList()
            arr.mapNotNull { el ->
                stationFromJson(el as? JsonObject)
            }
        }.getOrDefault(emptyList())
    }

    fun stationToJson(st: BrazilRadioStation): JsonObject = buildJsonObject {
        put("id", st.id)
        put("name", st.name)
        put("url", st.url)
        put("favicon", st.favicon)
        put("state", st.state)
        put("tags", st.tags)
        put("bitrate", st.bitrate)
        put("clicks", st.clicks)
    }

    fun stationFromJson(obj: JsonObject?): BrazilRadioStation? {
        if (obj == null) return null
        val url = obj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (url.isEmpty() || name.isEmpty()) return null
        return BrazilRadioStation(
            id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim()?.ifEmpty { url } ?: url,
            name = name,
            url = url,
            favicon = obj["favicon"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            state = obj["state"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            tags = obj["tags"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            bitrate = (obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
            clicks = (obj["clicks"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
        )
    }

    fun parseSingleStation(raw: String?): BrazilRadioStation? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            stationFromJson(json.parseToJsonElement(raw) as? JsonObject)
        }.getOrNull()
    }
}

/**
 * Live Brazilian radio player backed by the public Radio-Browser API (`countrycode=BR`)
 * and Media3 ExoPlayer with automatic mirror/stream failover and persistent favorites.
 */
@Singleton
class BrazilRadioPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val categoryCache = mutableMapOf<BrazilRadioCategory, List<BrazilRadioStation>>()

    private var player: ExoPlayer? = null
    private var fetchJob: Job? = null
    private var consecutiveErrors: Int = 0
    private var lastLoadedCategory: BrazilRadioCategory = BrazilRadioCategory.POPULAR

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<BrazilRadioState> = _state.asStateFlow()

    private fun loadInitialState(): BrazilRadioState {
        val favorites = BrazilRadioParser.deserializeStations(prefs.getString(KEY_FAVORITES, null))
        val savedLast = BrazilRadioParser.parseSingleStation(prefs.getString(KEY_LAST_STATION, null))
        val lastStation = savedLast?.takeUnless { st ->
            st.url.contains("vip-radios.fm", ignoreCase = true) ||
                st.name.equals("Smooth Jazz Lounge", ignoreCase = true)
        }
        val volume = prefs.getFloat(KEY_VOLUME, 0.85f).coerceIn(0.05f, 1f)
        return BrazilRadioState(
            favorites = favorites,
            currentStation = lastStation,
            volume = volume,
        )
    }

    fun ensureLoaded() {
        val current = _state.value
        if (current.stations.isEmpty() && !current.loadingList) {
            selectCategory(current.category, force = false)
        }
    }

    fun selectCategory(category: BrazilRadioCategory, force: Boolean = false) {
        lastLoadedCategory = category
        if (category == BrazilRadioCategory.FAVORITES) {
            fetchJob?.cancel()
            _state.update {
                it.copy(
                    category = category,
                    searchQuery = "",
                    stations = it.favorites,
                    loadingList = false,
                    error = if (it.favorites.isEmpty()) "Nenhuma rádio favorita ainda" else null,
                )
            }
            return
        }

        val cached = if (!force) categoryCache[category] else null
        if (!cached.isNullOrEmpty()) {
            fetchJob?.cancel()
            _state.update {
                it.copy(
                    category = category,
                    searchQuery = "",
                    stations = cached,
                    loadingList = false,
                    error = null,
                )
            }
            return
        }

        fetchJob?.cancel()
        _state.update {
            it.copy(
                category = category,
                searchQuery = "",
                loadingList = true,
                error = null,
            )
        }
        fetchJob = scope.launch {
            try {
                val list = fetchBrazilianStations(tag = category.apiTag, query = null)
                if (list.isNotEmpty()) {
                    categoryCache[category] = list
                }
                _state.update { current ->
                    val fallbackStation = current.currentStation ?: list.firstOrNull()
                    current.copy(
                        stations = list,
                        currentStation = fallbackStation,
                        loadingList = false,
                        error = if (list.isEmpty()) "Nenhuma emissora encontrada" else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(loadingList = false, error = "Falha ao carregar rádios")
                }
            }
        }
    }

    fun search(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            selectCategory(lastLoadedCategory, force = false)
            return
        }
        fetchJob?.cancel()
        _state.update {
            it.copy(
                searchQuery = clean,
                loadingList = true,
                error = null,
            )
        }
        fetchJob = scope.launch {
            try {
                val list = fetchBrazilianStations(tag = null, query = clean)
                _state.update {
                    it.copy(
                        stations = list,
                        loadingList = false,
                        error = if (list.isEmpty()) "Nenhuma rádio encontrada para \"$clean\"" else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(loadingList = false, error = "Erro ao buscar emissoras")
                }
            }
        }
    }

    fun playStation(station: BrazilRadioStation) {
        consecutiveErrors = 0
        startStationInternal(station)
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.playing || current.buffering) {
            stop()
            return
        }
        val target = current.currentStation ?: current.stations.firstOrNull()
        if (target != null) {
            playStation(target)
        } else {
            fetchJob?.cancel()
            _state.update { it.copy(loadingList = true, error = null) }
            fetchJob = scope.launch {
                try {
                    val list = fetchBrazilianStations(tag = null, query = null)
                    if (list.isNotEmpty()) {
                        categoryCache[BrazilRadioCategory.POPULAR] = list
                        _state.update {
                            it.copy(
                                category = BrazilRadioCategory.POPULAR,
                                stations = list,
                                loadingList = false,
                            )
                        }
                        playStation(list.first())
                    } else {
                        _state.update { it.copy(loadingList = false, error = "Sem rádios disponíveis") }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    _state.update { it.copy(loadingList = false, error = "Falha ao conectar rádio") }
                }
            }
        }
    }

    fun nextStation() {
        val current = _state.value
        val list = if (current.favorites.size > 1 && current.searchQuery.isEmpty()) {
            current.favorites
        } else {
            current.stations.ifEmpty { current.favorites }
        }
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == current.currentStation?.id || it.url == current.currentStation?.url }
        val nextIdx = if (idx >= 0) (idx + 1) % list.size else 0
        playStation(list[nextIdx])
    }

    fun previousStation() {
        val current = _state.value
        val list = if (current.favorites.size > 1 && current.searchQuery.isEmpty()) {
            current.favorites
        } else {
            current.stations.ifEmpty { current.favorites }
        }
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == current.currentStation?.id || it.url == current.currentStation?.url }
        val prevIdx = if (idx >= 0) (idx - 1 + list.size) % list.size else list.lastIndex
        playStation(list[prevIdx])
    }

    fun toggleFavorite(station: BrazilRadioStation) {
        val currentFavs = _state.value.favorites
        val exists = currentFavs.any { it.id == station.id || it.url == station.url }
        val updatedFavs = if (exists) {
            currentFavs.filterNot { it.id == station.id || it.url == station.url }
        } else {
            listOf(station) + currentFavs
        }
        prefs.edit().putString(KEY_FAVORITES, BrazilRadioParser.serializeStations(updatedFavs)).apply()
        _state.update { state ->
            val newStations = if (state.category == BrazilRadioCategory.FAVORITES && state.searchQuery.isEmpty()) {
                updatedFavs
            } else {
                state.stations
            }
            val newError = if (state.category == BrazilRadioCategory.FAVORITES && updatedFavs.isEmpty()) {
                "Nenhuma rádio favorita ainda"
            } else {
                state.error
            }
            state.copy(
                favorites = updatedFavs,
                stations = newStations,
                error = newError,
            )
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0.05f, 1f)
        prefs.edit().putFloat(KEY_VOLUME, clamped).apply()
        _state.update { it.copy(volume = clamped) }
        scope.launch {
            player?.volume = clamped
        }
    }

    fun stop() {
        consecutiveErrors = 0
        _state.update {
            it.copy(
                playing = false,
                buffering = false,
                nowPlayingTitle = null,
                error = null,
            )
        }
        scope.launch {
            runCatching {
                player?.stop()
                player?.clearMediaItems()
            }
        }
    }

    private fun startStationInternal(station: BrazilRadioStation) {
        prefs.edit().putString(KEY_LAST_STATION, BrazilRadioParser.stationToJson(station).toString()).apply()
        scope.launch {
            val exo = ensurePlayer()
            _state.update {
                it.copy(
                    currentStation = station,
                    playing = true,
                    buffering = true,
                    nowPlayingTitle = null,
                    error = null,
                )
            }
            exo.volume = _state.value.volume
            exo.setMediaItem(MediaItem.fromUri(station.url))
            exo.prepare()
            exo.playWhenReady = true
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
                            _state.update { it.copy(buffering = true) }
                        }
                    }
                    Player.STATE_READY -> {
                        consecutiveErrors = 0
                        _state.update { it.copy(buffering = false, error = null) }
                    }
                    Player.STATE_ENDED -> {
                        if (_state.value.playing && _state.value.stations.size > 1) {
                            nextStation()
                        } else {
                            _state.update { it.copy(playing = false, buffering = false) }
                        }
                    }
                    else -> Unit
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && _state.value.playing) {
                    _state.update { it.copy(playing = false, buffering = false) }
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                val title = mediaMetadata.title?.toString()?.trim().orEmpty()
                val artist = mediaMetadata.artist?.toString()?.trim().orEmpty()
                val combined = when {
                    title.isNotEmpty() && artist.isNotEmpty() && !title.contains(artist, ignoreCase = true) ->
                        "$artist — $title"
                    title.isNotEmpty() -> title
                    artist.isNotEmpty() -> artist
                    else -> null
                }
                if (!combined.isNullOrBlank()) {
                    _state.update { it.copy(nowPlayingTitle = combined.take(90)) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!_state.value.playing) return
                consecutiveErrors += 1
                val list = _state.value.stations
                if (list.size > 1 && consecutiveErrors < minOf(list.size, MAX_FAILOVER_RETRIES)) {
                    val idx = list.indexOfFirst { it.id == _state.value.currentStation?.id }
                    val nextIdx = if (idx >= 0) (idx + 1) % list.size else 0
                    startStationInternal(list[nextIdx])
                } else {
                    _state.update {
                        it.copy(
                            playing = false,
                            buffering = false,
                            error = "Emissora indisponível",
                        )
                    }
                }
            }
        })
        player = built
        return built
    }

    private suspend fun fetchBrazilianStations(
        tag: String?,
        query: String?,
    ): List<BrazilRadioStation> = withContext(Dispatchers.IO) {
        val filterForeign = query.isNullOrBlank()
        for (mirror in RADIO_BROWSER_MIRRORS) {
            val result = runCatching {
                val response = httpClient.get(mirror) {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("countrycode", "BR")
                    parameter("hidebroken", "true")
                    parameter("lastcheckok", "1")
                    parameter("order", "clickcount")
                    parameter("reverse", "true")
                    parameter("limit", "60")
                    if (!tag.isNullOrBlank()) parameter("tag", tag)
                    if (!query.isNullOrBlank()) parameter("name", query)
                }
                if (response.status.isSuccess()) {
                    BrazilRadioParser.parseStations(
                        rawJson = response.bodyAsText(),
                        filterForeignLanguage = filterForeign,
                    )
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
            if (result.isNotEmpty()) return@withContext result
        }
        if (!query.isNullOrBlank()) {
            CURATED_BRAZIL_FALLBACK.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.tags.contains(query, ignoreCase = true) ||
                    it.state.contains(query, ignoreCase = true)
            }
        } else {
            CURATED_BRAZIL_FALLBACK
        }
    }

    companion object {
        private const val PREFS_NAME = "lumi_brazil_radio"
        private const val KEY_FAVORITES = "favorites_json"
        private const val KEY_LAST_STATION = "last_station_json"
        private const val KEY_VOLUME = "volume"
        private const val USER_AGENT = "LumiHome/1.0"
        private const val MAX_FAILOVER_RETRIES = 3
        private val RADIO_BROWSER_MIRRORS = listOf(
            "https://de1.api.radio-browser.info/json/stations/search",
            "https://de2.api.radio-browser.info/json/stations/search",
            "https://at1.api.radio-browser.info/json/stations/search",
            "https://fi1.api.radio-browser.info/json/stations/search",
        )
        private val CURATED_BRAZIL_FALLBACK = listOf(
            BrazilRadioStation(
                id = "8e9b5ba4-dcc1-4dad-8ddf-e7cc04c33a00",
                name = "Rádio Jovem Pan 100.9 FM",
                url = "https://stream.zeno.fm/c45wbq2us3buv",
                state = "São Paulo",
                tags = "pop · hits · notícias",
                bitrate = 128,
            ),
            BrazilRadioStation(
                id = "3453d39d-ddc7-4995-a1a3-a0668d6da794",
                name = "Rádio Mix 106.3 FM",
                url = "https://playerservices.streamtheworld.com/api/livestream-redirect/MIXFM_SAOPAULOAAC.aac",
                state = "São Paulo",
                tags = "pop · rock · hits",
                bitrate = 64,
            ),
            BrazilRadioStation(
                id = "52994d67-31ea-448f-b6bc-7eaeb6a3504b",
                name = "CBN São Paulo",
                url = "https://playerservices.streamtheworld.com/api/livestream-redirect/CBN_SPAAC.aac",
                state = "São Paulo",
                tags = "news · jornalismo",
                bitrate = 128,
            ),
            BrazilRadioStation(
                id = "4a17b7fa-42a0-4c32-bdc6-dc1c59066c96",
                name = "BandNews FM SP",
                url = "https://playerservices.streamtheworld.com/api/livestream-redirect/BANDNEWSFM_SPAAC.m3u8",
                state = "São Paulo",
                tags = "news · jornalismo",
                bitrate = 64,
            ),
            BrazilRadioStation(
                id = "02fb63e7-410d-4dcb-a85f-1665cbd67a83",
                name = "Rádio Gaúcha 93.7 FM",
                url = "https://liverdgaupoa.rbsdirect.com.br/primary/gaucha_rbs.sdp/playlist.m3u8",
                state = "Rio Grande do Sul",
                tags = "news · esportes",
                bitrate = 128,
            ),
            BrazilRadioStation(
                id = "e5844d74-ce83-4e37-9b01-006b07c649e0",
                name = "Rádio Itatiaia 95.7 FM",
                url = "https://8903.brasilstream.com.br/stream",
                state = "Minas Gerais",
                tags = "news · esportes",
                bitrate = 64,
            ),
            BrazilRadioStation(
                id = "84a51775-4137-48c8-b72b-85f4b5edc7e5",
                name = "Super Rádio Tupi 96.5 FM",
                url = "https://8923.brasilstream.com.br/stream",
                state = "Rio de Janeiro",
                tags = "news · variedades",
                bitrate = 32,
            ),
            BrazilRadioStation(
                id = "531fced7-b22b-11e8-afe1-52543be04c81",
                name = "Antena 1 FM 94.7 São Paulo",
                url = "http://antena1.newradio.it/stream",
                state = "São Paulo",
                tags = "pop · adult contemporary",
                bitrate = 96,
            ),
        )
    }
}
