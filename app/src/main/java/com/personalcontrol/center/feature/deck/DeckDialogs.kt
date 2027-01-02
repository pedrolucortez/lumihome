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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI

private data class ActionInfo(val type: DeckActionType, val label: String, val icon: String)

private val Actions = listOf(
    ActionInfo(DeckActionType.OPEN_APP, "Abrir aplicativo", "app"),
    ActionInfo(DeckActionType.OPEN_CHROME_TAB, "Abrir guia no Chrome", "chrome"),
    ActionInfo(DeckActionType.OPEN_CHROME_BOOKMARK, "Favorito do Chrome", "chrome"),
    ActionInfo(DeckActionType.LOCATE_DEVICE, "Localizar dispositivo", "location"),
    ActionInfo(DeckActionType.INFO, "Informações (sem ação)", "devices"),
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

@Serializable
internal data class DeckChromeTab(val url: String = "", val profile: String = "", val bookmarkId: String? = null) {
    fun valid(): Boolean {
        if (profile.isBlank()) return false
        if (!bookmarkId.isNullOrBlank()) return true
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() !in listOf("http", "https")) return false
        if (uri.host.isNullOrBlank()) return false
        if (uri.userInfo != null) return false
        return true
    }

    companion object {
        fun read(value: String?): DeckChromeTab =
            runCatching { Json.decodeFromString<DeckChromeTab>(value.orEmpty()) }.getOrDefault(DeckChromeTab())
    }
}

@Serializable
private data class ChromeBookmarkQuery(val profile: String, val query: String, val offset: Int)

@Composable
private fun ChromeBookmarkPicker(profile: String, selected: String?,
                                 load: suspend (String) -> List<DeckListItem>?, onSelect: (DeckListItem) -> Unit) {
    var query by remember(profile) { mutableStateOf("") }
    var pages by remember(profile, query) { mutableIntStateOf(1) }
    var items by remember(profile, query) { mutableStateOf<List<DeckListItem>>(emptyList()) }
    var loading by remember(profile, query) { mutableStateOf(false) }
    var hasMore by remember(profile, query) { mutableStateOf(false) }
    LaunchedEffect(profile, query, pages) {
        loading = true
        delay(250)
        val result = mutableListOf<DeckListItem>()
        for (page in 0 until pages) {
            val request = ChromeBookmarkQuery(profile, query.trim(), page * 80)
            val batch = load("chrome_bookmarks:" + Json.encodeToString(ChromeBookmarkQuery.serializer(), request)).orEmpty()
            result.addAll(batch)
            if (batch.size < 80) break
        }
        items = result.distinctBy { it.id }
        hasMore = result.size == pages * 80
        loading = false
    }
    MesaText("Favorito", 14, bold = true)
    DeckField(query, { query = it }, "Buscar favorito ou pasta")
    if (loading) MesaText("Consultando favoritos…", 13, MesaColors.Muted)
    if (!loading) {
        if (items.isEmpty()) MesaText("Nenhum favorito encontrado.", 13, MesaColors.Muted)
    }
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(ItemShape)
        .background(Color.Black.copy(alpha = .25f))) {
        items(items, key = { it.id }) { item ->
            ChoiceRow(item.name, selected == item.id) { onSelect(item) }
        }
    }
    if (hasMore) DialogButton("Mostrar mais", enabled = !loading) { pages += 1 }
}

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
        if (icon != null) DeckIcon(icon, Modifier.size(20.dp), MesaColors.Text)
        MesaText(label, 14, bold = selected, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.CheckCircle, "Selecionado", Modifier.size(18.dp), tint = MesaColors.Green)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckEditorDialog(
    initial: DeckButton?, connected: Boolean, loadOptions: suspend (String) -> List<DeckListItem>?,
    onSave: (DeckButton) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit, onSettings: () -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var icon by remember { mutableStateOf(initial?.icon ?: "app") }
    var action by remember { mutableStateOf(initial?.action ?: DeckActionType.OPEN_APP) }
    var value by remember { mutableStateOf(initial?.value.orEmpty()) }
    var confirm by remember { mutableStateOf(initial?.confirm ?: false) }
    var color by remember { mutableIntStateOf(initial?.color ?: 0xFFFFFF) }
    var opacity by remember { mutableFloatStateOf(initial?.opacity ?: .09f) }
    var hex by remember { mutableStateOf("%06X".format(color)) }
    val initialTab = remember(initial) { DeckChromeTab.read(initial?.value) }
    var chromeUrl by remember { mutableStateOf(initialTab.url) }
    var profile by remember { mutableStateOf(initialTab.profile) }
    var bookmarkId by remember { mutableStateOf(initialTab.bookmarkId) }
    var bookmarkName by remember { mutableStateOf(initial?.label.orEmpty()) }
    var infoSource by remember { mutableStateOf(if (initial?.value == "tablet") "tablet" else "mac") }
    var search by remember { mutableStateOf("") }
    // Nome e ícone acompanham a ação até a pessoa escolher os seus.
    var ownLabel by remember { mutableStateOf(initial != null) }
    var ownIcon by remember { mutableStateOf(initial != null) }
    val source = when (action) {
        DeckActionType.OPEN_APP -> "apps"
        DeckActionType.RUN_SHORTCUT -> "shortcuts"
        DeckActionType.OPEN_CHROME_TAB -> "chrome_profiles"
        DeckActionType.OPEN_CHROME_BOOKMARK -> "chrome_profiles"
        DeckActionType.LOCATE_DEVICE -> "find_devices"
        else -> null
    }
    var options by remember(source) { mutableStateOf<List<DeckListItem>?>(null) }
    var loading by remember(source) { mutableStateOf(false) }
    var reload by remember(source) { mutableIntStateOf(0) }
    LaunchedEffect(source, connected, reload) {
        loading = false
        if (source == null) return@LaunchedEffect
        if (!connected) return@LaunchedEffect
        loading = true
        options = loadOptions(source)
        loading = false
    }
    val chromeTab = if (action == DeckActionType.OPEN_CHROME_BOOKMARK) {
        DeckChromeTab(profile = profile, bookmarkId = bookmarkId)
    } else DeckChromeTab(chromeUrl.trim(), profile)
    val actionValue = when (action) {
        DeckActionType.OPEN_CHROME_TAB, DeckActionType.OPEN_CHROME_BOOKMARK -> Json.encodeToString(DeckChromeTab.serializer(), chromeTab)
        DeckActionType.INFO -> infoSource
        else -> value.trim().takeIf { source != null }
    }
    val hasTarget = when (action) {
        DeckActionType.OPEN_CHROME_TAB -> chromeTab.valid()
        DeckActionType.OPEN_CHROME_BOOKMARK -> !profile.isBlank() && !bookmarkId.isNullOrBlank()
        else -> source == null || value.isNotBlank()
    }
    val valid = label.isNotBlank() && hasTarget && hex.length == 6 && hex.toIntOrNull(16) != null

    DeckDialog(820.dp, onDismiss, actions = {
        if (initial != null) DialogButton("Remover", color = MesaColors.Danger, onClick = onRemove)
        Spacer(Modifier.weight(1f))
        DialogButton("Cancelar", onClick = onDismiss)
        DialogButton("Salvar", primary = true, enabled = valid) {
            onSave(DeckButton(label.trim(), icon, action, actionValue, confirm,
                color, opacity, initial?.takeIf { it.value == value && it.action == action }?.appIcon))
        }
    }) {
        if (!WindowInsets.isImeVisible) MesaText(if (initial == null) "Novo botão" else "Editar botão", 18, bold = true)
        Row(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 420.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(.9f)) {
                DeckField(search, { search = it }, "Pesquisar")
                LazyColumn(Modifier.fillMaxSize()) {
                    items(Actions.filter { it.label.contains(search.trim(), ignoreCase = true) }) { info ->
                        ChoiceRow(info.label, info.type == action, info.icon) {
                            if (info.type != action) {
                                value = ""
                                profile = ""
                                bookmarkId = null
                                bookmarkName = ""
                            }
                            action = info.type
                            if (!ownIcon) icon = info.icon
                            if (!ownLabel) label = when (info.type) {
                                DeckActionType.OPEN_APP, DeckActionType.RUN_SHORTCUT, DeckActionType.LOCATE_DEVICE -> ""
                                else -> info.label
                            }
                        }
                    }
                    if (source != null && source != "chrome_profiles") {
                        item {
                            MesaText(when (source) {
                                "chrome_profiles" -> "Perfis do Chrome"
                                "find_devices" -> "Dispositivos do Buscar"
                                "apps" -> "Aplicativos do Mac"
                                else -> "Atalhos do Mac"
                            }, 13, MesaColors.Muted, modifier = Modifier.padding(8.dp))
                        }
                        if (loading) item { MesaText("Consultando o Mac…", 13, MesaColors.Muted) }
                        items(options.orEmpty().filter { it.name.contains(search.trim(), ignoreCase = true) }, key = { "option:" + it.id }) { item ->
                            val selected = if (action == DeckActionType.OPEN_CHROME_TAB) profile == item.id else value == item.id
                            ChoiceRow(item.name, selected) {
                                if (action == DeckActionType.OPEN_CHROME_TAB) profile = item.id else value = item.id
                                if (!ownLabel) {
                                    when (action) {
                                        DeckActionType.OPEN_APP, DeckActionType.RUN_SHORTCUT -> label = item.name.take(24)
                                        DeckActionType.LOCATE_DEVICE -> label = "Localizar ${item.name}".take(24)
                                        else -> Unit
                                    }
                                }
                            }
                        }
                        if (!loading) {
                            if (options.isNullOrEmpty()) item {
                                MesaText("Conecte o Mac e verifique a disponibilidade da lista.", 12, MesaColors.Muted,
                                    modifier = Modifier.padding(8.dp), lines = 3)
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (action == DeckActionType.OPEN_CHROME_TAB) {
                    DeckField(chromeUrl, { chromeUrl = it }, "URL da guia (https://…)",
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
                }
                if (source == "chrome_profiles") {
                    MesaText("Perfil do Chrome", 14, bold = true)
                    if (loading) MesaText("Consultando perfis…", 13, MesaColors.Muted)
                    if (!loading) {
                        if (options.isNullOrEmpty()) {
                            MesaText("Nenhum perfil disponível. Verifique a conexão com o Mac.", 13, MesaColors.Muted, lines = 3)
                            DialogButton("Tentar novamente") { reload += 1 }
                        }
                    }
                    options.orEmpty().forEach { item ->
                        ChoiceRow(item.name, profile == item.id) {
                            if (profile != item.id) {
                                bookmarkId = null
                                bookmarkName = ""
                            }
                            profile = item.id
                        }
                    }
                    if (profile.isNotBlank()) {
                        MesaText("Perfil selecionado: ${options?.find { it.id == profile }?.name ?: profile}", 13, MesaColors.Green)
                    }
                }
                if (action == DeckActionType.OPEN_CHROME_BOOKMARK) {
                    if (profile.isNotBlank()) {
                        ChromeBookmarkPicker(profile, bookmarkId, loadOptions) { item ->
                            bookmarkId = item.id
                            bookmarkName = item.name
                            if (!ownLabel) label = item.name.substringAfterLast(" / ").take(24)
                        }
                        if (bookmarkId != null) MesaText("Selecionado: $bookmarkName", 12, MesaColors.Muted, lines = 3)
                    }
                }
                if (action == DeckActionType.LOCATE_DEVICE) {
                    MesaText("Dispositivo: ${value.ifBlank { "Selecione à esquerda" }}", 13, MesaColors.Muted)
                    MesaText("O Mac usará Acessibilidade para reproduzir o som no Buscar.", 12, MesaColors.Muted, lines = 3)
                }
                if (action == DeckActionType.INFO) {
                    MesaText("Exibir informações de", 14, bold = true)
                    ChoiceRow("Mac", infoSource == "mac", "computer") { infoSource = "mac" }
                    ChoiceRow("Tablet", infoSource == "tablet", "devices") { infoSource = "tablet" }
                    MesaText("Mostra conexão, hora e bateria. Tocar não executa nenhuma ação.", 12, MesaColors.Muted, lines = 3)
                }
                if (source == "apps" || source == "shortcuts") {
                    if (options.isNullOrEmpty()) {
                        DeckField(value, { value = it }, if (source == "apps") "Identificador do aplicativo" else "Nome do Atalho")
                    }
                }
                DeckField(label, { label = it.take(24); ownLabel = it.isNotEmpty() }, "Nome")
                if (action == DeckActionType.OPEN_APP) MesaText("O ícone do Mac é usado automaticamente.", 12, MesaColors.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (DeckBrandIcons.keys + DeckIcons.keys).forEach { key ->
                        Box(Modifier.size(44.dp).clip(ItemShape)
                            .background(if (icon == key) MesaColors.Green else MesaColors.Track.copy(alpha = .5f))
                            .clickable(role = Role.RadioButton) { icon = key; ownIcon = true }
                            .semantics { contentDescription = "Ícone $key" }, contentAlignment = Alignment.Center) {
                            DeckIcon(key, Modifier.size(22.dp), if (icon == key) MesaColors.OnGreen else MesaColors.Text)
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
                if (action != DeckActionType.INFO) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        MesaText("Pedir confirmação antes de executar", 14, modifier = Modifier.weight(1f), lines = 2)
                        Switch(confirm, { confirm = it }, colors = SwitchDefaults.colors(
                            checkedTrackColor = MesaColors.Green, checkedThumbColor = MesaColors.OnGreen))
                    }
                }
                DialogButton("Configurar grade e conexão", onClick = onSettings)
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
        MesaText("Toque em uma posição vazia para criar. Segure uma posição vazia para configurar o Deck.", 13,
            MesaColors.Muted, lines = 3)
        ChoiceRow("Conexão com o Mac", false, onClick = onConnection)
    }
}
