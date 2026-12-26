package com.personalcontrol.center.feature.lumihome

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun HomeAddReminderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, LocalDate, LocalTime?) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var time by remember { mutableStateOf<LocalTime?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo lembrete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Título") }, singleLine = true)
                TextButton(onClick = {
                    DatePickerDialog(context, { _, year, month, day ->
                        date = LocalDate.of(year, month + 1, day)
                    }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                }) { Text("Data · ${date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}") }
                TextButton(onClick = {
                    val initial = time ?: LocalTime.now()
                    TimePickerDialog(context, { _, hour, minute ->
                        time = LocalTime.of(hour, minute)
                    }, initial.hour, initial.minute, true).show()
                }) { Text(time?.let { "Horário · ${it.format(DateTimeFormatter.ofPattern("HH:mm"))}" } ?: "Adicionar horário") }
                if (time != null) TextButton(onClick = { time = null }) { Text("Remover horário") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title.trim(), date, time) }, enabled = title.isNotBlank()) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
