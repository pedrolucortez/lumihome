package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

@Composable
internal fun LumiDeviceGrid(
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    details: @Composable (HomeEntity) -> Unit,
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 700.dp) 4 else if (maxWidth >= 500.dp) 3 else 2
        // Só os cartões visíveis são montados, o que deixa a abertura rápida mesmo com muitos dispositivos.
        LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(entities, key = { it.id }, contentType = { "device" }) { entity ->
                val active = when (entity.domain) {
                    "climate" -> entity.available && entity.state != "off"
                    "cover" -> entity.state in setOf("open", "opening")
                    else -> entity.on
                }
                val icon = when (entity.domain) {
                    "light" -> Icons.Rounded.Lightbulb
                    "switch" -> Icons.Rounded.Power
                    "fan" -> Icons.Rounded.Air
                    "climate" -> Icons.Rounded.Thermostat
                    "cover" -> Icons.Rounded.Blinds
                    "media_player" -> Icons.Rounded.Speaker
                    else -> Icons.Rounded.Devices
                }
                val shape = RoundedCornerShape(18.dp)
                val lightSurface = active && entity.available
                val ink = if (lightSurface) Color(0xFF15201E) else Color.White
                Box(Modifier.fillMaxWidth().height(112.dp).clip(shape)
                    .background(if (lightSurface) Color.White.copy(alpha = .88f) else Color(0xFF101918).copy(alpha = .72f))
                    .border(1.dp, Color.White.copy(alpha = .25f), shape)
                    .clickable { selectedId = entity.id }.padding(12.dp)) {
                    Icon(icon, null, Modifier.size(22.dp).align(Alignment.TopStart),
                        tint = if (lightSurface) Color(0xFFB56800) else Color.White)
                    Column(Modifier.align(Alignment.BottomStart).padding(end = 34.dp)) {
                        LumiLabel(entity.name, 15, ink, bold = true)
                        LumiLabel(if (!entity.available) "Indisponível" else if (active) "Ligado" else "Desligado",
                            11, ink.copy(alpha = .78f))
                    }
                    Box(Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape)
                        .background(if (lightSurface) Color.Black.copy(alpha = .10f) else Color.White.copy(alpha = .10f))
                        .clickable(enabled = entity.available) {
                            when (entity.domain) {
                                "cover" -> vm.command("cover", if (active) "close_cover" else "open_cover", entity.id)
                                "media_player" -> vm.command("media_player", "media_play_pause", entity.id)
                                else -> vm.toggle(entity)
                            }
                        }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PowerSettingsNew, "Alternar " + entity.name,
                            Modifier.size(19.dp), tint = ink.copy(alpha = if (entity.available) 1f else .4f))
                    }
                }
            }
        }
    }
    val selected = entities.firstOrNull { it.id == selectedId }
    if (selected != null) {
        AlertDialog(onDismissRequest = { selectedId = null },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { details(selected) } },
            confirmButton = { LumiChip("Fechar", true) { selectedId = null } })
    }
}
