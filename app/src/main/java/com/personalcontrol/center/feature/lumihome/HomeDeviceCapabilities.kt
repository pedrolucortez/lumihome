package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

private fun HomeEntity.intAttr(key: String): Int? =
    (attributes[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.floatOrNull?.roundToInt() }

private fun HomeEntity.floatAttr(key: String): Float? =
    (attributes[key] as? JsonPrimitive)?.floatOrNull

private fun HomeEntity.boolAttr(key: String): Boolean? =
    (attributes[key] as? JsonPrimitive)?.booleanOrNull

private fun HomeEntity.stringAttr(key: String): String? =
    (attributes[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

private fun HomeEntity.stringListAttr(key: String): List<String> =
    (attributes[key] as? JsonArray)?.mapNotNull {
        (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
    }.orEmpty()

private fun HomeEntity.floatListAttr(key: String): List<Float> =
    (attributes[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.floatOrNull }.orEmpty()

private fun HomeEntity.intListAttr(key: String): List<Int> =
    (attributes[key] as? JsonArray)?.mapNotNull {
        (it as? JsonPrimitive)?.let { p -> p.intOrNull ?: p.floatOrNull?.roundToInt() }
    }.orEmpty()

private val HomeEntity.supportedFeatures: Int
    get() = intAttr("supported_features") ?: 0

/** Converte temperatura de cor em Kelvin (1500..10000) para RGB (0..255) via algoritmo de Tanner Helland. */
internal fun kelvinToRgb(kelvin: Int): Triple<Int, Int, Int> {
    val temp = kelvin.coerceIn(1500, 10000) / 100.0
    val red = if (temp <= 66.0) 255.0 else 329.698727446 * (temp - 60.0).pow(-0.1332047592)
    val green = if (temp <= 66.0) {
        99.4708025861 * ln(temp) - 161.1195681661
    } else {
        288.1221695283 * (temp - 60.0).pow(-0.0755148492)
    }
    val blue = when {
        temp >= 66.0 -> 255.0
        temp <= 19.0 -> 0.0
        else -> 138.5177312231 * ln(temp - 10.0) - 305.0447927307
    }
    return Triple(
        red.roundToInt().coerceIn(0, 255),
        green.roundToInt().coerceIn(0, 255),
        blue.roundToInt().coerceIn(0, 255),
    )
}

/** Converte HSV (hue 0..360, saturation 0..100, value 0..100) para RGB (0..255). */
internal fun hsvToRgb(hue: Float, saturation: Float, value: Float = 100f): Triple<Int, Int, Int> {
    val h = ((hue % 360f) + 360f) % 360f
    val s = (saturation / 100f).coerceIn(0f, 1f)
    val v = (value / 100f).coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - kotlin.math.abs(((h / 60f) % 2f) - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Triple(
        ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
        ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
        ((b1 + m) * 255f).roundToInt().coerceIn(0, 255),
    )
}

/** Converte RGB (0..255) para (hue 0..360, saturation 0..100). */
internal fun rgbToHs(r: Int, g: Int, b: Int): Pair<Float, Float> {
    val rf = (r.coerceIn(0, 255)) / 255f
    val gf = (g.coerceIn(0, 255)) / 255f
    val bf = (b.coerceIn(0, 255)) / 255f
    val max = maxOf(rf, gf, bf)
    val min = minOf(rf, gf, bf)
    val delta = max - min
    val hue = when {
        delta == 0f -> 0f
        max == rf -> 60f * (((gf - bf) / delta) % 6f)
        max == gf -> 60f * (((bf - rf) / delta) + 2f)
        else -> 60f * (((rf - gf) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val sat = if (max == 0f) 0f else (delta / max) * 100f
    return hue to sat.coerceIn(0f, 100f)
}

internal fun kelvinLabel(kelvin: Int): String = when {
    kelvin < 3200 -> "Quente"
    kelvin < 4200 -> "Suave"
    kelvin < 5300 -> "Neutro"
    else -> "Frio"
}

private val lightColorModes = setOf("hs", "rgb", "rgbw", "rgbww", "xy")

data class LightCapabilities(
    val colorMode: String?,
    val supportedColorModes: List<String>,
    val brightnessPct: Int?,
    val supportsBrightness: Boolean,
    val supportsColor: Boolean,
    val supportsColorTemp: Boolean,
    val supportsWhiteMode: Boolean,
    val preferHsCommand: Boolean,
    val kelvin: Int?,
    val minKelvin: Int,
    val maxKelvin: Int,
    val hsColor: Pair<Float, Float>?,
    val rgbColor: Triple<Int, Int, Int>?,
    val displayRgb: Triple<Int, Int, Int>?,
    val effects: List<String>,
    val activeEffect: String?,
)

internal fun HomeEntity.lightCapabilities(): LightCapabilities {
    val modes = stringListAttr("supported_color_modes").map { it.lowercase() }
    val colorMode = stringAttr("color_mode")?.lowercase()
    val rawBrightness = intAttr("brightness")
    val brightnessPct = rawBrightness?.let { b ->
        if (b <= 0) 0 else ((b * 100f) / 255f).roundToInt().coerceIn(1, 100)
    }
    val rgbList = intListAttr("rgb_color")
    val rgb = if (rgbList.size >= 3) {
        Triple(rgbList[0].coerceIn(0, 255), rgbList[1].coerceIn(0, 255), rgbList[2].coerceIn(0, 255))
    } else null
    val hsList = floatListAttr("hs_color")
    val hs = if (hsList.size >= 2) {
        Pair(((hsList[0] % 360f) + 360f) % 360f, hsList[1].coerceIn(0f, 100f))
    } else rgb?.let { rgbToHs(it.first, it.second, it.third) }

    val kelvin = intAttr("color_temp_kelvin")
        ?: intAttr("color_temp")?.takeIf { it > 0 }?.let { 1_000_000 / it }
    val minKelvin = intAttr("min_color_temp_kelvin")
        ?: intAttr("max_mireds")?.takeIf { it > 0 }?.let { 1_000_000 / it }
        ?: 2700
    val rawMaxKelvin = intAttr("max_color_temp_kelvin")
        ?: intAttr("min_mireds")?.takeIf { it > 0 }?.let { 1_000_000 / it }
        ?: 6500
    val maxKelvin = maxOf(minKelvin, rawMaxKelvin)

    val supportsColor = if (modes.isNotEmpty()) modes.any { it in lightColorModes }
        else (rgb != null || hs != null)
    val supportsColorTemp = if (modes.isNotEmpty()) "color_temp" in modes
        else (intAttr("color_temp_kelvin") != null || intAttr("color_temp") != null)
    val supportsWhiteMode = "white" in modes
    val supportsBrightness = if (modes.isNotEmpty()) modes.any { it != "onoff" && it != "unknown" }
        else (rawBrightness != null || supportsColor || supportsColorTemp)
    val preferHsCommand = "hs" in modes && "rgb" !in modes && "rgbw" !in modes && "rgbww" !in modes

    val displayRgb = when {
        colorMode == "color_temp" && kelvin != null -> kelvinToRgb(kelvin)
        rgb != null -> rgb
        hs != null -> hsvToRgb(hs.first, hs.second)
        kelvin != null -> kelvinToRgb(kelvin)
        else -> null
    }

    return LightCapabilities(
        colorMode = colorMode,
        supportedColorModes = modes,
        brightnessPct = brightnessPct,
        supportsBrightness = supportsBrightness,
        supportsColor = supportsColor,
        supportsColorTemp = supportsColorTemp,
        supportsWhiteMode = supportsWhiteMode,
        preferHsCommand = preferHsCommand,
        kelvin = kelvin,
        minKelvin = minKelvin,
        maxKelvin = maxKelvin,
        hsColor = hs,
        rgbColor = rgb,
        displayRgb = displayRgb,
        effects = stringListAttr("effect_list"),
        activeEffect = stringAttr("effect"),
    )
}

data class ClimateCapabilities(
    val targetTemp: Float?,
    val ambientTemp: Float?,
    val limits: ClosedFloatingPointRange<Float>,
    val tempStep: Float,
    val hvacMode: String,
    val hvacModes: List<String>,
    val hvacAction: String?,
    val fanMode: String?,
    val fanModes: List<String>,
    val swingMode: String?,
    val swingModes: List<String>,
    val presetMode: String?,
    val presetModes: List<String>,
)

internal fun HomeEntity.climateCapabilities(): ClimateCapabilities = ClimateCapabilities(
    targetTemp = temperature,
    ambientTemp = ambient,
    limits = targetLimits,
    tempStep = floatAttr("target_temp_step")?.takeIf { it > 0f } ?: 1f,
    hvacMode = state,
    hvacModes = stringListAttr("hvac_modes"),
    hvacAction = stringAttr("hvac_action"),
    fanMode = stringAttr("fan_mode"),
    fanModes = stringListAttr("fan_modes"),
    swingMode = stringAttr("swing_mode"),
    swingModes = stringListAttr("swing_modes"),
    presetMode = stringAttr("preset_mode"),
    presetModes = stringListAttr("preset_modes"),
)

data class FanCapabilities(
    val percentage: Int?,
    val percentageStep: Float,
    val supportsSpeed: Boolean,
    val oscillating: Boolean?,
    val supportsOscillate: Boolean,
    val direction: String?,
    val supportsDirection: Boolean,
    val presetMode: String?,
    val presetModes: List<String>,
)

internal fun HomeEntity.fanCapabilities(): FanCapabilities {
    val percentage = intAttr("percentage")
    val oscillating = boolAttr("oscillating")
    val direction = stringAttr("direction")
    val features = supportedFeatures
    return FanCapabilities(
        percentage = percentage,
        percentageStep = floatAttr("percentage_step")?.takeIf { it > 0f } ?: 1f,
        supportsSpeed = percentage != null || (features and 1) != 0,
        oscillating = oscillating,
        supportsOscillate = oscillating != null || (features and 2) != 0,
        direction = direction,
        supportsDirection = direction != null || (features and 4) != 0,
        presetMode = stringAttr("preset_mode"),
        presetModes = stringListAttr("preset_modes"),
    )
}

data class CoverCapabilities(
    val position: Int?,
    val supportsPosition: Boolean,
    val tiltPosition: Int?,
    val supportsTilt: Boolean,
    val supportsStop: Boolean,
    val deviceClass: String?,
)

internal fun HomeEntity.coverCapabilities(): CoverCapabilities {
    val position = intAttr("current_position")
    val tilt = intAttr("current_tilt_position")
    val features = supportedFeatures
    return CoverCapabilities(
        position = position,
        supportsPosition = position != null || (features and 4) != 0,
        tiltPosition = tilt,
        supportsTilt = tilt != null || (features and 128) != 0,
        supportsStop = features == 0 || (features and 8) != 0,
        deviceClass = stringAttr("device_class"),
    )
}

data class MediaPlayerCapabilities(
    val mediaTitle: String?,
    val mediaArtist: String?,
    val appName: String?,
    val volumePct: Int?,
    val muted: Boolean?,
    val supportsVolumeSet: Boolean,
    val supportsVolumeStep: Boolean,
    val supportsMute: Boolean,
    val supportsPower: Boolean,
    val supportsTracks: Boolean,
    val source: String?,
    val sourceList: List<String>,
)

internal fun HomeEntity.mediaPlayerCapabilities(): MediaPlayerCapabilities {
    val volumePct = floatAttr("volume_level")?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
    val muted = boolAttr("is_volume_muted")
    val features = supportedFeatures
    return MediaPlayerCapabilities(
        mediaTitle = stringAttr("media_title"),
        mediaArtist = stringAttr("media_artist"),
        appName = stringAttr("app_name"),
        volumePct = volumePct,
        muted = muted,
        supportsVolumeSet = volumePct != null || (features and 4) != 0,
        supportsVolumeStep = (features and 1024) != 0,
        supportsMute = muted != null || (features and 8) != 0,
        supportsPower = (features and (128 or 256)) != 0,
        supportsTracks = features == 0 || (features and (16 or 32)) != 0,
        source = stringAttr("source"),
        sourceList = stringListAttr("source_list"),
    )
}

data class SwitchMetrics(
    val powerWatts: Float?,
    val voltage: Float?,
    val todayKwh: Float?,
    val isOutlet: Boolean,
)

internal fun HomeEntity.switchMetrics(): SwitchMetrics = SwitchMetrics(
    powerWatts = floatAttr("current_power_w") ?: floatAttr("power"),
    voltage = floatAttr("voltage"),
    todayKwh = floatAttr("today_energy_kwh"),
    isOutlet = stringAttr("device_class") == "outlet",
)

data class HumidifierCapabilities(
    val humidity: Int?,
    val currentHumidity: Int?,
    val minHumidity: Int,
    val maxHumidity: Int,
    val mode: String?,
    val modes: List<String>,
)

internal fun HomeEntity.humidifierCapabilities(): HumidifierCapabilities {
    val minHumidity = intAttr("min_humidity") ?: 30
    return HumidifierCapabilities(
        humidity = intAttr("humidity"),
        currentHumidity = intAttr("current_humidity"),
        minHumidity = minHumidity,
        maxHumidity = maxOf(minHumidity, intAttr("max_humidity") ?: 80),
        mode = stringAttr("mode"),
        modes = stringListAttr("available_modes"),
    )
}

data class VacuumCapabilities(
    val battery: Int?,
    val fanSpeed: String?,
    val fanSpeeds: List<String>,
)

internal fun HomeEntity.vacuumCapabilities(): VacuumCapabilities = VacuumCapabilities(
    battery = intAttr("battery_level") ?: intAttr("battery"),
    fanSpeed = stringAttr("fan_speed"),
    fanSpeeds = stringListAttr("fan_speed_list"),
)

internal val HomeEntity.isActiveDevice: Boolean
    get() = when (domain) {
        "climate" -> available && state != "off"
        "cover" -> available && (state in setOf("open", "opening") || (intAttr("current_position") ?: 0) > 0)
        "lock" -> available && state in setOf("unlocked", "unlocking")
        "vacuum" -> available && state in setOf("cleaning", "returning")
        "media_player" -> available && state in setOf("playing", "paused", "buffering", "on", "idle")
        else -> available && on
    }

internal fun HomeEntity.deviceStatusSummary(pendingTemp: Float? = null): String {
    if (!available) return "Indisponível"
    return when (domain) {
        "light" -> {
            if (!on) return "Desligada"
            val caps = lightCapabilities()
            val parts = buildList {
                caps.brightnessPct?.takeIf { caps.supportsBrightness && it > 0 }?.let { add("$it%") }
                when {
                    !caps.activeEffect.isNullOrBlank() && caps.activeEffect != "none" && caps.activeEffect != "None" ->
                        add(caps.activeEffect)
                    caps.colorMode == "color_temp" && caps.kelvin != null -> add("${caps.kelvin}K")
                    caps.colorMode != null && caps.colorMode in lightColorModes -> add("Cor")
                }
            }
            if (parts.isEmpty()) "Ligada" else parts.joinToString(" · ")
        }
        "climate" -> {
            if (state == "off") return "Desligado"
            val mode = hvacModeLabel(state)
            val temp = pendingTemp ?: temperature
            if (temp != null) "${degrees(temp)} · $mode" else mode
        }
        "fan" -> {
            if (!on) return "Desligado"
            val caps = fanCapabilities()
            val parts = buildList {
                caps.percentage?.takeIf { caps.supportsSpeed && it > 0 }?.let { add("$it%") }
                if (caps.oscillating == true) add("Oscilando")
            }
            if (parts.isEmpty()) "Ligado" else parts.joinToString(" · ")
        }
        "cover" -> coverStateLabel(state, intAttr("current_position"))
        "media_player" -> {
            val title = stringAttr("media_title")
            if (!title.isNullOrBlank() && (state == "playing" || state == "paused")) title
            else when (state) {
                "playing" -> "Tocando"
                "paused" -> "Pausado"
                "buffering" -> "Carregando…"
                "idle" -> "Em espera"
                "off", "standby" -> "Desligado"
                "on" -> "Ligado"
                else -> niceLabel(state)
            }
        }
        "switch" -> {
            if (!on) return "Desligado"
            val watts = switchMetrics().powerWatts
            if (watts != null) "${watts.roundToInt()} W" else "Ligado"
        }
        "lock" -> lockStateLabel(state)
        "humidifier" -> {
            if (!on) return "Desligado"
            humidifierCapabilities().humidity?.let { "Alvo $it%" } ?: "Ligado"
        }
        "vacuum" -> {
            val label = vacuumStateLabel(state)
            val battery = vacuumCapabilities().battery
            if (battery != null) "$label · $battery%" else label
        }
        else -> if (on) "Ligado" else "Desligado"
    }
}

internal val deviceCategoryOrder = listOf(
    "light", "climate", "switch", "fan", "cover", "media_player", "lock", "humidifier", "vacuum",
)

internal fun deviceCategoryLabel(domain: String): String = when (domain) {
    "light" -> "Luzes"
    "climate" -> "Clima"
    "switch" -> "Tomadas"
    "fan" -> "Ventiladores"
    "cover" -> "Cortinas"
    "media_player" -> "Mídia"
    "lock" -> "Fechaduras"
    "humidifier" -> "Umidificadores"
    "vacuum" -> "Robôs"
    else -> "Outros"
}

private fun niceLabel(raw: String): String =
    raw.replace('_', ' ').trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

internal fun hvacModeLabel(mode: String): String = when (mode.lowercase()) {
    "off" -> "Desligado"
    "cool" -> "Resfriar"
    "heat" -> "Aquecer"
    "heat_cool" -> "Auto"
    "auto" -> "Auto"
    "dry" -> "Desumidificar"
    "fan_only", "wind" -> "Ventilar"
    else -> niceLabel(mode)
}

internal fun hvacActionLabel(action: String): String = when (action.lowercase()) {
    "cooling" -> "Resfriando"
    "heating" -> "Aquecendo"
    "drying" -> "Desumidificando"
    "fan" -> "Ventilando"
    "idle" -> "Em espera"
    "off" -> "Desligado"
    else -> niceLabel(action)
}

internal fun fanModeLabel(mode: String): String = when (mode.lowercase()) {
    "auto" -> "Auto"
    "low" -> "Baixo"
    "medium", "mid" -> "Médio"
    "high" -> "Alto"
    "turbo" -> "Turbo"
    "quiet", "silent" -> "Silencioso"
    "strong" -> "Forte"
    "diffuse" -> "Difuso"
    else -> niceLabel(mode)
}

internal fun swingModeLabel(mode: String): String = when (mode.lowercase()) {
    "off", "fixed" -> "Fixo"
    "on" -> "Ativo"
    "vertical" -> "Vertical"
    "horizontal" -> "Horizontal"
    "both", "all" -> "Ambos"
    else -> niceLabel(mode)
}

internal fun presetModeLabel(mode: String): String = when (mode.lowercase()) {
    "none" -> "Normal"
    "eco" -> "Eco"
    "away" -> "Ausente"
    "boost" -> "Turbo"
    "comfort" -> "Conforto"
    "home" -> "Em casa"
    "sleep" -> "Dormir"
    "activity" -> "Atividade"
    "nature", "natural" -> "Natural"
    "breeze" -> "Brisa"
    "smart" -> "Inteligente"
    else -> niceLabel(mode)
}

internal fun coverStateLabel(state: String, position: Int?): String = when (state.lowercase()) {
    "opening" -> "Abrindo…"
    "closing" -> "Fechando…"
    "closed" -> "Fechada"
    "open" -> if (position != null && position in 1..99) "Aberta · $position%" else "Aberta"
    else -> position?.let { "$it%" } ?: niceLabel(state)
}

internal fun lockStateLabel(state: String): String = when (state.lowercase()) {
    "locked" -> "Trancada"
    "unlocked" -> "Destrancada"
    "locking" -> "Trancando…"
    "unlocking" -> "Destrancando…"
    "jammed" -> "Travada"
    else -> niceLabel(state)
}

internal fun vacuumStateLabel(state: String): String = when (state.lowercase()) {
    "cleaning" -> "Limpando"
    "docked" -> "Na base"
    "paused" -> "Pausado"
    "idle" -> "Parado"
    "returning" -> "Voltando"
    "error" -> "Erro"
    else -> niceLabel(state)
}

internal fun lightBrightnessPayload(pct: Int): JsonObject = buildJsonObject {
    put("brightness_pct", pct.coerceIn(1, 100))
}

internal fun lightColorTempPayload(kelvin: Int): JsonObject = buildJsonObject {
    put("color_temp_kelvin", kelvin)
}

internal fun lightColorPayload(hue: Float, saturation: Float, preferHs: Boolean): JsonObject = buildJsonObject {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 100f)
    if (preferHs) {
        put("hs_color", buildJsonArray {
            add(JsonPrimitive(h.roundToInt()))
            add(JsonPrimitive(s.roundToInt()))
        })
    } else {
        val (r, g, b) = hsvToRgb(h, s)
        put("rgb_color", buildJsonArray {
            add(JsonPrimitive(r))
            add(JsonPrimitive(g))
            add(JsonPrimitive(b))
        })
    }
}

internal fun lightEffectPayload(effect: String): JsonObject = buildJsonObject {
    put("effect", effect)
}
