package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.UrbanistFamily

@Composable
internal fun LumiDeviceGrid(
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    config: HomeConfig = HomeConfig(),
    initialRoom: String? = null,
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember(initialRoom) {
        mutableStateOf(initialRoom?.takeIf { it.isNotBlank() }?.let { "room:$it" } ?: "all")
    }
    val climateTargets by vm.climateTargets.collectAsStateWithLifecycle()

    val roomNames = remember(config.rooms) {
        (rooms + config.rooms.keys).distinct()
    }
    val devicesByRoom = remember(entities, roomNames, config) {
        roomNames.associateWith { room -> roomEntities(entities, room, config).sortedBy { it.name } }
    }
    val unassigned = remember(entities, devicesByRoom) {
        val assignedIds = devicesByRoom.values.flatten().map { it.id }.toSet()
        entities.filter { it.id !in assignedIds }
    }
    val activeCount = remember(entities) { entities.count { it.isActiveDevice } }

    val filtered = remember(entities, selectedTab, devicesByRoom, unassigned) {
        when {
            selectedTab == "all" -> entities
            selectedTab == "on" -> entities.filter { it.isActiveDevice }
            selectedTab == "other" -> unassigned
            selectedTab.startsWith("room:") -> devicesByRoom[selectedTab.removePrefix("room:")].orEmpty()
            else -> entities
        }
    }
    LaunchedEffect(selectedTab, activeCount, unassigned.size) {
        if (selectedTab == "on" && activeCount == 0) selectedTab = "all"
        if (selectedTab == "other" && unassigned.isEmpty()) selectedTab = "all"
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LumiChip("Todos (${entities.size})", selectedTab == "all") { selectedTab = "all" }
            if (activeCount > 0) {
                LumiChip("Ligados ($activeCount)", selectedTab == "on") { selectedTab = "on" }
            }
            roomNames.forEach { room ->
                val count = devicesByRoom[room]?.size ?: 0
                LumiChip("$room ($count)", selectedTab == "room:$room") { selectedTab = "room:$room" }
            }
            if (unassigned.isNotEmpty()) {
                LumiChip("Outros (${unassigned.size})", selectedTab == "other") { selectedTab = "other" }
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                LumiLabel("Nenhum dispositivo associado a este ambiente.", 14, Color.White.copy(alpha = 0.78f))
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val columns = if (maxWidth >= 760.dp) 4 else if (maxWidth >= 520.dp) 3 else 2
                // Só os cartões visíveis são montados, o que deixa a abertura rápida mesmo com muitos dispositivos.
                LazyVerticalGrid(
                    GridCells.Fixed(columns),
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }, contentType = { it.domain }) { entity ->
                        DeviceCard(
                            entity = entity,
                            pendingTemp = climateTargets[entity.id],
                            vm = vm,
                            onOpen = { selectedId = entity.id },
                        )
                    }
                }
            }
        }
    }

    val selected = entities.firstOrNull { it.id == selectedId }
    if (selected != null) {
        DeviceControlDialog(selected, vm) { selectedId = null }
    }
}

@Composable
private fun DeviceCard(
    entity: HomeEntity,
    pendingTemp: Float?,
    vm: LumiHomeViewModel,
    onOpen: () -> Unit,
) {
    val active = entity.isActiveDevice
    val shape = RoundedCornerShape(18.dp)
    val style = LocalCardStyle.current
    val ink = if (active) style.activeInk else style.ink
    val lightCaps = remember(entity) { if (entity.domain == "light") entity.lightCapabilities() else null }
    val fanCaps = remember(entity) { if (entity.domain == "fan") entity.fanCapabilities() else null }
    val accentTint = when {
        !active -> ink
        lightCaps?.displayRgb != null -> {
            val (r, g, b) = lightCaps.displayRgb
            Color(r, g, b)
        }
        style.light -> Color(0xFFFFAB19)
        else -> Color(0xFFB56800)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(124.dp)
            .clip(shape)
            .background(if (active) style.activeBackground else style.background)
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .clickable(onClick = onOpen)
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top row: icon + primary action toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(deviceIconForEntity(entity), null, Modifier.size(22.dp), tint = accentTint)
            val toggleIcon = when (entity.domain) {
                "lock" -> if (active) Icons.Rounded.LockOpen else Icons.Rounded.Lock
                "media_player" -> if (entity.state == "playing") Icons.Rounded.Pause else Icons.Rounded.PlayArrow
                "vacuum" -> if (entity.state == "cleaning") Icons.Rounded.Pause else Icons.Rounded.PlayArrow
                else -> Icons.Rounded.PowerSettingsNew
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape)
                    .background(ink.copy(alpha = 0.12f))
                    .clickable(enabled = entity.available) {
                        when (entity.domain) {
                            "cover" -> vm.command("cover", if (active) "close_cover" else "open_cover", entity.id)
                            "media_player" -> vm.command("media_player", "media_play_pause", entity.id)
                            "lock" -> vm.command("lock", if (active) "lock" else "unlock", entity.id)
                            "vacuum" -> vm.command("vacuum", if (entity.state == "cleaning") "pause" else "start", entity.id)
                            else -> vm.toggle(entity)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    toggleIcon,
                    "Alternar ${entity.name}",
                    Modifier.size(18.dp),
                    tint = ink.copy(alpha = if (entity.available) 1f else 0.38f),
                )
            }
        }

        // Middle: name + dynamic status summary
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                entity.name,
                fontFamily = UrbanistFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                entity.deviceStatusSummary(pendingTemp),
                fontFamily = UrbanistFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = ink.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Bottom quick inline strip (device-specific)
        Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.CenterStart) {
            when {
                !entity.available -> Unit
                entity.domain == "light" && active && lightCaps?.supportsBrightness == true && lightCaps.brightnessPct != null -> {
                    val frac = (lightCaps.brightnessPct / 100f).coerceIn(0.04f, 1f)
                    val barColor = lightCaps.displayRgb?.let { (r, g, b) -> Color(r, g, b) }
                        ?: if (style.light) Color(0xFFFFAB19) else Color(0xFFB56800)
                    InlineProgressBar(frac, barColor, ink.copy(alpha = 0.16f))
                }
                entity.domain == "climate" && active -> {
                    val target = pendingTemp ?: entity.temperature
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniIconButton(Icons.Rounded.Remove, "Diminuir temperatura", ink, target != null) {
                            vm.adjustTemperature(entity, -1)
                        }
                        Text(
                            degrees(target),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                        )
                        MiniIconButton(Icons.Rounded.Add, "Aumentar temperatura", ink, target != null) {
                            vm.adjustTemperature(entity, 1)
                        }
                    }
                }
                entity.domain == "cover" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniIconButton(Icons.Rounded.KeyboardArrowUp, "Abrir", ink, true) {
                            vm.command("cover", "open_cover", entity.id)
                        }
                        MiniIconButton(Icons.Rounded.Stop, "Parar", ink, true) {
                            vm.command("cover", "stop_cover", entity.id)
                        }
                        MiniIconButton(Icons.Rounded.KeyboardArrowDown, "Fechar", ink, true) {
                            vm.command("cover", "close_cover", entity.id)
                        }
                    }
                }
                entity.domain == "fan" && active && fanCaps?.supportsSpeed == true && fanCaps.percentage != null -> {
                    val frac = (fanCaps.percentage / 100f).coerceIn(0.04f, 1f)
                    InlineProgressBar(frac, Color(0xFF4CC9B0), ink.copy(alpha = 0.16f))
                }
                entity.domain == "media_player" && active -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniIconButton(Icons.Rounded.SkipPrevious, "Anterior", ink, true) {
                            vm.command("media_player", "media_previous_track", entity.id)
                        }
                        MiniIconButton(
                            if (entity.state == "playing") Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (entity.state == "playing") "Pausar" else "Tocar",
                            ink,
                            true,
                        ) {
                            vm.command("media_player", "media_play_pause", entity.id)
                        }
                        MiniIconButton(Icons.Rounded.SkipNext, "Próxima", ink, true) {
                            vm.command("media_player", "media_next_track", entity.id)
                        }
                    }
                }
                entity.domain == "lock" -> {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(ink.copy(alpha = 0.12f))
                            .clickable { vm.command("lock", if (active) "lock" else "unlock", entity.id) }
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            if (active) "Trancar" else "Destrancar",
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineProgressBar(fraction: Float, fill: Color, track: Color) {
    Box(
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(track),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .clip(RoundedCornerShape(50)).background(fill),
        )
    }
}

@Composable
private fun MiniIconButton(icon: ImageVector, label: String, ink: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(26.dp).clip(CircleShape)
            .background(ink.copy(alpha = 0.12f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(16.dp), tint = ink.copy(alpha = if (enabled) 1f else 0.35f))
    }
}
