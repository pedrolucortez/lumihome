package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.withoutPasswordList
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val agendaLocaleBr = Locale.forLanguageTag("pt-BR")
private val agendaMonthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", agendaLocaleBr)
private val agendaDayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", agendaLocaleBr)
private val agendaTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", agendaLocaleBr)

@Composable
internal fun LumiAgendaPreview(
    snapshot: DashboardSnapshot,
    modifier: Modifier,
    onCreate: (String, LocalDate, LocalTime?) -> Unit,
    onOpen: () -> Unit,
) {
    var addingReminder by remember { mutableStateOf(false) }
    if (addingReminder) {
        HomeAddReminderDialog(onDismiss = { addingReminder = false }) { title, date, time ->
            onCreate(title, date, time)
            addingReminder = false
        }
    }
    val today = Instant.ofEpochMilli(currentTime()).atZone(ZoneId.systemDefault()).toLocalDate()
    val month = YearMonth.from(today)
    val first = month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value % 7).toLong())
    val weeks = ((first.dayOfWeek.value % 7) + month.lengthOfMonth() + 6) / 7
    val pending = remember(snapshot.reminders) { snapshot.reminders.withoutPasswordList().filterNot { it.isCompleted } }
    val events = remember(snapshot.calendarEvents, today) {
        snapshot.calendarEvents.filter { eventOccursOn(it, today, ZoneId.systemDefault()) }
            .sortedBy { it.startTimeMs }.take(2)
    }
    val shape = RoundedCornerShape(18.dp)
    val style = LocalCardStyle.current
    val ink = style.ink
    val accent = style.accent
    val muted = ink.copy(alpha = .65f)
    BoxWithConstraints(
        modifier.clip(shape).background(style.background)
            .border(1.dp, ink.copy(alpha = .2f), shape).clickable(onClick = onOpen).padding(10.dp),
    ) {
        if (maxWidth >= 260.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        LumiLabel("Agenda", 13, ink, true)
                        LumiLabel(month.format(agendaMonthYearFormatter), 10, accent)
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("D", "S", "T", "Q", "Q", "S", "S").forEach {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LumiLabel(it, 10, muted) }
                        }
                    }
                    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
                        repeat(weeks) { week ->
                            Row(Modifier.fillMaxWidth().weight(1f)) {
                                repeat(7) { column ->
                                    val date = start.plusDays((week * 7 + column).toLong())
                                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(17.dp).then(if (date == today)
                                            Modifier.clip(CircleShape).background(accent) else Modifier), contentAlignment = Alignment.Center) {
                                            LumiLabel(date.dayOfMonth.toString(), 10, when {
                                                date == today -> if (style.light) Color.White else Color.Black
                                                YearMonth.from(date) != month -> muted.copy(alpha = .35f)
                                                else -> ink
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (events.isEmpty()) LumiLabel("Sem compromissos hoje", 11, muted)
                    events.forEach { event ->
                        val time = if (event.isAllDay) "Dia todo" else agendaTimeFormatter
                            .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(event.startTimeMs))
                        LumiLabel("$time · ${event.title}", 11, ink)
                    }
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(ink.copy(alpha = .12f)))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LumiLabel("Lembretes", 13, ink, true, Modifier.weight(1f))
                        Box(Modifier.size(30.dp).clip(CircleShape).background(ink.copy(alpha = .10f))
                            .clickable { addingReminder = true }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, "Criar lembrete", Modifier.size(18.dp), tint = ink)
                        }
                    }
                    LumiLabel("${pending.size} pendentes", 10, muted)
                    if (pending.isEmpty()) LumiLabel("Nenhum lembrete pendente", 11, muted)
                    pending.take(5).forEach { reminder ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(ink.copy(alpha = .08f))
                            .padding(5.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(8.dp).border(1.dp, accent, CircleShape))
                            LumiLabel(reminder.title, 11, ink)
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LumiLabel("Agenda", 13, ink, true, Modifier.weight(1f))
                    Box(Modifier.size(26.dp).clip(CircleShape).background(ink.copy(alpha = .10f))
                        .clickable { addingReminder = true }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, "Criar lembrete", Modifier.size(16.dp), tint = ink)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LumiLabel(today.format(agendaDayMonthFormatter), 18, accent, true)
                    val firstEvent = events.firstOrNull()
                    if (firstEvent != null) {
                        val time = if (firstEvent.isAllDay) "Dia todo" else agendaTimeFormatter
                            .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(firstEvent.startTimeMs))
                        LumiLabel("$time · ${firstEvent.title}", 11, ink)
                    } else {
                        LumiLabel("Sem compromissos", 11, muted)
                    }
                }
                LumiLabel("${pending.size} pendentes", 10, muted)
            }
        }
    }
}

internal fun eventOccursOn(event: CalendarEvent, day: LocalDate, zone: ZoneId): Boolean {
    val eventZone = if (event.isAllDay) ZoneOffset.UTC else zone
    val start = day.atStartOfDay(eventZone).toInstant().toEpochMilli()
    val end = day.plusDays(1).atStartOfDay(eventZone).toInstant().toEpochMilli()
    return event.startTimeMs < end && event.endTimeMs > start
}
