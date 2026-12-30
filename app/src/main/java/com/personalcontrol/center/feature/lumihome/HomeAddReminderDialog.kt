package com.personalcontrol.center.feature.lumihome

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
    LumiAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo lembrete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Título") },
                    singleLine = true,
                    colors = lumiFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LumiChip(
                        label = "Data · ${date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}",
                        icon = Icons.Rounded.CalendarMonth,
                    ) {
                        DatePickerDialog(context, { _, year, month, day ->
                            date = LocalDate.of(year, month + 1, day)
                        }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }
                    LumiChip(
                        label = time?.let { "Horário · ${it.format(DateTimeFormatter.ofPattern("HH:mm"))}" } ?: "Adicionar horário",
                        icon = Icons.Rounded.Schedule,
                    ) {
                        val initial = time ?: LocalTime.now()
                        TimePickerDialog(context, { _, hour, minute ->
                            time = LocalTime.of(hour, minute)
                        }, initial.hour, initial.minute, true).show()
                    }
                    if (time != null) {
                        LumiChip("Remover horário", icon = Icons.Rounded.Close) { time = null }
                    }
                }
            }
        },
        confirmButton = {
            LumiChip("Criar", selected = title.isNotBlank()) {
                if (title.isNotBlank()) onConfirm(title.trim(), date, time)
            }
        },
        dismissButton = { LumiChip("Cancelar", onClick = onDismiss) },
    )
}
