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
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

// Coming up (Home): the next day of what Clive has set (his blind and light actions and routines) and this phone's own timers and alarms, soonest first.
// It is the short window onto the Upcoming page: "See everything coming up" opens that page. Nothing shows when nothing is set.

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

/** One line of the card. [endsAt] is set for a timer (the moment it ends) and [durationSec] is how long it was, for the bar. */
data class ComingRow(
    val key: String, val icon: String, val title: String, val time: String, val tone: Tone, val at: LocalDateTime,
    val big: Boolean = false, val endsAt: LocalDateTime? = null, val durationSec: Int = 0, val where: String = "",
)

private fun hhmm(at: LocalDateTime) = "%02d:%02d".format(at.hour, at.minute)

/**
 * The rows for the card: Clive's actions and routines (and the house's own timers), plus this phone's timers and alarms, from the house's list and from
 * what the phone itself has set (which counts even before the house has heard of it, and with no house at all). Only the next 24 hours.
 */
fun comingRows(items: List<UpcomingItem>, local: List<ClockRinger.Armed>, now: LocalDateTime): List<ComingRow> {
    val end = now.plusHours(24)
    val rows = mutableListOf<ComingRow>()
    val localIds = local.map { it.id }.toSet()
    items.forEach { i ->
        val at = runCatching { LocalDateTime.parse(i.at) }.getOrNull() ?: return@forEach
        if (!at.isAfter(now.minusMinutes(1)) || at.isAfter(end)) return@forEach
        val clock = i.kind == "timer" || i.kind == "wake"
        when {
            i.clockId in localIds -> Unit // shown from the phone's own copy
            clock && i.clockId.isNotBlank() && !i.mine -> Unit // someone else's, or a satellite's: only in the full list
            clock -> rows += ComingRow(
                i.clockId.ifBlank { i.title + i.at }, upcomingIcon(i.kind), i.title, hhmm(at), upcomingTone(i.kind), at, big = true,
                endsAt = i.ends.takeIf { it.isNotBlank() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }, durationSec = i.durationSec, where = i.where,
            )
            i.src == "clive" -> rows += ComingRow(i.title + i.at, upcomingIcon(i.kind), i.title, hhmm(at), upcomingTone(i.kind), at)
        }
    }
    local.forEach { a ->
        val at = java.time.Instant.ofEpochMilli(a.at).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
        if (!at.isAfter(now.minusMinutes(1)) || at.isAfter(end)) return@forEach
        val timer = a.kind == "timer"
        rows += ComingRow(
            a.id, if (timer) "cd:clock" else "cd:clock-alert", a.title, hhmm(at), if (timer) Tone.Purple else Tone.Green, at, big = true,
            endsAt = if (timer) at else null, durationSec = a.duration, where = "This phone",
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

/** The Coming up card on Home. [onOpenAll] opens the Upcoming page. */
@Composable
fun ComingUpCard(onOpenAll: () -> Unit) {
    val context = LocalContext.current
    val items by rememberUpcomingItems(2)
    val version = ClockRinger.version
    val tick by produceState(LocalDateTime.now()) { while (true) { delay(1_000); value = LocalDateTime.now() } }
    val rows = remember(items, version, tick.minute, tick.hour) { comingRows(items.orEmpty(), ClockRinger.local(context), tick) }
    if (rows.isEmpty()) return
    val clive = toneColors(Tone.Gregg)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeaderRow("Coming up", "Set by Clive", clive.accent) { AssistantLogo(clive.accent, 22.dp) }
        ToneCard(Tone.Gregg) { _, _ ->
            val next = rows.firstOrNull { !it.big }
            rows.take(5).forEach { ComingPill(it, solid = it === next, now = tick) }
            Text(
                "See everything coming up", color = clive.accent, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable(onClickLabel = "Open Upcoming", onClick = onOpenAll).padding(vertical = 10.dp),
            )
        }
    }
}

@Composable
fun ComingPill(row: ComingRow, solid: Boolean, now: LocalDateTime, setOn: Boolean = false, onCancel: (() -> Unit)? = null) {
    val colors = toneColors(row.tone)
    val ground = if (solid) colors.accent else colors.accent.copy(alpha = 0.18f)
    val ink = if (solid) colors.onAccent else colors.onContainer
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (row.big) 72.dp else 52.dp).clip(CircleShape).background(ground).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HaIcon(row.icon, CdVectors.Info, ink, if (row.big) 28.dp else 24.dp)
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (row.big && row.where.isNotBlank()) Text(if (setOn) "Set on ${row.where}" else row.where, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f), maxLines = 1)
            val ends = row.endsAt
            if (ends != null && row.durationSec > 0) {
                val left = java.time.Duration.between(now, ends).seconds.coerceAtLeast(0)
                LevelBar((left.toFloat() / row.durationSec).coerceIn(0f, 1f), ink, ink, Modifier.padding(top = 6.dp).fillMaxWidth(), 4.dp)
            }
        }
        val text = row.endsAt?.let { timeLeft(it, now) } ?: row.time
        if (onCancel != null) Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Cancel ${row.title}", onClick = onCancel).padding(4.dp)) { HaIcon("cd:close", CdVectors.Info, ink.copy(alpha = 0.8f), 20.dp) }
        Text(
            text, color = ink, maxLines = 1,
            style = if (row.big) MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.titleSmall,
        )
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
