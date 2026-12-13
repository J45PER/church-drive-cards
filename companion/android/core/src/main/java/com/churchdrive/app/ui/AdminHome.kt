package com.churchdrive.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

// Clive Admin's Home page: a tasks block, then cards on the main app's card grid (eight square cells wide, the height a number of rows),
// folded to two and a half rows or open. What each says is worked out in AdminHomeData.kt.

private val ElectricityGlow = CliveColours.Energy.colour
private val GasGlow = CliveColours.Gas.colour

/**
 * The Home page: Tasks, then House (Security, Who's home, Energy), Clive (his devices) and System (Device health, Updates and backups), each under its title. A tap on a card (not its
 * arrow) opens the page that has more of it: [openHealth], [openEnergy] or [openDevices]; Tasks opens [openTodo] (the To-Do app, on a task when one is tapped),
 * or [openManager] where [openTodo] isn't given.
 */
@Composable
fun AdminHome(
    entities: Map<String, EntityState>, registry: Registry, areaNames: Map<String, String>,
    openManager: () -> Unit, openHealth: () -> Unit, openEnergy: () -> Unit, openDevices: () -> Unit, openSecurity: () -> Unit,
    openTodo: ((list: String?, uid: String?) -> Unit)? = null,
) {
    val now = remember(entities) { System.currentTimeMillis() }
    val health = remember(entities, registry, areaNames) { deviceHealthList(entities, registry, areaNames) }
    val week = rememberEnergyWeek(entities)
    val clive = rememberWs("church_drive/clive/devices", every = 60_000L)
    // Each group is the phone app's section: its icon, the title in the section's colour, then its cards.
    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        HomeTasks(entities, openTodo ?: { _, _ -> openManager() })
        // A heading that has a page opens it (the arrow at its end); a card with a page of its own and no such heading has a View details button.
        SectionPanel("House and Security", icon = CdVectors.Home, tone = Tone.Blue, onClick = openSecurity) {
            HomeCard("security", "Security", securitySummary(entities, registry, now), ring = true)
            HomeCard("people", "Who's home", peopleSummary(entities, registry), ring = false, foldable = false)
        }
        SectionPanel("Energy Summary", icon = CdVectors.Bolt, tone = Tone.Energy, onClick = openEnergy) {
            energySummary(entities, now).let { e ->
                HomeCard("energy", "Energy", e.copy(items = e.items + weekItems(week)), ring = false)
            }
        }
        // Clive's section wears his own mark (the two rounded squares, still: the moving one is for when he is working) in his purple, not the notification bubble.
        SectionPanel("Clive", tone = Tone.Purple, iconSlot = { c ->
            Box(Modifier.size(36.dp).background(c.accent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                AssistantLogo(c.accent, 24.dp)
            }
        }) {
            HomeCard("clive", "Clive's devices", cliveDevicesSummary(clive.data, now), ring = false)
        }
        SectionPanel("System", icon = CdVectors.Cog, tone = Tone.Grey) {
            HomeCard("health", "Device health", healthSummary(health) { deviceIcon(it, entities, registry) }, ring = true, onTap = openHealth)
            HomeCard("system", "Updates and backups", systemSummary(entities, now), ring = false, onTap = openDevices)
        }
    }
}

/** One card of the Home page. [ring] draws the status ring with the headline beside it; otherwise the headline is one line under the title. */
@Composable
private fun HomeCard(key: String, title: String, s: HomeSummary, ring: Boolean, foldable: Boolean = true, onTap: (() -> Unit)? = null) {
    // Device health and Updates and backups are the neutral card and say how things are with the colour of their figures; Clive's devices wear his three colours.
    val colours = if (s.clive) ToneColors(CliveThree.grounds[0], CliveThree.ink, CliveThree.accents[0], CliveThree.ink) else if (s.neutral) toneColors(Tone.Grey) else toneColors(s.tone)
    val ringColour = s.ringSeverity?.let { HealthRamp.colour(it) } ?: colours.accent
    val fold = rememberFold("admin-home|$key", true)
    val open = !foldable || !fold.value
    // Open: the band over rows 2 and 3 (as the alarm card), or none for a plain card, then a row every three quarters of a cell and half a cell under the last.
    val top = if (ring) 3f else 1f
    // A card with a page of its own and no heading that opens it has a View details row under its lines.
    val more = if (onTap != null) 0.75 else 0.0
    val rows = if (open) Math.ceil(((top + s.items.sumOf { it.height.toDouble() } + more + 0.5) * 2.0)).toFloat() / 2f else if (ring) 2.5f else 2f
    GridCard(colours.container, colours.onContainer, rows, title, Modifier, fold = if (foldable) fold else null, wash = s.clive) {
        val ink = colours.onContainer
        if (ring) {
            if (open) {
                Box(Modifier.atCentre(1.25f, 2f, 1.5f, 1.5f), contentAlignment = Alignment.Center) { StatusRing(ringColour, 1.5f, cell, s.icon, 40, s.ringFraction) }
                Column(Modifier.at(2.5f, 1f, 5f, 2f), verticalArrangement = Arrangement.Center) {
                    Text(s.line1, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (s.line2.isNotBlank()) Text(s.line2, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Box(Modifier.atCentre(1f, 1.5f, 1f, 1f), contentAlignment = Alignment.Center) { StatusRing(ringColour, 1f, cell, s.icon, 26, s.ringFraction) }
                Column(Modifier.at(2f, 0.9f, 5.5f, 1.2f), verticalArrangement = Arrangement.Center) {
                    Text(s.line1, style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (s.line2.isNotBlank()) Text(s.line2, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else if (!open) {
            Column(Modifier.at(0.5f, 0.9f, 7f, 0.9f), verticalArrangement = Arrangement.Center) {
                Text(s.line1, style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (s.line2.isNotBlank()) Text(s.line2, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (open) {
            var y = top
            s.items.forEach { item ->
                when (item) {
                    is HomeItem.Row -> HomeRow(item, colours, Modifier.at(0.5f, y, 7f, 0.75f))
                    is HomeItem.Device -> DevicePill(item, colours, Modifier.at(0.5f, y, 7f, 0.65f))
                    is HomeItem.Head -> Row(Modifier.at(0.5f, y, 7f, 0.75f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.8f), maxLines = 1)
                        Text(item.value, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.8f), maxLines = 1)
                    }
                    is HomeItem.Balance -> Column(Modifier.at(0.5f, y, 7f, 1f), verticalArrangement = Arrangement.Center) {
                        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                            val e = (size.width - 2.dp.toPx()) * item.electricityPercent / 100f
                            drawRoundRect(ElectricityGlow, Offset(0f, 0f), Size(e, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                            drawRoundRect(GasGlow, Offset(e + 2.dp.toPx(), 0f), Size(size.width - e - 2.dp.toPx(), size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                        }
                        Row(Modifier.fillMaxWidth().height(20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Text(item.left, style = MaterialTheme.typography.labelMedium, color = ElectricityGlow)
                            Text(item.right, style = MaterialTheme.typography.labelMedium, color = GasGlow)
                        }
                    }
                }
                y += item.height
            }
            if (onTap != null) Row(Modifier.at(0.5f, y, 7f, 0.75f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                ViewDetailsPill(colours, onTap)
            }
        }
    }
}

/** The way to a card's page, now that the whole card opens nothing: a plain neutral button at the foot of the card, whatever the card's colour. */
@Composable
private fun ViewDetailsPill(colours: ToneColors, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(colours.onContainer.copy(alpha = 0.12f))
            .clickable(onClickLabel = "View details", onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("View details", style = MaterialTheme.typography.labelLarge, color = colours.onContainer)
        Icon(CdVectors.ChevronRight, contentDescription = null, tint = colours.onContainer, modifier = Modifier.size(18.dp))
    }
}

/** One of Clive's devices: a pill with its type's icon, its name and what it says at the right; neutral when fine, amber when out of date, red when not heard from. */
@Composable
private fun DevicePill(item: HomeItem.Device, colours: ToneColors, modifier: Modifier) {
    val accent = when (item.level) {
        HealthLevel.Ok -> null
        HealthLevel.Warn -> toneColors(Tone.Amber).accent
        HealthLevel.Bad -> toneColors(Tone.Red).accent
    }
    val ink = colours.onContainer
    Row(
        modifier.clip(CircleShape).background(accent?.copy(alpha = 0.22f) ?: ink.copy(alpha = 0.09f)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HaIcon(item.icon, CdVectors.Info, accent ?: ink.copy(alpha = 0.8f), 20.dp)
        Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.value, style = MaterialTheme.typography.bodySmall, color = accent ?: ink.copy(alpha = 0.8f), maxLines = 1)
    }
}

/** A line on a card: icon, name, value. A warning or a fault takes its colour for the icon and the value. */
@Composable
private fun HomeRow(item: HomeItem.Row, colours: ToneColors, modifier: Modifier) {
    // A row with a severity (Device health, Updates and backups) takes its colour from the green to red scale; the others by their level.
    val colour = item.severity?.let { HealthRamp.colour(it) } ?: when (item.level) {
        HealthLevel.Ok -> colours.accent
        HealthLevel.Warn -> toneColors(Tone.Amber).accent
        HealthLevel.Bad -> toneColors(Tone.Red).accent
    }
    val valueColour = if (item.severity != null) colour else if (item.level == HealthLevel.Ok) colours.onContainer.copy(alpha = 0.8f) else colour
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HaIcon(item.icon, CdVectors.Info, colour, 20.dp)
        Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colours.onContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            item.value, style = MaterialTheme.typography.bodyMedium, color = valueColour, maxLines = 1,
            fontStyle = if (item.value == "Data not available") androidx.compose.ui.text.font.FontStyle.Italic else null,
        )
    }
}

/**
 * The status ring a card's headline sits beside, with the card's icon in it. [fraction] is the part filled (Device health: the share of devices that are fine), with the
 * rest a faint track of the same colour; null draws it full.
 */
@Composable
private fun StatusRing(colour: Color, sizeCells: Float, cell: androidx.compose.ui.unit.Dp, icon: String, iconDp: Int, fraction: Float? = null) {
    Canvas(Modifier.size(cell * sizeCells)) {
        val stroke = 5.dp.toPx() * sizeCells / 1.5f
        val inset = stroke / 2
        val box = Size(size.width - stroke, size.height - stroke)
        if (fraction != null) drawArc(colour.copy(alpha = 0.22f), -90f, 360f, false, Offset(inset, inset), box, style = Stroke(stroke))
        drawArc(colour, -90f, 360f * (fraction ?: 1f), false, Offset(inset, inset), box, style = Stroke(stroke, cap = StrokeCap.Round))
    }
    HaIcon(icon, CdVectors.Info, colour, iconDp.dp)
}

/**
 * Tasks, at the top and always there as on the main app's Home: up to three lines (this person's own tasks, the shared list and the house's jobs for them, the
 * same as the main app shows, a website edit waiting is a task on the administrator's own list now), the rest behind "+N more"; the button and a task open the To-Do app.
 */
@Composable
private fun HomeTasks(entities: Map<String, EntityState>, openTodo: (String?, String?) -> Unit) {
    val me = LocalUserName.current
    val first = me?.trim()?.substringBefore(' ')
    val mine = myTodoList(me)
    val own = rememberTodoItems(mine.orEmpty(), entities)
    val shared = rememberTodoItems(SHARED_LIST, entities)
    val cleaning = rememberTodoItems(CLEANING_LIST, entities)
    val house = rememberTodoItems(HOUSE_LIST, entities)
    val jobs = todoHighlights(
        buildMap {
            if (mine != null) own?.let { put(mine, it) }
            shared?.let { put(SHARED_LIST, it) }
            cleaning?.let { put(CLEANING_LIST, it) }
            house?.let { put(HOUSE_LIST, it) }
        },
        first,
    )
    val purple = toneColors(Tone.Tasks)
    val green = toneColors(Tone.Green)
    val neutral = toneColors(Tone.Grey)
    // (words, icon, colour, the task it opens in the To-Do app, if it is one)
    val lines = jobs.map { h -> TaskLine(h.text, h.icon, toneColors(highlightTone(h)), h) }
    val shown = lines.take(HIGHLIGHT_ROWS)
    val extra = lines.size - shown.size
    EntityCard(neutral.container, neutral.onContainer) {
        // The same fixed height as the other apps' to-do card: room for three rows, whatever is shown.
        Row(Modifier.fillMaxWidth().height(HIGHLIGHT_LIST_HEIGHT), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HIGHLIGHT_GAP)) {
                if (shown.isEmpty()) {
                    val loaded = own != null || shared != null || house != null
                    HighlightPill(if (loaded) "Nothing waiting on you" else "Loading…", if (loaded) "mdi:check-circle-outline" else "cd:todo", if (loaded) green else purple, null, { openTodo(null, null) })
                }
                shown.forEach { line -> HighlightPill(line.text, line.icon, line.tone, null, line.task?.let { t -> { openTodo(t.list, t.uid) } }) }
            }
            Column(
                Modifier.width(58.dp).fillMaxHeight().background(purple.accent.copy(alpha = 0.22f), RoundedCornerShape(12.dp)).clickable { openTodo(null, null) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HaIcon("cd:todo", CdVectors.Todo, purple.onContainer, 22.dp)
                Text(if (extra > 0) "+$extra more" else "Tasks", color = purple.onContainer, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

/** One line of the Admin Home's Tasks card. */
private class TaskLine(val text: String, val icon: String, val tone: ToneColors, val task: Highlight?)

/** The last seven finished days, read from the house's long-term statistics and read again every half hour; null until they have been read. */
@Composable
private fun rememberEnergyWeek(entities: Map<String, EntityState>): WeekSummary? {
    val api = LocalHaApi.current
    val elec = Octopus.find(entities, Octopus.electricityRate)?.entityId
    val gas = Octopus.find(entities, Octopus.gasRate)?.entityId
    val ids = remember(elec, gas) { EnergyWeek.ids(elec, gas) }
    val zone = remember { ZoneId.systemDefault() }
    var result by remember(ids) { mutableStateOf<Any?>(null) }
    LaunchedEffect(ids, api) {
        if (api == null || ids.all().isEmpty()) return@LaunchedEffect
        while (true) {
            val params = JSONObject()
                .put("start_time", LocalDate.now(zone).minusDays(10).atStartOfDay(zone).toInstant().toString())
                .put("statistic_ids", JSONArray(ids.all()))
                .put("period", "day")
                .put("types", JSONArray(listOf("change")))
            api.ask("recorder/statistics_during_period", params)?.let { result = it }
            delay(30 * 60_000L)
        }
    }
    val data = result ?: return null
    return remember(data) { EnergyWeek.build(data, ids, System.currentTimeMillis(), zone) }
}
