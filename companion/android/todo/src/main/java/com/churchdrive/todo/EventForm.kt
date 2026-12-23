package com.churchdrive.todo

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ui.AppAlert
import com.churchdrive.app.ui.AppMenu
import com.churchdrive.app.ui.AppSwitch
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.CAL_CATEGORY_DEFAULT
import com.churchdrive.app.ui.CalAccount
import com.churchdrive.app.ui.CalCategory
import com.churchdrive.app.ui.CatBy
import com.churchdrive.app.ui.byKey
import com.churchdrive.app.ui.catSub
import com.churchdrive.app.ui.CalEntry
import com.churchdrive.app.ui.CalEvent
import com.churchdrive.app.ui.CalState
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.DatePickDialog
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.TimePickDialog
import com.churchdrive.app.ui.TitledField
import com.churchdrive.app.ui.Ui
import com.churchdrive.app.ui.calColour
import com.churchdrive.app.ui.toneColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val INK = Color(0xFF14181E)
private val CORAL = Color(0xFFFF9C8A)

/** A reminder as the form holds it: [R_DEFAULT] (the calendar's own), [R_NONE], or a number of minutes before the start. */
private const val R_DEFAULT = -1
private const val R_NONE = -2

private fun remindText(code: Int): String = when {
    code == R_DEFAULT -> "Default"
    code == R_NONE -> "No reminder"
    code == 0 -> "At start"
    else -> {
        val h = code / 60
        val m = code % 60
        listOfNotNull(if (h > 0) "$h h" else null, if (m > 0) "$m min" else null).joinToString(" ") + " before"
    }
}

/** What an event form holds while it is open. */
private class EventDraft(
    title: String, calendar: String?, allDay: Boolean, date: LocalDate, from: LocalTime, to: LocalTime, remind: Int, people: List<String>,
) {
    var title by mutableStateOf(title)
    var calendar by mutableStateOf(calendar)
    var allDay by mutableStateOf(allDay)
    var date by mutableStateOf(date)
    var from by mutableStateOf(from)
    var to by mutableStateOf(to)
    var remind by mutableStateOf(remind)
    var people by mutableStateOf(people)
    /** True once the date or a time was changed here (until then an existing event keeps its own start and end exactly). */
    var timeTouched by mutableStateOf(false)
}

internal fun writableCalendars(c: CalendarController): List<Pair<CalAccount, CalEntry>> =
    c.setup?.accounts.orEmpty().flatMap { a -> a.calendars.filter { it.writable && it.id !in c.hidden }.map { a to it } }

/** The fields both forms share, in the order of the mock-up: title, calendar dropdown, all day, date and times, reminder, people. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.EventFields(c: CalendarController, d: EventDraft, category: (@Composable ColumnScope.() -> Unit)? = null) {
    val lime = toneColors(Tone.Agenda)
    var picker by remember { mutableStateOf<String?>(null) }
    var reminding by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { c.loadPeople() }
    TitledField(d.title, { d.title = it }, "Title", lime, placeholder = "Enter the event")
    Text("Calendar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    CalendarDropdown(c, d.calendar) { d.calendar = it }
    // Straight under Calendar: what an item that is not a task is (shown only for those).
    category?.invoke(this)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("All day", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        AppSwitch(d.allDay, { d.allDay = it; d.timeTouched = true }, tone = lime)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldTile(d.date.format(DateTimeFormatter.ofPattern("EEE d MMM")), "cd:calendar") { picker = "date" }
        if (!d.allDay) {
            FieldTile(d.from.toString(), "cd:clock") { picker = "from" }
            FieldTile(d.to.toString(), "cd:clock") { picker = "to" }
        }
    }
    Text("Reminder", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    DropRow({ CdIcon("cd:clock-alert", lime.accent, 24.dp) }, remindText(d.remind), null) { reminding = true }
    Text("People", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        d.people.forEach { email ->
            val name = c.people.firstOrNull { it.email.equals(email, true) }?.name ?: email
            Row(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(toneColors(Tone.Tasks).accent.copy(alpha = 0.22f)).padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp))
                IconButton({ d.people = d.people - email }, Modifier.size(32.dp).semantics { contentDescription = "Remove $name" }) { CdIcon("cd:close", MaterialTheme.colorScheme.onSurfaceVariant, 16.dp) }
            }
        }
        Row(
            Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(lime.accent.copy(alpha = 0.22f)).clickable { adding = true }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CdIcon("cd:plus", lime.accent, 20.dp)
            Text("Add person", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    when (picker) {
        "date" -> DatePickDialog(d.date, { d.date = it; d.timeTouched = true; picker = null }, { picker = null })
        "from" -> TimePickDialog(d.from.toString(), { v -> val t = LocalTime.parse(v); d.from = t; if (!d.to.isAfter(t)) d.to = t.plusHours(1); d.timeTouched = true; picker = null }, { picker = null })
        "to" -> TimePickDialog(d.to.toString(), { v -> d.to = LocalTime.parse(v); d.timeTouched = true; picker = null }, { picker = null })
    }
    if (reminding) ReminderDialog(d.remind, { d.remind = it; reminding = false }, { reminding = false })
    if (adding) AddPersonDialog(c, d.people, { d.people = d.people + it; adding = false }, { adding = false })
}

@Composable
private fun FieldTile(text: String, icon: String, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = Ui.TileHeight).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CdIcon(icon, toneColors(Tone.Agenda).accent, 20.dp)
        Text(text, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
    }
}

/** A full-width field that opens something (a menu or a dialog): [lead] on the left, the words, an optional second line, and a chevron. */
@Composable
internal fun DropRow(lead: @Composable () -> Unit, text: String, sub: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        lead()
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        CdIcon("cd:chevron-up", MaterialTheme.colorScheme.onSurfaceVariant, 24.dp, Modifier.rotate(180f))
    }
}

/** The Category field: a mini circle in the calendar's colour with the category's icon, its name, and what made it so; opens the category pop-up. */
@Composable
private fun ColumnScope.CategoryField(categories: List<CalCategory>, key: String?, sub: String, tint: Color, onClick: () -> Unit) {
    Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    val cat = key?.let { categories.byKey(it) }
    DropRow(
        { Box(Modifier.size(36.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) { CdIcon(cat?.icon ?: "cd:sparkles", INK, 22.dp) } },
        cat?.name ?: "Let Clive guess", sub, onClick,
    )
}

@Composable
internal fun CalendarDropdown(c: CalendarController, selected: String?, placeholder: String = "Pick a calendar", onPick: (String) -> Unit) {
    val all = writableCalendars(c)
    val current = all.firstOrNull { it.second.id == selected }
    var open by remember { mutableStateOf(false) }
    Box {
        DropRow(
            { Box(Modifier.size(20.dp).clip(CircleShape).background(Color(calColour(current?.second?.colour.orEmpty().ifEmpty { "#B5DB63" })))) },
            current?.let { c.nameOf(it.second) } ?: placeholder, if (current?.first?.house == true) "Shared with everyone in the house" else null,
        ) { open = true }
        AppMenu(expanded = open, onDismiss = { open = false }) {
            all.groupBy { it.first }.forEach { (account, list) ->
                Text(
                    if (account.house) "Church Drive" else account.email.ifEmpty { "Account" }, Modifier.padding(start = 14.dp, top = 8.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                list.forEach { (_, cal) ->
                    val ink = toneColors(Tone.Grey).onContainer
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(if (cal.id == selected) ink.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { open = false; onPick(cal.id) }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(calColour(cal.colour))))
                        Text(c.nameOf(cal), style = MaterialTheme.typography.bodyLarge, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ---- the reminder wheels ----------------------------------------------------------------------------

/** A column of numbers that snaps to one at a time, like the Android timer's: [count] of them, the one in the middle band is chosen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wheel(count: Int, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = value.coerceIn(0, count - 1))
    val itemPx = with(LocalDensity.current) { Ui.TileHeight.toPx() }
    val centre by remember { derivedStateOf { ((state.firstVisibleItemIndex * itemPx + state.firstVisibleItemScrollOffset) / itemPx).roundToInt().coerceIn(0, count - 1) } }
    LaunchedEffect(centre) { onChange(centre) }
    LazyColumn(modifier.heightIn(max = Ui.TileHeight * 3), state = state, flingBehavior = rememberSnapFlingBehavior(state), horizontalAlignment = Alignment.CenterHorizontally) {
        item { Box(Modifier.heightIn(min = Ui.TileHeight)) {} }
        items((0 until count).toList()) { i ->
            Box(Modifier.heightIn(min = Ui.TileHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "%02d".format(i), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                    color = if (i == centre) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { Box(Modifier.heightIn(min = Ui.TileHeight)) {} }
    }
}

/** The reminder: Default, No reminder, or hours and minutes before the start on two wheels. */
@Composable
private fun ReminderDialog(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val lime = toneColors(Tone.Agenda)
    var mode by remember { mutableStateOf(if (current == R_DEFAULT) R_DEFAULT else if (current == R_NONE) R_NONE else 0) }
    var hours by remember { mutableStateOf(if (current >= 0) (current / 60).coerceAtMost(47) else 0) }
    var minutes by remember { mutableStateOf(if (current >= 0) current % 60 else 10) }
    val code = when (mode) { R_DEFAULT -> R_DEFAULT; R_NONE -> R_NONE; else -> hours * 60 + minutes }
    AppAlert(
        onDismissRequest = onDismiss,
        title = { Text("Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R_DEFAULT to "Default", R_NONE to "No reminder").forEach { (m, label) ->
                        val on = mode == m
                        Text(
                            label, Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) lime.accent else lime.accent.copy(alpha = 0.18f)).clickable { mode = m }.padding(horizontal = 14.dp, vertical = 8.dp),
                            color = if (on) INK else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().heightIn(min = Ui.TileHeight * 3), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().heightIn(min = Ui.TileHeight).clip(RoundedCornerShape(18.dp)).background(lime.accent.copy(alpha = if (mode >= 0 || mode == 0) 0.18f else 0.06f)))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Wheel(48, hours, { if (it != hours) { hours = it; mode = 0 } }, Modifier.width(88.dp))
                        Text("h", Modifier.width(36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Wheel(60, minutes, { if (it != minutes) { minutes = it; mode = 0 } }, Modifier.width(88.dp))
                        Text("min", Modifier.width(44.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
                Text(remindText(code), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        confirmButton = { TextButton({ onPick(code) }) { Text("Set") } },
    )
}

// ---- people --------------------------------------------------------------------------------------------

@Composable
private fun AddPersonDialog(c: CalendarController, taken: List<String>, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    val lime = toneColors(Tone.Agenda)
    var email by remember { mutableStateOf("") }
    val choices = c.people.filter { p -> taken.none { it.equals(p.email, true) } }
    AppAlert(
        onDismissRequest = onDismiss,
        title = { Text("Add person") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                choices.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable { onAdd(p.email) },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CdIcon("cd:person", lime.accent, 24.dp)
                        Column(Modifier.weight(1f)) {
                            Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                TitledField(email, { email = it.trim() }, "Or an email address", lime, placeholder = "name@example.com", imeAction = androidx.compose.ui.text.input.ImeAction.Done)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        confirmButton = { TextButton({ if (email.contains("@") && email.length > 3) onAdd(email) }) { Text("Add") } },
    )
}

// ---- the two sheets ------------------------------------------------------------------------------------

@Composable
private fun sheetMax() = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.8f).dp

/** New event: the same fields as Manage event, plus "Make it a task". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEventSheet(c: CalendarController) {
    val writable = writableCalendars(c)
    val lime = toneColors(Tone.Agenda)
    val first = remember { LocalTime.of(LocalTime.now().hour, 0).plusHours(1) }
    val d = remember { EventDraft("", c.setup?.default?.takeIf { d -> writable.any { it.second.id == d } } ?: writable.firstOrNull { it.second.on }?.second?.id ?: writable.firstOrNull()?.second?.id, false, c.selected, first, first.plusHours(1), R_DEFAULT, emptyList()) }
    var task by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    BarSheet(onDismissRequest = { c.addOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = sheetMax()).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("New event", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (writable.isEmpty()) {
                Text("Connect a calendar you can write to first (the calendar button).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val tint = Color(calColour(c.setup?.accounts.orEmpty().flatMap { it.calendars }.firstOrNull { it.id == d.calendar }?.colour.orEmpty().ifEmpty { "#B5DB63" }))
            EventFields(c, d, if (task) null else ({
                CategoryField(c.categories, category, if (category == null) "Clive guesses it from the title" else "You chose this", tint) { choosing = true }
            }))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Make it a task", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                AppSwitch(task, { task = it }, tone = toneColors(Tone.Tasks))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(
                    {
                        val cal = d.calendar ?: return@IconButton
                        if (d.title.isBlank()) return@IconButton
                        val endTime = if (d.to.isAfter(d.from)) d.to else d.from.plusHours(1)
                        val start = if (d.allDay) d.date.toString() else LocalDateTime.of(d.date, d.from).toString()
                        val end = if (d.allDay) d.date.plusDays(1).toString() else LocalDateTime.of(d.date, endTime).toString()
                        c.add(cal, d.title.trim(), start, end, d.allDay, d.remind.takeIf { it >= 0 }, task, d.people, d.remind == R_NONE, category)
                        c.addOpen = false
                    },
                    Modifier.size(Ui.TileHeight).clip(CircleShape).background(lime.accent).semantics { contentDescription = "Add the event" },
                ) { CdIcon("cd:check", INK, 28.dp) }
            }
        }
    }
    if (choosing) CategoryDialog(c.categories, category ?: CAL_CATEGORY_DEFAULT, false, { choosing = false }) { category = it; choosing = false }
}

private fun localTime(value: String, zone: ZoneId): LocalDateTime =
    runCatching { OffsetDateTime.parse(value).atZoneSameInstant(zone).toLocalDateTime() }.getOrElse { LocalDateTime.parse(value) }

/** Manage event: change an existing event's calendar, title, time, reminder and people, mark it a task or not, or delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageEventSheet(c: CalendarController, e: CalEvent) {
    val zone = remember { ZoneId.systemDefault() }
    val lime = toneColors(Tone.Agenda)
    val startAt = remember(e.id) { if (e.allDay) LocalDate.parse(e.start.take(10)).atStartOfDay() else localTime(e.start, zone) }
    val endAt = remember(e.id) { if (e.allDay) LocalDate.parse(e.end.take(10).ifEmpty { e.start.take(10) }).atStartOfDay() else localTime(e.end, zone) }
    val d = remember(e.id) {
        EventDraft(e.title.untick(), e.cal, e.allDay, startAt.toLocalDate(), startAt.toLocalTime(), endAt.toLocalTime(), e.remind ?: R_NONE, e.people)
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var marking by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    val live = c.events.firstOrNull { it.id == e.id } ?: e
    val calendar = c.setup?.accounts.orEmpty().flatMap { it.calendars }.firstOrNull { it.id == e.cal }
    BarSheet(onDismissRequest = { c.managing = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = sheetMax()).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Manage event", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (calendar?.writable == false) Text("This calendar is read-only, so the event can't be changed here.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            val notTask = !live.tasks || live.state == CalState.NOT
            val tint = Color(calColour(live.colour.ifEmpty { "#B5DB63" }))
            EventFields(c, d, if (notTask && live.clive.isEmpty()) ({
                CategoryField(c.categories, live.cat, catSub(live.catBy, live.catWhy), tint) { choosing = true }
            }) else null)
            if (e.tasks) FieldTile("Task or not a task", "cd:checklist") { marking = true }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(
                    Modifier.heightIn(min = Ui.TileHeight).clip(RoundedCornerShape(24.dp)).background(CORAL.copy(alpha = 0.14f)).clickable { confirmDelete = true }.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CdIcon("cd:bin", CORAL, 24.dp)
                    Text("Delete", style = MaterialTheme.typography.labelLarge, color = CORAL)
                }
                IconButton(
                    {
                        val cal = d.calendar ?: return@IconButton
                        if (d.title.isBlank()) return@IconButton
                        val start: String
                        val end: String
                        if (d.allDay) {
                            val days = if (e.allDay) maxOf(1L, java.time.temporal.ChronoUnit.DAYS.between(startAt.toLocalDate(), endAt.toLocalDate())) else 1L
                            start = d.date.toString(); end = d.date.plusDays(days).toString()
                        } else if (!d.timeTouched && !e.allDay) {
                            start = startAt.toString(); end = endAt.toString()
                        } else {
                            val endTime = if (d.to.isAfter(d.from)) d.to else d.from.plusHours(1)
                            start = LocalDateTime.of(d.date, d.from).toString(); end = LocalDateTime.of(d.date, endTime).toString()
                        }
                        c.update(e, cal, d.title.trim(), start, end, d.allDay, d.remind.takeIf { it >= 0 }, d.remind == R_NONE, d.people)
                        c.managing = null
                    },
                    Modifier.size(Ui.TileHeight).clip(CircleShape).background(lime.accent).semantics { contentDescription = "Save the event" },
                ) { CdIcon("cd:check", INK, 28.dp) }
            }
        }
    }
    if (choosing) CategoryDialog(c.categories, live.cat, live.catBy == CatBy.CLIVE, { choosing = false }) { key -> choosing = false; c.setCategory(live, key) }
    if (marking) ChooseDialog(e, { marking = false }) { state -> marking = false; c.mark(e, state); c.managing = null }
    if (confirmDelete) AppAlert(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this event?") },
        text = {
            Text(
                "${e.title.untick()} is removed from ${calendar?.let { c.nameOf(it) } ?: "its calendar"}" +
                    if (c.setup?.accounts.orEmpty().any { a -> a.house && a.calendars.any { it.id == e.cal } }) " for everyone in the house." else ".",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } },
        confirmButton = { TextButton({ confirmDelete = false; c.deleteEvent(e); c.managing = null }) { Text("Delete", color = CORAL) } },
    )
}

