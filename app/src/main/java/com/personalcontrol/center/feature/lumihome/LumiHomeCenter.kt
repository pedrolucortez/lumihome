package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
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
private val amber = Color(0xFFFFAB19)
private val localeBr = Locale.forLanguageTag("pt-BR")
private val cardShape = RoundedCornerShape(18.dp)
private val pill = RoundedCornerShape(50)

@Composable
fun LumiHomeScreen(viewModel: LumiHomeViewModel, onModule: (String) -> Unit, onWork: () -> Unit) {
    LiveHome(viewModel)
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
            val wide = maxWidth >= 600.dp && maxHeight >= 260.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wide) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        WeatherPill(weather, { onModule("clima") }, Modifier.align(Alignment.CenterStart))
                        HomeTabs("inicio", { onModule("painel") }, { onModule("timer") }, { onModule("musica") })
                        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HomeClockPill()
                            SettingsAction { onModule("config") }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        WeatherPill(weather, { onModule("clima") })
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HomeClockPill()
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
                                Modifier.weight(1f).fillMaxHeight(), onWork, amber)
                            ImageTile(R.drawable.lumi_home_casa, "Casa", Icons.Rounded.Home,
                                Modifier.weight(1f).fillMaxHeight(), { onModule("casa") })
                            LumiAgendaPreview(snapshot, Modifier.weight(2f).fillMaxHeight(), viewModel::createReminder) { onModule("agenda") }
                        }
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeatherTile(weather, Modifier.weight(2f).fillMaxHeight()) { onModule("clima") }
                            StopwatchTile(viewModel.tools, Modifier.weight(1f).fillMaxHeight()) { onModule("cronometro") }
                            CalculatorTile(viewModel.tools, Modifier.weight(1f).fillMaxHeight()) { onModule("calculadora") }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ImageTile(R.drawable.lumi_home_work, "Trabalho", Icons.Rounded.WorkOutline,
                                Modifier.weight(1f).height(112.dp), onWork, amber)
                            ImageTile(R.drawable.lumi_home_casa, "Casa", Icons.Rounded.Home,
                                Modifier.weight(1f).height(112.dp), { onModule("casa") })
                        }
                        LumiAgendaPreview(snapshot, Modifier.fillMaxWidth().height(200.dp), viewModel::createReminder) { onModule("agenda") }
                        WeatherTile(weather, Modifier.fillMaxWidth().height(120.dp)) { onModule("clima") }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StopwatchTile(viewModel.tools, Modifier.weight(1f).height(112.dp)) { onModule("cronometro") }
                            CalculatorTile(viewModel.tools, Modifier.weight(1f).height(112.dp)) { onModule("calculadora") }
                        }
                    }
                }

            }
        }
        message?.let {
            Box(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(cardShape).background(glass)
                .clickable { viewModel.clearMessage() }.padding(12.dp)) { LumiLabel(it) }
        }
    }
}

@Composable
private fun HomeClockPill() {
    val now = currentTime()
    val time = remember(now) { SimpleDateFormat("HH:mm", localeBr).format(Date(now)) }
    Row(Modifier.clip(pill).background(glass.copy(alpha = .75f)).border(1.dp, edge, pill)
        .height(36.dp).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.Schedule, "Hora local", Modifier.size(15.dp), tint = Color.White)
        LumiLabel(time, 13, Color.White, true)
    }
}

@Composable
internal fun HomeTabs(selected: String, onPanel: () -> Unit, onTimer: () -> Unit, onMusic: () -> Unit, onHome: () -> Unit = {}) {
    val animations = LocalAnimationsEnabled.current
    Row(Modifier.height(40.dp).clip(pill).background(glass.copy(alpha = .75f))
        .border(1.dp, edge, pill).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(
            Triple("painel", "Painel", onPanel), Triple("inicio", "Início", onHome),
            Triple("timer", "Timer", onTimer), Triple("musica", "Música", onMusic),
        ).forEach { (id, label, action) ->
            val selectedTab = selected == id
            val background by animateColorAsState(
                if (selectedTab) Color.White else Color.Transparent,
                tween(if (animations) 160 else 0), label = "Fundo da aba",
            )
            val foreground by animateColorAsState(
                if (selectedTab) glass else Color.White,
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
    Row(modifier.clip(pill).background(glass.copy(alpha = .75f)).border(1.dp, edge, pill)
        .clickable(onClick = onBack).height(36.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Rounded.ArrowBack, "Voltar", Modifier.size(18.dp), tint = Color.White)
        LumiLabel("Voltar", 13, Color.White, true)
    }
}

@Composable
internal fun SettingsAction(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(36.dp).clip(CircleShape).background(glass.copy(alpha = .75f)).border(1.dp, edge, CircleShape)
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Settings, "Configurações", Modifier.size(20.dp), tint = Color.White)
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
internal fun WeatherPill(weather: WeatherSnapshot?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(pill).background(glass.copy(alpha = .65f)).border(1.dp, edge, pill)
        .clickable(onClick = onClick).height(36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(weatherIcon(weather), "Clima", Modifier.size(18.dp), tint = amber)
        LumiLabel(weather?.let { "${it.tempC}°" } ?: "Clima", 14, Color.White, true)
        if (weather != null) LumiLabel("· Máx ${weather.maxTempC ?: "—"}° · Mín ${weather.minTempC ?: "—"}°", 11, Color.White)
    }
}

@Composable
private fun ImageTile(res: Int, label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit, tint: Color = Color.White) {
    Box(modifier.clip(cardShape).background(glass).border(1.dp, edge, cardShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Image(painterResource(res), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .48f)))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(30.dp), tint = tint)
            LumiLabel(label, 12, Color.White)
        }
    }
}

@Composable
private fun WeatherTile(weather: WeatherSnapshot?, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(cardShape).background(glass).border(1.dp, edge, cardShape).clickable(onClick = onClick)) {
        WeatherWidgetBackdrop(weather)
        Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                LumiLabel(weather?.city ?: "Local", 12, Color.White)
                LumiLabel(weather?.let { "${it.tempC}°" } ?: "—", 40, Color.White, true)
            }
            Column(horizontalAlignment = Alignment.End) {
                Icon(weatherIcon(weather), null, Modifier.size(30.dp), tint = amber)
                LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 12, Color.White)
                if (weather != null) LumiLabel("Máx ${weather.maxTempC ?: "—"}° · Mín ${weather.minTempC ?: "—"}°", 11, Color.White)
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
