package com.churchdrive.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.churchdrive.app.house.ClockRinger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * The timing of the timer and alarm card's icon: Clive's logo turns into a clock over [MORPH_MS] (the real morph engine, baked into `clock-morph.json`
 * by `tools/bake-clock-morph.mjs`), and for an alarm the "!" badge then pops in over [BADGE_MS] while the clock settles back to make room for it.
 * [progress] is 0 to 1 over the whole thing.
 */
object ClockMotion {
    const val MORPH_MS = 1100
    const val BADGE_MS = 380
    fun totalMs(alarm: Boolean) = MORPH_MS + if (alarm) BADGE_MS else 0
    /** How far through the logo-to-clock morph (0 to 1). */
    fun morph(progress: Float, alarm: Boolean) = (progress * totalMs(alarm) / MORPH_MS).coerceIn(0f, 1f)
    /** How far through the badge's pop-in (0 to 1; 0 for a timer). */
    fun badge(progress: Float, alarm: Boolean) = if (!alarm) 0f else ((progress * totalMs(alarm) - MORPH_MS) / BADGE_MS).coerceIn(0f, 1f)
    /** The badge's size as it pops in: 0, overshoots a little, then 1. */
    fun pop(x: Float): Float { val c1 = 1.7f; val c3 = c1 + 1f; val t = x - 1f; return 1f + c3 * t * t * t + c1 * t * t }
    /** The clock's settle: slow, fast, slow. */
    fun ease(b: Float) = if (b < 0.5f) 2f * b * b else 1f - Math.pow((-2.0 * b + 2.0), 2.0).toFloat() / 2f
    /** The clock gives the badge room by shrinking to this much of its size... */
    const val SETTLE_SCALE = 0.813f
    /** ...towards this point (of 200), where the clock icon with its badge keeps its centre. */
    const val SETTLE_CENTRE = 86f
    /** How wide the clear ring round the badge is, on top of the badge itself (in the 200-unit grid). */
    const val GAP_RADIUS = 50f
    /** The badge's centre in the 200-unit grid. */
    const val BADGE_CENTRE = 133f
}

/** The baked morph frames, read from the app's assets the first time a timer or alarm card is shown (before it appears, so it never waits). */
object ClockMorph {
    @Volatile var frames: List<Path>? = null
        private set
    @Volatile var badge: Path? = null
        private set

    private fun path(d: String) = PathParser().parsePathString(d).toPath().apply { fillType = PathFillType.EvenOdd }

    suspend fun load(context: Context) {
        if (frames != null && badge != null) return
        withContext(Dispatchers.IO) {
            val json = JSONObject(context.assets.open("clock-morph.json").bufferedReader().use { it.readText() })
            val list = json.getJSONArray("frames")
            val parsed = (0 until list.length()).map { i ->
                val parts = list.getJSONArray(i)
                path((0 until parts.length()).joinToString(" ") { parts.getJSONObject(it).getString("d") })
            }
            // The badge of the real alarm-clock icon: its disc and the "!" (everything after the hand and the ring).
            val subs = subpaths(CdIcons.icons["clock-alert"]?.firstOrNull()?.d.orEmpty())
            badge = subs.drop(2).takeIf { it.isNotEmpty() }?.joinToString(" ")?.let { path(it) }
            frames = parsed
        }
    }

    /** The separate shapes of a path of straight lines ("M... L... Z M... Z"). */
    fun subpaths(d: String): List<String> = Regex("M[^M]*").findAll(d).map { it.value.trim() }.toList()
}

/** Building and reading the timer and alarm card's fields (kind "clock"); pure, so it is tested without a phone. */
object ClockCards {
    const val KIND = "clock"

    fun isAlarm(card: AssistantCard) = card.fields.optString("mode") == "alarm"

    /** "Weekdays", "Weekends", "Every day" or "Mon, Wed"; empty for one that rings once. */
    fun repeatWord(days: List<Int>): String = when (days.sorted()) {
        emptyList<Int>() -> ""
        (0..6).toList() -> "Every day"
        listOf(0, 1, 2, 3, 4) -> "Weekdays"
        listOf(5, 6) -> "Weekends"
        else -> days.sorted().joinToString(", ") { java.time.DayOfWeek.of(it + 1).getDisplayName(TextStyle.SHORT, Locale.UK) }
    }

    /** "today", "tomorrow" or the day's name. */
    fun dayWord(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "today"
        today.plusDays(1) -> "tomorrow"
        else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)
    }

    private fun clockText(at: Long, zone: ZoneId): String = Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }

    private fun fieldsOf(a: ClockRinger.Armed, now: Long, zone: ZoneId): JSONObject {
        val ring = Instant.ofEpochMilli(a.at).atZone(zone)
        return JSONObject().put("mode", a.kind).put("id", a.id).put("title", a.title).put("at", a.at).put("duration", a.duration)
            .put("clock", clockText(a.at, zone)).put("repeat", repeatWord(a.days)).put("where", "This phone")
            .put("day", dayWord(ring.toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate()))
    }

    /** The card for one timer or alarm: a live countdown, or the alarm time. */
    fun single(a: ClockRinger.Armed, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()) = AssistantCard(KIND, fieldsOf(a, now, zone))

    /** The card for several: a row each, soonest first. */
    fun list(items: List<ClockRinger.Armed>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): AssistantCard {
        val rows = JSONArray()
        items.sortedBy { it.at }.forEach { rows.put(fieldsOf(it, now, zone)) }
        return AssistantCard(KIND, JSONObject().put("mode", "list").put("rows", rows))
    }

    /** What a timer has left as a clock: "8:00", "0:05", "1:05:00". Never below zero. */
    fun left(ms: Long): String {
        val total = (Math.max(0L, ms) + 999) / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** The line under a timer or alarm: "Rings 17:42 · This phone" (or "Rang ..." once it has), with "Weekdays ·" in front of a repeating alarm. */
    fun detail(f: JSONObject, done: Boolean): String {
        val alarm = f.optString("mode") == "alarm"
        val verb = if (done) "Rang" else "Rings"
        val when_ = if (alarm && !done) "$verb ${f.optString("day")}" else "$verb ${f.optString("clock")}"
        return listOf(f.optString("repeat").takeIf { alarm && it.isNotBlank() }, when_, f.optString("where")).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
    }

    /** Where a card's timer or alarm has got to: still going, gone off, or cancelled (it is no longer on this phone before its time). */
    enum class Phase { Running, Done, Cancelled }

    /**
     * [live] is the same item as this phone has it now (null when it is gone). A timer follows it (a minute added moves its end); an alarm that has gone off is
     * Done even though a repeating one is already set for its next time. Returns the phase and when it rings.
     */
    fun phase(mode: String, cardAt: Long, live: ClockRinger.Armed?, now: Long): Pair<Phase, Long> {
        val at = if (mode == "alarm") cardAt else (live?.at ?: cardAt)
        return when {
            now >= at -> Phase.Done to at
            live == null -> Phase.Cancelled to at
            else -> Phase.Running to at
        }
    }

    /** What the card says it is once it has gone off: "Timer finished", "Weekday alarm rang". */
    fun doneTitle(f: JSONObject): String = if (f.optString("mode") == "alarm") "${f.optString("title")} rang" else "${f.optString("title")} finished"

    /** "Pasta timer cancelled"; its line under says when it was due: "Was due 17:42 · This phone". */
    fun cancelledTitle(f: JSONObject): String = "${f.optString("title")} cancelled"
    fun cancelledDetail(f: JSONObject): String = listOf("Was due ${f.optString("clock")}", f.optString("where")).filter { it.isNotBlank() }.joinToString(" · ")
}

/** The time now, redrawn as it passes: every second while a timer is counting down, every half minute for an alarm, and stopping once [until] has gone by. */
@Composable
private fun rememberClockNow(until: Long, everySecond: Boolean): Long {
    val now by produceState(System.currentTimeMillis(), until, everySecond) {
        while (true) {
            value = System.currentTimeMillis()
            if (value >= until) break
            val step = if (everySecond) 1000L - value % 1000L else 30_000L
            delay(Math.min(step, until - value).coerceAtLeast(150L))
        }
    }
    return now
}

/** The icon at the top of the card: Clive's logo turning into the clock (and the alarm's badge popping in), then the clock itself. [progress] is 0 to 1 through [ClockMotion.totalMs]. */
@Composable
fun ClockCardIcon(card: AssistantCard, tint: Color, size: Dp, progress: Float) {
    val alarm = ClockCards.isAlarm(card)
    if (progress >= 1f || ClockMorph.frames == null) {
        HaIcon(if (alarm) "cd:clock-alert" else "cd:clock", CdVectors.Info, tint, size)
        return
    }
    val frames = ClockMorph.frames ?: return
    val badge = ClockMorph.badge
    val u = ClockMotion.morph(progress, alarm)
    val b = ClockMotion.badge(progress, alarm)
    val frame = frames[Math.round(u * (frames.size - 1))]
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension / 200f
        scale(s, s, pivot = Offset.Zero) {
            if (b <= 0f || badge == null) {
                drawPath(frame, tint)
            } else {
                val e = ClockMotion.ease(b)
                val sc = 1f - (1f - ClockMotion.SETTLE_SCALE) * e
                val tx = 100f + (ClockMotion.SETTLE_CENTRE - 100f) * e
                val k = ClockMotion.pop(b).coerceAtLeast(0f)
                // The clock has a round hole cut where the badge is, from the first frame of the pop, so the badge never overlaps it.
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(-50f, -50f, 250f, 250f), Paint())
                    withTransform({ translate(tx, tx); scale(sc, sc, pivot = Offset.Zero); translate(-100f, -100f) }) { drawPath(frame, tint) }
                    drawCircle(Color.Black, radius = k * ClockMotion.GAP_RADIUS, center = Offset(ClockMotion.BADGE_CENTRE, ClockMotion.BADGE_CENTRE), blendMode = BlendMode.Clear)
                    canvas.restore()
                }
                withTransform({ translate(ClockMotion.BADGE_CENTRE, ClockMotion.BADGE_CENTRE); scale(k, k, pivot = Offset.Zero); translate(-ClockMotion.BADGE_CENTRE, -ClockMotion.BADGE_CENTRE) }) { drawPath(badge, tint) }
            }
        }
    }
}

private val TIMER_TONE = Tone.Purple
private val ALARM_TONE = Tone.Green

/** The figures of a timer or alarm card (a single one, or a list), under the icon. */
@Composable
fun ClockCardBody(card: AssistantCard, ink: Color, soft: Color) {
    val f = card.fields
    if (f.optString("mode") == "list") ClockListBody(f, ink, soft) else ClockSingleBody(f, ink, soft)
}

@Composable
private fun ClockSingleBody(f: JSONObject, ink: Color, soft: Color) {
    val timer = f.optString("mode") != "alarm"
    // What this phone has now: cancelling it from Home, the Coming up list or by asking changes this card, and a minute added to a timer moves its end.
    val context = androidx.compose.ui.platform.LocalContext.current
    val version = ClockRinger.version
    val id = f.optString("id")
    val live = androidx.compose.runtime.remember(version, id) { ClockRinger.local(context).firstOrNull { it.id == id } }
    val cardAt = f.optLong("at")
    val until = if (timer) (live?.at ?: cardAt) else cardAt
    val now = rememberClockNow(until, everySecond = timer)
    val (phase, at) = ClockCards.phase(f.optString("mode"), cardAt, live, now)
    val done = phase == ClockCards.Phase.Done
    val cancelled = phase == ClockCards.Phase.Cancelled
    val duration = if (timer && live != null) live.duration else f.optInt("duration")
    val tone = toneColors(if (timer) TIMER_TONE else ALARM_TONE)
    Text(
        when { cancelled -> "Cancelled"; done -> "Done"; timer -> ClockCards.left(at - now); else -> f.optString("clock") },
        style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = ink, textAlign = TextAlign.Center,
    )
    if (timer && phase == ClockCards.Phase.Running && duration > 0) {
        val p = ((at - now).toFloat() / (duration * 1000f)).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth(p).height(4.dp).clip(CircleShape).background(tone.accent))
        }
    }
    Text(when { cancelled -> ClockCards.cancelledTitle(f); done -> ClockCards.doneTitle(f); else -> f.optString("title") }, style = MaterialTheme.typography.titleMedium, color = ink, textAlign = TextAlign.Center)
    Text(if (cancelled) ClockCards.cancelledDetail(f) else ClockCards.detail(f, done), style = MaterialTheme.typography.bodySmall, color = soft, textAlign = TextAlign.Center)
}

@Composable
private fun ClockListBody(f: JSONObject, ink: Color, soft: Color) {
    val rows = f.optJSONArray("rows") ?: return
    val items = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
    val shown = items.take(6)
    val context = androidx.compose.ui.platform.LocalContext.current
    val version = ClockRinger.version
    val liveById = androidx.compose.runtime.remember(version) { ClockRinger.local(context).associateBy { it.id } }
    // One tick for every timer in the list; it stops when the last has gone.
    val now = rememberClockNow(items.filter { it.optString("mode") == "timer" }.maxOfOrNull { liveById[it.optString("id")]?.at ?: it.optLong("at") } ?: 0L, everySecond = true)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        for (r in shown) {
            val timer = r.optString("mode") == "timer"
            val tone = toneColors(if (timer) TIMER_TONE else ALARM_TONE)
            val (phase, at) = ClockCards.phase(r.optString("mode"), r.optLong("at"), liveById[r.optString("id")], now)
            val done = timer && phase == ClockCards.Phase.Done
            val cancelled = phase == ClockCards.Phase.Cancelled
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(tone.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    HaIcon(if (timer) "cd:clock" else "cd:clock-alert", CdVectors.Info, tone.accent, 22.dp)
                }
                Column(Modifier.weight(1f)) {
                    Text(r.optString("title"), style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(r.optString("repeat").takeIf { !timer && it.isNotBlank() }, r.optString("where")).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    when { cancelled -> "Cancelled"; timer -> if (done) "Done" else ClockCards.left(at - now); phase == ClockCards.Phase.Done -> "Done"; else -> r.optString("clock") },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink, maxLines = 1,
                )
            }
        }
        if (items.size > shown.size) Text("+${items.size - shown.size} more", style = MaterialTheme.typography.bodySmall, color = soft, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}
