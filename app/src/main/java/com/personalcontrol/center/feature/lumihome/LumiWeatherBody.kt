package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherPlace
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val cardShape = RoundedCornerShape(16.dp)
private val CardStyle.sun: Color get() = if (light) Color(0xFFB34700) else Color(0xFFFF9340)
private val CardStyle.rain: Color get() = if (light) Color(0xFF1F5FB8) else Color(0xFF7FB2FF)
private fun Modifier.weatherBox(style: CardStyle) = clip(cardShape).background(style.background)
    .border(1.dp, Color.White.copy(alpha = .2f), cardShape).padding(12.dp)

private fun kindIcon(kind: WeatherConditionKind): ImageVector = when (kind) {
    WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherConditionKind.RAIN -> Icons.Rounded.WaterDrop
    WeatherConditionKind.STORM -> Icons.Rounded.Thunderstorm
    WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
    WeatherConditionKind.CLOUDY, WeatherConditionKind.FOG -> Icons.Rounded.Cloud
    WeatherConditionKind.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
}

private fun kindTint(kind: WeatherConditionKind, style: CardStyle): Color = when (kind) {
    WeatherConditionKind.CLEAR_DAY -> style.sun
    WeatherConditionKind.CLEAR_NIGHT, WeatherConditionKind.RAIN, WeatherConditionKind.STORM -> style.rain
    else -> style.ink
}

@Composable
internal fun WeatherBody(vm: LumiHomeViewModel, weather: WeatherSnapshot?, modifier: Modifier) {
    var choosing by remember { mutableStateOf(false) }
    val now = remember(currentTime()) { LocalTime.now() }
    BoxWithConstraints(modifier) {
        val wide = maxWidth >= 600.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WeatherHeader(weather, { choosing = true }) { vm.refreshWeather() }
            if (weather != null) {
                HourlyCard(weather)
                if (wide) Row(Modifier.fillMaxWidth().height(380.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DailyCard(weather, Modifier.weight(1f).fillMaxHeight())
                    MetricCards(weather, now, Modifier.weight(1.45f).fillMaxHeight())
                } else {
                    DailyCard(weather, Modifier.fillMaxWidth().height(380.dp))
                    MetricCards(weather, now, Modifier.fillMaxWidth().height(380.dp))
                }
            }
        }
    }
    if (choosing) PlaceDialog(vm) { choosing = false }
}

@Composable
private fun WeatherHeader(weather: WeatherSnapshot?, onPlace: () -> Unit, onRefresh: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Trocar cidade", onClick = onPlace)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.LocationOn, null, Modifier.size(13.dp), tint = Color.White)
                LumiLabel("MINHA LOCALIZAÇÃO", 10, Color.White, true)
                Icon(Icons.Rounded.Edit, "Trocar cidade", Modifier.size(13.dp), tint = Color.White.copy(alpha = .78f))
            }
            LumiLabel(weather?.city ?: "Clima", 26, Color.White, true)
            LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 13, Color.White, true)
            if (weather != null) LumiLabel("Máx: ${weather.maxTempC ?: "—"}°   Mín: ${weather.minTempC ?: "—"}°", 11, Color.White.copy(alpha = .78f))
        }
        Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onRefresh), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Refresh, "Atualizar previsão", Modifier.size(18.dp), tint = Color.White.copy(alpha = .78f))
        }
        Spacer(Modifier.width(14.dp))
        if (weather != null) Icon(kindIcon(weather.conditionKind), null, Modifier.size(46.dp), tint = kindTint(weather.conditionKind, CardStyle()))
        Spacer(Modifier.width(12.dp))
        Text(weather?.let { "${it.tempC}°" } ?: "—", color = Color.White, fontFamily = UrbanistFamily,
            fontWeight = FontWeight.Light, fontSize = 58.sp, maxLines = 1)
    }
}

@Composable
private fun CardTitle(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val style = LocalCardStyle.current
    val ink = style.ink
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, Modifier.size(13.dp), tint = ink.copy(alpha = .78f))
        LumiLabel(text, 10, ink.copy(alpha = .78f), true)
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(LumiText.copy(alpha = .12f)))

@Composable
private fun HourlyCard(weather: WeatherSnapshot) {
    val style = LocalCardStyle.current
    val ink = style.ink
    val columns = remember(weather) { hourColumns(weather) }
    Column(Modifier.fillMaxWidth().weatherBox(style), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(Icons.Rounded.Schedule, "PREVISÃO POR HORA")
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { LumiLabel(weatherSummary(weather), 11, ink) }
        }
        Divider()
        if (columns.isEmpty()) LumiLabel("Previsão horária indisponível", 12, ink)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fits = maxWidth >= 600.dp
            Row(Modifier.fillMaxWidth().then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState()))) {
                columns.forEach { hour ->
                    Column(if (fits) Modifier.weight(if (hour.event) 1.5f else 1f) else Modifier.width(if (hour.event) 100.dp else 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LumiLabel(hour.label, 11, ink, true)
                        Icon(hour.kind?.let(::kindIcon) ?: Icons.Rounded.WbTwilight, null, Modifier.size(20.dp),
                            tint = hour.kind?.let { kindTint(it, style) } ?: style.sun)
                        LumiLabel(hour.value, if (hour.event) 11 else 14, ink, true)
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCard(weather: WeatherSnapshot, modifier: Modifier) {
    val style = LocalCardStyle.current
    val ink = style.ink
    val days = weather.daily.take(10)
    val low = days.mapNotNull { it.minC }.minOrNull() ?: 0
    val range = ((days.mapNotNull { it.maxC }.maxOrNull() ?: 1) - low).coerceAtLeast(1)
    Column(modifier.weatherBox(style)) {
        CardTitle(Icons.Rounded.CalendarMonth, "PREVISÃO DE ${days.size} DIAS", Modifier.padding(bottom = 6.dp))
        days.forEachIndexed { index, day ->
            Divider()
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                val label = if (index == 0) "Hoje" else runCatching {
                    LocalDate.parse(day.date).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.forLanguageTag("pt-BR"))
                }.getOrDefault("—").replace(".", "").replaceFirstChar { it.uppercase() }
                val kind = OpenMeteoWeatherClient.mapWmoCode(day.code, true).second
                LumiLabel(label, 13, ink, true, Modifier.width(44.dp))
                Icon(kindIcon(kind), null, Modifier.size(17.dp), tint = kindTint(kind, style))
                Box(Modifier.width(38.dp).padding(start = 3.dp)) {
                    if (kind in setOf(WeatherConditionKind.RAIN, WeatherConditionKind.STORM) && (day.rainChance ?: 0) > 0)
                        LumiLabel("${day.rainChance}%", 9, style.rain, true)
                }
                LumiLabel(day.minC?.let { "$it°" } ?: "—", 12, ink.copy(alpha = .78f))
                Canvas(Modifier.weight(1f).height(10.dp).padding(horizontal = 6.dp)) {
                    val y = size.height / 2
                    val stroke = 4.dp.toPx()
                    fun x(temp: Int) = stroke / 2 + (size.width - stroke) * ((temp - low).toFloat() / range).coerceIn(0f, 1f)
                    drawLine(ink.copy(alpha = .16f), Offset(stroke / 2, y), Offset(size.width - stroke / 2, y), stroke, StrokeCap.Round)
                    if (day.minC != null && day.maxC != null) drawLine(
                        Brush.horizontalGradient(listOf(Color(0xFF6FB7FF), Color(0xFF5FD08A), Color(0xFFFFA84D)), x(day.minC), x(day.maxC) + 1f),
                        Offset(x(day.minC), y), Offset(x(day.maxC), y), stroke, StrokeCap.Round)
                    if (index == 0) drawCircle(ink, 3.dp.toPx(), Offset(x(weather.tempC), y))
                }
                LumiLabel(day.maxC?.let { "$it°" } ?: "—", 12, ink, true)
            }
        }
    }
}

@Composable
private fun MetricCards(weather: WeatherSnapshot, now: LocalTime, modifier: Modifier) {
    val style = LocalCardStyle.current
    val ink = style.ink
    val gap = Arrangement.spacedBy(10.dp)
    Column(modifier, verticalArrangement = gap) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
            val cell = Modifier.weight(1f).fillMaxHeight()
            val uv = weather.uvIndex?.roundToInt()
            Metric(Icons.Rounded.WbSunny, "ÍNDICE UV", uv?.toString() ?: "—", uvAdvice(weather, now), cell) {
                if (uv != null) {
                    LumiLabel(uvLabel(uv), 13, ink, true)
                    UvBar(uv)
                }
            }
            Metric(Icons.Rounded.WbTwilight, "PÔR DO SOL", weather.sunset?.take(5) ?: "—",
                "Nascer do sol: ${weather.sunrise?.take(5) ?: "—"}", cell) {
                SunArc(sunProgress(weather.sunrise, weather.sunset, now))
            }
            Metric(Icons.Rounded.Air, "VENTO", weather.windKmh?.let { "$it km/h" } ?: "—",
                weather.gustKmh?.let { "Rajadas de até $it km/h" } ?: "", cell) {
                weather.windDirection?.let { degrees ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()) {
                        LumiLabel("Direção\n${windDirection(degrees)}", 11, ink)
                        Compass(degrees)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
            val cell = Modifier.weight(1f).fillMaxHeight()
            Metric(Icons.Rounded.WaterDrop, "PRECIPITAÇÃO", weather.rainLast24Mm?.let(::millimeters) ?: "—",
                weather.rainNext24Mm?.let {
                    if (it < .05) "Sem chuva prevista para as próximas 24 horas." else "${millimeters(it)} previstos para as próximas 24 horas."
                } ?: "", cell) { LumiLabel("Nas últimas 24h", 11, ink) }
            Metric(Icons.Rounded.Thermostat, "SENSAÇÃO", "${weather.feelsLikeC}°", feelsText(weather.feelsLikeC, weather.tempC), cell)
            Metric(Icons.Rounded.WaterDrop, "UMIDADE", weather.humidity?.let { "$it%" } ?: "—",
                weather.dewPointC?.let { "O ponto de orvalho é de $it°." } ?: "", cell)
        }
    }
}

@Composable
private fun Metric(icon: ImageVector, title: String, value: String, detail: String, modifier: Modifier,
                   content: @Composable ColumnScope.() -> Unit = {}) {
    val style = LocalCardStyle.current
    val ink = style.ink
    Column(modifier.weatherBox(style)) {
        CardTitle(icon, title)
        Spacer(Modifier.height(8.dp))
        LumiLabel(value, 24, ink, true)
        content()
        Spacer(Modifier.weight(1f))
        Text(detail, color = ink, fontFamily = UrbanistFamily, fontWeight = FontWeight.Medium,
            fontSize = 11.sp, lineHeight = 14.sp, maxLines = 3)
    }
}

@Composable
private fun UvBar(uv: Int) {
    val style = LocalCardStyle.current
    val ink = style.ink
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp)) {
        val y = size.height / 2
        val stroke = 4.dp.toPx()
        drawLine(Brush.horizontalGradient(listOf(Color(0xFF55D07A), Color(0xFFFFD54F), Color(0xFFFF8A4C), Color(0xFFE0569B))),
            Offset(stroke / 2, y), Offset(size.width - stroke / 2, y), stroke, StrokeCap.Round)
        drawCircle(ink, 4.dp.toPx(), Offset((size.width * (uv / 11f).coerceIn(0f, 1f)).coerceIn(size.height / 2, size.width - size.height / 2), y))
    }
}

/** Caminho do sol. O trecho já percorrido fica em destaque; à noite só o pontilhado aparece. */
@Composable
private fun SunArc(progress: Float?) {
    val style = LocalCardStyle.current
    val ink = style.ink
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(38.dp)) {
        val dot = 5.dp.toPx()
        val arc = Size(size.width - 2 * dot, (size.height - dot) * 2)
        val corner = Offset(dot, dot)
        drawArc(ink.copy(alpha = .35f), 180f, 180f, false, corner, arc,
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
        drawLine(ink.copy(alpha = .12f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        if (progress != null) {
            drawArc(style.sun, 180f, 180f * progress, false, corner, arc, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            val angle = PI * (1 + progress)
            drawCircle(style.sun, dot, Offset((corner.x + arc.width / 2 * (1 + cos(angle))).toFloat(),
                (corner.y + arc.height / 2 * (1 + sin(angle))).toFloat()))
        }
    }
}

/** A seta aponta para onde o vento vai; os graus informam de onde ele vem. */
@Composable
private fun Compass(degrees: Int) {
    val style = LocalCardStyle.current
    val ink = style.ink
    Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(ink.copy(alpha = .35f), size.minDimension / 2 - 1.dp.toPx(),
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f))))
            val angle = Math.toRadians(degrees.toDouble())
            val reach = size.minDimension * .25f
            val from = Offset((sin(angle) * reach).toFloat(), (-cos(angle) * reach).toFloat())
            drawLine(style.rain, center + from, center - from, 2.dp.toPx(), StrokeCap.Round)
            drawCircle(ink, 3.dp.toPx(), center - from)
        }
        LumiLabel("N", 7, ink.copy(alpha = .78f), modifier = Modifier.align(Alignment.TopCenter))
        LumiLabel("S", 7, ink.copy(alpha = .78f), modifier = Modifier.align(Alignment.BottomCenter))
        LumiLabel("L", 7, ink.copy(alpha = .78f), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 3.dp))
        LumiLabel("O", 7, ink.copy(alpha = .78f), modifier = Modifier.align(Alignment.CenterStart).padding(start = 3.dp))
    }
}

@Composable
private fun PlaceDialog(vm: LumiHomeViewModel, onClose: () -> Unit) {
    val current by vm.weatherPlace.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherPlace>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        results = emptyList()
        status = null
        if (query.trim().length < 3) return@LaunchedEffect
        delay(450)
        status = "Buscando…"
        vm.searchPlaces(query).onSuccess {
            results = it
            status = if (it.isEmpty()) "Nenhuma cidade encontrada." else null
        }.onFailure { status = "Não foi possível buscar. Confira a internet." }
    }
    LumiAlertDialog(onDismissRequest = onClose, title = { Text("Cidade da previsão") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Buscar cidade") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                status?.let { LumiLabel(it, 13, LumiMuted) }
                results.forEach { place ->
                    PlaceRow(place.name, place.region, place == current) { vm.setWeatherPlace(place); onClose() }
                }
                PlaceRow("Automática", "Pela internet. Pode mostrar a cidade do provedor.", current == null) {
                    vm.setWeatherPlace(null); onClose()
                }
            }
        },
        confirmButton = { LumiChip("Fechar", onClick = onClose) })
}

@Composable
private fun PlaceRow(name: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LumiCard).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            LumiLabel(name, 14, bold = true)
            LumiLabel(detail, 12, LumiMuted)
        }
        if (selected) Icon(Icons.Rounded.CheckCircle, "Selecionada", Modifier.size(20.dp), tint = LumiPrimary)
    }
}
