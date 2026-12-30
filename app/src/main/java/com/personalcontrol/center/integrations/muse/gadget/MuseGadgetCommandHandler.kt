package com.personalcontrol.center.integrations.muse.gadget

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.speech.tts.TextToSpeech
import android.util.Log
import com.personalcontrol.center.core.common.PomodoroController
import com.personalcontrol.center.core.database.MuseAlertEntity
import com.personalcontrol.center.core.database.MuseDao
import com.personalcontrol.center.feature.lumihome.HomeEntity
import com.personalcontrol.center.feature.lumihome.LumiHomeRepository
import com.personalcontrol.center.feature.lumihome.LumiToolsController
import com.personalcontrol.center.feature.lumihome.SmartThingsClimateRepository
import com.personalcontrol.center.feature.lumihome.formatStopwatch
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

data class FilteredHomeStates(
    val items: List<HomeEntity>,
    val totalMatched: Int,
)

/** Accent-insensitive search and domain filter for Muse `home.states`. */
object MuseHomeStatesFilter {
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val WHITESPACE = Regex("\\s+")

    fun normalize(text: String): String =
        Normalizer.normalize(text.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")

    fun filter(
        entities: List<HomeEntity>,
        entityId: String = "",
        query: String = "",
        domain: String = "",
        limit: Int = 50,
    ): FilteredHomeStates {
        val exactId = entityId.trim()
        if (exactId.isNotEmpty()) {
            val matches = entities.filter { it.id.equals(exactId, ignoreCase = true) }
            return FilteredHomeStates(matches.take(limit), matches.size)
        }
        val cleanDomain = domain.trim().lowercase(Locale.ROOT).removeSuffix(".")
        val normQuery = normalize(query)
        val normQuerySnake = normQuery.replace(WHITESPACE, "_")
        val matches = entities.filter { entity ->
            val domainOk = cleanDomain.isEmpty() || entity.domain.equals(cleanDomain, ignoreCase = true)
            val queryOk = normQuery.isEmpty() ||
                normalize(entity.name).contains(normQuery) ||
                normalize(entity.id).contains(normQuery) ||
                normalize(entity.id).contains(normQuerySnake)
            domainOk && queryOk
        }
        return FilteredHomeStates(matches.take(limit), matches.size)
    }
}

@Serializable
data class MuseCardButton(
    val id: String,
    val label: String,
)

@Serializable
data class MuseScreenCard(
    val id: String,
    val title: String,
    val text: String,
    val imageUrl: String? = null,
    val buttons: List<MuseCardButton> = emptyList(),
    val expiresAtMs: Long? = null,
    val html: String? = null,
    val fullscreen: Boolean = false,
)

data class MuseReplyCard(
    val id: String,
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long,
)

/** Reading-time floor and ceiling used for Muse reply cards and timed `screen.show` cards. */
internal object MuseReadingTime {
    const val MIN_SECONDS = 30
    const val MAX_SECONDS = 300
    const val CHARS_PER_SECOND = 12

    fun readingSecondsFor(text: String): Int {
        val chars = text.trim().length
        val computed = ceil(chars / CHARS_PER_SECOND.toDouble()).toInt()
        return computed.coerceIn(MIN_SECONDS, MAX_SECONDS)
    }

    fun effectiveScreenShowTtlSeconds(requestedTtlSeconds: Int?, text: String): Int? {
        if (requestedTtlSeconds == null) return null
        val clamped = requestedTtlSeconds.coerceIn(1, 86_400)
        if (text.isBlank()) return clamped
        return maxOf(clamped, readingSecondsFor(text))
    }
}

/** Normalizes raw SVG or HTML fragments into a viewport-sized transparent HTML5 document. */
internal object MuseHtmlNormalizer {
    private const val VIEWPORT_META =
        "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no\">"
    private const val FALLBACK_SVG_STYLE =
        "<style>html,body{background:transparent!important;margin:0;padding:0;overflow:hidden;}" +
            "svg{max-width:92vw;max-height:86vh;display:block;}" +
            "svg:not([width]):not([height]){width:min(76vw,76vh);height:min(76vw,76vh);}</style>"

    fun normalize(rawHtml: String?, rawSvg: String?): String? {
        val html = rawHtml?.trim()?.takeIf { it.isNotEmpty() }
        val svg = rawSvg?.trim()?.takeIf { it.isNotEmpty() }
        val source = html ?: svg ?: return null
        val lower = source.lowercase(Locale.ROOT)
        if (!lower.contains("<html")) {
            return "<!doctype html><html><head><meta charset=\"utf-8\">$VIEWPORT_META" +
                "<style>html,body{margin:0;padding:0;width:100%;height:100%;background:transparent;overflow:hidden;" +
                "display:flex;align-items:center;justify-content:center;}" +
                "svg{max-width:92vw;max-height:86vh;display:block;}" +
                "svg:not([width]):not([height]){width:min(76vw,76vh);height:min(76vw,76vh);}</style>" +
                "</head><body>$source</body></html>"
        }
        val injection = buildString {
            if (!lower.contains("name=\"viewport\"") && !lower.contains("name='viewport'")) append(VIEWPORT_META)
            append(FALLBACK_SVG_STYLE)
        }
        val headCloseIdx = lower.indexOf("</head>")
        if (headCloseIdx >= 0) {
            return source.substring(0, headCloseIdx) + injection + source.substring(headCloseIdx)
        }
        val bodyOpenIdx = lower.indexOf("<body")
        if (bodyOpenIdx >= 0) {
            return source.substring(0, bodyOpenIdx) + "<head>$injection</head>" + source.substring(bodyOpenIdx)
        }
        return injection + source
    }
}

/**
 * Executes Muse `link.invoke` commands directly against the Painel's native services.
 */
@Singleton
class MuseGadgetCommandHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val lumiHomeRepository: LumiHomeRepository,
    private val smartThingsRepository: SmartThingsClimateRepository,
    private val spotifyBridge: SpotifyLocalMediaBridge,
    private val pomodoroController: PomodoroController,
    private val toolsController: LumiToolsController,
    private val museDao: MuseDao,
) {
    @Volatile var allowHomeControlProvider: () -> Boolean = { false }
    @Volatile var activeCardGetter: () -> MuseScreenCard? = { null }
    @Volatile var onShowCard: (MuseScreenCard) -> Unit = {}
    @Volatile var onClearCard: () -> Unit = {}
    @Volatile var onNavigate: (String) -> Unit = {}
    @Volatile var connectionStatusProvider: () -> String = { "unknown" }
    @Volatile var standbyActiveProvider: () -> Boolean = { false }
    @Volatile var restDisplayModeProvider: () -> String = { "background" }

    private val ttsLock = Any()
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false

    fun commandsV2(): JsonObject = buildJsonObject {
        put("device.guide", spec("Read instructions about this Lumi Home Panel and its capabilities."))
        put("device.capabilities", spec("Discover this Lumi Home Panel's features and readiness."))
        put("device.status", spec("Actual Muse connection state and active card summary; no credentials."))
        put(
            "screen.show",
            spec(
                description = "Show content on the Lumi Home Panel. In Muse Rest Mode you own the canvas: use html or svg (with transparent/dark background and fullscreen=true, omitting ttl_s) to render your own animated eyes, face, or visuals, or use title/text/image/buttons for cards.",
                optional = mapOf(
                    "title" to field("string", "Card title."),
                    "text" to field("string", "Card body text."),
                    "image" to field("string", "Optional HTTPS/HTTP URL or data:image/... base64 URI."),
                    "html" to field("string", "Self-contained HTML/CSS/SVG/JS rendered on transparent dark background (ideal for your animated eyes/face or custom UI)."),
                    "svg" to field("string", "Raw <svg>...</svg> markup centered on transparent background."),
                    "fullscreen" to field("boolean", "Fill the Muse standby canvas edge-to-edge without a card frame (defaults to true for html/svg without title/text/buttons)."),
                    "buttons" to field("array", "Up to 6 objects with id and label."),
                    "ttl_s" to field("integer", "Auto-hide after 1..86400 seconds. Omit to persist."),
                ),
            ),
        )
        put("screen.clear", spec("Dismiss the active card on the Lumi Home Panel."))
        put("screen.status", spec("Read the currently shown card on the panel."))
        put(
            "speech.say",
            spec(
                description = "Speak text using Android TTS on the panel.",
                required = mapOf("text" to field("string", "Text to speak.")),
                optional = mapOf(
                    "language" to field("string", "BCP-47 tag, default pt-BR."),
                    "rate" to field("number", "Speech rate 0.5..2.0."),
                ),
            ),
        )
        put("speech.stop", spec("Stop speaking."))
        put("speech.status", spec("Read Android TTS readiness."))
        put(
            "timer.set",
            spec(
                description = "Start a countdown timer on the Lumi Home Panel and open the timer screen automatically.",
                required = mapOf("seconds" to field("integer", "Duration 1..86399 seconds.")),
                optional = mapOf("label" to field("string", "Optional label.")),
            ),
        )
        put(
            "timer.control",
            spec(
                description = "Control or inspect the countdown timer (pause, resume, reset, status). Resuming opens the timer screen.",
                required = mapOf("action" to field("string", "pause, resume, reset, status.")),
            ),
        )
        put(
            "stopwatch.control",
            spec(
                description = "Control or inspect the stopwatch on the Lumi Home Panel (start, pause, reset, status). Starting opens the stopwatch screen automatically.",
                required = mapOf("action" to field("string", "start, pause, reset, status.")),
                optional = mapOf("reset" to field("boolean", "When action=start, reset elapsed time to zero before starting.")),
            ),
        )
        put(
            "panel.open",
            spec(
                description = "Navigate the Lumi Home Panel to a specific screen.",
                required = mapOf("screen" to field("string", "timer, stopwatch, musica, casa, inicio, cameras, clima, calculadora, muse.")),
            ),
        )
        put("home.status", spec("Home Assistant & SmartThings connection state."))
        put(
            "home.states",
            spec(
                description = "Read smart home states. Use query to search by name (e.g. 'trilho da sala') or domain to filter (light, switch, climate).",
                optional = mapOf(
                    "entity_id" to field("string", "Exact entity ID, e.g. switch.trilho_do_escritorio"),
                    "query" to field("string", "Search term matched against friendly name and entity_id, accent-insensitive"),
                    "domain" to field("string", "Domain filter, e.g. light or switch"),
                ),
            ),
        )
        put(
            "home.call",
            spec(
                description = "Call a Home Assistant action when enabled in panel settings.",
                required = mapOf(
                    "domain" to field("string", "Domain, e.g. light, switch, climate."),
                    "service" to field("string", "Service, e.g. turn_on, turn_off."),
                    "entity_id" to field("string", "One entity ID or comma-separated IDs."),
                ),
                optional = mapOf("data" to field("object", "Extra service data.")),
            ),
        )
        put(
            "media.control",
            spec(
                description = "Control Spotify/media playback on the panel.",
                required = mapOf("action" to field("string", "play, resume, pause, next, previous.")),
            ),
        )
        put("sensors.read", spec("Read battery, charging, and network status."))
    }

    suspend fun execute(command: String, params: JsonObject, timeoutMs: Int?): JsonObject =
        when (command) {
            "device.guide" -> ok(buildJsonObject {
                put(
                    "guide",
                    "This device is a Lumi Home Panel (Android wall/desk dashboard). " +
                        "In Muse Rest Mode the panel leaves the entire canvas free for you to draw your own animated eyes, face, or anything you want via screen.show " +
                        "(pass html or svg with a transparent/dark background, fullscreen=true, and omit ttl_s so it stays visible; or send image/title/text/buttons for cards, and clear with screen.clear). " +
                        "Users tap the microphone button on the Muse standby screen to record voice and tap send when finished. " +
                        "You can also speak aloud via speech.say, " +
                        "start/control timers via timer.set/timer.control (automatically opens the timer screen), " +
                        "start/control the stopwatch via stopwatch.control (automatically opens the stopwatch screen), " +
                        "navigate screens via panel.open, control media via media.control, " +
                        "and read or (when enabled by the user) control smart home devices via home.states/home.call. " +
                        "Respond concisely in Portuguese (pt-BR) unless asked otherwise.",
                )
            })
            "device.capabilities" -> ok(buildJsonObject {
                put("platform", "android-panel")
                put("screen", true)
                put("speech", true)
                put("timer", true)
                put("stopwatch", true)
                put("navigation", true)
                put("media", true)
                put("home_configured", lumiHomeRepository.state.value.configured)
                put("home_control_enabled", allowHomeControlProvider())
            })
            "device.status" -> ok(buildJsonObject {
                put("connection", connectionStatusProvider())
                put("home_connected", lumiHomeRepository.state.value.connected)
                put("card_visible", activeCardGetter() != null)
                put("standby_active", standbyActiveProvider())
                put("rest_display_mode", restDisplayModeProvider())
            })
            "screen.show" -> handleScreenShow(params)
            "screen.clear" -> {
                onClearCard()
                ok(buildJsonObject { put("cleared", true) })
            }
            "screen.status" -> {
                val card = activeCardGetter()
                ok(buildJsonObject {
                    put("visible", card != null)
                    if (card != null) {
                        put("title", card.title)
                        put("text", card.text)
                    }
                })
            }
            "speech.say" -> handleSpeechSay(params)
            "speech.stop" -> {
                synchronized(ttsLock) { runCatching { tts?.stop() } }
                ok(buildJsonObject { put("stopped", true) })
            }
            "speech.status" -> ok(buildJsonObject {
                put("ready", ttsReady)
                put("speaking", synchronized(ttsLock) { tts?.isSpeaking == true })
            })
            "timer.set" -> handleTimerSet(params)
            "timer.control" -> handleTimerControl(params)
            "stopwatch.control" -> handleStopwatchControl(params)
            "panel.open" -> handlePanelOpen(params)
            "home.status" -> ok(buildJsonObject {
                val ha = lumiHomeRepository.state.value
                val st = smartThingsRepository.state.value
                put("configured", ha.configured || st.configured)
                put("connected", ha.connected || st.entities.isNotEmpty())
                put("entity_count", ha.entities.size + st.entities.size)
                put("allow_call", allowHomeControlProvider())
            })
            "home.states" -> handleHomeStates(params)
            "home.call" -> handleHomeCall(params)
            "media.control" -> handleMediaControl(params)
            "sensors.read" -> handleSensorsRead()
            else -> error("unsupported command: $command")
        }

    private suspend fun handleScreenShow(params: JsonObject): JsonObject {
        val explicitTitle = params.stringOrEmpty("title").trim()
        val text = params.stringOrEmpty("text")
        val rawHtml = params.stringOrEmpty("html").trim().takeIf { it.isNotEmpty() }
        val rawSvg = params.stringOrEmpty("svg").trim().takeIf { it.isNotEmpty() }
        val resolvedHtml = MuseHtmlNormalizer.normalize(rawHtml, rawSvg)
        val imageUrl = params.stringOrEmpty("image").takeIf {
            it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("data:image/", ignoreCase = true)
        }
        val ttlSeconds = MuseReadingTime.effectiveScreenShowTtlSeconds(
            requestedTtlSeconds = params.intOrNull("ttl_s"),
            text = text,
        )
        val buttons = (params["buttons"] as? JsonArray)?.take(6)?.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.stringOrEmpty("id").ifBlank { return@mapNotNull null }
            val label = obj.stringOrEmpty("label").ifBlank { id }
            MuseCardButton(id, label)
        }.orEmpty()
        val explicitFullscreen = (params["fullscreen"] as? JsonPrimitive)?.booleanOrNull
        val fullscreen = explicitFullscreen ?: (resolvedHtml != null && explicitTitle.isBlank() && text.isBlank() && buttons.isEmpty())
        val title = if (resolvedHtml == null && explicitTitle.isBlank()) "Muse" else explicitTitle

        val now = System.currentTimeMillis()
        val card = MuseScreenCard(
            id = "card_$now",
            title = title,
            text = text,
            imageUrl = imageUrl,
            buttons = buttons,
            expiresAtMs = ttlSeconds?.let { now + it * 1000L },
            html = resolvedHtml,
            fullscreen = fullscreen,
        )
        onShowCard(card)
        Log.i(TAG, "screen.show fullscreen=$fullscreen htmlLen=${resolvedHtml?.length ?: 0} hasImage=${imageUrl != null} title='$title'")

        // Persist in MuseDao for history/alerts visibility.
        if (!fullscreen || title.isNotBlank() || text.isNotBlank()) {
            runCatching {
                museDao.upsertAlerts(
                    listOf(
                        MuseAlertEntity(
                            id = "muse_card_$now",
                            title = title.ifBlank { "Muse canvas" }.take(80),
                            preview = text.take(140),
                            fullDescription = text.ifBlank { title.ifBlank { "Visual exibido pela Muse" } },
                            category = "CARD",
                            source = "Muse Gadget",
                            sourceUrl = imageUrl?.takeIf { !it.startsWith("data:", ignoreCase = true) },
                            metadataJson = null,
                            createdAt = now,
                            isRead = false,
                            updatedAt = now,
                        ),
                    ),
                )
            }
        }
        return ok(buildJsonObject {
            put("shown", true)
            put("id", card.id)
            put("fullscreen", fullscreen)
        })
    }

    private suspend fun handleSpeechSay(params: JsonObject): JsonObject = withContext(Dispatchers.Main) {
        val text = params.stringOrEmpty("text").trim()
        if (text.isEmpty()) return@withContext error("missing text")
        val language = params.stringOrEmpty("language").ifBlank { "pt-BR" }
        val rate = params.doubleOrNull("rate")?.toFloat()?.coerceIn(0.5f, 2.0f) ?: 1.0f

        ensureTts { engine ->
            runCatching {
                engine.language = Locale.forLanguageTag(language)
                engine.setSpeechRate(rate)
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "muse_${System.currentTimeMillis()}")
            }.onFailure { Log.w(TAG, "TTS speak failed: ${it.message}") }
        }
        ok(buildJsonObject {
            put("queued", true)
            put("language", language)
        })
    }

    private fun ensureTts(onReady: (TextToSpeech) -> Unit) {
        synchronized(ttsLock) {
            val existing = tts
            if (existing != null && ttsReady) {
                onReady(existing)
                return
            }
            if (existing == null) {
                tts = TextToSpeech(context.applicationContext) { status ->
                    synchronized(ttsLock) {
                        ttsReady = status == TextToSpeech.SUCCESS
                        if (ttsReady) tts?.let(onReady)
                    }
                }
            }
        }
    }

    private fun handleTimerSet(params: JsonObject): JsonObject {
        val seconds = params.intOrNull("seconds") ?: return error("missing seconds")
        val clamped = seconds.coerceIn(1, 86_399)
        pomodoroController.selectDuration(clamped)
        pomodoroController.toggleStartPause()
        toolsController.showTimerMode()
        onNavigate("timer")
        return ok(buildJsonObject {
            put("started", true)
            put("seconds", clamped)
            put("opened_screen", "timer")
            params.stringOrEmpty("label").takeIf { it.isNotBlank() }?.let { put("label", it) }
        })
    }

    private fun handleTimerControl(params: JsonObject): JsonObject {
        val action = params.stringOrEmpty("action").trim().lowercase(Locale.ROOT)
        when (action) {
            "pause" -> if (pomodoroController.state.value.isRunning) pomodoroController.toggleStartPause()
            "resume" -> {
                if (!pomodoroController.state.value.isRunning) pomodoroController.toggleStartPause()
                toolsController.showTimerMode()
                onNavigate("timer")
            }
            "reset" -> pomodoroController.reset()
            "status" -> Unit
            else -> return error("unsupported timer action: $action")
        }
        val state = pomodoroController.state.value
        return ok(buildJsonObject {
            put("action", action)
            put("running", state.isRunning)
            put("remaining_seconds", state.remainingSeconds)
            put("duration_seconds", state.durationSeconds)
        })
    }

    private fun handleStopwatchControl(params: JsonObject): JsonObject {
        val action = params.stringOrEmpty("action").trim().lowercase(Locale.ROOT)
        when (action) {
            "start" -> {
                val resetFirst = (params["reset"] as? JsonPrimitive)?.booleanOrNull == true
                toolsController.startStopwatch(resetFirst = resetFirst)
                toolsController.showStopwatchMode()
                onNavigate("timer")
            }
            "pause" -> toolsController.pauseStopwatch()
            "reset" -> toolsController.resetStopwatch()
            "status" -> Unit
            else -> return error("unsupported stopwatch action: $action")
        }
        val sw = toolsController.stopwatch.value
        val elapsedMs = sw.elapsed()
        return ok(buildJsonObject {
            put("action", action)
            put("running", sw.running)
            put("elapsed_ms", elapsedMs)
            put("formatted", formatStopwatch(elapsedMs))
            if (action == "start") put("opened_screen", "stopwatch")
        })
    }

    private fun handlePanelOpen(params: JsonObject): JsonObject {
        val screen = params.stringOrEmpty("screen").trim().lowercase(Locale.ROOT)
        if (screen !in ALLOWED_PANEL_SCREENS) {
            return error("unsupported screen: $screen")
        }
        when (screen) {
            "stopwatch" -> {
                toolsController.showStopwatchMode()
                onNavigate("timer")
            }
            "timer" -> {
                toolsController.showTimerMode()
                onNavigate("timer")
            }
            else -> onNavigate(screen)
        }
        return ok(buildJsonObject {
            put("opened", true)
            put("screen", screen)
        })
    }

    private suspend fun handleHomeStates(params: JsonObject): JsonObject {
        if (lumiHomeRepository.state.value.entities.isEmpty()) {
            lumiHomeRepository.refresh()
        }
        val all = lumiHomeRepository.state.value.entities + smartThingsRepository.state.value.entities
        val filtered = MuseHomeStatesFilter.filter(
            entities = all,
            entityId = params.stringOrEmpty("entity_id"),
            query = params.stringOrEmpty("query"),
            domain = params.stringOrEmpty("domain"),
            limit = 50,
        )
        return ok(buildJsonObject {
            put("total_matched", filtered.totalMatched)
            put("states", buildJsonArray {
                filtered.items.forEach { entity ->
                    add(buildJsonObject {
                        put("entity_id", entity.id)
                        put("domain", entity.domain)
                        put("name", entity.name)
                        put("state", entity.state)
                        put("available", entity.available)
                    })
                }
            })
        })
    }

    private suspend fun handleHomeCall(params: JsonObject): JsonObject {
        if (!allowHomeControlProvider()) {
            return error("home control disabled in panel settings")
        }
        val domain = params.stringOrEmpty("domain").trim()
        val service = params.stringOrEmpty("service").trim()
        val entityIds = params.stringOrEmpty("entity_id")
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (domain.isEmpty() || service.isEmpty() || entityIds.isEmpty()) {
            return error("missing domain, service or entity_id")
        }
        val extra = (params["data"] as? JsonObject) ?: JsonObject(emptyMap())
        val result = lumiHomeRepository.service(domain, service, entityIds, extra)
        return if (result.isSuccess) {
            ok(buildJsonObject { put("called", true) })
        } else {
            error(result.exceptionOrNull()?.message ?: "home assistant call failed")
        }
    }

    private fun handleMediaControl(params: JsonObject): JsonObject {
        val actionStr = params.stringOrEmpty("action").lowercase()
        val action = when (actionStr) {
            "play", "resume" -> SpotifyControlAction.PLAY
            "pause", "stop" -> SpotifyControlAction.PAUSE
            "next" -> SpotifyControlAction.NEXT
            "previous", "prev" -> SpotifyControlAction.PREVIOUS
            else -> return error("unsupported media action: $actionStr")
        }
        val result = spotifyBridge.controlLocal(action)
        return if (result.isSuccess) {
            ok(buildJsonObject { put("action", actionStr) })
        } else {
            error(result.exceptionOrNull()?.message ?: "media control failed")
        }
    }

    private fun handleSensorsRead(): JsonObject {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        return ok(buildJsonObject {
            if (level >= 0 && scale > 0) put("battery_pct", (level * 100) / scale)
            put("charging", plugged != 0)
            if (tempTenths > 0) put("battery_temp_c", tempTenths / 10.0)
            put("wifi", hasWifi)
            put("online", hasInternet)
        })
    }

    private fun ok(payload: JsonObject): JsonObject = buildJsonObject {
        put("ok", true)
        put("payload", payload)
    }

    private fun error(message: String): JsonObject = buildJsonObject {
        put("ok", false)
        put("error", message)
    }

    private fun spec(
        description: String,
        required: Map<String, JsonElement> = emptyMap(),
        optional: Map<String, JsonElement> = emptyMap(),
        timeoutMs: Int = 30_000,
    ): JsonObject = buildJsonObject {
        put("description", description)
        put("required", buildJsonObject { required.forEach { (k, v) -> put(k, v) } })
        put("optional", buildJsonObject { optional.forEach { (k, v) -> put(k, v) } })
        put("timeout_ms", timeoutMs)
    }

    private fun field(type: String, description: String): JsonObject = buildJsonObject {
        put("type", type)
        put("description", description)
    }

    private fun JsonObject.stringOrEmpty(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.doubleOrNull(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    companion object {
        private const val TAG = "MuseGadgetCmd"
        private val ALLOWED_PANEL_SCREENS = setOf(
            "timer", "stopwatch", "musica", "casa", "inicio",
            "cameras", "clima", "calculadora", "muse",
        )
    }
}
