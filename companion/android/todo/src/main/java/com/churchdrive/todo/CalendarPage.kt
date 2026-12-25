package com.churchdrive.todo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.abs
import kotlin.math.sign
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.HazeState
import com.churchdrive.app.ui.rememberAcrylicStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.churchdrive.app.ui.AppAlert
import com.churchdrive.app.ui.AppDialog
import com.churchdrive.app.ui.CalCategory
import com.churchdrive.app.ui.CatBy
import com.churchdrive.app.ui.DialogButtons
import com.churchdrive.app.ui.byKey
import com.churchdrive.app.ui.AppSwitch
import com.churchdrive.app.ui.AssistantLogo
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.DatePickDialog
import com.churchdrive.app.ui.TimePickDialog
import com.churchdrive.app.ui.TitledField
import com.churchdrive.app.ui.AppMenuItem
import com.churchdrive.app.ui.AppMenu
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.detectTapGestures
import com.churchdrive.app.ui.Ui
import com.churchdrive.app.ui.CalAccount
import com.churchdrive.app.ui.CalEntry
import com.churchdrive.app.ui.CalEvent
import com.churchdrive.app.ui.CalState
import com.churchdrive.app.ui.binKind
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.calColour
import com.churchdrive.app.ui.dayDots
import com.churchdrive.app.ui.eventTime
import com.churchdrive.app.ui.eventsOn
import com.churchdrive.app.ui.monthGrid
import com.churchdrive.app.ui.tapMark
import com.churchdrive.app.ui.toneColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// The Calendar page (docs/CALENDAR.md): a month with no background of its own, and the agenda for the chosen day on an acrylic panel that
// slides up. Each row ends in a full-fill circle: tap ticks a task off, press and hold chooses task / not a task.

private val INK = Color(0xFF14181E)
private val CORAL = Color(0xFFFF9C8A)
internal const val TICK = "✅ "
/** The title without a tick in front: the current one, or the old-style one earlier versions wrote. */
internal fun String.isTicked(): Boolean = startsWith(TICK) || startsWith("✓ ")
internal fun String.untick(): String = removePrefix(TICK).removePrefix("✓ ")

/** The width of a switch column in the Calendars sheet and the gap between columns (the heading symbols use the same). */
private val SWITCH_COLUMN = 56.dp
private val SWITCH_GAP = 4.dp

@Composable
fun CalendarPage(c: CalendarController) {
    com.churchdrive.app.ui.UsesBackgroundTone(Tone.Agenda)
    val zone = remember { ZoneId.systemDefault() }
    val lime = toneColors(Tone.Agenda)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight - 56.dp
        val peek = 300.dp
        val haze = remember { HazeState() }
        Column(Modifier.fillMaxSize().haze(haze).padding(horizontal = 8.dp)) {
            MonthHeader(c, lime.accent)
            MonthSwipe(c) { MonthGrid(c, zone, lime.accent) }
        }
        Panel(c, zone, peek, full, haze, Modifier.align(Alignment.BottomCenter))
        c.note?.let { n ->
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).background(Color(0xE6202733), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(n, color = Color(0xFFEEF1F5), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    CalendarSheets(c)
}

/**
 * Swipe the dates up for the next month and down for the one before (the month name and arrows stay put): they follow your finger, and on letting go it either slides away (and the new
 * month slides in from the other side) or springs back.
 */
@Composable
private fun MonthSwipe(c: CalendarController, content: @Composable () -> Unit) {
    val off = remember { Animatable(0f) }
    var h by remember { mutableStateOf(1f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxWidth().clipToBounds()
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { d -> scope.launch { off.snapTo((off.value + d).coerceIn(-h, h)) } },
                onDragStopped = { v ->
                    val dir = if (off.value != 0f) sign(off.value) else sign(v)
                    if (dir != 0f && (abs(off.value) > h * 0.18f || abs(v) > 1200f)) {
                        off.animateTo(dir * h, tween(160))
                        c.month = if (dir < 0f) c.month.plusMonths(1) else c.month.minusMonths(1)
                        off.snapTo(-dir * h)
                        off.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                    } else off.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                },
            ),
    ) {
        // Only the dates move; the month name and the arrows above stay where they are.
        Column(
            Modifier.fillMaxWidth().onSizeChanged { h = it.height.toFloat().coerceAtLeast(1f) }
                .graphicsLayer { translationY = off.value * 0.6f; alpha = (1f - abs(off.value) / h).coerceIn(0f, 1f) },
        ) { content() }
    }
}

@Composable
private fun MonthHeader(c: CalendarController, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ c.month = c.month.minusMonths(1) }, Modifier.semantics { contentDescription = "Previous month" }) { CdIcon("cd:chevron-left", MaterialTheme.colorScheme.onBackground, 24.dp) }
        Text(
            c.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + c.month.year, Modifier.weight(1f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground,
        )
        IconButton({ c.month = c.month.plusMonths(1) }, Modifier.semantics { contentDescription = "Next month" }) { CdIcon("cd:chevron-right", MaterialTheme.colorScheme.onBackground, 24.dp) }
    }
}

@Composable
private fun MonthGrid(c: CalendarController, zone: ZoneId, accent: Color) {
    val days = remember(c.month) { monthGrid(c.month) }
    val today = LocalDate.now()
    Row(Modifier.fillMaxWidth()) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    days.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { day ->
                val inMonth = day.month == c.month.month
                val chosen = day == c.selected
                Column(
                    Modifier.weight(1f).height(52.dp).clickable { c.select(day) }.semantics { contentDescription = day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(if (chosen) accent else Color.Transparent), contentAlignment = Alignment.Center) {
                        Text(
                            day.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                            color = when { chosen -> INK; day == today -> accent; inMonth -> MaterialTheme.colorScheme.onBackground; else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) },
                        )
                    }
                    Row(Modifier.height(8.dp).padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        dayDots(c.events, day, zone).forEach { Box(Modifier.size(5.dp).clip(CircleShape).background(Color(calColour(it)))) }
                    }
                }
            }
        }
    }
}

/** The acrylic agenda: a peek of the day's events. Drag its handle and it follows your finger, then settles at the peek or nearly the whole screen. */
@Composable
private fun Panel(c: CalendarController, zone: ZoneId, peek: Dp, full: Dp, haze: HazeState, modifier: Modifier) {
    val day = c.selected
    val list = remember(c.events, day) { eventsOn(c.events, day, zone) }
    val density = LocalDensity.current
    val peekPx = with(density) { peek.toPx() }
    val fullPx = with(density) { full.toPx() }
    val height = remember(peekPx, fullPx) { Animatable(peekPx) }
    val scope = rememberCoroutineScope()
    val style = rememberAcrylicStyle()
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    fun settle(towardsFull: Boolean?) {
        val up = towardsFull ?: (height.value > (peekPx + fullPx) / 2)
        scope.launch { height.animateTo(if (up) fullPx else peekPx, spring(stiffness = Spring.StiffnessMediumLow)) }
    }
    Column(modifier.fillMaxWidth().height(with(density) { height.value.toDp() }).clip(shape).hazeChild(haze, style)
        // The whole panel takes touches (even where nothing in it does), so a swipe on it never reaches the month dates behind.
        .pointerInput(Unit) {}) {
        var lastDy = 0f
        Box(
            Modifier.fillMaxWidth().height(28.dp)
                .clickable { settle(height.value < (peekPx + fullPx) / 2) }
                .pointerInput(peekPx, fullPx) {
                    detectVerticalDragGestures(
                        onDragStart = { lastDy = 0f },
                        onDragEnd = { settle(if (lastDy < -2f) true else if (lastDy > 2f) false else null) },
                        onDragCancel = { settle(null) },
                    ) { change, dy ->
                        change.consume()
                        lastDy = dy
                        scope.launch { height.snapTo((height.value - dy).coerceIn(peekPx, fullPx)) }
                    }
                }
                .semantics { contentDescription = "Drag the agenda up or down" },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))) }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Arrows step a day at a time (a swipe opens the sidebar, so the agenda has none).
            IconButton({ c.select(day.minusDays(1)) }, Modifier.semantics { contentDescription = "Previous day" }) { CdIcon("cd:chevron-left", MaterialTheme.colorScheme.onSurface, 26.dp) }
            Text(
                day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            IconButton({ c.select(day.plusDays(1)) }, Modifier.semantics { contentDescription = "Next day" }) { CdIcon("cd:chevron-right", MaterialTheme.colorScheme.onSurface, 26.dp) }
            IconButton({ c.addOpen = true }, Modifier.semantics { contentDescription = "Add an event" }) { CdIcon("cd:plus", toneColors(Tone.Agenda).accent, 26.dp) }
        }
        if (list.isEmpty()) {
            Text(
                if (c.loaded) "Nothing on" else "Loading your calendar…", Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp)) {
                items(list, key = { it.id }) { e -> EventRow(e, zone, c.setup?.accounts.orEmpty().flatMap { it.calendars }.firstOrNull { it.id == e.cal }?.let { c.nameOf(it) }.orEmpty(), e.id in c.flashing, c.categories, onCategory = { c.categorising = e }, onTap = {
                    val next = tapMark(e.state)
                    if (next != null) c.mark(e, next) else c.say("Press and hold to mark it as a task or not a task")
                }, onHold = {
                    if (e.clive.isEmpty()) c.managing = e
                    else if (e.task != null) c.openTask(e.task!!)
                    else c.say("That's not a task, so there is nothing to change here")
                }, onTick = { c.tickTask(e, !e.title.isTicked()) }) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EventRow(e: CalEvent, zone: ZoneId, calName: String, flash: Boolean, categories: List<CalCategory>, onCategory: () -> Unit, onTap: () -> Unit, onHold: () -> Unit, onTick: () -> Unit) {
    // Bin days wear the Bins colour and cleaning tasks the Cleaning colour, as on their own pages.
    val cal = when (e.clive) {
        "bins" -> toneColors(Tone.Blinds).accent
        "cleaning" -> toneColors(Tone.Gregg).accent
        else -> Color(calColour(e.colour.ifEmpty { "#B5DB63" }))
    }
    val lime = toneColors(Tone.Agenda)
    val tasks = toneColors(Tone.Tasks)
    val base = when (e.state) { CalState.TASK -> tasks.accent; CalState.DONE -> lime.accent; else -> cal }
    val fill by animateColorAsState(if (e.state == CalState.NOT && flash) CORAL else base, tween(if (flash) 150 else 900), label = "circle")
    val icon = when (e.state) { CalState.TASK -> "cd:checklist"; CalState.DONE -> "cd:check"; CalState.NOT -> "cd:calendar-remove"; else -> "cd:checkbox" }
    val title = e.title.untick()
    // A task Clive wrote to the calendar (mine, shared, cleaning) is ticked or unticked from its circle.
    val ticked = e.clive.isNotEmpty() && e.task != null && e.title.isTicked()
    val time = eventTime(e, zone).let { if (e.allDay) "All Day" else it }
    val suffix = when (e.state) { CalState.TASK -> " · Task"; CalState.DONE -> " · Done"; else -> "" }  // the circle's icon already says "not a task"
    Row(
        Modifier.fillMaxWidth().height(Ui.TallTileHeight).background(cal.copy(alpha = 0.10f), RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 32.dp, bottomEnd = 32.dp))
            .combinedClickable(onClick = {}, onLongClick = onHold, onLongClickLabel = "Manage event").padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(28.dp).clip(CircleShape).background(cal))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (e.state == CalState.DONE || ticked) TextDecoration.LineThrough else null,
            )
            // "09:00 | From Family Calendar", or with Clive's logo in the line for what Clive wrote: "16:00 | Task From (logo) Clive" for a task, "All Day | Reminder From (logo) Clive" for the rest.
            val subColor = MaterialTheme.colorScheme.onSurfaceVariant
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$time | ${if (e.clive.isEmpty()) "" else if (e.task != null) "Task " else "Reminder "}From ", style = MaterialTheme.typography.bodySmall, color = subColor, maxLines = 1)
                if (e.clive.isNotEmpty()) {
                    AssistantLogo(subColor, 14.dp)
                    Text(" Clive$suffix", style = MaterialTheme.typography.bodySmall, color = subColor, maxLines = 1)
                } else Text(calName.ifEmpty { "calendar" } + suffix, style = MaterialTheme.typography.bodySmall, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val bin = if (e.clive == "bins") e.bins.firstNotNullOfOrNull { binKind(it) } else null
        if (bin != null) {
            // A bin day: its own circle, in the bin's colour with the bin's icon (two bins on one day are two rows).
            Box(Modifier.size(Ui.TallTileHeight).clip(CircleShape).background(bin.tint), contentAlignment = Alignment.Center) {
                CdIcon(if (bin.key == "food") "cd:food-caddy" else "cd:wheelie-bin", Color.White, 28.dp)
            }
        } else if (e.clive == "cleaning") {
            Box(
                Modifier.size(Ui.TallTileHeight).clip(CircleShape).background(if (ticked) lime.accent else cal)
                    .then(if (e.task != null) Modifier.combinedClickable(onClick = onTick, onLongClick = onHold, onClickLabel = if (ticked) "Untick the task" else "Tick off the task", onLongClickLabel = "Open the task") else Modifier),
                contentAlignment = Alignment.Center,
            ) { CdIcon(if (ticked) "cd:check" else "cd:sparkles", INK, 28.dp) }
        } else if (e.clive.isNotEmpty()) {
            // Written by Clive from a task: his logo, in the colour of the task's list. Tap to tick it off or untick it; hold to open the task.
            val tone = if (ticked) lime.accent else toneColors(if (e.clive == "shared") Tone.TodoShared else Tone.Tasks).accent
            Box(
                Modifier.size(Ui.TallTileHeight).clip(CircleShape).background(tone)
                    .then(if (e.task != null) Modifier.combinedClickable(onClick = onTick, onLongClick = onHold, onClickLabel = if (ticked) "Untick the task" else "Tick off the task", onLongClickLabel = "Open the task") else Modifier),
                contentAlignment = Alignment.Center,
            ) { if (e.task != null) CdIcon(if (ticked) "cd:check" else "cd:checklist", INK, 28.dp) else AssistantLogo(INK, 30.dp) }
        } else if (e.tasks && e.state != CalState.NOT) Box(
            Modifier.size(Ui.TallTileHeight).clip(CircleShape).background(fill)
                .combinedClickable(onClick = onTap, onLongClick = onHold, onClickLabel = "Tick off a task", onLongClickLabel = "Manage event"),
            contentAlignment = Alignment.Center,
        ) { CdIcon(icon, INK, 28.dp) }
        else {
            // An item that is not a task wears its category: the icon in the calendar's colour. Tap it to change the category.
            val category = categories.byKey(e.cat)
            Box(
                Modifier.size(Ui.TallTileHeight).clip(CircleShape).background(fill)
                    .combinedClickable(onClick = onCategory, onLongClick = onHold, onClickLabel = "Change the category, now ${category.name}", onLongClickLabel = "Manage event"),
                contentAlignment = Alignment.Center,
            ) { CdIcon(category.icon, INK, 28.dp) }
        }
    }
}

/** The list of categories an item that is not a task can wear: its icon and name, the current one washed, and the one Clive guessed said so. */
@Composable
internal fun CategoryDialog(categories: List<CalCategory>, current: String, guessed: Boolean, onClose: () -> Unit, pick: (String) -> Unit) {
    val lime = toneColors(Tone.Agenda)
    AppDialog(onClose) { t ->
        Text("Category", style = MaterialTheme.typography.headlineSmall, color = t.onContainer)
        Spacer(Modifier.height(14.dp))
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            categories.forEach { cat ->
                val selected = cat.key == current
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(if (selected) t.onContainer.copy(alpha = 0.10f) else Color.Transparent)
                        .clickable(onClickLabel = cat.name) { pick(cat.key) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(lime.accent), contentAlignment = Alignment.Center) { CdIcon(cat.icon, INK, 22.dp) }
                    Column(Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.bodyLarge, color = t.onContainer)
                        if (selected && guessed) Text("Clive's guess", style = MaterialTheme.typography.bodySmall, color = t.onContainer.copy(alpha = 0.7f))
                    }
                    if (selected) CdIcon("cd:check", t.accent, 22.dp)
                }
            }
        }
        DialogButtons(t, onClose, onOk = null)
    }
}

@Composable
internal fun ChooseDialog(e: CalEvent, onClose: () -> Unit, pick: (String) -> Unit) {
    val tasks = toneColors(Tone.Tasks)
    AppAlert(
        onDismissRequest = onClose, confirmButton = {},
        title = { Text(e.title.untick(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (e.why.isNotEmpty()) Text(e.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Choice("Task", "cd:checklist", tasks.accent, e.state == CalState.TASK || e.state == CalState.DONE) { pick(if (e.state == CalState.DONE) CalState.DONE else CalState.TASK) }
                    Choice("Not a task", "cd:calendar-remove", CORAL, e.state == CalState.NOT) { pick(CalState.NOT) }
                }
            }
        },
    )
}

@Composable
private fun Choice(label: String, icon: String, colour: Color, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(if (selected) colour else colour.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { CdIcon(icon, if (selected) INK else colour, 32.dp) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ---- the sheets: Calendars, adding an event, the Outlook code -------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarSheets(c: CalendarController) {
    if (c.calendarsOpen) CalendarsSheet(c)
    if (c.addOpen) AddEventSheet(c)
    c.managing?.let { ManageEventSheet(c, it) }
    c.categorising?.let { ev ->
        val live = c.events.firstOrNull { it.id == ev.id } ?: ev
        CategoryDialog(c.categories, live.cat, live.catBy == CatBy.CLIVE, { c.categorising = null }) { key -> c.categorising = null; c.setCategory(live, key) }
    }
    c.outlook?.let { o ->
        val context = LocalContext.current
        AppAlert(
            onDismissRequest = { c.cancelOutlook() },
            title = { Text("Sign in to Outlook") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Go to the Microsoft page, type this code and sign in with your Outlook or Hotmail account.")
                    CopyCodeRow(o.code)
                }
            },
            confirmButton = {
                // All three on one row: Cancel, Open the page, I've signed in.
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ c.cancelOutlook() }) { Text("Cancel") }
                    TextButton({ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(o.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Open the page") }
                    TextButton({ c.checkOutlook() }) { Text("I've signed in") }
                }
            },
        )
    }
}

/** The Outlook code: the whole row copies it when tapped, and says "Copied" for a moment. */
@Composable
private fun CopyCodeRow(code: String) {
    val context = LocalContext.current
    val lime = toneColors(Tone.Agenda)
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(2_000); copied = false } }
    Row(
        Modifier.fillMaxWidth().height(Ui.TallTileHeight).clip(RoundedCornerShape(18.dp)).background(lime.accent.copy(alpha = 0.10f))
            .clickable {
                runCatching {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Outlook code", code))
                    copied = true
                }
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(code, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = lime.accent)
        Text(if (copied) "Copied" else "Tap to copy", style = MaterialTheme.typography.labelLarge, color = if (copied) lime.accent else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A sheet never goes higher than this: the top bar stays in view, and the dimmed page above it can be tapped (or the handle dragged down) to close. */
@Composable
private fun sheetMaxHeight() = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.8f).dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarsSheet(c: CalendarController) {
    val context = LocalContext.current
    val setup = c.setup
    var picking by remember { mutableStateOf<CalEntry?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    var reordering by remember { mutableStateOf(false) }
    val ids = setup?.accounts.orEmpty().map { it.id }
    var order by remember(ids) { mutableStateOf(ids) }
    val heights = remember { mutableMapOf<String, Int>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    val lime = toneColors(Tone.Agenda)
    val gap = with(LocalDensity.current) { 14.dp.toPx() }
    BarSheet(onDismissRequest = { c.calendarsOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = sheetMaxHeight()).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Calendars", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                if (ids.size > 1) Text(
                    if (reordering) "Done" else "Reorder",
                    Modifier.clip(RoundedCornerShape(20.dp)).background(if (reordering) lime.accent else lime.accent.copy(alpha = 0.18f)).clickable { reordering = !reordering }.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (reordering) INK else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge,
                )
            }
            if (reordering) Text("Drag the grip to reorder accounts.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (setup == null || setup.accounts.isEmpty()) {
                Text(
                    if (setup != null && !setup.google && !setup.microsoft) "The house isn't set up for Google or Outlook calendars yet. An administrator can do that (see docs/CALENDAR.md)." else "No calendar is connected yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
            val shown = (order.mapNotNull { id -> setup?.accounts?.firstOrNull { it.id == id } } + setup?.accounts.orEmpty().filter { it.id !in order })
            shown.forEach { a ->
                androidx.compose.runtime.key(a.id) {
                    Box(Modifier.onSizeChanged { heights[a.id] = it.height }.zIndex(if (dragging == a.id) 1f else 0f).graphicsLayer { translationY = if (dragging == a.id) dragY else 0f }) {
                        val grip = Modifier.pointerInput(a.id) {
                            detectVerticalDragGestures(
                                onDragStart = { dragging = a.id; dragY = 0f },
                                onDragEnd = { dragging = null; dragY = 0f; c.reorder(order) },
                                onDragCancel = { dragging = null; dragY = 0f },
                            ) { _, dy ->
                                dragY += dy
                                val i = order.indexOf(a.id)
                                if (dragY > 0 && i in 0 until order.lastIndex) {
                                    val h = (heights[order[i + 1]] ?: 0) + gap
                                    if (dragY > h / 2) { order = order.toMutableList().also { it.add(i + 1, it.removeAt(i)) }; dragY -= h }
                                } else if (dragY < 0 && i > 0) {
                                    val h = (heights[order[i - 1]] ?: 0) + gap
                                    if (-dragY > h / 2) { order = order.toMutableList().also { it.add(i - 1, it.removeAt(i)) }; dragY += h }
                                }
                            }
                        }
                        AccountBlock(c, a, reordering, grip) { picking = it }
                    }
                }
            }
            if (writableCalendars(c).isNotEmpty() && !reordering) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Default Tasks Calendar", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CalendarDropdown(c, setup?.default?.ifEmpty { null }, "Not chosen yet") { c.setDefault(it) }
                }
            }
            val hiddenCount = setup?.accounts.orEmpty().sumOf { a -> a.calendars.count { it.id in c.hidden } }
            if (hiddenCount > 0) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Ui.TileHeight).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).clickable { showHidden = true }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CdIcon("cd:eye-off", MaterialTheme.colorScheme.onSurface, 24.dp)
                    Text("Hidden calendars \u00B7 $hiddenCount", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Show", style = MaterialTheme.typography.labelLarge, color = toneColors(Tone.Agenda).accent)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (setup?.google == true) AddTile("Google", "cd:plus") { c.googleUrl { u -> if (u != null) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } else c.say("Couldn't start the Google sign-in") } }
                if (setup?.microsoft == true) AddTile("Outlook", "cd:plus") { c.addOutlook { u -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }
            }
        }
    }
    if (showHidden) HiddenCalendarsDialog(c) { showHidden = false }
    picking?.let { cal ->
        val swatches = c.setup?.swatches.orEmpty()
        AppAlert(
            onDismissRequest = { picking = null }, confirmButton = {}, title = { Text(c.nameOf(cal)) },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    swatches.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { hex ->
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape).background(Color(calColour(hex))).clickable { c.pref(cal.id, colour = hex); picking = null }
                                        .semantics { contentDescription = "Colour $hex" },
                                    contentAlignment = Alignment.Center,
                                ) { if (hex.equals(cal.colour, true)) CdIcon("cd:check", INK, 22.dp) }
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun AccountBlock(c: CalendarController, a: CalAccount, reordering: Boolean, gripModifier: Modifier, pick: (CalEntry) -> Unit) {
    val lime = toneColors(Tone.Agenda)
    var confirm by remember { mutableStateOf(false) }
    var accountMenu by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    val anyPrimary = c.setup?.accounts.orEmpty().any { it.primary }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(24.dp)).padding(vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (reordering) Box(gripModifier.size(36.dp), contentAlignment = Alignment.Center) { GripIcon(MaterialTheme.colorScheme.onSurfaceVariant) }
            // Hold the email to remove the account (a menu, then a confirmation): never one tap away.
            val haptic = LocalHapticFeedback.current
            Box(Modifier.weight(1f)) {
                Text(
                    if (a.house) "Church Drive (shared with the house)" else a.email.ifEmpty { "Account" },
                    Modifier.fillMaxWidth().pointerInput(a.id) { detectTapGestures(onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); accountMenu = true }) }
                        .padding(vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                AppMenu(expanded = accountMenu, onDismiss = { accountMenu = false }) {
                    if (a.house) AppMenuItem("cd:lock", "Signed out in the Admin app", { accountMenu = false }) else AppMenuItem("cd:bin", "Remove account", { accountMenu = false; removing = true })
                }
            }
            if (!a.broken && !a.house) {
                if (a.primary) Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(lime.accent).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) { CdIcon("cd:star", INK, 16.dp); Text("Primary", color = INK, style = MaterialTheme.typography.labelLarge) }
                else Text(
                    "Make primary", Modifier.clip(RoundedCornerShape(20.dp)).background(lime.accent.copy(alpha = 0.18f))
                        .clickable { if (anyPrimary) confirm = true else c.setPrimary(a.id) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (a.broken) Text("Sign in again: this account was signed out. Remove it and add it back.", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = CORAL, style = MaterialTheme.typography.bodySmall)
        if (a.primary && a.clive.isNotEmpty()) {
            // Clive's own calendar: his logo as the dot, always on, so no colour and no switches.
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface), contentAlignment = Alignment.Center) {
                    AssistantLogo(MaterialTheme.colorScheme.surfaceContainerHigh, 15.dp)
                }
                Text(a.clive, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                CdIcon("cd:lock", MaterialTheme.colorScheme.onSurfaceVariant, 18.dp)
                Text("Always on", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
        }
        // The three switch columns, named once per account by their symbols: find tasks, show, reminders.
        if (!reordering && c.visible(a).isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(SWITCH_GAP, Alignment.End)) {
            Box(Modifier.width(SWITCH_COLUMN), contentAlignment = Alignment.Center) { CdIcon("cd:checklist", toneColors(Tone.Tasks).accent, 22.dp) }
            Box(Modifier.width(SWITCH_COLUMN), contentAlignment = Alignment.Center) { CdIcon("cd:eye", toneColors(Tone.Agenda).accent, 22.dp) }
            Box(Modifier.width(SWITCH_COLUMN), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(com.churchdrive.core.R.drawable.cd_clive_chat), contentDescription = null, tint = toneColors(Tone.Air).accent, modifier = Modifier.size(22.dp))
            }
        }
        c.visible(a).forEach { cal ->
            var menu by remember { mutableStateOf(false) }
            var renaming by remember { mutableStateOf(false) }
            val haptic = LocalHapticFeedback.current
            Box {
                val isDefault = cal.id == c.setup?.default
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(28.dp))
                        .background(if (isDefault) toneColors(Tone.Tasks).accent.copy(alpha = 0.18f) else Color.Transparent)
                        .heightIn(min = 52.dp).pointerInput(cal.id) { detectTapGestures(onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); menu = true }) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(Color(calColour(cal.colour))).clickable { pick(cal) }.semantics { contentDescription = "Change the colour of ${c.nameOf(cal)}" },
                    )
                    Text(c.nameOf(cal), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // The three switch columns: each switch sits centred in a box as wide as its heading symbol, so they line up.
                    if (!reordering) Row(horizontalArrangement = Arrangement.spacedBy(SWITCH_GAP), verticalAlignment = Alignment.CenterVertically) {
                    // Whether Clive may find tasks in this calendar (off for Holidays, a family calendar and the like).
                    Box(Modifier.width(SWITCH_COLUMN), contentAlignment = Alignment.Center) { AppSwitch(
                        checked = cal.tasks, onCheckedChange = { c.pref(cal.id, tasks = it) }, tone = toneColors(Tone.Tasks),
                        modifier = Modifier.semantics { contentDescription = (if (cal.tasks) "Stop finding tasks in " else "Find tasks in ") + c.nameOf(cal) },
                    ) }
                    Box(Modifier.width(SWITCH_COLUMN), contentAlignment = Alignment.Center) { AppSwitch(
                        checked = cal.on, onCheckedChange = { c.pref(cal.id, on = it) }, tone = toneColors(Tone.Agenda),
                        modifier = Modifier.semantics { contentDescription = (if (cal.on) "Hide " else "Show ") + c.nameOf(cal) },
                    ) }
                    // Whether this calendar's other events send reminders (a task always does).
                    Box(Modifier.width(SWITCH_COLUMN), contentAlignment = Alignment.Center) { AppSwitch(
                        checked = cal.notify, onCheckedChange = { c.pref(cal.id, notify = it) }, tone = toneColors(Tone.Air),
                        modifier = Modifier.semantics { contentDescription = (if (cal.notify) "Stop reminders from " else "Send reminders from ") + c.nameOf(cal) },
                    ) }
                    }
                }
                AppMenu(expanded = menu, onDismiss = { menu = false }) {
                    AppMenuItem("cd:pencil", "Rename", { menu = false; renaming = true })
                    AppMenuItem("cd:eye-off", "Hide", { menu = false; c.hide(cal.id); c.say("${c.nameOf(cal)} hidden") })
                }
            }
            if (renaming) RenameCalendarDialog(c, cal, a.email) { renaming = false }
        }
    }
    if (confirm) MakePrimaryDialog(a, { confirm = false }) { confirm = false; c.setPrimary(a.id) }
    if (removing) AppAlert(
        onDismissRequest = { removing = false },
        title = { Text("Remove this account?") },
        text = { Text("${a.email.ifEmpty { "This account" }} and its calendars go from the house and this app. Clive stops using them. You can sign in again to add it back.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        dismissButton = { TextButton({ removing = false }) { Text("Cancel") } },
        confirmButton = { TextButton({ removing = false; c.removeAccount(a.id) }) { Text("Remove", color = CORAL) } },
    )
}

/** Six dots in two columns: the handle that drags an account up or down. */
@Composable
private fun GripIcon(tint: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
        val r = size.width * 0.075f
        for (col in 0..1) for (row in 0..2) drawCircle(tint, r, androidx.compose.ui.geometry.Offset(size.width * (0.36f + col * 0.28f), size.height * (0.2f + row * 0.3f)))
    }
}

/** Gives a calendar a name of your own (app only): empty goes back to the account's. */
@Composable
private fun RenameCalendarDialog(c: CalendarController, cal: CalEntry, email: String, onClose: () -> Unit) {
    var text by remember { mutableStateOf(c.aliases[cal.id].orEmpty()) }
    val lime = toneColors(Tone.Agenda)
    AppAlert(
        onDismissRequest = onClose,
        title = { Text("Rename calendar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Only shown in this app. ${email.ifEmpty { "Account" }} \u00B7 ${cal.name}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                TitledField(text, { text = it.take(40) }, "Name", lime, placeholder = cal.name, imeAction = ImeAction.Done, onImeAction = { c.rename(cal.id, text); onClose() })
                Text("Leave it empty to use the original name.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
        confirmButton = { TextButton({ c.rename(cal.id, text); onClose() }) { Text("Save") } },
    )
}

/** The calendars hidden from the sheet and the New event form, with a tick on each to show again. */
@Composable
private fun HiddenCalendarsDialog(c: CalendarController, onClose: () -> Unit) {
    val list = c.setup?.accounts.orEmpty().flatMap { a -> a.calendars.filter { it.id in c.hidden }.map { it to a.email } }
    var ticked by remember { mutableStateOf(setOf<String>()) }
    AppAlert(
        onDismissRequest = onClose,
        title = { Text("Hidden calendars") },
        text = {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Tick the ones to show again.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                list.forEach { (cal, email) ->
                    val on = cal.id in ticked
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable { ticked = if (on) ticked - cal.id else ticked + cal.id },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CdIcon(if (on) "cd:checkbox-checked" else "cd:checkbox", toneColors(Tone.Agenda).accent, 24.dp)
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(calColour(cal.colour))))
                        Column(Modifier.weight(1f)) {
                            Text(c.nameOf(cal), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
        confirmButton = { TextButton({ c.show(ticked); onClose() }) { Text("Show") } },
    )
}

@Composable
private fun MakePrimaryDialog(a: CalAccount, onClose: () -> Unit, onYes: () -> Unit) {
    AppAlert(
        onDismissRequest = onClose,
        title = { Text("Make ${a.email.ifEmpty { "this account" }} the primary?") },
        text = { Text("The Clive calendar moves to this account. The old Clive calendar is emptied and removed.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
        confirmButton = { TextButton(onYes) { Text("Make primary") } },
    )
}

@Composable
private fun AddTile(label: String, icon: String, onClick: () -> Unit) {
    val lime = toneColors(Tone.Agenda)
    Row(
        Modifier.height(Ui.TileHeight).clip(RoundedCornerShape(24.dp)).background(lime.accent.copy(alpha = 0.22f)).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CdIcon(icon, lime.accent, 24.dp)
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The two buttons in the top bar: today's date (back to today) and the Calendars sheet. */
@Composable
fun CalendarActions(c: CalendarController) {
    val lime = toneColors(Tone.Agenda)
    val now = LocalDate.now()
    val special = specialDayOn(now)
    Box(
        Modifier.padding(horizontal = 2.dp).size(44.dp).clip(CircleShape).clickable { c.today() }
            .semantics { contentDescription = if (special != null) "Back to today, ${special.label}" else "Back to today" },
        contentAlignment = Alignment.Center,
    ) { TodayFace(special, now.dayOfMonth.toString(), lime.accent, lime.accent.copy(alpha = 0.25f)) }
    Box(
        Modifier.padding(horizontal = 2.dp).size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { c.calendarsOpen = true }
            .semantics { contentDescription = "Calendars" },
        contentAlignment = Alignment.Center,
    ) { CdIcon("cd:calendar", MaterialTheme.colorScheme.onSurface, 24.dp) }
}
