package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun SmartThingsSettings(vm: LumiHomeViewModel) {
    val state by vm.smartThingsState.collectAsStateWithLifecycle()
    var token by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    LumiPanel {
        LumiLabel("Samsung SmartThings · Ar-condicionado", 17, bold = true)
        LumiLabel(when {
            state.error != null -> state.error ?: ""
            state.loading -> "Consultando aparelhos…"
            state.configured -> "Conectado · ${state.entities.size} aparelho(s)"
            else -> "Desconectado"
        }, 13, LumiMuted)
        OutlinedTextField(token, { token = it }, label = { Text("Token SmartThings") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true,
            modifier = Modifier.fillMaxWidth())
        LumiLabel("Use um token com permissão de leitura e execução de dispositivos. Tokens pessoais novos expiram em 24 horas.", 12, LumiMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LumiChip(if (connecting) "Conectando…" else "Conectar", true) {
                if (!connecting && token.isNotBlank()) {
                    connecting = true
                    vm.connectSmartThings(token) { ok ->
                        connecting = false
                        if (ok) token = ""
                    }
                }
            }
            if (state.configured) {
                LumiChip("Atualizar") { vm.refreshSmartThings() }
                LumiChip("Desconectar") { vm.disconnectSmartThings() }
            }
        }
        state.entities.forEach { entity ->
            LumiLabel("${entity.name} · ${if (entity.available) entity.state else "indisponível"}", 13, LumiMuted)
        }
    }
}
