package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.core.common.YouTubeAppLauncher
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import com.personalcontrol.center.core.design.LocalAnimationsEnabled
import com.personalcontrol.center.core.design.UrbanistFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.R
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val glass = Color(0xFF101918)
private val edge = Color.White.copy(alpha = .25f)
private val localeBr = Locale.forLanguageTag("pt-BR")
private val cardShape = RoundedCornerShape(18.dp)
private val pill = RoundedCornerShape(50)

@Composable
fun LumiHomeScreen(viewModel: LumiHomeViewModel, onModule: (String) -> Unit, onWork: () -> Unit) {
    LiveHome(viewModel)
    val config by viewModel.config.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val museState by viewModel.museGadget.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val openYouTube = {
        if (!YouTubeAppLauncher.open(context)) {
            viewModel.notify("YouTube indisponível neste aparelho")
        }
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
            val wide = maxWidth >= 600.dp && maxHeight >= 260.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wide) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        WeatherPill(weather, { onModule("clima") }, Modifier.align(Alignment.CenterStart), showRange = false)
                        HomeTabs("inicio", { onModule("painel") }, { onModule("timer") }, { onModule("musica") })
                        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MuseAction(connected = museState.canChat) { onModule("muse") }
                            YouTubeAction(onClick = openYouTube)
                            SettingsAction { onModule("config") }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        WeatherPill(weather, { onModule("clima") }, showRange = false)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MuseAction(connected = museState.canChat) { onModule("muse") }
                            YouTubeAction(onClick = openYouTube)
                            SettingsAction { onModule("config") }
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        HomeTabs("inicio", { onModule("painel") }, { onModule("timer") }, { onModule("musica") })
                    }
                }
                if (wide) {
                    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ImageTile(R.drawable.lumi_home_work, "Trabalho", Icons.Rounded.WorkOutline,
                                Modifier.weight(1f).fillMaxHeight(), onWork, accent = true)
                            ImageTile(R.drawable.lumi_home_casa, "Casa", Icons.Rounded.Home,
                                Modifier.weight(1f).fillMaxHeight(), { onModule("casa") })
                            LumiAgendaPreview(snapshot, Modifier.weight(2f).fillMaxHeight(), viewModel::createReminder) { onModule("agenda") }
                        }
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StyledCard(config, "clima") {
                                WeatherTile(weather, "clima" !in config.panelCardOverrides, Modifier.weight(2f).fillMaxHeight()) { onModule("clima") }
                            }
                            StopwatchTile(viewModel.tools, Modifier.weight(1f).fillMaxHeight())
                            CalculatorTile(Modifier.weight(1f).fillMaxHeight()) { onModule("calculadora") }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ImageTile(R.drawable.lumi_home_work, "Trabalho", Icons.Rounded.WorkOutline,
                                Modifier.weight(1f).height(112.dp), onWork, accent = true)
                            ImageTile(R.drawable.lumi_home_casa, "Casa", Icons.Rounded.Home,
                                Modifier.weight(1f).height(112.dp), { onModule("casa") })
                        }
                        LumiAgendaPreview(snapshot, Modifier.fillMaxWidth().height(200.dp), viewModel::createReminder) { onModule("agenda") }
                        StyledCard(config, "clima") {
                            WeatherTile(weather, "clima" !in config.panelCardOverrides, Modifier.fillMaxWidth().height(120.dp)) { onModule("clima") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StopwatchTile(viewModel.tools, Modifier.weight(1f).height(112.dp))
                            CalculatorTile(Modifier.weight(1f).height(112.dp)) { onModule("calculadora") }
                        }
                    }
                }

            }
        }
        message?.let {
            LumiToast(it, Modifier.align(Alignment.BottomCenter)) { viewModel.clearMessage() }
        }
    }
}

@Composable
internal fun HomeClockPill() {
    val now = currentTime()
    val time = remember(now) { SimpleDateFormat("HH:mm", localeBr).format(Date(now)) }
    Row(Modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .height(36.dp).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.Schedule, "Hora local", Modifier.size(15.dp), tint = LumiText)
        LumiLabel(time, 13, LumiText, true)
    }
}

@Composable
internal fun HomeTabs(selected: String, onPanel: () -> Unit, onTimer: () -> Unit, onMusic: () -> Unit, onHome: () -> Unit = {}) {
    val animations = LocalAnimationsEnabled.current
    val style = LocalCardStyle.current
    Row(Modifier.height(40.dp).clip(pill).background(LumiSurface)
        .border(1.dp, edge, pill).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(
            Triple("painel", "Painel", onPanel), Triple("inicio", "Início", onHome),
            Triple("timer", "Timer", onTimer), Triple("musica", "Música", onMusic),
        ).forEach { (id, label, action) ->
            val selectedTab = selected == id
            val background by animateColorAsState(
                if (selectedTab) style.ink else style.ink.copy(alpha = 0f),
                tween(if (animations) 160 else 0), label = "Fundo da aba",
            )
            val foreground by animateColorAsState(
                if (selectedTab) style.activeInk else style.ink,
                tween(if (animations) 160 else 0), label = "Texto da aba",
            )
            Box(Modifier.width(68.dp).fillMaxHeight().clip(pill).background(background)
                .clickable(onClick = action), contentAlignment = Alignment.Center) {
                Text(label, color = foreground, fontFamily = UrbanistFamily, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun BackAction(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Row(modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .clickable(onClick = onBack).height(36.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Rounded.ArrowBack, "Voltar", Modifier.size(18.dp), tint = LumiText)
        LumiLabel("Voltar", 13, LumiText, true)
    }
}

@Composable
internal fun YouTubeAction(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .clickable(onClick = onClick).height(36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Rounded.SmartDisplay, "YouTube", Modifier.size(18.dp), tint = youTubeBrandRed)
        LumiLabel("YouTube", 13, LumiText, true)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SettingsAction(
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(LumiSurface)
            .border(1.dp, edge, CircleShape)
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Settings, "Configurações", Modifier.size(20.dp), tint = LumiText)
    }
}

internal fun weatherIcon(weather: WeatherSnapshot?): ImageVector = when (weather?.conditionKind) {
    WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherConditionKind.RAIN, WeatherConditionKind.STORM -> Icons.Rounded.WaterDrop
    WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
    WeatherConditionKind.CLOUDY, WeatherConditionKind.FOG -> Icons.Rounded.Cloud
    else -> Icons.Rounded.WbCloudy
}

@Composable
internal fun WeatherPill(weather: WeatherSnapshot?, onClick: () -> Unit, modifier: Modifier = Modifier, showRange: Boolean = false) {
    Row(modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .clickable(onClick = onClick).height(36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (showRange) {
            Icon(weatherIcon(weather), "Clima", Modifier.size(18.dp), tint = LocalCardStyle.current.accent)
            LumiLabel(weather?.let { "${it.tempC}°" } ?: "Clima", 14, LumiText, true)
            if (weather != null) LumiLabel("· Máx ${weather.maxTempC ?: "—"}° · Mín ${weather.minTempC ?: "—"}°", 11, LumiText)
        } else {
            val now = currentTime()
            val time = remember(now) { SimpleDateFormat("HH:mm", localeBr).format(Date(now)) }
            LumiLabel(time, 15, LumiText, true)
            LumiLabel("·", 12, LumiMuted)
            Icon(weatherIcon(weather), "Clima", Modifier.size(16.dp), tint = LocalCardStyle.current.accent)
            LumiLabel(weather?.let { "${it.tempC}°" } ?: "Clima", 12, LumiText)
        }
    }
}

@Composable
private fun ImageTile(res: Int, label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit, accent: Boolean = false) {
    // A foto cobre o card, então a cor escolhida vai no fundo do nome.
    val style = LocalCardStyle.current
    Box(modifier.clip(cardShape).background(glass).border(1.dp, edge, cardShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Image(painterResource(res), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .3f)))
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(style.background).padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(26.dp), tint = if (accent) style.accent else style.ink)
            LumiLabel(label, 13, style.ink, true)
        }
    }
}

@Composable
private fun WeatherTile(weather: WeatherSnapshot?, picture: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = if (picture) Color.White else style.ink
    Box(modifier.clip(cardShape).background(style.background).border(1.dp, edge, cardShape).clickable(onClick = onClick)) {
        if (picture) WeatherWidgetBackdrop(weather)
        Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                LumiLabel(weather?.city ?: "Local", 12, ink)
                LumiLabel(weather?.let { "${it.tempC}°" } ?: "—", 40, ink, true)
            }
            Column(horizontalAlignment = Alignment.End) {
                Icon(weatherIcon(weather), null, Modifier.size(30.dp), tint = if (picture) Color(0xFFFFAB19) else style.accent)
                LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 12, ink)
                if (weather != null) LumiLabel("Máx ${weather.maxTempC ?: "—"}° · Mín ${weather.minTempC ?: "—"}°", 11, ink)
            }
        }
    }
}

@Composable
private fun CalendarTile(day: String, number: String, month: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(cardShape).background(Color(0xFFF4F4F4)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().background(Color(0xFFB91C1C)).padding(5.dp), contentAlignment = Alignment.Center) {
            LumiLabel(day, 12, Color.White)
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            LumiLabel(number, 23, glass, true)
            LumiLabel(month, 12, glass)
        }
    }
}
