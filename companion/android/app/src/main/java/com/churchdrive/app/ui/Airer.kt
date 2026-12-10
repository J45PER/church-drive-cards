package com.churchdrive.app.ui

import com.churchdrive.uikit.BarSlider
import com.churchdrive.uikit.PresenceBar

import android.os.SystemClock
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * The heated airer (a heated airer on a smart plug): two cards on the Cleaning page, the control (how long, Start or Stop, the daily start and the
 * cheap-rate link) and the plug with its safety, and the pop-ups (the evening question, the normal-rate question and a protection trip). The rules
 * are in the house (heated_airer.py); this only shows them and asks. The cards take the state's colour: the cooling blue when off, the heating
 * orange while it heats and a calm indigo while it cools down; the ring round the icon is the timer.
 */
data class AirerRun(val remaining: Int, val minutes: Int, val by: String, val why: String, val fraction: Float)
data class AirerCool(val left: Int, val fraction: Float)
data class AirerNext(val day: String, val time: String, val minutes: Int, val answered: Int?, val skipped: Boolean)
data class AirerAsk(val time: String, val minutes: List<Int>)
data class AirerCheap(val known: Boolean, val on: Boolean?, val start: String?, val end: String?, val ratePence: Double?)
data class AirerTrip(val kind: String, val title: String, val text: String)
data class AirerStatus(
    val available: Boolean, val plug: Boolean, val state: String, val minutes: Int, val daily: Boolean, val time: String, val ask: String, val cheapLink: Boolean,
    val limit: Int, val notHeating: Boolean, val dropout: Boolean, val run: AirerRun?, val cool: AirerCool?, val next: AirerNext?, val pending: AirerAsk?,
    val cheap: AirerCheap, val watts: Double?, val amps: Double?, val volts: Double?, val kwh: Double?, val trip: AirerTrip?,
)

const val AIRER_LIMIT_MIN = 500
const val AIRER_LIMIT_MAX = 2500
const val AIRER_LIMIT_STEP = 100

private fun JSONObject.dbl(k: String): Double? = if (isNull(k) || !has(k)) null else optDouble(k).takeIf { !it.isNaN() }

/** The house's answer to `church_drive/airer`, or null if it didn't answer. */
fun parseAirer(result: Any?): AirerStatus? {
    val o = result as? JSONObject ?: return null
    val s = o.optJSONObject("settings") ?: return null
    val run = o.optJSONObject("run")?.let { AirerRun(it.optInt("remaining"), it.optInt("minutes"), it.optString("by"), it.optString("why"), it.optDouble("fraction", 0.0).toFloat()) }
    val cool = o.optJSONObject("cooldown")?.let { AirerCool(it.optInt("left"), it.optDouble("fraction", 0.0).toFloat()) }
    val next = o.optJSONObject("next")?.let { AirerNext(it.optString("day"), it.optString("time"), it.optInt("minutes"), if (it.isNull("answered")) null else it.optInt("answered"), it.optBoolean("skipped")) }
    val ask = o.optJSONObject("ask")?.let { a -> AirerAsk(a.optString("time"), a.optJSONArray("minutes")?.let { arr -> (0 until arr.length()).map { arr.optInt(it) } } ?: listOf(60, 120, 180)) }
    val c = o.optJSONObject("cheap")
    val cheap = AirerCheap(c?.optBoolean("known") == true, if (c == null || c.isNull("on")) null else c.optBoolean("on"), c?.optString("start")?.takeIf { it.isNotBlank() && it != "null" }, c?.optString("end")?.takeIf { it.isNotBlank() && it != "null" }, c?.dbl("rate_p"))
    val p = o.optJSONObject("power")
    val trip = o.optJSONObject("trip")?.let { AirerTrip(it.optString("kind"), it.optString("title"), it.optString("text")) }
    return AirerStatus(
        o.optBoolean("available"), o.optBoolean("plug"), o.optString("state", "off"), s.optInt("minutes", 120), s.optBoolean("daily"), s.optString("time", "00:30"), s.optString("ask", "21:00"),
        s.optBoolean("cheap", true), s.optInt("limit", 1500), s.optBoolean("not_heating", true), s.optBoolean("dropout", true), run, cool, next, ask, cheap,
        p?.dbl("w"), p?.dbl("a"), p?.dbl("v"), p?.dbl("kwh"), trip,
    )
}

/** What a manual start needs to ask first: it is the normal rate. */
data class AirerRateAsk(val minutes: Int, val ratePence: Double?, val cheapAt: String?)

object AirerWords {
    fun hours(minutes: Int) = if (minutes % 60 == 0) "${minutes / 60} h" else "$minutes min"
    fun left(seconds: Int): String {
        val m = (seconds + 59) / 60
        return when {
            seconds < 60 -> "$seconds s"
            m >= 60 && m % 60 != 0 -> "${m / 60} h ${m % 60} min"
            m >= 60 -> "${m / 60} h"
            else -> "$m min"
        }
    }
    fun pence(p: Double?) = p?.let { if (it == Math.floor(it)) "${it.toInt()}p" else "%.2fp".format(it) } ?: "the normal rate"
    fun clock(iso: String?): String? = iso?.let { Regex("T(\\d\\d:\\d\\d)").find(it)?.groupValues?.get(1) }
}

/** The state's tone: blue off, orange heating, indigo cooling down. */
fun airerTone(state: String): Tone = when (state) { "on" -> Tone.Heating; "cooling" -> Tone.Night; else -> Tone.Cooling }

class AirerController(
    val status: AirerStatus?, val rateAsk: AirerRateAsk?, val elapsedSeconds: () -> Int,
    val start: () -> Unit, val stop: () -> Unit, val duration: (Int) -> Unit, val set: (JSONObject) -> Unit, val answer: (Int) -> Unit,
    val dismissTrip: () -> Unit, val resetCooldown: () -> Unit, val startAnyway: () -> Unit, val waitCheap: () -> Unit, val cancelRate: () -> Unit,
)

/** The airer's state from the house, kept up to date (an event, and every ten seconds while the app is on screen), with the actions on it. */
@Composable
fun rememberAirer(api: HaApi?): AirerController {
    var status by remember { mutableStateOf<AirerStatus?>(null) }
    var rateAsk by remember { mutableStateOf<AirerRateAsk?>(null) }
    var changed by remember { mutableIntStateOf(0) }
    var receivedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var tick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, changed, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                parseAirer(api?.ask("church_drive/airer", JSONObject()))?.let { status = it; receivedAt = SystemClock.elapsedRealtime() }
                delay(10_000)
            }
        }
    }
    DisposableEffect(api) {
        val sub = api?.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_airer_changed")) { changed++ } ?: -1
        onDispose { if (sub >= 0) api?.close(sub) }
    }
    // The countdowns tick every second between answers from the house.
    LaunchedEffect(status?.run != null, status?.cool != null) { while (status?.run != null || status?.cool != null) { delay(1000); tick++ } }
    fun call(type: String, body: JSONObject = JSONObject(), done: (Any?) -> Unit = {}) {
        scope.launch { val r = api?.ask(type, body); done(r); changed++ }
    }
    fun startWith(minutes: Int, normalOk: Boolean, wait: Boolean) = call("church_drive/airer/start", JSONObject().put("minutes", minutes).put("normal_ok", normalOk).put("wait_cheap", wait)) { r ->
        val o = r as? JSONObject
        if (o != null && !o.optBoolean("ok") && o.optString("reason") == "normal_rate") rateAsk = AirerRateAsk(o.optInt("minutes", minutes), o.dbl("rate_p"), if (o.isNull("cheap_at")) null else o.optString("cheap_at"))
        else rateAsk = null
    }
    return AirerController(
        status = status, rateAsk = rateAsk,
        elapsedSeconds = { tick.let { ((SystemClock.elapsedRealtime() - receivedAt) / 1000).toInt() } },
        start = { startWith(status?.minutes ?: 120, false, false) },
        stop = { call("church_drive/airer/stop") },
        duration = { m -> call("church_drive/airer/duration", JSONObject().put("minutes", m)) },
        set = { body -> call("church_drive/airer/set", body) },
        answer = { m -> call("church_drive/airer/answer", JSONObject().put("minutes", m)) },
        dismissTrip = { call("church_drive/airer/dismiss") },
        resetCooldown = { call("church_drive/airer/reset_cooldown") },
        startAnyway = { val m = rateAsk?.minutes ?: (status?.minutes ?: 120); rateAsk = null; startWith(m, true, false) },
        waitCheap = { val m = rateAsk?.minutes ?: (status?.minutes ?: 120); rateAsk = null; startWith(m, false, true) },
        cancelRate = { rateAsk = null },
    )
}

/**
 * The airer's icon: a flat-topped pop-up wardrobe cut out of a disc, with heat waves, inside a ring. The ring is the timer: faint when idle,
 * and while it runs (or cools down) a bright arc shows how much of that time is left.
 */
@Composable
fun AirerIcon(fraction: Float, colour: Color, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 11f / 200f
            val inset = this.size.minDimension * (100f - 84.5f) / 200f
            val arc = Size(this.size.minDimension - 2 * inset, this.size.minDimension - 2 * inset)
            drawArc(colour.copy(alpha = 0.25f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            if (fraction > 0f) drawArc(colour, -90f, 360f * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Butt))
        }
        HaIcon("cd:airer", CdVectors.Info, colour, size)
    }
}

@Composable
private fun AirerStatus.tone() = toneColors(airerTone(state))

private fun AirerStatus.summary(ctl: AirerController): String {
    val gone = ctl.elapsedSeconds()
    return when {
        state == "on" && run != null -> AirerWords.left((run.remaining - gone).coerceAtLeast(0)) + " left"
        state == "cooling" && cool != null -> "Ready in " + AirerWords.left((cool.left - gone).coerceAtLeast(0))
        state == "unavailable" -> "Plug not answering"
        daily && next != null -> nextSummary()
        else -> "Off"
    }
}

/** Tonight's start as the card says it: waiting for the answer, confirmed (and for how long), skipped, or just when it will ask. */
private fun AirerStatus.nextSummary(): String {
    val n = next ?: return "Off"
    val day = n.day.replaceFirstChar { it.uppercase() }
    return when {
        n.answered == 0 || n.skipped -> "$day ${n.time} skipped"
        n.answered != null -> "$day ${n.time} · ${AirerWords.hours(n.answered)} confirmed"
        pending != null -> "$day ${n.time} · waiting for your answer"
        else -> "$day ${n.time} · ${AirerWords.hours(n.minutes)}"
    }
}

/** The bar under the tiles when it is idle: what will happen at the next start, in a sentence. */
private fun AirerStatus.nextBar(): String {
    val n = next ?: return "No start set"
    val cheapNote = if (cheapLink) ", cheap rate" else ""
    return when {
        n.answered == 0 -> "Skipped ${n.day} (${n.time})"
        n.skipped -> "Skipped ${n.day} (${n.time}): no answer to the question"
        n.answered != null -> "Will run ${n.day} at ${n.time} for ${AirerWords.hours(n.answered)}$cheapNote"
        pending != null -> "Waiting for your answer: ${n.day} at ${n.time}. No answer skips"
        else -> "${n.day.replaceFirstChar { it.uppercase() }} ${n.time}, ${AirerWords.hours(n.minutes)}$cheapNote. Asks at $ask"
    }
}

private fun AirerStatus.pillText() = when (state) { "on" -> "On"; "cooling" -> "Cooling"; "unavailable" -> "Offline"; else -> "Off" }

/** The Heated Airer section of the Cleaning page: the control card and the plug-and-safety card. */
@Composable
fun AirerSection() {
    val api = LocalHaApi.current
    val ctl = rememberAirer(api)
    val st = ctl.status ?: return
    if (!st.available) return
    val tone = st.tone()
    val gone = ctl.elapsedSeconds()
    val ringFraction = when {
        st.state == "on" && st.run != null -> {
            val total = if (st.run.fraction > 0f) st.run.remaining / st.run.fraction else st.run.remaining.toFloat().coerceAtLeast(1f)
            ((st.run.remaining - gone) / total).coerceIn(0f, 1f)
        }
        st.state == "cooling" && st.cool != null -> ((st.cool.left - gone) / 1800f).coerceIn(0f, 1f)
        else -> 0f
    }
    SectionPanel("Heated Airer", tone = airerTone(st.state), summary = st.pillText(), iconSlot = { AirerIcon(ringFraction, it.accent, 40.dp) }) {
        AirerControlCard(st, ctl, ringFraction)
        AirerPlugCard(st, ctl)
    }
    AirerRateDialog(ctl)
}

@Composable
private fun AirerHeader(icon: @Composable () -> Unit, title: String, sub: String, pill: String?, tone: ToneColors, folded: Boolean, onFold: () -> Unit) {
    val ink = tone.onContainer
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icon()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.85f), maxLines = 1)
        }
        if (pill != null) AccentPill(pill, tone.accent)
        Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = if (folded) "Open" else "Fold", onClick = onFold), contentAlignment = Alignment.Center) {
            Icon(if (folded) CdVectors.ChevronDown else CdVectors.ChevronUp, contentDescription = null, tint = ink.copy(alpha = 0.6f), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun AirerSwitch(label: String, sub: String?, checked: Boolean, enabled: Boolean, tone: ToneColors, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = tone.onContainer)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f))
        }
        AppSwitch(checked = checked, onCheckedChange = onChange, enabled = enabled, tone = tone)
    }
}

/** Lets it start again now: two taps (the first arms it for a few seconds), as the Parts reset does, because the rest period is a safety rule. */
@Composable
private fun AirerResetCooldown(ctl: AirerController, tone: ToneColors) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) { if (armed) { delay(4_000); armed = false } }
    TileRow(
        listOf(TileItem("cd:power-unavailable", if (armed) "Tap again to start it again now" else "Reset cool-down", armed) { if (armed) { armed = false; ctl.resetCooldown() } else armed = true }),
        tone, tone.onContainer, perRow = 1,
    )
}

@Composable
private fun AirerFixed(label: String, sub: String, tone: ToneColors) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = tone.onContainer)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f))
        }
        Text("Fixed", style = MaterialTheme.typography.labelMedium, color = tone.onContainer.copy(alpha = 0.8f), modifier = Modifier.clip(CircleShape).background(tone.onContainer.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

@Composable
private fun AirerControlCard(st: AirerStatus, ctl: AirerController, ringFraction: Float) {
    val tone = st.tone()
    val ink = tone.onContainer
    val admin = LocalIsAdmin.current
    val fold = rememberFold("airer|control", true)
    val gone = ctl.elapsedSeconds()
    val on = st.state == "on"
    val cooling = st.state == "cooling"
    EntityCard(tone.container, ink) {
        AirerHeader({ AirerIcon(ringFraction, tone.accent, 44.dp) }, "Heated Airer", st.summary(ctl), st.pillText(), tone, fold.value) { fold.value = !fold.value }
        // The key bits stay when it is folded: how long, and Start or Stop.
        val actionLabel = when { on -> "Stop"; cooling -> AirerWords.left(((st.cool?.left ?: 0) - gone).coerceAtLeast(0)); else -> "Start" }
        TileRow(
            listOf(60, 120, 180).map { m -> TileItem("cd:clock", AirerWords.hours(m), st.minutes == m) { ctl.duration(m) } } +
                TileItem(if (on) "cd:stop" else if (cooling) "cd:power-unavailable" else "cd:play", actionLabel, on) { if (on) ctl.stop() else if (!cooling) ctl.start() },
            tone, ink, perRow = 4,
        )
        val barText = when {
            on && st.run != null -> if (st.run.why == "cheap") "Stops when the cheap rate ends${AirerWords.clock(st.cheap.end)?.let { " ($it)" } ?: ""}" else "Runs for ${AirerWords.hours(st.run.minutes)}"
            cooling && st.cool != null -> "Can start again in ${AirerWords.left(((st.cool.left - gone)).coerceAtLeast(0))}"
            st.daily && st.next != null -> st.nextBar()
            else -> "No start set"
        }
        val barFraction = when { on -> ringFraction; cooling -> ringFraction; else -> 0f }
        PresenceBar(barFraction, barText, ink, Modifier.height(38.dp))
        if (!fold.value) {
            AirerSwitch("Daily start", "Asks you the evening before${if (cooling) ". If it falls in a cool-down it starts when that ends" else ""}", st.daily, admin, tone) { ctl.set(JSONObject().put("daily", it)) }
            // Tonight's answer, with the choice to change it until it starts (the question's own buttons, kept on the card).
            val nx = st.next
            if (st.daily && nx != null && admin) {
                Text("${nx.day.replaceFirstChar { it.uppercase() }} at ${nx.time}", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
                TileRow(
                    listOf(TileItem("cd:close", "Skip", nx.answered == 0 || nx.skipped) { ctl.answer(0) }) +
                        listOf(60, 120, 180).map { m -> TileItem("cd:clock", AirerWords.hours(m), nx.answered == m) { ctl.answer(m) } },
                    tone, ink, perRow = 4,
                )
            }
            if (st.daily) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { ScheduleTime("Starts", st.time, false, ink) { t -> if (t != null && admin) ctl.set(JSONObject().put("time", t)) } }
                Box(Modifier.weight(1f)) { ScheduleTime("Asks at", st.ask, false, ink) { t -> if (t != null && admin) ctl.set(JSONObject().put("ask", t)) } }
            }
            AirerSwitch("Stop when the cheap rate ends", st.cheap.let { c -> if (c.known) "Cheap rate until ${AirerWords.clock(c.end) ?: "later"}" else "The cheap rate isn't known" }, st.cheapLink, admin, tone) { ctl.set(JSONObject().put("cheap", it)) }
        }
    }
}

@Composable
private fun AirerPlugCard(st: AirerStatus, ctl: AirerController) {
    val tone = st.tone()
    val ink = tone.onContainer
    val admin = LocalIsAdmin.current
    val fold = rememberFold("airer|plug", true)
    val watts = st.watts
    val wattsText = watts?.let { "${it.roundToInt()} W" } ?: "No reading"
    EntityCard(tone.container, ink) {
        AirerHeader({ ToneIconName("cd:plug", CdVectors.Info, tone, 44) }, "Plug and safety", "$wattsText · protected", null, tone, fold.value) { fold.value = !fold.value }
        if (fold.value) {
            PresenceBar(((watts ?: 0.0) / st.limit).toFloat().coerceIn(0f, 1f), if (st.state == "on") "${wattsText} of the ${st.limit} W limit" else "$wattsText · plug is off", ink, Modifier.height(38.dp))
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "W" to watts?.let { "${it.roundToInt()}" }, "A" to st.amps?.let { "%.1f".format(it) }, "V" to st.volts?.let { "${it.roundToInt()}" }, "kWh" to st.kwh?.let { "%.1f".format(it) },
                ).forEach { (unit, v) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f)).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(v ?: "–", style = MaterialTheme.typography.titleMedium, color = ink)
                        Text(unit, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.75f))
                    }
                }
            }
            fun limitOf(f: Float) = ((f * AIRER_LIMIT_MAX / AIRER_LIMIT_STEP).roundToInt() * AIRER_LIMIT_STEP).coerceIn(AIRER_LIMIT_MIN, AIRER_LIMIT_MAX)
            BarSlider(
                label = "Overpower cut-off", value = "${st.limit} W", fraction = st.limit.toFloat() / AIRER_LIMIT_MAX,
                fill = Brush.horizontalGradient(listOf(tone.accent.copy(alpha = 0.45f), tone.accent)), thumbOnly = false,
                onSet = { f -> if (admin) ctl.set(JSONObject().put("limit", limitOf(f))) },
                snap = { f -> limitOf(f).toFloat() / AIRER_LIMIT_MAX }, valueOf = { f -> "${limitOf(f)} W" }, enabled = admin,
                behind = { Box(Modifier.fillMaxHeight().fillMaxWidth(((watts ?: 0.0) / AIRER_LIMIT_MAX).toFloat().coerceIn(0f, 1f)).background(ink.copy(alpha = 0.18f))) },
            )
            Text("Switches the plug off if it draws more than this for 10 seconds", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f))
            AirerFixed("Cool-down: 30 min", "After it has run 1½ h or more within 2 h. A short test needs none", tone)
            if (st.state == "cooling" && admin) AirerResetCooldown(ctl, tone)
            AirerFixed("Longest run: 3 h", "Always off after 3 h, even if a timer is lost", tone)
            AirerSwitch("Tell me if it isn't heating", "On but under 20 W for 5 minutes", st.notHeating, admin, tone) { ctl.set(JSONObject().put("not_heating", it)) }
            AirerSwitch("Off if the plug drops out", "Tells you, and makes sure it is off on return", st.dropout, admin, tone) { ctl.set(JSONObject().put("dropout", it)) }
        }
    }
}

/** The normal-rate question after a manual Start: shown by the card that asked (it owns the answer), so it is a separate composable from [AirerHost]. */
@Composable
private fun AirerRateDialog(ctl: AirerController) {
    val ask = ctl.rateAsk ?: return
    val cheapAt = AirerWords.clock(ask.cheapAt)
    AirerDialog(
        Tone.Amber, "cd:pound", "Normal rate",
        "Electricity is at the normal rate (${AirerWords.pence(ask.ratePence)})${cheapAt?.let { " until $it" } ?: ""}. Start the heated airer for ${AirerWords.hours(ask.minutes)} anyway?",
        onDismiss = ctl.cancelRate,
    ) { t ->
        TileRow(
            listOf(TileItem("cd:clock", "Wait for cheap", false) { ctl.waitCheap() }, TileItem("cd:play", "Start anyway", true) { ctl.startAnyway() }),
            t, t.onContainer, perRow = 2,
        )
    }
}

/** One airer pop-up: an acrylic card with the state's colour on the icon, title and buttons only. */
@Composable
private fun AirerDialog(tone: Tone, icon: String, title: String, text: String, onDismiss: () -> Unit, buttons: @Composable (ToneColors) -> Unit) {
    val t = toneColors(tone)
    AppDialog(onDismiss = onDismiss) { _ ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ToneIconName(icon, CdVectors.Info, t)
            Text(title, style = MaterialTheme.typography.titleLarge, color = t.accent, modifier = Modifier.weight(1f))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp, bottom = 16.dp))
        buttons(t)
    }
}

/**
 * The airer's pop-ups, wherever the person is in the app: the evening question for an administrator (Skip, or 1, 2 or 3 hours; closing it leaves it
 * waiting, and with no answer it skips) and a protection trip for everyone. (The normal-rate question is shown by the card that asks.)
 */
@Composable
fun AirerHost(isAdmin: Boolean) {
    val api = LocalHaApi.current
    val ctl = rememberAirer(api)
    val st = ctl.status ?: return
    var seen by remember { mutableStateOf(setOf<String>()) }
    st.trip?.let { trip ->
        AirerDialog(Tone.Red, "cd:fire-alert", trip.title, trip.text, onDismiss = ctl.dismissTrip) { t ->
            TileRow(listOf(TileItem("cd:check", "OK", true) { ctl.dismissTrip() }), t, t.onContainer, perRow = 1)
        }
        return
    }
    val ask = st.pending
    if (isAdmin && ask != null && ask.time !in seen) {
        AirerDialog(
            Tone.Cooling, "cd:clock", "Heated airer tonight?",
            "The heated airer is set to start at ${ask.time}. Pick how long to run it, or skip. No answer skips.",
            onDismiss = { seen = seen + ask.time },
        ) { t ->
            TileRow(
                listOf(TileItem("cd:close", "Skip", false) { ctl.answer(0) }) + ask.minutes.map { m -> TileItem("cd:clock", AirerWords.hours(m), true) { ctl.answer(m) } },
                t, t.onContainer, perRow = 4,
            )
        }
    }
}
