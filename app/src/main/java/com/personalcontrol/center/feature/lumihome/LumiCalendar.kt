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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.withoutPasswordList
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class AgendaPalette(
    val surface: Color,
    val card: Color,
    val border: Color,
    val primary: Color,
    val ink: Color,
    val text: Color,
    val muted: Color,
)

/** Cores da Agenda do Lumi Home. O painel de trabalho informa as suas. */
@Composable
internal fun lumiAgendaPalette() = AgendaPalette(
    surface = LumiSurface, card = LumiText.copy(alpha = .1f), border = LumiBorder,
    primary = LumiPrimary, ink = LumiInk, text = LumiText, muted = LumiMuted,
)

private val calendarLocaleBr = Locale.forLanguageTag("pt-BR")
private val calendarMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", calendarLocaleBr)
private val calendarSelectedDayFormatter = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", calendarLocaleBr)
private val upcomingEventFormatter = DateTimeFormatter.ofPattern("dd/MM · HH:mm", calendarLocaleBr)
private val calendarTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", calendarLocaleBr)
private val calendarColors = listOf(Color(0xFF8AB4F8), Color(0xFF81C995), Color(0xFFFDD663), Color(0xFFCCA8E8))

@Composable
internal fun LumiCalendar(
    events: List<CalendarEvent>,
    reminders: List<Reminder>,
    palette: AgendaPalette,
    onToggleReminder: ((Reminder) -> Unit)? = null,
    onAddReminder: (() -> Unit)? = null,
    onOpenCalendar: (() -> Unit)? = null,
    onOpenReminders: (() -> Unit)? = null,
    showUpcoming: Boolean = false,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember(zone) { LocalDate.now(zone) }
    var selectedIso by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = LocalDate.parse(selectedIso)
    val month = YearMonth.from(selected)
    val first = month.atDay(1)
    val gridStart = first.minusDays((first.dayOfWeek.value % 7).toLong())
    val weeks = ((first.dayOfWeek.value % 7) + month.lengthOfMonth() + 6) / 7
    fun selectMonth(target: YearMonth) {
        selectedIso = target.atDay(selected.dayOfMonth.coerceAtMost(target.lengthOfMonth())).toString()
    }
    // Pre-index visible grid events once per (events, gridStart, weeks) -> O(N + 42) instead of O(42 * N).
    val eventsByDay = remember(events, gridStart, weeks, zone) {
        val map = mutableMapOf<LocalDate, MutableList<CalendarEvent>>()
        val totalDays = weeks * 7
        val gridEndDay = gridStart.plusDays(totalDays.toLong())
        events.forEach { event ->
            val eventZone = if (event.isAllDay) ZoneOffset.UTC else zone
            val evStartDay = Instant.ofEpochMilli(event.startTimeMs).atZone(eventZone).toLocalDate()
            val evEndExclusive = Instant.ofEpochMilli(event.endTimeMs).atZone(eventZone).let { zdt ->
                if (zdt.toLocalTime() == java.time.LocalTime.MIDNIGHT && event.endTimeMs > event.startTimeMs) {
                    zdt.toLocalDate()
                } else {
                    zdt.toLocalDate().plusDays(1)
                }
            }
            var d = maxOf(evStartDay, gridStart)
            val end = minOf(evEndExclusive, gridEndDay)
            while (d.isBefore(end)) {
                map.getOrPut(d) { mutableListOf() }.add(event)
                d = d.plusDays(1)
            }
        }
        map.mapValues { (_, list) -> list.sortedBy { it.startTimeMs } }
    }
    val upcoming = remember(events, zone, today, showUpcoming) {
        if (showUpcoming) {
            val tomorrow = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            events.asSequence()
                .filter { !it.isAllDay && it.startTimeMs >= tomorrow }
                .sortedBy { it.startTimeMs }
                .take(5)
                .toList()
        } else emptyList()
    }
    fun eventsOn(day: LocalDate): List<CalendarEvent> = eventsByDay[day].orEmpty()
    fun eventColor(event: CalendarEvent) = calendarColors[(event.calendarName.hashCode() and Int.MAX_VALUE) % calendarColors.size]

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val cellHeight = ((maxHeight - 83.dp) / weeks).coerceIn(16.dp, 46.dp)
            Column(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(18.dp)).padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    AgendaLabel(month.format(calendarMonthFormatter)
                        .replaceFirstChar { it.titlecase(calendarLocaleBr) }, 16, palette.text, true, Modifier.weight(1f))
                    AgendaChip("Hoje", palette) { selectedIso = today.toString() }
                    listOf(false, true).forEach { next ->
                        Box(Modifier.size(30.dp).clip(CircleShape).background(palette.card).clickable {
                            selectMonth(if (next) month.plusMonths(1) else month.minusMonths(1))
                        }, contentAlignment = Alignment.Center) {
                            Icon(if (next) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                                if (next) "Próximo mês" else "Mês anterior", Modifier.size(19.dp), tint = palette.text)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("D", "S", "T", "Q", "Q", "S", "S").forEach {
                        Box(Modifier.weight(1f).height(20.dp), contentAlignment = Alignment.Center) {
                            AgendaLabel(it, 11, palette.muted)
                        }
                    }
                }
                repeat(weeks) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val day = gridStart.plusDays((week * 7 + column).toLong())
                            val dayEvents = eventsOn(day)
                            Box(Modifier.weight(1f).height(cellHeight).border(0.5.dp, palette.border)
                                .background(if (day == selected) palette.primary.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { selectedIso = day.toString() }, contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(23.dp).clip(CircleShape)
                                        .background(if (day == today) palette.primary else Color.Transparent),
                                        contentAlignment = Alignment.Center) {
                                        AgendaLabel(day.dayOfMonth.toString(), 12, when {
                                            day == today -> palette.ink
                                            YearMonth.from(day) != month -> palette.muted.copy(alpha = 0.45f)
                                            else -> palette.text
                                        }, day == selected || day == today)
                                    }
                                    if (cellHeight >= 28.dp) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        dayEvents.take(3).forEach {
                                            Box(Modifier.size(4.dp).clip(CircleShape).background(eventColor(it)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (onOpenCalendar != null) AgendaChip("Abrir calendário", palette, onOpenCalendar)
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AgendaPanel("Compromissos", Modifier.weight(1f), palette) {
                AgendaLabel(selected.format(calendarSelectedDayFormatter), 12, palette.muted)
                val dayEvents = eventsOn(selected)
                if (dayEvents.isEmpty()) AgendaLabel("Nenhum compromisso neste dia.", 12, palette.muted)
                dayEvents.forEach { event ->
                    val time = if (event.isAllDay) "Dia todo" else calendarTimeFormatter
                        .withZone(zone).format(Instant.ofEpochMilli(event.startTimeMs))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(eventColor(event)))
                        AgendaLabel("$time · ${event.title}", 13, palette.text, true)
                    }
                }
                if (selected == today && upcoming.isNotEmpty()) {
                    AgendaLabel("Próximos compromissos", 12, palette.muted)
                    upcoming.forEach { event ->
                        val start = Instant.ofEpochMilli(event.startTimeMs).atZone(zone)
                        Row(
                            Modifier.fillMaxWidth().clickable { selectedIso = start.toLocalDate().toString() }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(eventColor(event)))
                            AgendaLabel("${start.format(upcomingEventFormatter)} · ${event.title}", 13, palette.text, true)
                        }
                    }
                }
            }
            AgendaPanel("Lembretes", Modifier.weight(1f), palette, onAddReminder) {
                val pending = reminders.withoutPasswordList().filterNot { it.isCompleted }
                if (pending.isEmpty()) AgendaLabel("Nenhum lembrete pendente.", 12, palette.muted)
                pending.forEach { reminder ->
                    Row(Modifier.fillMaxWidth().then(if (onToggleReminder != null) Modifier.clickable { onToggleReminder(reminder) } else Modifier),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(17.dp), tint = palette.muted)
                        AgendaLabel(reminder.title, 13, palette.text)
                    }
                }
                if (onOpenReminders != null) AgendaChip("Ver lembretes", palette, onOpenReminders)
            }
        }
    }
}

@Composable
private fun AgendaLabel(text: String, size: Int, color: Color, bold: Boolean = false, modifier: Modifier = Modifier) {
    Text(text, modifier, fontFamily = UrbanistFamily, fontSize = size.sp, color = color,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun AgendaChip(label: String, palette: AgendaPalette, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).background(palette.card).clickable(onClick = onClick)
        .padding(horizontal = 9.dp, vertical = 5.dp)) {
        AgendaLabel(label, 12, palette.text)
    }
}

@Composable
private fun AgendaPanel(title: String, modifier: Modifier, palette: AgendaPalette, onAdd: (() -> Unit)? = null,
                        content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.surface)
        .border(1.dp, palette.border, RoundedCornerShape(18.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AgendaLabel(title, 16, palette.text, true, Modifier.weight(1f))
            if (onAdd != null) Box(Modifier.size(28.dp).clip(CircleShape).background(palette.card)
                .clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, "Novo lembrete", Modifier.size(17.dp), tint = palette.primary)
            }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
    }
}
