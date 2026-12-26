package com.personalcontrol.center.integrations.weather

import com.personalcontrol.center.core.common.AppLogger
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
    val airQualityIndex: Int? = null,
    val hourly: List<WeatherHour> = emptyList(),
    val daily: List<WeatherDay> = emptyList(),
)

data class WeatherHour(val time: String, val tempC: Int?, val code: Int, val isDay: Boolean)
data class WeatherDay(val date: String, val minC: Int?, val maxC: Int?, val code: Int)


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
    @SerialName("uv_index") val uv: List<Double?> = emptyList(),
)

@Serializable
private data class AirQualityResponse(val current: AirQualityCurrent? = null)

@Serializable
private data class AirQualityCurrent(@SerialName("us_aqi") val aqi: Double? = null)

/**
 * Fetches free local weather without any API key using IP geolocation (geojs.io)
 * and Open-Meteo's official public forecast endpoint.
 */
@Singleton
class OpenMeteoWeatherClient @Inject constructor(
    private val httpClient: HttpClient,
    private val logger: AppLogger,
) {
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
        try {
        runCatching {
            val geoFresh = cachedLat != null && cachedLon != null && now - cachedGeoAtMs < GEO_CACHE_MS
            if (!geoFresh) {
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
            val lat = cachedLat ?: error("Localização IP indisponível")
            val lon = cachedLon ?: error("Localização IP indisponível")

            val response = httpClient.get(OPEN_METEO_URL) {
                parameter("latitude", lat)
                parameter("longitude", lon)
                parameter("current", "temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m,wind_speed_10m")
                parameter("hourly", "temperature_2m,weather_code,is_day,uv_index")
                parameter("daily", "temperature_2m_max,temperature_2m_min,weather_code,uv_index_max,sunrise,sunset")
                parameter("timezone", "auto")
                parameter("forecast_days", 7)
            }.body<OpenMeteoResponseDto>()

            val current = response.current ?: error("Resposta Open-Meteo sem bloco current")
            val tempC = current.temperature2m?.roundToInt() ?: error("Temperatura ausente")
            val feelsC = current.apparentTemperature?.roundToInt() ?: tempC
            val (label, kind) = mapWmoCode(current.weatherCode, isDay = current.isDay == 1)

            val hours = response.hourly
            val currentHour = current.time?.take(13)
            val startIndex = hours?.time?.indexOfFirst { it.take(13) == currentHour }?.takeIf { it >= 0 } ?: 0
            val hourly = hours?.time?.indices?.drop(startIndex)?.take(24)?.map { i ->
                WeatherHour(hours.time[i], hours.temps.getOrNull(i)?.roundToInt(),
                    hours.codes.getOrNull(i) ?: 0, hours.day.getOrNull(i) == 1)
            }.orEmpty()
            val daily = response.daily?.let { day ->
                day.time.indices.map { i ->
                    WeatherDay(day.time[i], day.minTemps.getOrNull(i)?.roundToInt(),
                        day.maxTemps.getOrNull(i)?.roundToInt(), day.codes.getOrNull(i) ?: 0)
                }
            }.orEmpty()
            // A previsão continua disponível se o serviço de qualidade do ar falhar.
            val aqi = withTimeoutOrNull(4_000L) {
                runCatching {
                    httpClient.get(AIR_QUALITY_URL) {
                        parameter("latitude", lat)
                        parameter("longitude", lon)
                        parameter("current", "us_aqi")
                    }.body<AirQualityResponse>().current?.aqi?.roundToInt()
                }.getOrNull()
            }
            val snapshot = WeatherSnapshot(
                city = cachedCity,
                tempC = tempC,
                feelsLikeC = feelsC,
                minTempC = response.daily?.minTemps?.firstOrNull()?.roundToInt(),
                maxTempC = response.daily?.maxTemps?.firstOrNull()?.roundToInt(),
                conditionLabel = label,
                conditionKind = kind,
                updatedAtMs = now,
                humidity = current.humidity?.roundToInt(),
                windKmh = current.wind?.roundToInt(),
                uvIndex = hours?.uv?.getOrNull(startIndex) ?: response.daily?.uvMax?.firstOrNull(),
                sunrise = response.daily?.sunrise?.firstOrNull()?.substringAfter("T"),
                sunset = response.daily?.sunset?.firstOrNull()?.substringAfter("T"),
                airQualityIndex = aqi,
                hourly = hourly,
                daily = daily,
            )
            lastRefreshMs = now
            _state.value = snapshot
        }.onFailure { err ->
            logger.warn("Clima", "Falha ao atualizar clima: ${err.message}")
        }
        } finally {
            refreshMutex.unlock()
        }
    }

    companion object {
        private const val GEO_IP_URL = "https://get.geojs.io/v1/ip/geo.json"
        private const val AIR_QUALITY_URL = "https://air-quality-api.open-meteo.com/v1/air-quality"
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
