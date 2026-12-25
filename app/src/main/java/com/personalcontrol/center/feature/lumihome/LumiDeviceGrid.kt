package com.personalcontrol.center.feature.lumihome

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable
internal fun LumiDeviceGrid(
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    details: @Composable (HomeEntity) -> Unit,
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 650.dp) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entities.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { entity ->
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
                        val shape = RoundedCornerShape(20.dp)
                        Box(Modifier.weight(1f).height(112.dp).clip(shape)
                            .background(LumiSurface).border(1.dp, LumiBorder, shape)
                            .clickable { selectedId = entity.id }.padding(11.dp)) {
                            Icon(icon, null, Modifier.size(22.dp).align(Alignment.TopStart),
                                tint = if (active) LumiPrimary else LumiMuted)
                            Column(Modifier.align(Alignment.BottomStart).padding(end = 37.dp)) {
                                LumiLabel(entity.name, 15, bold = true)
                                LumiLabel(if (!entity.available) "Indisponível" else if (active) "Ligado" else "Desligado",
                                    11, LumiMuted)
                            }
                            Box(Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape)
                                .background(if (active) LumiPrimary else LumiCard)
                                .clickable(enabled = entity.available) {
                                    when (entity.domain) {
                                        "cover" -> vm.command("cover", if (active) "close_cover" else "open_cover", entity.id)
                                        "media_player" -> vm.command("media_player", "media_play_pause", entity.id)
                                        else -> vm.toggle(entity)
                                    }
                                }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PowerSettingsNew, "Alternar " + entity.name,
                                    Modifier.size(19.dp), tint = when {
                                        !entity.available -> LumiMuted.copy(alpha = 0.4f)
                                        active -> LumiInk
                                        else -> LumiMuted
                                    })
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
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
