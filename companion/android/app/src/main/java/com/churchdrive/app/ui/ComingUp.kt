package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.house.ClockRinger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

// Coming up (Home): a permanent card above Security with timers, alarms and what was asked of Clive at a set time (not routines and schedules; the Upcoming
// page has those). Three rows at most, each a normal single-height pill; with more, "+N more" opens the Timers and alarms list.

/** What the house says is coming in the next [days] days (`church_drive/upcoming`), kept fresh: when anything that feeds it changes, and every half minute. Null until it answers. */
@Composable
fun rememberUpcomingItems(days: Int): State<List<UpcomingItem>?> {
    val api = LocalHaApi.current
    val state = remember { mutableStateOf<List<UpcomingItem>?>(null) }
    var changed by remember { mutableIntStateOf(0) }
    LaunchedEffect(api, days, changed) {
        while (true) {
            parseUpcoming(api?.ask("church_drive/upcoming", JSONObject().put("days", days)))?.let { state.value = it }
            delay(30_000)
        }
    }
    DisposableEffect(api) {
        val subs = listOf("church_drive_routines_changed", "church_drive_blind_schedule_changed", "church_drive_clock_changed").map {
            api?.subscribe("subscribe_events", JSONObject().put("event_type", it)) { changed++ } ?: -1
        }
        onDispose { subs.forEach { if (it >= 0) api?.close(it) } }
    }
    return state
}

/** One line of the card. [kind] is "act" (a thing asked of Clive), "timer" or "alarm". [endsAt] is a timer's end and [durationSec] how long it was, for the bar. */
data class ComingRow(
    val key: String, val icon: String, val title: String, val time: String, val tone: Tone, val at: LocalDateTime, val kind: String = "act",
    val endsAt: LocalDateTime? = null, val durationSec: Int = 0, val where: String = "",
    /** This phone's own copy (it can be changed here), or the house's id of an item; [tapTo]/[tapId] say what a Clive action is. */
    val local: Boolean = false, val tapTo: String = "", val tapId: String = "", val mayAct: Boolean = false,
)

private fun hhmm(at: LocalDateTime) = "%02d:%02d".format(at.hour, at.minute)

/**
 * The rows: what was asked of Clive at a set time (a routine he made; ones made in the app are the Upcoming page's), the house's timers, and timers and
 * alarms, including this phone's own (counted even before the house has heard of it, and with no house at all). Only the next 24 hours.
 * [everything] is the full list (everyone's that this person may see); otherwise only this person's own for the card.
 */
fun comingRows(items: List<UpcomingItem>, local: List<ClockRinger.Armed>, now: LocalDateTime, isAdmin: Boolean = false, everything: Boolean = false): List<ComingRow> {
    val end = now.plusHours(24)
    val rows = mutableListOf<ComingRow>()
    val localIds = local.map { it.id }.toSet()
    items.forEach { i ->
        val at = runCatching { LocalDateTime.parse(i.at) }.getOrNull() ?: return@forEach
        if (!at.isAfter(now.minusMinutes(1)) || at.isAfter(end)) return@forEach
        if (i.kind == "timer" && !at.isAfter(now)) return@forEach // a timer that has run out is ringing or done, not "0:00 left"
        val clock = i.kind == "timer" || i.kind == "wake"
        when {
            i.clockId in localIds -> Unit // shown from the phone's own copy
            clock && i.clockId.isNotBlank() && !everything && !i.mine -> Unit // someone else's, or a satellite's: only in the list
            clock -> rows += ComingRow(
                i.clockId.ifBlank { i.title + i.at }, upcomingIcon(i.kind), i.title, hhmm(at), upcomingTone(i.kind), at, if (i.kind == "timer") "timer" else "alarm",
                i.ends.takeIf { it.isNotBlank() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }, i.durationSec, i.where, mayAct = i.clockId.isNotBlank() && (i.mine || isAdmin),
            )
            i.src == "clive" -> rows += ComingRow(
                i.title + i.at, upcomingIcon(i.kind), i.title, hhmm(at), Tone.Gregg, at, "act", where = "Clive",
                tapTo = i.tapTo, tapId = i.tapId, mayAct = isAdmin && i.tapId.isNotBlank() && (i.tapTo == "oneoff" || i.tapTo == "routine"),
            )
        }
    }
    local.forEach { a ->
        val at = java.time.Instant.ofEpochMilli(a.at).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
        if (!at.isAfter(now.minusMinutes(1)) || at.isAfter(end)) return@forEach
        if (a.kind == "timer" && !at.isAfter(now)) return@forEach
        val timer = a.kind == "timer"
        rows += ComingRow(
            a.id, if (timer) "cd:clock" else "cd:clock-alert", a.title, hhmm(at), if (timer) Tone.Purple else Tone.Green, at, if (timer) "timer" else "alarm",
            if (timer) at else null, a.duration, "this phone", local = true, mayAct = true,
        )
    }
    return rows.sortedBy { it.at }
}

/** The text for the end of a timer's row: what is left, "8:00" or "1:05:00". */
fun timeLeft(endsAt: LocalDateTime, now: LocalDateTime): String {
    val s = java.time.Duration.between(now, endsAt).seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = s % 3600 / 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s % 60) else "%d:%02d".format(m, s % 60)
}

/** What the card shows of [rows]: three at most; with more, two and a "+N more" pill. Pure, so it is tested. */
fun comingShown(rows: List<ComingRow>): Pair<List<ComingRow>, Int> = if (rows.size > 3) rows.take(2) to rows.size - 2 else rows to 0

/** Cancels a row: this phone's own is cancelled here, the house's through the house, a Clive action by removing its routine. */
private fun cancelRow(context: android.content.Context, api: HaApi?, scope: kotlinx.coroutines.CoroutineScope, row: ComingRow, done: () -> Unit) {
    // The row goes at once (the card is told below); the house's own list catches up when it answers.
    when {
        row.local -> { ClockRinger.cancelId(context, row.key); done() }
        row.kind == "act" -> scope.launch { api?.ask("church_drive/routines/delete", JSONObject().put("routine_id", row.tapId)); done() }
        else -> scope.launch { api?.ask("church_drive/clock/cancel", JSONObject().put("id", row.key)); done() }
    }
}

/** The change buttons under a tapped row, as pills: a timer gets a minute more, an alarm a new time, and each can be cancelled. */
@Composable
private fun RowActions(row: ComingRow, colors: ToneColors, onGone: (String) -> Unit, done: () -> Unit) {
    val context = LocalContext.current
    val api = LocalHaApi.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (row.local && row.kind == "timer") ActionPill("Add a minute", colors.accent, Modifier.weight(1f)) { ClockRinger.addMinute(context, row.key); done() }
        if (row.local && row.kind == "alarm") ActionPill("Change time", colors.accent, Modifier.weight(1f)) {
            val at = row.at
            android.app.TimePickerDialog(context, { _, h, m -> ClockRinger.retime(context, row.key, h, m); done() }, at.hour, at.minute, true).show()
        }
        ActionPill(
            when (row.kind) { "timer" -> "Cancel timer"; "alarm" -> "Cancel alarm"; else -> if (row.tapTo == "routine") "Remove" else "Cancel" },
            colors.accent, Modifier.weight(1f),
        ) { onGone(row.key); cancelRow(context, api, scope, row, done) }
    }
}

@Composable
private fun ActionPill(text: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 48.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)).clickable(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = accent, maxLines = 1)
    }
}

/** The Coming up card on Home: always there, above Security. [onOpenList] opens Timers and alarms. */
@Composable
fun ComingUpCard(isAdmin: Boolean, onOpenList: () -> Unit) {
    val context = LocalContext.current
    val items by rememberUpcomingItems(2)
    val version = ClockRinger.version
    var changed by remember { mutableIntStateOf(0) }
    val tick by produceState(LocalDateTime.now()) { while (true) { delay(1_000); value = LocalDateTime.now() } }
    var gone by remember { mutableStateOf(setOf<String>()) }
    val rows = remember(items, version, changed, tick.minute, tick.hour, gone) { comingRows(items.orEmpty(), ClockRinger.local(context), tick, isAdmin).filter { it.key !in gone } }.filter { r -> r.endsAt?.isAfter(tick) ?: true }
    var picked by remember { mutableStateOf<String?>(null) }
    val (shown, more) = comingShown(rows)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CliveSectionHeaderRow("Coming up", "Set by Clive") { AssistantLogo(CliveThree.ink, 22.dp) }
        CliveCard { ink ->
            if (rows.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(ink.copy(alpha = 0.09f)).padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AssistantLogo(ink.copy(alpha = 0.8f), 22.dp)
                    Text("Nothing set", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.8f))
                }
            }
            shown.forEachIndexed { n, row ->
                ComingPill(row, solid = false, now = tick, onClick = if (row.mayAct) ({ picked = if (picked == row.key) null else row.key }) else null)
                if (picked == row.key && row.mayAct) RowActions(row, toneColors(row.tone), { gone = gone + it }) { picked = null; changed++ }
            }
            if (more > 0) MorePill("+$more more", ink, onOpenList)
        }
    }
}

/** The "+N more" pill: the same single height as the rest, with the three-dots icon. */
@Composable
private fun MorePill(text: String, accent: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)).clickable(onClickLabel = "Open Timers and alarms", onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HaIcon("cd:more", CdVectors.Info, accent, 24.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = accent, modifier = Modifier.weight(1f))
        Text("All", style = MaterialTheme.typography.titleSmall, color = accent)
    }
}

/** The Timers and alarms list ("+N more"): everything this person may see, each with where it is set, and cancelling. Not the Upcoming page. */
@Composable
fun ClockListPage(isAdmin: Boolean) {
    val context = LocalContext.current
    val items by rememberUpcomingItems(2)
    val version = ClockRinger.version
    var changed by remember { mutableIntStateOf(0) }
    val tick by produceState(LocalDateTime.now()) { while (true) { delay(1_000); value = LocalDateTime.now() } }
    var gone by remember { mutableStateOf(setOf<String>()) }
    val rows = remember(items, version, changed, tick.minute, tick.hour, gone) { comingRows(items.orEmpty(), ClockRinger.local(context), tick, isAdmin, everything = true).filter { it.key !in gone } }.filter { r -> r.endsAt?.isAfter(tick) ?: true }
    var picked by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (rows.isEmpty()) "Nothing set." else (if (isAdmin) "Everyone's, " else "Yours and the Clive devices', ") + "next 24 hours",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        rows.forEach { row ->
            ComingPill(row, solid = false, now = tick, setOn = true, onClick = if (row.mayAct) ({ picked = if (picked == row.key) null else row.key }) else null)
            if (picked == row.key && row.mayAct) RowActions(row, toneColors(row.tone), { gone = gone + it }) { picked = null; changed++ }
        }
    }
}

@Composable
fun ComingPill(row: ComingRow, solid: Boolean, now: LocalDateTime, setOn: Boolean = false, onClick: (() -> Unit)? = null) {
    val colors = toneColors(row.tone)
    val ground = if (solid) colors.accent else colors.accent.copy(alpha = 0.22f)
    val ink = if (solid) colors.onAccent else colors.onContainer
    // Each pill is in its own colour (a Clive action blue, a timer purple, an alarm green): the icon and the time take it, the words stay plain.
    val mark = if (solid) ink else colors.accent
    val ends = row.endsAt
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(ground).let { if (onClick != null) it.clickable(onClick = onClick) else it }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HaIcon(row.icon, CdVectors.Info, mark, 24.dp)
            Column(Modifier.weight(1f)) {
                Text(row.title, style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (setOn && row.where.isNotBlank()) Text("Set on ${row.where}", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f), maxLines = 1)
            }
            Text(if (ends != null) timeLeft(ends, now) + " left" else row.time, color = mark, maxLines = 1, style = MaterialTheme.typography.titleSmall)
        }
        if (ends != null && row.durationSec > 0) {
            val left = java.time.Duration.between(now, ends).seconds.coerceAtLeast(0)
            LevelBar((left.toFloat() / row.durationSec).coerceIn(0f, 1f), ink, ink, Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp).padding(bottom = 3.dp).fillMaxWidth(), 3.dp)
        }
    }
}

/** Keeps this phone's own timers and alarms and the house's list in line while the app is open (the background connection does it when the app is closed). */
@Composable
fun ClockSync() {
    val api = LocalHaApi.current
    val context = LocalContext.current.applicationContext
    var changed by remember { mutableIntStateOf(0) }
    LaunchedEffect(api, changed) {
        val link = api ?: return@LaunchedEffect
        val zone = runCatching { java.time.ZoneId.of(HomeTime.zoneId ?: "") }.getOrDefault(java.time.ZoneId.systemDefault())
        ClockRinger.sync(context, ClockRinger.House { type, body, done -> link.request(type, body, done) }, zone)
    }
    DisposableEffect(api) {
        val sub = api?.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_clock_changed")) { changed++ } ?: -1
        onDispose { if (sub >= 0) api?.close(sub) }
    }
}
