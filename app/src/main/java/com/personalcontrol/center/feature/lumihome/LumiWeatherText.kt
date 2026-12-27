package com.personalcontrol.center.feature.lumihome

import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherHour
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/** Coluna da previsão por hora. Nascer e pôr do sol entram entre as horas, com [event] preenchido. */
internal data class HourColumn(val label: String, val value: String, val kind: WeatherConditionKind?, val event: Boolean = false)

private val WeatherHour.kind get() = OpenMeteoWeatherClient.mapWmoCode(code, isDay).second

internal fun hourColumns(weather: WeatherSnapshot, count: Int = 10): List<HourColumn> {
    val hours = weather.hourly
    val suns = weather.daily.take(2).flatMap { listOfNotNull(it.sunrise?.to("Nascer do sol"), it.sunset?.to("Pôr do sol")) }
    val columns = mutableListOf<HourColumn>()
    hours.forEachIndexed { index, hour ->
        columns += HourColumn(if (index == 0) "Agora" else hour.time.substringAfter('T').take(5),
            (if (index == 0) weather.tempC else hour.tempC)?.let { "$it°" } ?: "—",
            if (index == 0) weather.conditionKind else hour.kind)
        val next = hours.getOrNull(index + 1)?.time ?: return@forEachIndexed
        // Datas ISO podem ser comparadas como texto.
        suns.filter { it.first > hour.time && it.first <= next }.forEach { (time, label) ->
            columns += HourColumn(time.substringAfter('T').take(5), label, null, event = true)
        }
    }
    return columns.take(count)
}

internal fun weatherSummary(weather: WeatherSnapshot): String {
    val hours = weather.hourly.take(12)
    val wet = setOf(WeatherConditionKind.RAIN, WeatherConditionKind.STORM)
    val sky = when {
        hours.isEmpty() -> weather.conditionLabel + "."
        hours.first().kind in wet -> "Chuva nas próximas horas."
        hours.any { it.kind in wet } -> "Chuva prevista por volta das ${hours.first { it.kind in wet }.time.substringAfter('T').take(5)}."
        hours.all { it.code == 0 } -> "Céu limpo nas próximas horas."
        hours.all { it.kind == WeatherConditionKind.CLOUDY } -> "Céu nublado nas próximas horas."
        else -> "Sem chuva nas próximas horas."
    }
    return sky + (weather.gustKmh?.let { " Rajadas de até $it km/h hoje." } ?: "")
}

internal fun windDirection(degrees: Int): String =
    listOf("N", "NE", "L", "SE", "S", "SO", "O", "NO")[(((degrees % 360 + 360) % 360) / 45f).roundToInt() % 8]

internal fun uvLabel(uv: Int): String = when {
    uv < 3 -> "Baixo"
    uv < 6 -> "Moderado"
    uv < 8 -> "Alto"
    uv < 11 -> "Muito alto"
    else -> "Extremo"
}

internal fun uvAdvice(weather: WeatherSnapshot, now: LocalTime): String {
    val until = weather.uvProtectionUntil ?: return "Sem necessidade de proteção hoje."
    val end = runCatching { LocalTime.parse(until) }.getOrNull() ?: return ""
    return if (now < end && (weather.uvIndex ?: 0.0) >= 3) "Use proteção solar até as $until." else "Sem necessidade de proteção agora."
}

internal fun feelsText(feels: Int, real: Int): String = when {
    abs(feels - real) <= 1 -> "Semelhante à temperatura real."
    feels > real -> "Parece mais quente que os $real° reais."
    else -> "Parece mais frio que os $real° reais."
}

internal fun millimeters(value: Double): String =
    if (value < .05) "0 mm" else if (value >= 10) "${value.roundToInt()} mm"
    else "%.1f mm".format(java.util.Locale.forLanguageTag("pt-BR"), value)

/** Posição do sol no arco do dia: 0 no nascer, 1 no pôr. Nulo à noite. */
internal fun sunProgress(sunrise: String?, sunset: String?, now: LocalTime): Float? {
    val rise = runCatching { LocalTime.parse(sunrise) }.getOrNull() ?: return null
    val set = runCatching { LocalTime.parse(sunset) }.getOrNull() ?: return null
    if (now < rise || now > set) return null
    return (now.toSecondOfDay() - rise.toSecondOfDay()).toFloat() / (set.toSecondOfDay() - rise.toSecondOfDay()).coerceAtLeast(1)
}
