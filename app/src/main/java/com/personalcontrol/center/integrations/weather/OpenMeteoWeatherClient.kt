package com.personalcontrol.center.integrations.weather

import android.content.Context
import com.personalcontrol.center.core.common.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class WeatherConditionKind {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    STORM,
    SNOW,
}

data class WeatherSnapshot(
    val city: String,
    val tempC: Int,
    val feelsLikeC: Int,
    val minTempC: Int?,
    val maxTempC: Int?,
    val conditionLabel: String,
    val conditionKind: WeatherConditionKind,
    val updatedAtMs: Long,
    val humidity: Int? = null,
    val windKmh: Int? = null,
    val uvIndex: Double? = null,
    val sunrise: String? = null,
    val sunset: String? = null,
    val windDirection: Int? = null,
    val gustKmh: Int? = null,
    val dewPointC: Int? = null,
    val rainLast24Mm: Double? = null,
    val rainNext24Mm: Double? = null,
    /** Fim do período de hoje com índice UV de 3 ou mais, no formato HH:mm. */
    val uvProtectionUntil: String? = null,
    val hourly: List<WeatherHour> = emptyList(),
    val daily: List<WeatherDay> = emptyList(),
)

data class WeatherHour(val time: String, val tempC: Int?, val code: Int, val isDay: Boolean)

/** Cidade escolhida para a previsão. */
@Serializable
data class WeatherPlace(val name: String, val region: String, val latitude: Double, val longitude: Double)

data class WeatherDay(val date: String, val minC: Int?, val maxC: Int?, val code: Int,
                      val rainChance: Int? = null, val sunrise: String? = null, val sunset: String? = null)


@Serializable
private data class GeoIpDto(
    val latitude: String? = null,
    val longitude: String? = null,
    val city: String? = null,
)

@Serializable
private data class OpenMeteoResponseDto(
    val current: OpenMeteoCurrentDto? = null,
    val daily: OpenMeteoDailyDto? = null,
    val hourly: OpenMeteoHourlyDto? = null,
)

@Serializable
private data class OpenMeteoCurrentDto(
    val time: String? = null,
    @SerialName("wind_direction_10m") val direction: Double? = null,
    @SerialName("dew_point_2m") val dewPoint: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Double? = null,
    @SerialName("wind_speed_10m") val wind: Double? = null,
    @SerialName("temperature_2m") val temperature2m: Double? = null,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("weather_code") val weatherCode: Int = 0,
    @SerialName("is_day") val isDay: Int = 1,
)

@Serializable
private data class OpenMeteoDailyDto(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val codes: List<Int> = emptyList(),
    @SerialName("uv_index_max") val uvMax: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max") val rainChance: List<Double?> = emptyList(),
    @SerialName("wind_gusts_10m_max") val gusts: List<Double?> = emptyList(),
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
    @SerialName("temperature_2m_max") val maxTemps: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val minTemps: List<Double> = emptyList(),
)

@Serializable
private data class OpenMeteoHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temps: List<Double?> = emptyList(),
    @SerialName("weather_code") val codes: List<Int> = emptyList(),
    @SerialName("is_day") val day: List<Int> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("uv_index") val uv: List<Double?> = emptyList(),
)

@Serializable
private data class GeocodingResponse(val results: List<GeocodingResult> = emptyList())

@Serializable
private data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val admin1: String? = null,
    val country: String? = null,
)

/**
 * Fetches free local weather without any API key from Open-Meteo's public forecast endpoint.
 * Uses the city chosen by the user or, when there is none, IP geolocation (geojs.io),
 * que costuma apontar para a cidade do provedor.
 */
@Singleton
class OpenMeteoWeatherClient @Inject constructor(
    private val httpClient: HttpClient,
    private val logger: AppLogger,
    private val json: Json,
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val _place = MutableStateFlow(prefs.getString("place", null)
        ?.let { raw -> runCatching { json.decodeFromString<WeatherPlace>(raw) }.getOrNull() })
    /** Nulo quando a cidade é detectada pela internet. */
    val place: StateFlow<WeatherPlace?> = _place.asStateFlow()
    private val refreshMutex = Mutex()
    private val _state = MutableStateFlow<WeatherSnapshot?>(null)
    val state: StateFlow<WeatherSnapshot?> = _state.asStateFlow()

    @Volatile private var lastRefreshMs: Long = 0L
    @Volatile private var cachedLat: Double? = null
    @Volatile private var cachedLon: Double? = null
    @Volatile private var cachedCity: String = "Local"
    @Volatile private var cachedGeoAtMs: Long = 0L

    suspend fun refresh(force: Boolean = false) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && _state.value != null && now - lastRefreshMs < REFRESH_INTERVAL_MS) {
            return@withContext
        }
        if (!refreshMutex.tryLock()) return@withContext
        try { load(now) } finally { refreshMutex.unlock() }
    }

    suspend fun setPlace(place: WeatherPlace?) = withContext(Dispatchers.IO) {
        prefs.edit().apply {
            if (place == null) remove("place") else putString("place", json.encodeToString(place))
        }.apply()
        _place.value = place
        // Espera uma consulta em andamento para a cidade antiga não ficar na tela.
        refreshMutex.withLock { load(System.currentTimeMillis()) }
    }

    suspend fun reloadFromStorage() = withContext(Dispatchers.IO) {
        _place.value = prefs.getString("place", null)
            ?.let { raw -> runCatching { json.decodeFromString<WeatherPlace>(raw) }.getOrNull() }
        runCatching { refresh(force = true) }
    }

    suspend fun searchPlaces(query: String): Result<List<WeatherPlace>> = withContext(Dispatchers.IO) {
        try {
            Result.success(httpClient.get(GEOCODING_URL) {
                parameter("name", query.trim())
                parameter("count", 8)
                parameter("language", "pt")
            }.body<GeocodingResponse>().results.map {
                WeatherPlace(it.name, listOfNotNull(it.admin1, it.country).joinToString(", "), it.latitude, it.longitude)
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun load(now: Long) {
        val chosen = _place.value
        runCatching {
            val geoFresh = cachedLat != null && cachedLon != null && now - cachedGeoAtMs < GEO_CACHE_MS
            if (chosen == null && !geoFresh) {
                val geo = httpClient.get(GEO_IP_URL).body<GeoIpDto>()
                val lat = geo.latitude?.toDoubleOrNull()
                val lon = geo.longitude?.toDoubleOrNull()
                if (lat != null && lon != null) {
                    cachedLat = lat
                    cachedLon = lon
                    cachedCity = geo.city?.takeIf(String::isNotBlank) ?: "Local"
                    cachedGeoAtMs = now
                }
            }
            val lat = chosen?.latitude ?: cachedLat ?: error("Localização IP indisponível")
            val lon = chosen?.longitude ?: cachedLon ?: error("Localização IP indisponível")

            val response = httpClient.get(OPEN_METEO_URL) {
                parameter("latitude", lat)
                parameter("longitude", lon)
                parameter("current", "temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m,wind_speed_10m,wind_direction_10m,dew_point_2m")
                parameter("hourly", "temperature_2m,weather_code,is_day,uv_index,precipitation")
                parameter("daily", "temperature_2m_max,temperature_2m_min,weather_code,uv_index_max,sunrise,sunset,precipitation_probability_max,wind_gusts_10m_max")
                parameter("timezone", "auto")
                parameter("forecast_days", 10)
                // O dia anterior entra só para somar a chuva das últimas 24 horas.
                parameter("past_days", 1)
            }.body<OpenMeteoResponseDto>()

            val current = response.current ?: error("Resposta Open-Meteo sem bloco current")
            val tempC = current.temperature2m?.roundToInt() ?: error("Temperatura ausente")
            val feelsC = current.apparentTemperature?.roundToInt() ?: tempC
            val (label, kind) = mapWmoCode(current.weatherCode, isDay = current.isDay == 1)

            val hours = response.hourly
            val today = current.time?.take(10)
            val todayIndex = response.daily?.time?.indexOf(today)?.takeIf { it >= 0 } ?: 0
            val currentHour = current.time?.take(13)
            val startIndex = hours?.time?.indexOfFirst { it.take(13) == currentHour }?.takeIf { it >= 0 } ?: 0
            val hourly = hours?.time?.indices?.drop(startIndex)?.take(24)?.map { i ->
                WeatherHour(hours.time[i], hours.temps.getOrNull(i)?.roundToInt(),
                    hours.codes.getOrNull(i) ?: 0, hours.day.getOrNull(i) == 1)
            }.orEmpty()
            val daily = response.daily?.let { day ->
                day.time.indices.drop(todayIndex).map { i ->
                    WeatherDay(day.time[i], day.minTemps.getOrNull(i)?.roundToInt(),
                        day.maxTemps.getOrNull(i)?.roundToInt(), day.codes.getOrNull(i) ?: 0,
                        day.rainChance.getOrNull(i)?.roundToInt(), day.sunrise.getOrNull(i), day.sunset.getOrNull(i))
                }
            }.orEmpty()
            val rain = hours?.precipitation.orEmpty()
            val uvEnd = hours?.time?.indices?.lastOrNull {
                hours.time[it].take(10) == today && (hours.uv.getOrNull(it) ?: 0.0) >= 3
            }?.let { hours.time[it].substring(11, 13).toInt() + 1 }
            val snapshot = WeatherSnapshot(
                city = chosen?.name ?: cachedCity,
                tempC = tempC,
                feelsLikeC = feelsC,
                minTempC = response.daily?.minTemps?.getOrNull(todayIndex)?.roundToInt(),
                maxTempC = response.daily?.maxTemps?.getOrNull(todayIndex)?.roundToInt(),
                conditionLabel = label,
                conditionKind = kind,
                updatedAtMs = now,
                humidity = current.humidity?.roundToInt(),
                windKmh = current.wind?.roundToInt(),
                uvIndex = hours?.uv?.getOrNull(startIndex) ?: response.daily?.uvMax?.getOrNull(todayIndex),
                sunrise = response.daily?.sunrise?.getOrNull(todayIndex)?.substringAfter("T"),
                sunset = response.daily?.sunset?.getOrNull(todayIndex)?.substringAfter("T"),
                windDirection = current.direction?.roundToInt(),
                gustKmh = response.daily?.gusts?.getOrNull(todayIndex)?.roundToInt(),
                dewPointC = current.dewPoint?.roundToInt(),
                // Cada valor horário soma a hora que terminou naquele horário.
                rainLast24Mm = rain.take(startIndex + 1).takeLast(24).takeIf { it.isNotEmpty() }?.sumOf { it ?: 0.0 },
                rainNext24Mm = rain.drop(startIndex + 1).take(24).takeIf { it.isNotEmpty() }?.sumOf { it ?: 0.0 },
                uvProtectionUntil = uvEnd?.let { "%02d:00".format(it) },
                hourly = hourly,
                daily = daily,
            )
            lastRefreshMs = now
            _state.value = snapshot
        }.onFailure { err ->
            logger.warn("Clima", "Falha ao atualizar clima: ${err.message}")
        }
    }

    companion object {
        private const val GEO_IP_URL = "https://get.geojs.io/v1/ip/geo.json"
        private const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
        private const val OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast"
        private const val REFRESH_INTERVAL_MS = 30L * 60_000L
        private const val GEO_CACHE_MS = 24L * 60L * 60_000L

        fun mapWmoCode(code: Int, isDay: Boolean): Pair<String, WeatherConditionKind> = when (code) {
            0 -> "Limpo" to if (isDay) WeatherConditionKind.CLEAR_DAY else WeatherConditionKind.CLEAR_NIGHT
            1, 2 -> "Parcialmente nublado" to WeatherConditionKind.PARTLY_CLOUDY
            3 -> "Nublado" to WeatherConditionKind.CLOUDY
            45, 48 -> "Neblina" to WeatherConditionKind.FOG
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "Chuva" to WeatherConditionKind.RAIN
            71, 73, 75, 77, 85, 86 -> "Neve" to WeatherConditionKind.SNOW
            95, 96, 99 -> "Tempestade" to WeatherConditionKind.STORM
            else -> "Tempo estável" to if (isDay) WeatherConditionKind.CLEAR_DAY else WeatherConditionKind.CLEAR_NIGHT
        }
    }
}
