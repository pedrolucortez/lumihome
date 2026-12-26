package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherDay
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

private val weatherCard = Color(0xFF102B28).copy(alpha = .82f)
private val weatherEdge = Color.White.copy(alpha = .14f)
private val weatherGold = Color(0xFFFFB21B)
private val weatherShape = RoundedCornerShape(12.dp)
private fun Modifier.weatherBox() = clip(weatherShape).background(weatherCard).border(1.dp, weatherEdge, weatherShape)

internal fun weatherWallpaper(weather: com.personalcontrol.center.integrations.weather.WeatherSnapshot?): Int =
    when (weather?.conditionKind) {
        WeatherConditionKind.CLEAR_DAY -> R.drawable.lumi_weather_ensolarado
        WeatherConditionKind.CLEAR_NIGHT -> R.drawable.lumi_weather_noite
        WeatherConditionKind.RAIN -> R.drawable.lumi_weather_chuvoso
        WeatherConditionKind.STORM -> R.drawable.lumi_weather_tempestade
        else -> R.drawable.lumi_weather_nublado
    }

@Composable
internal fun WeatherWidgetBackdrop(weather: com.personalcontrol.center.integrations.weather.WeatherSnapshot?) {
    Image(painterResource(weatherWallpaper(weather)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
        listOf(Color.Black.copy(alpha = .35f), Color.Black.copy(alpha = .12f), Color.Black.copy(alpha = .45f))
    )))
}

@Composable
internal fun LumiWeatherScreen(vm: LumiHomeViewModel, onHome: () -> Unit, onModule: (String) -> Unit, onBack: () -> Unit) {
    val weather by vm.weather.collectAsStateWithLifecycle()
    val data = weather
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Color(0xFF0A1514))) {
        Image(painterResource(weatherWallpaper(data)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = .40f), Color.Black.copy(alpha = .18f), Color.Black.copy(alpha = .38f))
        )))
        BoxWithConstraints(Modifier.fillMaxSize().padding(10.dp)) {
            val wide = maxWidth >= 600.dp && maxHeight >= 280.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BackAction(Modifier.align(Alignment.CenterStart), onBack)
                    HomeTabs("", onPanel = { onModule("painel") }, onTimer = { onModule("timer") },
                        onMusic = { onModule("musica") }, onHome = onHome)
                    SettingsAction(Modifier.align(Alignment.CenterEnd)) { onModule("config") }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LumiLabel(data?.city ?: "Clima", 17, Color.White, true)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(weatherIcon(data), null, Modifier.size(24.dp), tint = weatherGold)
                            LumiLabel(data?.let { "${it.tempC}°" } ?: "—", 38, Color.White, true)
                        }
                        LumiLabel(data?.conditionLabel ?: "Aguardando previsão", 11, Color.White)
                        if (data != null) LumiLabel("Máx ${data.maxTempC ?: "—"}° · Mín ${data.minTempC ?: "—"}°", 10, Color.White.copy(alpha = .8f))
                    }
                    Box(Modifier.align(Alignment.CenterEnd).size(34.dp).clip(CircleShape)
                        .background(weatherCard).clickable { vm.refreshWeather() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Refresh, "Atualizar previsão", Modifier.size(18.dp), tint = Color.White)
                    }
                }
                if (wide) {
                    HourlyForecast(data?.hourly.orEmpty(), Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WeeklyForecast(data?.daily.orEmpty(), Modifier.weight(1.45f).fillMaxHeight())
                        MetricsGrid(data, Modifier.weight(2.05f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HourlyForecast(data?.hourly.orEmpty(), Modifier.fillMaxWidth())
                        WeeklyForecast(data?.daily.orEmpty(), Modifier.fillMaxWidth().height(220.dp))
                        MetricsGrid(data, Modifier.fillMaxWidth().height(190.dp))
                        LumiChip("Atualizar previsão", true) { vm.refreshWeather() }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyForecast(hours: List<com.personalcontrol.center.integrations.weather.WeatherHour>, modifier: Modifier) {
    Column(modifier.weatherBox().padding(7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        LumiLabel("PREVISÃO POR HORA", 9, Color.White.copy(alpha = .75f), true)
        if (hours.isEmpty()) LumiLabel("Previsão horária indisponível", 12, Color.White)
        else BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 500.dp
            Row(Modifier.fillMaxWidth().then(if (wide) Modifier else Modifier.horizontalScroll(rememberScrollState())),
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            hours.filterIndexed { i, _ -> i % 3 == 0 }.forEachIndexed { index, hour ->
                Column((if (wide) Modifier.weight(1f) else Modifier.width(64.dp)).clip(RoundedCornerShape(8.dp))
                    .background(if (index == 0) Color.White.copy(alpha = .15f) else Color.Transparent).padding(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    LumiLabel(if (index == 0) "Agora" else hour.time.substringAfter("T").take(5), 10, Color.White)
                    val kind = OpenMeteoWeatherClient.mapWmoCode(hour.code, hour.isDay).second
                    Icon(IconForKind(kind), null, Modifier.size(16.dp), tint = weatherGold)
                    LumiLabel(hour.tempC?.let { "$it°" } ?: "—", 11, Color.White, true)
                }
            }
            }
        }
    }
}

private fun IconForKind(kind: WeatherConditionKind): ImageVector = when (kind) {
    WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherConditionKind.RAIN, WeatherConditionKind.STORM -> Icons.Rounded.WaterDrop
    WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
    WeatherConditionKind.CLOUDY, WeatherConditionKind.FOG -> Icons.Rounded.Cloud
    else -> Icons.Rounded.WbCloudy
}

@Composable
private fun WeeklyForecast(days: List<WeatherDay>, modifier: Modifier) {
    val low = days.mapNotNull { it.minC }.minOrNull() ?: 0
    val high = days.mapNotNull { it.maxC }.maxOrNull() ?: 1
    val range = (high - low).coerceAtLeast(1)
    Column(modifier.weatherBox().padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        LumiLabel("PREVISÃO PARA 7 DIAS", 10, Color.White.copy(alpha = .8f), true)
        if (days.isEmpty()) LumiLabel("Sem previsão semanal", 12, Color.White)
        days.take(7).forEachIndexed { index, day ->
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val label = if (index == 0) "Hoje" else runCatching {
                    LocalDate.parse(day.date).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.forLanguageTag("pt-BR"))
                }.getOrDefault("—").replace(".", "").replaceFirstChar { it.uppercase() }
                LumiLabel(label, 10, Color.White, modifier = Modifier.width(29.dp))
                Icon(IconForKind(OpenMeteoWeatherClient.mapWmoCode(day.code, true).second), null,
                    Modifier.size(13.dp), tint = weatherGold)
                LumiLabel(day.minC?.let { "$it°" } ?: "—", 9, Color.White.copy(alpha = .7f))
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    val y = size.height / 2
                    drawLine(Color.White.copy(alpha = .12f), Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
                    if (day.minC != null && day.maxC != null) {
                        val x1 = size.width * (day.minC - low).toFloat() / range
                        val x2 = size.width * (day.maxC - low).toFloat() / range
                        drawLine(Brush.horizontalGradient(listOf(Color(0xFF20C99B), weatherGold, Color(0xFFF15B36))),
                            Offset(x1, y), Offset(x2.coerceAtLeast(x1 + 1), y), 3.dp.toPx(), StrokeCap.Round)
                    }
                }
                LumiLabel(day.maxC?.let { "$it°" } ?: "—", 10, Color.White)
            }
        }
    }
}

@Composable
private fun MetricsGrid(data: com.personalcontrol.center.integrations.weather.WeatherSnapshot?, modifier: Modifier) {
    val uv = data?.uvIndex
    val uvRounded = uv?.roundToInt()
    val uvLabel = when {
        uvRounded == null -> "Indisponível"
        uvRounded < 3 -> "Baixo"
        uvRounded < 6 -> "Moderado"
        uvRounded < 8 -> "Alto"
        uvRounded < 11 -> "Muito alto"
        else -> "Extremo"
    }
    val air = data?.airQualityIndex
    val airLabel = when {
        air == null -> "Indisponível"
        air <= 50 -> "Boa"
        air <= 100 -> "Moderada"
        air <= 150 -> "Insalubre para sensíveis"
        else -> "Ruim"
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Metric("Índice UV", uv?.let { kotlin.math.round(it).toInt().toString() } ?: "—", uvLabel, Icons.Rounded.WbSunny, Modifier.weight(1f).fillMaxHeight())
            Metric("Pôr do sol", data?.sunset?.take(5) ?: "—", data?.sunrise?.take(5)?.let { "Nascer $it" } ?: "", Icons.Rounded.WbTwilight, Modifier.weight(1f).fillMaxHeight())
            Metric("Vento", data?.windKmh?.let { "$it km/h" } ?: "—", "Velocidade atual", Icons.Rounded.Air, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Metric("Umidade", data?.humidity?.let { "$it%" } ?: "—", "Umidade relativa", Icons.Rounded.WaterDrop, Modifier.weight(1f).fillMaxHeight())
            Metric("Qualidade do ar", air?.toString() ?: "—", airLabel, Icons.Rounded.Cloud, Modifier.weight(1f).fillMaxHeight())
            Metric("Sensação", data?.let { "${it.feelsLikeC}°" } ?: "—", "Temperatura aparente", Icons.Rounded.Thermostat, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Metric(label: String, value: String, detail: String, icon: ImageVector, modifier: Modifier) {
    Column(modifier.weatherBox().padding(7.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(13.dp), tint = weatherGold)
            LumiLabel(label, 10, Color.White.copy(alpha = .8f))
        }
        Column {
            LumiLabel(value, 18, Color.White, true)
            LumiLabel(detail, 9, Color.White.copy(alpha = .7f))
        }
    }
}
