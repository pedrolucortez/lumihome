package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun SmartThingsSettings(vm: LumiHomeViewModel) {
    val state by vm.smartThingsState.collectAsStateWithLifecycle()
    var token by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    LumiPanel {
        LumiLabel("Samsung SmartThings · Ar-condicionado", 17, bold = true)
        LumiLabel(when {
            state.configured && state.loading -> "Consultando aparelhos…"
            state.configured && state.error != null -> "Token salvo, mas a última consulta falhou"
            state.configured && state.entities.isEmpty() -> "Conectado, mas nenhum ar-condicionado foi encontrado nesta conta"
            state.configured -> "Conectado · ${state.entities.size} aparelho(s)"
            else -> "Desconectado"
        }, 14, if (state.configured && state.error == null) LumiGood else LumiMuted, true)
        (problem ?: state.error)?.let { LumiLabel(it, 13, LumiError) }
        state.entities.forEach { entity ->
            LumiLabel(entity.name + " · " + when {
                !entity.available -> "indisponível"
                entity.state == "off" -> "desligado"
                else -> "ligado"
            }, 13, LumiText)
        }
        val editing = !state.configured || replacing
        if (editing) {
            OutlinedTextField(colors = lumiFieldColors(), value = token, onValueChange = { token = it; problem = null }, label = { Text("Token SmartThings") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true,
                modifier = Modifier.fillMaxWidth())
            LumiLabel("Use um token com leitura e execução de dispositivos.", 12, LumiMuted)
            LumiLabel("Tokens pessoais novos expiram em 24 horas. Depois disso, gere outro.", 12, LumiMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (editing) LumiChip(if (connecting) "Conectando…" else "Conectar", true) {
                if (token.isBlank()) problem = "Cole o token antes de conectar."
                else if (!connecting) {
                    connecting = true
                    problem = null
                    vm.connectSmartThings(token) { error ->
                        connecting = false
                        problem = error
                        if (error == null) { token = ""; replacing = false }
                    }
                }
            }
            if (state.configured) {
                if (replacing) LumiChip("Cancelar") { replacing = false; token = ""; problem = null }
                else {
                    LumiChip("Atualizar") { vm.refreshSmartThings() }
                    LumiChip("Trocar token") { replacing = true }
                    LumiChip("Desconectar") { vm.disconnectSmartThings() }
                }
            }
        }
    }
}
