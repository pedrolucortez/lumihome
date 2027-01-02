package com.personalcontrol.center.feature.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaText
import com.personalcontrol.center.integrations.deck.DeckActionType
import com.personalcontrol.center.integrations.deck.DeckConnection
import com.personalcontrol.center.integrations.deck.DeckEndpoint
import com.personalcontrol.center.integrations.deck.DeckListItem
import com.personalcontrol.center.integrations.deck.DeckProtocol
import com.personalcontrol.center.integrations.deck.DeckStatus
import kotlinx.coroutines.flow.Flow

private data class ActionInfo(val type: DeckActionType, val label: String, val icon: String)

private val Actions = listOf(
    ActionInfo(DeckActionType.OPEN_APP, "Abrir aplicativo", "app"),
    ActionInfo(DeckActionType.RUN_SHORTCUT, "Executar Atalho", "bolt"),
    ActionInfo(DeckActionType.PLAY_PAUSE, "Play/Pause", "play"),
    ActionInfo(DeckActionType.PREVIOUS, "Anterior", "previous"),
    ActionInfo(DeckActionType.NEXT, "Próxima", "next"),
    ActionInfo(DeckActionType.MUTE, "Mudo", "mute"),
    ActionInfo(DeckActionType.VOLUME_DOWN, "Volume −", "volume_down"),
    ActionInfo(DeckActionType.VOLUME_UP, "Volume +", "volume_up"),
    ActionInfo(DeckActionType.LOCK, "Bloquear Mac", "lock"),
    ActionInfo(DeckActionType.SWITCH_APP, "Alternar aplicativo", "switch"),
)

private val DialogShape = RoundedCornerShape(24.dp)
private val ItemShape = RoundedCornerShape(12.dp)

/** Em paisagem o teclado deixa pouco mais de 100 dp: nesse momento só o conteúdo rolável fica na tela. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckDialog(width: Dp, onDismiss: () -> Unit, actions: @Composable RowScope.() -> Unit,
                       content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val typing = WindowInsets.isImeVisible
        Column(Modifier.imePadding().padding(horizontal = 16.dp, vertical = if (typing) 4.dp else 16.dp)
            .widthIn(max = width).fillMaxWidth().clip(DialogShape)
            .background(MesaColors.Panel).border(1.dp, Color.White.copy(alpha = .16f), DialogShape)
            .padding(horizontal = 18.dp, vertical = if (typing) 6.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
            if (!typing) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
    }
}

@Composable
private fun DialogButton(label: String, primary: Boolean = false, enabled: Boolean = true,
                         color: Color = MesaColors.Text, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clip(ItemShape)
        .background(when { primary && enabled -> MesaColors.Green; primary -> MesaColors.Track; else -> Color.Transparent })
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center) {
        MesaText(label, 14, when { primary && enabled -> MesaColors.OnGreen; enabled -> color; else -> MesaColors.Muted }, bold = true)
    }
}

@Composable
private fun DeckField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
                      keyboard: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                      actions: KeyboardActions = KeyboardActions.Default) {
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), singleLine = true, keyboardOptions = keyboard,
        keyboardActions = actions,
        label = { MesaText(label, 12, MesaColors.Muted) }, shape = ItemShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MesaColors.Text, unfocusedTextColor = MesaColors.Text, cursorColor = MesaColors.Green,
            focusedBorderColor = MesaColors.Green, unfocusedBorderColor = MesaColors.Track))
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, icon: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(ItemShape)
        .background(if (selected) MesaColors.Green.copy(alpha = .28f) else Color.Transparent)
        .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        icon?.let { DeckIcons[it] }?.let { Icon(it, null, Modifier.size(20.dp), tint = MesaColors.Text) }
        MesaText(label, 14, bold = selected)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckEditorDialog(
    initial: DeckButton?, connected: Boolean, loadOptions: suspend (String) -> List<DeckListItem>?,
    onSave: (DeckButton) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var icon by remember { mutableStateOf(initial?.icon ?: "app") }
    var action by remember { mutableStateOf(initial?.action ?: DeckActionType.OPEN_APP) }
    var value by remember { mutableStateOf(initial?.value.orEmpty()) }
    var confirm by remember { mutableStateOf(initial?.confirm ?: false) }
    var color by remember { mutableIntStateOf(initial?.color ?: 0xFFFFFF) }
    var opacity by remember { mutableFloatStateOf(initial?.opacity ?: .09f) }
    var hex by remember { mutableStateOf("%06X".format(color)) }
    // Nome e ícone acompanham a ação até a pessoa escolher os seus.
    var ownLabel by remember { mutableStateOf(initial != null) }
    var ownIcon by remember { mutableStateOf(initial != null) }
    val source = when (action) {
        DeckActionType.OPEN_APP -> "apps"
        DeckActionType.RUN_SHORTCUT -> "shortcuts"
        else -> null
    }
    val valid = label.isNotBlank() && (source == null || value.isNotBlank()) && hex.length == 6 && hex.toIntOrNull(16) != null

    DeckDialog(820.dp, onDismiss, actions = {
        if (initial != null) DialogButton("Remover", color = MesaColors.Danger, onClick = onRemove)
        Spacer(Modifier.weight(1f))
        DialogButton("Cancelar", onClick = onDismiss)
        DialogButton("Salvar", primary = true, enabled = valid) {
            onSave(DeckButton(label.trim(), icon, action, value.trim().takeIf { source != null }, confirm,
                color, opacity, initial?.takeIf { it.value == value && it.action == action }?.appIcon))
        }
    }) {
        if (!WindowInsets.isImeVisible) MesaText(if (initial == null) "Novo botão" else "Editar botão", 18, bold = true)
        Row(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 420.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(.8f).verticalScroll(rememberScrollState())) {
                Actions.forEach { info ->
                    ChoiceRow(info.label, info.type == action, info.icon) {
                        if (info.type != action) value = ""
                        action = info.type
                        if (!ownIcon) icon = info.icon
                        if (!ownLabel) label = if (info.type == DeckActionType.OPEN_APP || info.type == DeckActionType.RUN_SHORTCUT) "" else info.label
                    }
                }
            }
            Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (source != null) OptionPicker(source, value, connected, loadOptions) { item ->
                    value = item.id
                    if (!ownLabel) label = item.name
                }
                DeckField(label, { label = it.take(24); ownLabel = it.isNotEmpty() }, "Nome")
                if (action == DeckActionType.OPEN_APP) MesaText("O ícone do Mac é usado automaticamente.", 12, MesaColors.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeckIcons.forEach { (key, image) ->
                        Box(Modifier.size(44.dp).clip(ItemShape)
                            .background(if (icon == key) MesaColors.Green else MesaColors.Track.copy(alpha = .5f))
                            .clickable(role = Role.RadioButton) { icon = key; ownIcon = true }
                            .semantics { contentDescription = "Ícone $key" }, contentAlignment = Alignment.Center) {
                            Icon(image, null, Modifier.size(22.dp), tint = if (icon == key) MesaColors.OnGreen else MesaColors.Text)
                        }
                    }
                }
                MesaText("Fundo do botão", 14, bold = true)
                DeckField(hex, { text ->
                    hex = text.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    hex.toIntOrNull(16)?.takeIf { hex.length == 6 }?.let { color = it }
                }, "Cor hexadecimal (RRGGBB)")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0xFFFFFF, 0x38BDF8, 0x22C55E, 0xF59E0B, 0xEF4444, 0xA855F7, 0x111827).forEach { preset ->
                        Box(Modifier.size(26.dp).clip(ItemShape)
                            .background(Color(0xFF000000 or preset.toLong()))
                            .border(1.dp, Color.White.copy(alpha = .4f), ItemShape)
                            .clickable { color = preset; hex = "%06X".format(preset) })
                    }
                }
                MesaText("Opacidade do fundo: ${(opacity * 100).toInt()}%", 13, MesaColors.Muted)
                Slider(opacity, { opacity = it }, valueRange = 0f..1f)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MesaText("Pedir confirmação antes de executar", 14, modifier = Modifier.weight(1f), lines = 2)
                    Switch(confirm, { confirm = it }, colors = SwitchDefaults.colors(
                        checkedTrackColor = MesaColors.Green, checkedThumbColor = MesaColors.OnGreen))
                }
            }
        }
    }
}

/** Lista vinda do Mac. Sem conexão, ainda dá para digitar. */
@Composable
private fun OptionPicker(source: String, value: String, connected: Boolean,
                         load: suspend (String) -> List<DeckListItem>?, onPick: (DeckListItem) -> Unit) {
    var options by remember(source) { mutableStateOf<List<DeckListItem>?>(null) }
    var loading by remember(source) { mutableStateOf(connected) }
    var filter by remember(source) { mutableStateOf("") }
    LaunchedEffect(source, connected) {
        if (!connected) { loading = false; return@LaunchedEffect }
        loading = true
        options = load(source) ?: options
        loading = false
    }
    val apps = source == "apps"
    val list = options
    when {
        loading -> MesaText("Consultando o Mac…", 13, MesaColors.Muted)
        list.isNullOrEmpty() -> {
            DeckField(value, { onPick(DeckListItem(it, if (apps) "" else it.take(24))) },
                if (apps) "Identificador (ex.: com.apple.Safari)" else "Nome do Atalho")
            MesaText(when {
                !connected -> "Conecte o Mac para escolher em uma lista."
                apps -> "O Mac não enviou a lista de aplicativos."
                else -> "Nenhum Atalho disponível no Mac."
            }, 12, MesaColors.Muted, lines = 2)
        }
        else -> {
            if (list.size > 8) DeckField(filter, { filter = it }, if (apps) "Buscar aplicativo" else "Buscar Atalho")
            val shown = list.filter { it.name.contains(filter.trim(), ignoreCase = true) }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(ItemShape).background(Color.Black.copy(alpha = .25f))) {
                items(shown, key = { it.id }) { ChoiceRow(it.name, it.id == value) { onPick(it) } }
            }
        }
    }
}

@Composable
internal fun DeckConfirmDialog(title: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    DeckDialog(400.dp, onDismiss, actions = {
        Spacer(Modifier.weight(1f))
        DialogButton("Cancelar", onClick = onDismiss)
        DialogButton(confirmLabel, primary = true, onClick = onConfirm)
    }) {
        MesaText(title, 17, bold = true, lines = 2)
    }
}

@Composable
internal fun DeckPairingDialog(progress: PairingProgress, nearby: Flow<List<DeckEndpoint>>,
                               onPair: (String, Int, String) -> Unit, onDismiss: () -> Unit) {
    val macs by nearby.collectAsStateWithLifecycle(emptyList())
    var chosen by remember { mutableStateOf<DeckEndpoint?>(null) }
    var address by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    LaunchedEffect(macs) { if (chosen == null && address.isBlank()) chosen = macs.singleOrNull() }
    val normalized = DeckProtocol.normalizeCode(code)
    val target = parseDeckAddress(address) ?: chosen?.let { it.host to it.port }

    val ready = !progress.busy && target != null && normalized.length == DeckProtocol.CODE_LENGTH
    val submit = { if (ready) target?.let { (host, port) -> onPair(host, port, normalized) } }
    val keyboardController = LocalSoftwareKeyboardController.current

    DeckDialog(520.dp, onDismiss, actions = {
        Spacer(Modifier.weight(1f))
        DialogButton("Cancelar", onClick = onDismiss)
        DialogButton(if (progress.busy) "Pareando…" else "Parear", primary = true, enabled = ready) { submit() }
    }) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MesaText("Parear Mac", 18, bold = true)
            MesaText("No Mac, abra o Lumi Deck na barra de menus e toque em Parear tablet.", 13, MesaColors.Muted, lines = 3)
            if (macs.isEmpty()) MesaText("Procurando Macs na rede…", 13, MesaColors.Muted)
            macs.forEach { mac ->
                ChoiceRow(mac.name, address.isBlank() && mac.macId == chosen?.macId) { chosen = mac; address = "" }
            }
            DeckField(address, { address = it.trim() }, "Endereço do Mac (se não aparecer acima)",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next))
            DeckField(code, { code = it.uppercase().take(DeckProtocol.CODE_LENGTH + 1) }, "Código de 8 caracteres",
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { keyboardController?.hide(); submit() }))
            progress.error?.let { MesaText(it, 13, MesaColors.Danger, lines = 3) }
        }
    }
}

/** "192.168.0.10" ou "192.168.0.10:47800". Null quando vazio ou inválido. */
internal fun parseDeckAddress(text: String): Pair<String, Int>? {
    val host = text.trim().substringBefore(':')
    if (host.isEmpty() || host.any { !it.isLetterOrDigit() && it != '.' && it != '-' }) return null
    if (':' !in text) return host to DeckProtocol.DEFAULT_PORT
    return text.trim().substringAfter(':').toIntOrNull()?.takeIf { it in 1..65535 }?.let { host to it }
}

@Composable
internal fun DeckConnectionDialog(connection: DeckConnection, onRetry: () -> Unit, onPairAgain: () -> Unit,
                                  onUnpair: () -> Unit, onDismiss: () -> Unit) {
    DeckDialog(480.dp, onDismiss, actions = {
        DialogButton("Esquecer Mac", color = MesaColors.Danger, onClick = onUnpair)
        Spacer(Modifier.weight(1f))
        when (connection.status) {
            DeckStatus.REJECTED -> DialogButton("Parear", primary = true, onClick = onPairAgain)
            DeckStatus.CONNECTED -> DialogButton("Fechar", primary = true, onClick = onDismiss)
            else -> DialogButton("Tentar agora", primary = true, onClick = onRetry)
        }
    }) {
        MesaText(connection.macName ?: "Mac", 18, bold = true)
        MesaText(when (connection.status) {
            DeckStatus.CONNECTED -> "Conectado pela rede local, com criptografia."
            DeckStatus.REJECTED -> "Este Mac não reconhece mais o tablet. Faça o pareamento de novo."
            DeckStatus.OFFLINE -> "Verifique se o Mac está ligado, na mesma rede e com o Lumi Deck aberto."
            else -> "Conectando ao Mac…"
        }, 13, MesaColors.Muted, lines = 3)
    }
}

@Composable
internal fun DeckButtonMenu(label: String, onEdit: () -> Unit, onMove: () -> Unit,
                            onDelete: () -> Unit, onDismiss: () -> Unit) {
    DeckDialog(400.dp, onDismiss, actions = {
        Spacer(Modifier.weight(1f))
        DialogButton("Fechar", onClick = onDismiss)
    }) {
        MesaText(label, 18, bold = true)
        ChoiceRow("Editar botão", false, onClick = onEdit)
        ChoiceRow("Mover para outra posição ou página", false, onClick = onMove)
        ChoiceRow("Excluir atalho", false, onClick = onDelete)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckMoveDialog(layout: DeckLayout, page: Int, slot: Int,
                            onMove: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var targetPage by remember { mutableIntStateOf(page) }
    var targetSlot by remember { mutableIntStateOf(slot) }
    DeckDialog(480.dp, onDismiss, actions = {
        Spacer(Modifier.weight(1f))
        DialogButton("Cancelar", onClick = onDismiss)
        DialogButton("Mover", primary = true) { onMove(targetPage, targetSlot) }
    }) {
        MesaText("Mover botão", 18, bold = true)
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MesaText("Página", 13, MesaColors.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(layout.deckPages) { index ->
                    DialogButton("${index + 2}", primary = targetPage == index) {
                        targetPage = index
                        targetSlot = 0
                    }
                }
            }
            MesaText("Posição de destino", 13, MesaColors.Muted)
            repeat(layout.slots) { index ->
                val label = layout.button(targetPage, index)?.label ?: "Vazia"
                ChoiceRow("${index + 1} · $label", targetSlot == index) { targetSlot = index }
            }
            if (layout.button(targetPage, targetSlot) != null) {
                MesaText("Se a posição estiver ocupada, os botões trocam de lugar.", 12, MesaColors.Muted, lines = 2)
            }
        }
    }
}

@Composable
internal fun DeckSettingsDialog(layout: DeckLayout, onResize: (Int, Int) -> Boolean,
                                onConnection: () -> Unit, onDismiss: () -> Unit) {
    var columns by remember { mutableIntStateOf(layout.columns) }
    var rows by remember { mutableIntStateOf(layout.rows) }
    var error by remember { mutableStateOf(false) }
    DeckDialog(440.dp, onDismiss, actions = {
        Spacer(Modifier.weight(1f))
        DialogButton("Cancelar", onClick = onDismiss)
        DialogButton("Salvar", primary = true) {
            if (onResize(columns, rows)) onDismiss() else error = true
        }
    }) {
        MesaText("Configurar Deck", 18, bold = true)
        MesaText("Colunas", 13, MesaColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { value -> DialogButton("$value", primary = columns == value) { columns = value; error = false } }
        }
        MesaText("Linhas", 13, MesaColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..4).forEach { value -> DialogButton("$value", primary = rows == value) { rows = value; error = false } }
        }
        if (error) MesaText("Não há espaço para todos os botões nessa grade.", 13, MesaColors.Danger, lines = 2)
        MesaText("Toque em uma posição vazia para criar. Segure um botão para editar, mover ou excluir.", 13,
            MesaColors.Muted, lines = 3)
        ChoiceRow("Conexão com o Mac", false, onClick = onConnection)
    }
}
