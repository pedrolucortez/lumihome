package com.personalcontrol.center.integrations.spotify

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

sealed interface TrackLyricsState {
    data object Idle : TrackLyricsState
    data object Loading : TrackLyricsState
    data class Loaded(
        val trackKey: String,
        val syncedLines: List<LyricLine>,
        val plainLines: List<String>,
        val instrumental: Boolean,
    ) : TrackLyricsState
    data object NotFound : TrackLyricsState
}

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val METADATA_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*]$""")
    private val PAREN_SUFFIX_REGEX = Regex(
        """\s*[\(\[](?:feat\.?|ft\.?|with|ao vivo|live|remaster(?:ed)?|acoustic|ac[uú]stic[oa]|deluxe|version|vers[aã]o|edit|radio edit|explicit|clean|bonus).*?[\)\]]\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val DASH_SUFFIX_REGEX = Regex(
        """\s+-\s+(?:remaster(?:ed)?|ao vivo|live|acoustic|ac[uú]stic[oa]|radio edit|single version|album version|deluxe|bonus|feat\.?|ft\.?).*$""",
        RegexOption.IGNORE_CASE,
    )
    private val ARTIST_SPLIT_REGEX = Regex("""(?:\s*[,;&/]\s*|\s+(?:feat\.?|ft\.?|x|with)\s+)""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { originalLine ->
            val line = originalLine.trim()
            if (line.isEmpty()) return@forEach
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) {
                if (METADATA_TAG_REGEX.matches(line)) return@forEach
                return@forEach
            }
            val lyricText = line.replace(TIMESTAMP_REGEX, "").trim()
            if (lyricText.isEmpty()) return@forEach
            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                result += LyricLine(
                    timeMs = minutes * 60_000L + seconds * 1_000L + millis,
                    text = lyricText,
                )
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        val target = positionMs + 250L
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= target) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun visibleWindow(
        totalLines: Int,
        activeIndex: Int,
        above: Int = 2,
        below: Int = 3,
    ): IntRange {
        if (totalLines <= 0) return IntRange.EMPTY
        val windowSize = (above + 1 + below).coerceAtLeast(1)
        val focus = activeIndex.coerceIn(0, totalLines - 1)
        var start = (focus - above).coerceAtLeast(0)
        val end = (start + windowSize - 1).coerceAtMost(totalLines - 1)
        start = (end - windowSize + 1).coerceAtLeast(0)
        return start..end
    }

    fun cleanTrackTitle(raw: String): String {
        var cleaned = raw.trim()
        while (true) {
            val next = cleaned
                .replace(PAREN_SUFFIX_REGEX, "")
                .replace(DASH_SUFFIX_REGEX, "")
                .trim()
            if (next == cleaned || next.isEmpty()) break
            cleaned = next
        }
        return cleaned.ifEmpty { raw.trim() }
    }

    fun primaryArtist(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val first = trimmed.split(ARTIST_SPLIT_REGEX, limit = 2).firstOrNull()?.trim().orEmpty()
        return first.ifEmpty { trimmed }
    }
}

@Serializable
private data class LrcLibDto(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

/**
 * Fetches synchronized (LRC) and plain lyrics from the free public LRCLIB API (no API key required).
 */
@Singleton
class SpotifyLyricsClient @Inject constructor(
    private val httpClient: HttpClient,
) {
    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, TrackLyricsState>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TrackLyricsState>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    suspend fun fetchLyrics(
        trackName: String,
        artistName: String,
        albumName: String,
        durationMs: Long,
    ): TrackLyricsState {
        val cleanTrack = trackName.trim()
        val cleanArtist = artistName.trim()
        if (cleanTrack.isEmpty()) return TrackLyricsState.NotFound

        val cacheKey = "${cleanTrack.lowercase()}|${cleanArtist.lowercase()}"
        synchronized(cacheLock) {
            cache[cacheKey]?.let { return it }
        }

        val durationSec = (durationMs / 1_000L).takeIf { it > 0L }
        var hadNetworkError = false

        // 1. Exact lookup via /api/get
        val exact = runCatching {
            val response = httpClient.get("$BASE_URL/api/get") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                parameter("track_name", cleanTrack)
                if (cleanArtist.isNotEmpty()) parameter("artist_name", cleanArtist)
                if (albumName.isNotBlank()) parameter("album_name", albumName.trim())
                if (durationSec != null) parameter("duration", durationSec.toString())
            }
            when {
                response.status == HttpStatusCode.NotFound -> null
                response.status.isSuccess() -> response.body<LrcLibDto>()
                else -> {
                    hadNetworkError = response.status.value >= 500
                    null
                }
            }
        }.onFailure { hadNetworkError = true }.getOrNull()

        toLoadedState(cacheKey, exact)?.let { loaded ->
            putCache(cacheKey, loaded)
            return loaded
        }

        // 2. Fallback search with cleaned title & primary artist
        val simplifiedTitle = LrcParser.cleanTrackTitle(cleanTrack)
        val firstArtist = LrcParser.primaryArtist(cleanArtist)
        val searchCandidates = runCatching {
            val response = httpClient.get("$BASE_URL/api/search") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                parameter("track_name", simplifiedTitle)
                if (firstArtist.isNotEmpty()) parameter("artist_name", firstArtist)
            }
            if (response.status.isSuccess()) {
                response.body<List<LrcLibDto>>()
            } else {
                hadNetworkError = hadNetworkError || response.status.value >= 500
                emptyList()
            }
        }.onFailure { hadNetworkError = true }.getOrDefault(emptyList())

        pickBestMatch(searchCandidates, durationSec)?.let { dto ->
            toLoadedState(cacheKey, dto)?.let { loaded ->
                putCache(cacheKey, loaded)
                return loaded
            }
        }

        // 3. Fallback free-text query when cleaned differs from exact
        val query = listOf(simplifiedTitle, firstArtist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isNotBlank() && (simplifiedTitle != cleanTrack || firstArtist != cleanArtist)) {
            val freeCandidates = runCatching {
                val response = httpClient.get("$BASE_URL/api/search") {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("q", query)
                }
                if (response.status.isSuccess()) {
                    response.body<List<LrcLibDto>>()
                } else {
                    hadNetworkError = hadNetworkError || response.status.value >= 500
                    emptyList()
                }
            }.onFailure { hadNetworkError = true }.getOrDefault(emptyList())

            pickBestMatch(freeCandidates, durationSec)?.let { dto ->
                toLoadedState(cacheKey, dto)?.let { loaded ->
                    putCache(cacheKey, loaded)
                    return loaded
                }
            }
        }

        if (!hadNetworkError) {
            putCache(cacheKey, TrackLyricsState.NotFound)
        }
        return TrackLyricsState.NotFound
    }

    private fun pickBestMatch(candidates: List<LrcLibDto>, durationSec: Long?): LrcLibDto? {
        if (candidates.isEmpty()) return null
        val target = durationSec?.toDouble()
        val withSynced = candidates.filter { !it.syncedLyrics.isNullOrBlank() }
        if (withSynced.isNotEmpty()) {
            return if (target != null) {
                withSynced.minByOrNull { abs((it.duration ?: target) - target) }
            } else {
                withSynced.first()
            }
        }
        val withPlain = candidates.filter { !it.plainLyrics.isNullOrBlank() }
        if (withPlain.isNotEmpty()) {
            return if (target != null) {
                withPlain.minByOrNull { abs((it.duration ?: target) - target) }
            } else {
                withPlain.first()
            }
        }
        return candidates.firstOrNull { it.instrumental }
    }

    private fun toLoadedState(trackKey: String, dto: LrcLibDto?): TrackLyricsState.Loaded? {
        if (dto == null) return null
        val synced = dto.syncedLyrics?.let(LrcParser::parse).orEmpty()
        val plain = dto.plainLyrics
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toList()
            .orEmpty()
        if (synced.isEmpty() && plain.isEmpty() && !dto.instrumental) return null
        return TrackLyricsState.Loaded(
            trackKey = trackKey,
            syncedLines = synced,
            plainLines = plain,
            instrumental = dto.instrumental,
        )
    }

    private fun putCache(key: String, state: TrackLyricsState) {
        synchronized(cacheLock) {
            cache[key] = state
        }
    }

    companion object {
        private const val BASE_URL = "https://lrclib.net"
        private const val USER_AGENT = "LumiHome/1.0 (https://github.com/pedrolucortez/lumihome)"
        private const val MAX_CACHE_ENTRIES = 40
    }
}
