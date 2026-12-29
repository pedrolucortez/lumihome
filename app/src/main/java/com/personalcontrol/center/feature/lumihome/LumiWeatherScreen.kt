package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.integrations.weather.WeatherConditionKind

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
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BackAction(onBack = onBack)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HomeClockPill()
                    SettingsAction { onModule("config") }
                }
            }
            WeatherBody(vm, data, Modifier.fillMaxWidth().weight(1f))
        }
    }
}
