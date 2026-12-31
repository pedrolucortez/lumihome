package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.common.ScreenLocker
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.delay

private val linkAccent = Color(0xFF80CBC4)
private val linkText = Color(0xFFF4F6F7)
private val linkShape = RoundedCornerShape(14.dp)

/** Resumo dos vínculos para o botão que abre o seletor. */
internal fun WidgetBinding.summary(entities: List<HomeEntity>): String {
    val devices = when (links.size) {
        0 -> null
        1 -> links.keys.first().let { id -> entities.firstOrNull { it.id == id }?.name ?: id }
        else -> "${links.size} dispositivos"
    }
    return when {
        devices == null && !lockScreen -> "Sem ação (vincular…)"
        devices == null -> "Bloquear a tela"
        lockScreen -> "Bloquear a tela + $devices"
        else -> "Vínculo: $devices"
    }
}

/** Filtros por ambiente, tipo e estado. Só mostra opções que têm algum dispositivo. */
@Composable
internal fun DeviceFilterBar(
    entities: List<HomeEntity>,
    byRoom: Map<String, Set<String>>,
    filter: DeviceFilter,
    onChange: (DeviceFilter) -> Unit,
    selectedCount: Int? = null,
) {
    val ids = remember(entities) { entities.mapTo(hashSetOf()) { it.id } }
    val roomCounts = remember(ids, byRoom) {
        byRoom.mapValues { (_, members) -> members.count { it in ids } }.filterValues { it > 0 }
    }
    val withoutRoom = remember(ids, byRoom) { (ids - byRoom.values.flatten().toSet()).size }
    val typeCounts = remember(entities) { entities.groupingBy { it.domain }.eachCount() }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterRow("Ambiente:") {
            LumiChip("Todos", filter.room == null) { onChange(filter.copy(room = null)) }
            roomCounts.forEach { (room, count) ->
                LumiChip("$room ($count)", filter.room == room) { onChange(filter.copy(room = room)) }
            }
            if (withoutRoom > 0) LumiChip("Sem ambiente ($withoutRoom)", filter.room == NO_ROOM) {
                onChange(filter.copy(room = NO_ROOM))
            }
        }
        FilterRow("Tipo:") {
            LumiChip("Todos", filter.type == null) { onChange(filter.copy(type = null)) }
            deviceTypeLabels.forEach { (type, label) ->
                val count = typeCounts[type] ?: 0
                if (count > 0) LumiChip("$label ($count)", filter.type == type) { onChange(filter.copy(type = type)) }
            }
        }
        FilterRow("Mostrar:") {
            LumiChip("Ligados agora", filter.onlyActive) { onChange(filter.copy(onlyActive = !filter.onlyActive)) }
            if (selectedCount != null) LumiChip("Selecionados ($selectedCount)", filter.onlySelected) {
                onChange(filter.copy(onlySelected = !filter.onlySelected))
            }
            if (filter.isActive) LumiChip("Limpar filtros", icon = Icons.Rounded.Close) { onChange(DeviceFilter()) }
        }
    }
}

@Composable
private fun FilterRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
        content()
    }
}

/** Seletor de vários dispositivos e da ação de bloquear a tela, dentro dos modais de widget. */
@Composable
internal fun ColumnScope.WidgetLinkPicker(
    entities: List<HomeEntity>,
    config: HomeConfig,
    binding: WidgetBinding,
    onChange: (WidgetBinding) -> Unit,
    onDone: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeviceFilter()) }
    val linkable = remember(entities) { entities.filter { it.domain in deviceTypeLabels }.sortedBy { it.name } }
    val byRoom = remember(linkable, config.rooms) { devicesByRoom(linkable, config) }
    val shown = remember(linkable, byRoom, filter, query, binding.links.keys) {
        filterDevices(linkable, byRoom, filter, query, binding.links.keys)
    }
    val pending = shown.filter { it.id !in binding.links }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassModalIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar", onClick = onDone)
        Text(
            "Vincular dispositivos (${binding.links.size})",
            color = linkText,
            fontFamily = UrbanistFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        LumiChip("Concluir", selected = true, onClick = onDone)
    }

    // Busca e filtros rolam junto com a lista: em telas baixas eles ocupariam todo o espaço.
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 230.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
        item(key = "__lock__", span = { GridItemSpan(maxLineSpan) }) {
            LinkRow(
                icon = Icons.Rounded.Lock,
                title = "Bloquear a tela",
                detail = "Executa as ações escolhidas abaixo, depois bloqueia e apaga a tela",
                selected = binding.lockScreen,
                onClick = { onChange(binding.copy(lockScreen = !binding.lockScreen)) },
            )
        }
        item(key = "__search__", span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar dispositivo…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                singleLine = true,
                colors = lumiFieldColors(),
                shape = linkShape,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "__filters__", span = { GridItemSpan(maxLineSpan) }) {
            DeviceFilterBar(linkable, byRoom, filter, { filter = it }, selectedCount = binding.links.size)
        }
        item(key = "__bulk__", span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pending.isNotEmpty() && (filter.isActive || query.isNotBlank())) {
                    LumiChip("Selecionar os ${pending.size} da lista", icon = Icons.Rounded.Check) {
                        onChange(binding.copy(links = binding.links + pending.associate { it.id to defaultLinkAction(it.id) }))
                    }
                }
                if (binding.links.isNotEmpty()) LumiChip("Remover todos", icon = Icons.Rounded.LinkOff) {
                    onChange(binding.copy(links = emptyMap()))
                }
                Text(
                    when {
                        linkable.isEmpty() -> "Conecte o Home Assistant para ver os dispositivos."
                        shown.isEmpty() -> "Nenhum dispositivo com esses filtros."
                        binding.lockScreen -> "Escolha o que cada dispositivo faz antes de bloquear."
                        else -> "Com mais de um, um toque liga ou desliga todos juntos."
                    },
                    color = Color.White.copy(alpha = 0.72f),
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                )
            }
        }
        items(shown, key = { it.id }) { entity ->
            val action = binding.links[entity.id]
            LinkRow(
                icon = deviceIcon(entity),
                title = entity.name,
                detail = listOfNotNull(
                    deviceTypeLabels[entity.domain],
                    byRoom.entries.firstOrNull { entity.id in it.value }?.key,
                    if (entity.available) null else "indisponível",
                ).joinToString(" · "),
                selected = action != null,
                onClick = { onChange(binding.toggled(entity.id)) },
            ) {
                if (action != null && binding.lockScreen) {
                    val cover = entity.domain == "cover"
                    val label = when {
                        entity.domain in runnable -> "Executar"
                        entity.domain == "lock" -> "Trancar"
                        action == "on" -> if (cover) "Abrir" else "Ligar"
                        else -> if (cover) "Fechar" else "Desligar"
                    }
                    LumiChip(label) {
                        if (entity.domain !in runnable && entity.domain != "lock") {
                            onChange(binding.copy(links = binding.links + (entity.id to if (action == "on") "off" else "on")))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(linkShape)
            .background(if (selected) Color(0xFF416660).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.08f))
            .border(
                if (selected) 1.5.dp else 0.75.dp,
                if (selected) linkAccent else Color.White.copy(alpha = 0.16f),
                linkShape,
            )
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = linkAccent)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = linkText,
                fontFamily = UrbanistFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                color = Color.White.copy(alpha = 0.62f),
                fontFamily = UrbanistFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
        Icon(
            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            if (selected) "Selecionado" else "Não selecionado",
            Modifier.size(20.dp),
            tint = if (selected) linkAccent else Color.White.copy(alpha = 0.55f),
        )
    }
}

/** Widget com vários vínculos e, se escolhido, o bloqueio da tela. */
@Composable
internal fun DeviceGroupSlot(
    widget: PanelWidget,
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val style = LocalCardStyle.current
    val activeCount = remember(widget.links, entities) { groupActiveCount(widget.links, entities) }
    val active = activeCount > 0 && !widget.lockScreen
    val label = widget.displayName?.takeIf { it.isNotBlank() } ?: if (widget.lockScreen) "Bloquear a tela" else "Grupo"
    val status = when {
        widget.lockScreen && widget.links.isEmpty() -> "Toque para bloquear"
        widget.lockScreen -> "${widget.links.size} ações + bloqueio"
        activeCount > 0 -> "$activeCount de ${widget.links.size} ligados"
        else -> "${widget.links.size} dispositivos"
    }
    var taps by remember { mutableIntStateOf(0) }
    var animating by remember { mutableStateOf(false) }
    LaunchedEffect(taps) {
        if (taps > 0) {
            animating = true
            delay(3_000L)
            animating = false
        }
    }
    val cardBg by animateColorAsState(
        if (active) style.activeBackground else style.background, tween(220), label = "groupCardBg",
    )
    val ink by animateColorAsState(if (active) style.activeInk else style.ink, tween(220), label = "groupCardInk")

    BoxWithConstraints(
        modifier = modifier
            .panelCard(cardBg)
            .clickable {
                if (widget.lockScreen && !ScreenLocker.isEnabled(context)) {
                    vm.notify("Autorize o bloqueio da tela e toque de novo no widget.")
                    ScreenLocker.requestEnable(context)
                } else {
                    taps += 1
                    vm.runDeviceGroup(widget, label)
                }
            }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Em celulares deitados um widget 1×1 tem pouca altura: o nome não pode ser cortado.
        val compact = maxHeight < 78.dp
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
        ) {
            SmartDeviceAnimatedIcon(
                iconKey = resolveSmartDeviceIconKey(widget.icon, if (widget.lockScreen) "lock" else "light"),
                active = active,
                animateMotion = animating,
                color = ink,
                backgroundColor = cardBg,
                modifier = Modifier.size(if (compact) 24.dp else 36.dp),
            )
            Text(
                label,
                color = ink,
                fontFamily = UrbanistFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (!compact) Text(
                status,
                color = ink.copy(alpha = 0.75f),
                fontFamily = UrbanistFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
