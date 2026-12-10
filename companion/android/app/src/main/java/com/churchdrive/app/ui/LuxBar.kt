package com.churchdrive.app.ui

import com.churchdrive.uikit.BarSlider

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.churchdrive.app.ha.EntityState
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Room brightness: the light level a sensor action's sensor reads, shown as a bar (the dark level is set on it in the sensor's editor) and, on a
 * light's card, as a mini histogram of the last 24 hours that opens with the card into the full graph and when the light was on.
 */
object LuxScale {
    const val MAX = 500f
    const val STEP = 5
    val Daylight = Color(0xFFF2C464)
    val Dark = Color(0xFF9AA5F0)

    /** Where a reading sits along a bar, 0 to 1. The dark end is stretched (a square root), so a level like 30 lx is easy to set and to see. */
    fun position(lux: Float): Float = sqrt((lux / MAX).coerceIn(0f, 1f))

    /** The dark level a position along the bar stands for, in steps of [STEP] lx. */
    fun level(position: Float): Int = ((position * position * MAX / STEP).roundToInt() * STEP).coerceIn(STEP, MAX.toInt())

    fun isDark(lux: Float, level: Int): Boolean = lux < level
    fun colour(lux: Float?, level: Int): Color = if (lux != null && isDark(lux, level)) Dark else Daylight
}

/** The brightest light-sensor reading among [sensors] (the room's reading, as a sensor action takes it), or null when none is a number. */
fun luxReading(entities: Map<String, EntityState>, sensors: List<String>): Float? =
    sensors.mapNotNull { entities[it]?.state?.toFloatOrNull() }.maxOrNull()

/** The last 24 hours: 48 half-hour readings (null where there is none) and the stretches the light was on, as fractions of the 24 hours. */
data class LuxHistory(val levels: List<Float?>, val on: List<Pair<Float, Float>>)

fun parseLuxHistory(result: Any?): LuxHistory? {
    val o = result as? JSONObject ?: return null
    val a = o.optJSONArray("levels") ?: return null
    val levels = (0 until a.length()).map { if (a.isNull(it)) null else a.optDouble(it).toFloat() }
    val on = o.optJSONArray("on")?.let { spans -> (0 until spans.length()).mapNotNull { spans.optJSONArray(it) }.map { it.optDouble(0).toFloat() to it.optDouble(1).toFloat() } }.orEmpty()
    return LuxHistory(levels, on)
}

/** Asks the house for the room's last 24 hours, now and every five minutes while the app is on screen (null until it answers, or when it can't). */
@Composable
fun rememberLuxHistory(api: HaApi?, sensors: List<String>, lights: List<String>): LuxHistory? {
    var state by remember(sensors, lights) { mutableStateOf<LuxHistory?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, sensors, lights, lifecycle) {
        if (sensors.isEmpty()) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val body = JSONObject().put("sensors", JSONArray(sensors)).put("lights", JSONArray(lights))
                parseLuxHistory(api?.ask("church_drive/lux_history", body))?.let { state = it }
                kotlinx.coroutines.delay(5 * 60 * 1000L)
            }
        }
    }
    return state
}

/** The half-hour bars: amber at or above the dark level, indigo below it. A missing reading is left empty. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLuxBars(levels: List<Float?>, now: Float, level: Int) {
    val all = (levels.dropLast(1) + now).takeLast(48)
    val bw = size.width / 48f
    all.forEachIndexed { i, v ->
        if (v == null) return@forEachIndexed
        val h = (size.height * LuxScale.position(v)).coerceAtLeast(2.dp.toPx())
        drawRoundRect(
            if (v >= level) LuxScale.Daylight else LuxScale.Dark, Offset(i * bw + bw * 0.12f, size.height - h), Size(bw * 0.76f, h), CornerRadius(bw * 0.3f),
            alpha = if (i == all.lastIndex) 1f else 0.85f,
        )
    }
}

/**
 * The brightness bar on a light's card. Folded it is one line: the sun or moon, a mini histogram and the reading. With the card open it grows to the full
 * graph (three times as tall, so it never dominates): the reading and Daylight or Dark, the bars with the dark level dashed, when the light was on, and the hours.
 * [onToggle] opens or folds the whole card.
 */
@Composable
fun LuxHistoryBar(now: Float, level: Int, history: LuxHistory?, open: Boolean, ink: Color, onToggle: (() -> Unit)?, modifier: Modifier = Modifier) {
    val dark = LuxScale.isDark(now, level)
    val levels = history?.levels ?: List(48) { null }
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.12f)).let { m -> if (onToggle != null) m.clickable(onClickLabel = if (open) "Fold" else "Open brightness") { onToggle() } else m },
    ) {
        Row(Modifier.fillMaxWidth().then(if (open) Modifier.weight(0.3f) else Modifier.fillMaxHeight()).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HaIcon(if (dark) "cd:moon" else "cd:sun", CdVectors.Info, ink, 20.dp)
            if (!open) Canvas(Modifier.weight(1f).height(26.dp)) { drawLuxBars(levels, now, level) }
            Text("${now.roundToInt()} lx", style = if (open) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
            if (open) Text(if (dark) "Dark" else "Daylight", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f), modifier = Modifier.weight(1f), maxLines = 1)
        }
        if (open) {
            Column(Modifier.weight(0.7f).fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Canvas(Modifier.weight(1f).fillMaxWidth()) {
                    drawLuxBars(levels, now, level)
                    val y = size.height * (1f - LuxScale.position(level.toFloat()))
                    drawLine(ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                }
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    drawRoundRect(ink.copy(alpha = 0.12f), size = size, cornerRadius = CornerRadius(size.height / 2f))
                    history?.on?.forEach { (a, b) -> drawRoundRect(ink.copy(alpha = 0.9f), Offset(a * size.width, 0f), Size(((b - a) * size.width).coerceAtLeast(size.height), size.height), CornerRadius(size.height / 2f)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("24 h ago", fontSize = 10.sp, color = ink.copy(alpha = 0.75f), maxLines = 1)
                    Text("Dashed: dark level $level lx · White: light on", fontSize = 10.sp, color = ink.copy(alpha = 0.75f), maxLines = 1)
                    Text("Now", fontSize = 10.sp, color = ink.copy(alpha = 0.75f), maxLines = 1)
                }
            }
        }
    }
}

/**
 * The dark level in a sensor's editor: the room's reading now, whether the lights would come on, and one bar slider with the room's brightness as a
 * soft bar behind it. The slider takes its colour from the verdict (amber in daylight, indigo once dark); "Use this reading" sets the level to the room as it is.
 */
@Composable
fun DarkLevelBar(level: Int, now: Float?, ink: Color, tone: ToneColors, onLevel: (Int) -> Unit) {
    val colour = LuxScale.colour(now, level)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (now != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text("${now.roundToInt()} lx", style = MaterialTheme.typography.headlineSmall, color = ink)
                Text("Live now", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f))
            }
            val dark = LuxScale.isDark(now, level)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HaIcon(if (dark) "cd:moon" else "cd:sun", CdVectors.Info, ink, 20.dp)
                Text(if (dark) "Dark enough: the lights will come on" else "Too bright: the lights will stay off", style = MaterialTheme.typography.bodyMedium, color = ink)
            }
        }
        BarSlider(
            label = "Dark is below", value = "$level lx", fraction = LuxScale.position(level.toFloat()),
            fill = Brush.horizontalGradient(listOf(colour.copy(alpha = 0.45f), colour)), thumbOnly = false,
            onSet = { onLevel(LuxScale.level(it)) },
            snap = { LuxScale.position(LuxScale.level(it).toFloat()) }, valueOf = { "${LuxScale.level(it)} lx" },
            behind = if (now == null) null else ({
                Box(Modifier.fillMaxHeight().fillMaxWidth(LuxScale.position(now)).background(colour.copy(alpha = 0.28f)))
            }),
        )
        if (now != null) {
            Text("Behind the slider: the room now (${now.roundToInt()} lx)", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f))
            TileRow(
                listOf(TileItem("cd:sensor", "Use this reading (${now.roundToInt()} lx)", false) { onLevel(LuxScale.level(LuxScale.position(now))) }),
                tone, ink, perRow = 1,
            )
        }
    }
}
