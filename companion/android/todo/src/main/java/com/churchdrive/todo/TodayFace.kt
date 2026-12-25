package com.churchdrive.todo

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/*
 * The Today button dressed for a special day. Every design is drawn in a 44 x 44 box (the button's size in dp) and was signed off as a mock-up
 * by Jamie (2026-12-25); the numbers and colours here are the mock-up's.
 */

private val RED = Color(0xFFF28B82)
private val AMBER = Color(0xFFFDD663)
private val PURPLE = Color(0xFFC58AF9)
private val GREEN = Color(0xFF81C995)
private val BLUE = Color(0xFF8AB4F8)
private val ORANGE = Color(0xFFFFAB70)
private val CORAL = Color(0xFFFF9C8A)
private val POPPY = Color(0xFFD93025)
private val POPPY2 = Color(0xFFF04A3F)

/** The circle's wash and the number's colour for each day (the number gets a soft glow so it reads on the drawing). */
private data class Face(val wash: Color, val number: Color, val glow: Color)

private fun faceOf(day: SpecialDay): Face = when (day) {
    SpecialDay.Christmas -> Face(RED.copy(alpha = 0.25f), RED, Color.Transparent)
    SpecialDay.NewYear -> Face(AMBER.copy(alpha = 0.25f), AMBER, Color.Transparent)
    SpecialDay.Easter -> Face(Color.Transparent, Color.White, Color.Black.copy(alpha = 0.45f))
    SpecialDay.Halloween -> Face(Color(0xFF241838), ORANGE, Color.Transparent)
    SpecialDay.Bonfire -> Face(Color.Transparent, ORANGE, Color.Transparent)
    SpecialDay.Remembrance -> Face(Color(0xFFF28B82).copy(alpha = 0.18f), Color.White, Color.Black.copy(alpha = 0.55f))
    SpecialDay.Valentines -> Face(CORAL.copy(alpha = 0.22f), Color.White, Color.Black.copy(alpha = 0.45f))
    SpecialDay.MothersDay -> Face(CORAL.copy(alpha = 0.22f), Color.White, Color.Black.copy(alpha = 0.5f))
    SpecialDay.FathersDay -> Face(BLUE.copy(alpha = 0.2f), Color.White, Color.Black.copy(alpha = 0.5f))
    SpecialDay.Pancake -> Face(AMBER.copy(alpha = 0.2f), Color.White, Color.Black.copy(alpha = 0.55f))
    SpecialDay.StGeorge -> Face(Color(0xFF012169), Color.Black, Color.White.copy(alpha = 0.7f))
}

/** The Today button's circle: the plain one on an ordinary day, or the day's own face (still when the system's animations are off). */
@Composable
fun TodayFace(day: SpecialDay?, number: String, plain: Color, plainWash: Color, modifier: Modifier = Modifier) {
    if (day == null) {
        Box(modifier.fillMaxSize().background(plainWash), contentAlignment = Alignment.Center) {
            Text(number, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = plain)
        }
        return
    }
    val context = LocalContext.current
    val moves = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    val clock = rememberInfiniteTransition(label = "today")
    val t by clock.animateFloat(0f, 600f, infiniteRepeatable(tween(600_000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val face = faceOf(day)
    Box(modifier.fillMaxSize().background(face.wash), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 44f
            withTransform({ scale(k, k, Offset.Zero) }) { draw(day, if (moves) t else STILL) }
        }
        Text(
            number, color = face.number,
            style = MaterialTheme.typography.titleMedium.merge(TextStyle(shadow = if (face.glow == Color.Transparent) null else Shadow(face.glow, Offset.Zero, 6f))),
            fontWeight = FontWeight.Bold,
        )
    }
}

/** The moment a still (animations off) picture is taken at, chosen so each design shows its best frame. */
private const val STILL = 3.2f

/** Where something that loops every [period] seconds is, 0 to 1, [seconds] in (shifted by [shift] of a loop). */
private fun phase(seconds: Float, period: Float, shift: Float = 0f): Float { val x = seconds / period + shift; return x - floor(x) }

/** A back-and-forth swing 0 to 1 and back, [period] seconds long. */
private fun swing(seconds: Float, period: Float, shift: Float = 0f): Float = 0.5f - 0.5f * cos(2f * PI.toFloat() * (seconds / period + shift))

private fun DrawScope.draw(day: SpecialDay, s: Float) {
    when (day) {
        SpecialDay.Christmas -> snow(s)
        SpecialDay.NewYear -> rockets(s)
        SpecialDay.Easter -> stripes(s)
        SpecialDay.Halloween -> web(s)
        SpecialDay.Bonfire -> bonfire(s)
        SpecialDay.Remembrance -> poppy(s)
        SpecialDay.Valentines -> hearts(s)
        SpecialDay.MothersDay -> party(s, Party(Color(0xFFFF9C8A), Color(0xFFF8BBD0), Color(0xFFE0677A)))
        SpecialDay.FathersDay -> party(s, Party(Color(0xFF8AB4F8), Color(0xFFBBD3FB), Color(0xFF4F7FD0)))
        SpecialDay.Pancake -> pancakes(s)
        SpecialDay.StGeorge -> tudorRose(s)
    }
}

// ---- Christmas ----
private fun DrawScope.snow(s: Float) {
    listOf(8, 20, 32, 44, 56, 68, 80, 90, 26, 62).forEachIndexed { i, x ->
        val y = phase(s, 2.4f + (i % 4) * 0.4f, i * 0.17f) * 48f - 2f
        drawCircle(Color.White.copy(alpha = 0.85f), radius = 0.8f + (i % 3) * 0.4f, center = Offset(44f * x / 100f, y))
    }
}

// ---- New Year: rockets that rise, then burst ----
private fun DrawScope.rockets(s: Float) {
    val cols = listOf(listOf(AMBER, RED), listOf(PURPLE, BLUE, AMBER), listOf(GREEN, AMBER, RED))
    listOf(0.24f, 0.78f, 0.5f).forEachIndexed { i, fx ->
        val c = phase(s, 2.6f, i * 0.34f)
        val x = 44f * fx
        if (c < 0.35f) {
            val y = 44f - 32f * (c / 0.35f)
            drawLine(Color.White, Offset(x, y), Offset(x, y + 4f), strokeWidth = 0.9f)
        } else if (c < 0.95f) {
            val p = (c - 0.35f) / 0.6f
            val r = 13f * p
            for (k in 0 until 10) {
                val a = 2f * PI.toFloat() * k / 10f
                drawCircle(cols[i][k % cols[i].size].copy(alpha = 1f - p), radius = 0.85f, center = Offset(x + r * cos(a), 12f + r * sin(a)))
            }
        }
    }
}

// ---- Easter: stripes that slowly change colour ----
private fun DrawScope.stripes(s: Float) {
    val band = 6f
    val hue = (s / 8f) * 360f
    rotate(45f, Offset(22f, 22f)) {
        var x = -44f
        var k = 0
        while (x < 88f) {
            drawRect(Color.hsv((listOf(277f, 45f, 140f)[k % 3] + hue) % 360f, 0.45f, 0.95f, 0.35f), Offset(x, -44f), Size(band, 132f))
            x += band; k++
        }
    }
}

// ---- Halloween: an orb web, with a spider that swings in from the left, swings a few times and leaves ----
private val SPIDER_BODY = Color(0xFFE9E1F5)

private fun DrawScope.web(s: Float) {
    val white = Color.White.copy(alpha = 0.6f)
    val st = Stroke(width = 0.6f)
    for (k in 0 until 8) {
        val a = 2f * PI.toFloat() * k / 8f
        drawLine(white, Offset(22f, 22f), Offset(22f + 30f * cos(a), 22f + 30f * sin(a)), strokeWidth = 0.6f)
    }
    for (r in listOf(5f, 10f, 15f, 20f, 26f)) {
        val p = Path()
        for (k in 0 until 8) {
            val a0 = 2f * PI.toFloat() * k / 8f
            val a1 = 2f * PI.toFloat() * (k + 1) / 8f
            val am = (a0 + a1) / 2f
            val half = cos((a1 - a0) / 2f)
            if (k == 0) p.moveTo(22f + r * cos(a0), 22f + r * sin(a0))
            p.quadraticBezierTo(22f + r * 0.9f * cos(am) / half * 0.97f, 22f + r * 0.9f * sin(am) / half * 0.97f, 22f + r * cos(a1), 22f + r * sin(a1))
        }
        drawPath(p, white, style = st)
    }
    // the visit: waits off to the left, swings in, swings a few times, leaves the way it came (6.5 s a time)
    val key = listOf(0f to -95f, 0.30f to -95f, 0.38f to 34f, 0.48f to -34f, 0.58f to 30f, 0.67f to -20f, 0.78f to -95f, 1f to -95f)
    val p = phase(s, 6.5f)
    var angle = -95f
    for (i in 0 until key.size - 1) {
        val (t0, a0) = key[i]; val (t1, a1) = key[i + 1]
        if (p >= t0 && p <= t1) {
            val u = if (t1 == t0) 0f else (p - t0) / (t1 - t0)
            val e = u * u * (3f - 2f * u)
            angle = a0 + (a1 - a0) * e
            break
        }
    }
    withTransform({ translate(22f, -2f); rotate(angle, Offset.Zero) }) {
        drawLine(Color.White.copy(alpha = 0.85f), Offset.Zero, Offset(0f, 28f), strokeWidth = 1f)
        withTransform({ translate(-10f, 23f); scale(1.25f, 1.25f, Offset.Zero) }) { spider(s) }
    }
}

private fun DrawScope.spider(s: Float) {
    val legs = listOf(
        listOf(8f to 7f, 3f to 3f, 1f to 6f), listOf(8f to 8f, 2f to 8f, 0f to 11f), listOf(8f to 9f, 3f to 13f, 1f to 15f), listOf(8f to 10f, 4f to 16f, 3f to 18f),
        listOf(8f to 7f, 13f to 3f, 15f to 6f), listOf(8f to 8f, 14f to 8f, 16f to 11f), listOf(8f to 9f, 13f to 13f, 15f to 15f), listOf(8f to 10f, 12f to 16f, 13f to 18f),
    )
    val wig = 1f + 0.12f * sin(s * 25f)
    legs.forEachIndexed { i, l ->
        val k = if (i % 2 == 0) wig else 2f - wig
        val path = Path().apply {
            moveTo(l[0].first, l[0].second)
            lineTo(l[1].first, l[1].second * k.coerceAtLeast(0.9f).coerceAtMost(1.1f))
            lineTo(l[2].first, l[2].second)
        }
        drawPath(path, SPIDER_BODY, style = Stroke(width = 1.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
    drawCircle(SPIDER_BODY, 3.4f, Offset(8f, 11f))
    drawCircle(SPIDER_BODY, 2.2f, Offset(8f, 6.6f))
    drawCircle(Color(0xFF1C1430), 0.5f, Offset(7f, 6.2f))
    drawCircle(Color(0xFF1C1430), 0.5f, Offset(9f, 6.2f))
}

// ---- Bonfire Night: layered flames at the bottom of a night sky, sparks rising ----
private fun DrawScope.bonfire(s: Float) {
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF10152E), Color(0xFF3A1C10))), radius = 22f, center = Offset(22f, 22f))
    listOf(14f to 14f, 40f to 8f, 70f to 14f, 86f to 32f, 8f to 38f, 56f to 24f).forEachIndexed { i, (x, y) ->
        val tw = 0.15f + 0.85f * swing(s, 1.8f, i * 0.2f)
        drawCircle(Color(0xFFCFE0FF).copy(alpha = tw), 0.8f, Offset(44f * x / 100f, 44f * y / 100f))
    }
    val pulse = 0.55f + 0.45f * swing(s, 2.2f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFF8A3C).copy(alpha = 0.85f * pulse), Color.Transparent), center = Offset(22f, 44f), radius = 34f), radius = 22f, center = Offset(22f, 22f))
    val by = 48f
    val sc = 1.5f
    fun flame(dx: Float, h: Float, w: Float, dur: Float, delay: Float, sk: Float, color: Color) {
        val f = swing(s, dur * 2f, delay)
        val sy = 0.82f + 0.26f * f
        val sx = 1.05f - 0.12f * f
        val ang = sk * (0.5f - f) * 0.9f
        withTransform({ translate(22f + dx * sc, by); rotate(ang, Offset.Zero); scale(w * sc / 20f * sx, h * sc / 30f * sy, Offset.Zero); translate(-10f, -30f) }) { drawPath(FLAME, color) }
    }
    for ((dx, h, w, dur, d, sk) in listOf(F(-8f, 16f, 9f, .7f, 0f, -7f), F(8f, 15f, 9f, .8f, .2f, 7f), F(-3f, 22f, 11f, .6f, .1f, 5f), F(4f, 21f, 11f, .75f, .3f, -5f), F(0f, 28f, 13f, .65f, .05f, 4f))) flame(dx, h, w, dur, d, sk, Color(0xFFE2553A))
    for ((dx, h, w, dur, d, sk) in listOf(F(-5f, 12f, 7f, .55f, .1f, -6f), F(5f, 13f, 7f, .6f, .25f, 6f), F(0f, 20f, 9f, .5f, 0f, -4f))) flame(dx, h, w, dur, d, sk, Color(0xFFFF8A3C))
    for ((dx, h, w, dur, d, sk) in listOf(F(-2f, 9f, 5f, .45f, .05f, 5f), F(2f, 12f, 6f, .5f, .2f, -5f), F(0f, 15f, 6f, .42f, .1f, 3f))) flame(dx, h, w, dur, d, sk, AMBER)
    flame(0f, 8f, 4f, .4f, 0f, 3f, Color(0xFFFFF3C4))
    for (i in 0 until 5) {
        val p = phase(s, 2.0f, i * 0.225f)
        drawCircle(Color(0xFFFFAB70).copy(alpha = 1f - p), 0.9f, Offset(44f * (26f + i * 8f) / 100f + 6f * p, 36f - 34f * p))
    }
}

private data class F(val dx: Float, val h: Float, val w: Float, val dur: Float, val d: Float, val sk: Float)

private val FLAME = Path().apply {
    moveTo(10f, 30f)
    cubicTo(1f, 24f, 3f, 13f, 10f, 1f)
    cubicTo(11.5f, 8f, 19f, 11f, 19f, 20f)
    cubicTo(19f, 26f, 15f, 30f, 10f, 30f)
    close()
}

// ---- Remembrance Sunday: a full-size poppy with a soft glow, slowly breathing ----
private fun DrawScope.poppy(s: Float) {
    val glow = 0.5f + 0.5f * swing(s, 4.8f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF25046).copy(alpha = 0.5f * glow), Color.Transparent), center = Offset(22f, 22f), radius = 22f), radius = 22f, center = Offset(22f, 22f))
    val breathe = 0.92f + 0.14f * swing(s, 2.4f)
    scale(breathe, breathe, Offset(22f, 22f)) {
        val r = 24f
        for (k in 0 until 5) {
            rotate(k * 72f, Offset(22f, 22f)) {
                drawOval(if (k % 2 == 0) POPPY else POPPY2, Offset(22f - r * 0.55f, 22f - r * 0.55f - r * 0.62f), Size(r * 1.1f, r * 1.24f))
            }
        }
        drawCircle(Color(0xFF1A1A1A), r * 0.24f, Offset(22f, 22f))
        for (a in 0 until 8) drawCircle(Color(0xFF222222), r * 0.05f, Offset(22f + r * 0.28f * cos(a * PI.toFloat() / 4f), 22f + r * 0.28f * sin(a * PI.toFloat() / 4f)))
    }
}

// ---- Valentine's Day: little hearts floating up ----
private val HEART = Path().apply {
    moveTo(22f, 39f)
    cubicTo(3f, 26f, 6f, 9f, 16f, 9f)
    cubicTo(20f, 9f, 22f, 12f, 22f, 15f)
    cubicTo(22f, 12f, 24f, 9f, 28f, 9f)
    cubicTo(38f, 9f, 41f, 26f, 22f, 39f)
    close()
}

private fun DrawScope.hearts(s: Float) {
    val pink = Color(0xFFFF8FB1)
    val rose = Color(0xFFF2506A)
    listOf(
        Triple(10f, 0f, 3.0f), Triple(30f, 0.8f, 3.4f), Triple(50f, 1.6f, 2.8f), Triple(70f, 0.4f, 3.2f), Triple(84f, 1.2f, 3.0f), Triple(40f, 2.2f, 3.4f),
    ).forEachIndexed { i, (x, delay, dur) ->
        val sz = listOf(8f, 6f, 9f, 6f, 8f, 5f)[i]
        val col = listOf(CORAL, pink, rose, CORAL, pink, CORAL)[i]
        val p = phase(s + delay, dur)
        val top = 44f + 8f - sz - 50f * p
        withTransform({ translate(44f * x / 100f, top); scale(sz / 44f, sz / 44f, Offset.Zero) }) { drawPath(HEART, col.copy(alpha = 1f - p)) }
    }
}

// ---- Mother's Day and Father's Day: confetti and balloons (the same design in each day's colours) ----
private data class Party(val main: Color, val light: Color, val dark: Color)

private fun DrawScope.party(s: Float, c: Party) {
    val cols = listOf(c.main, c.light, c.dark, AMBER, Color.White)
    // twelve pieces, each with its own place, size, speed and start
    val xs = listOf(8, 20, 33, 45, 12, 28, 40, 52, 70, 80, 60, 90)
    val ws = listOf(3, 4, 5, 3, 4, 3, 5, 4, 3, 5, 4, 3)
    val hs = listOf(5, 3, 7, 5, 7, 3, 5, 7, 3, 5, 7, 5)
    for (i in 0 until 12) {
        val p = phase(s, 2.4f + (i % 5) * 0.4f, i * 0.37f)
        withTransform({ translate(44f * xs[i] / 100f, -4f + 52f * p); rotate(p * 240f, Offset.Zero) }) {
            drawRect(cols[i % cols.size], Offset.Zero, Size(ws[i] * 0.5f, hs[i] * 0.5f))
        }
    }
    listOf(Triple(10f, 0f, 4.0f), Triple(24f, 1.2f, 4.6f), Triple(34f, 0.5f, 4.2f)).forEachIndexed { i, (x, delay, dur) ->
        val p = phase(s + delay, dur)
        val a = if (p < 0.15f) p / 0.15f else if (p > 0.85f) (1f - p) / 0.15f else 1f
        val col = listOf(c.main, c.light, c.dark)[i]
        withTransform({ translate(x, 44f + 22f - 20f - 50f * p) }) {
            drawOval(col.copy(alpha = a), Offset(1f, 0.6f), Size(10f, 12.8f))
            drawLine(Color.White.copy(alpha = 0.6f * a), Offset(6f, 13.4f), Offset(6f, 20f), strokeWidth = 0.7f)
        }
    }
}

// ---- Pancake Day: a stack with a tilted orange wedge, juice dripping, sugar falling ----
private fun DrawScope.pancake(cx: Float, cy: Float, rx: Float, ry: Float) {
    drawOval(Color(0xFFE2A857), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
    drawOval(Color(0xFFF0C277), Offset(cx - rx * 0.88f, cy - ry * 0.15f - ry * 0.8f), Size(rx * 1.76f, ry * 1.6f))
    listOf(-.4f to -.1f, .2f to .2f, .45f to -.2f, -.1f to .35f, 0f to -.3f).forEach { (dx, dy) -> drawCircle(Color(0xFFB9783A).copy(alpha = 0.7f), rx * 0.07f, Offset(cx + dx * rx, cy + dy * ry)) }
}

private fun DrawScope.pancakes(s: Float) {
    pancake(22f, 38f, 14f, 4.2f); pancake(22f, 34f, 14f, 4.2f); pancake(22f, 30f, 14f, 4.2f)
    // the orange wedge: flat edge on the stack, curve up, leaning a little
    val rim = Color(0xFFF28A1E); val pulp = Color(0xFFFFA94D); val pith = Color(0xFFFFF6D0)
    rotate(-14f, Offset(22f, 27f)) {
        val outer = Path().apply { moveTo(13f, 27f); arcTo(Rect(13f, 18f, 31f, 36f), 180f, 180f, false); close() }
        val inner = Path().apply { moveTo(14.8f, 27f); arcTo(Rect(14.8f, 19.8f, 29.2f, 34.2f), 180f, 180f, false); close() }
        drawPath(outer, rim); drawPath(inner, pulp)
        drawLine(pith, Offset(22f, 27f), Offset(17f, 21.9f), strokeWidth = 0.7f)
        drawLine(pith, Offset(22f, 27f), Offset(22f, 20f), strokeWidth = 0.7f)
        drawLine(pith, Offset(22f, 27f), Offset(27f, 21.9f), strokeWidth = 0.7f)
    }
    listOf(16f to 0f, 30f to 0.6f).forEach { (x, d) ->
        val g = 0.4f + 0.6f * swing(s, 2.4f, d / 2.4f)
        drawLine(Color(0xFFFFA94D).copy(alpha = 0.85f), Offset(x, 28f), Offset(x, 28f + 6f * g), strokeWidth = 2.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
    listOf(14f to 0f, 30f to 0.5f, 50f to 0.9f, 68f to 0.3f, 82f to 1.2f, 40f to 1.6f).forEach { (x, d) ->
        val p = phase(s, 2.0f, d / 2.0f)
        drawCircle(Color.White, 0.6f, Offset(44f * x / 100f, -2f + 50f * p))
    }
}

// ---- St George's Day: the Tudor rose on Union flag blue ----
private fun DrawScope.tudorRose(s: Float) {
    val b = 0.94f + 0.10f * swing(s, 3f)
    scale(b, b, Offset(22f, 22f)) {
        val rr = 21f
        for (k in 0 until 5) rotate(k * 72f, Offset(22f, 22f)) {
            drawOval(if (k % 2 == 0) POPPY else POPPY2, Offset(22f - rr * 0.55f, 22f - rr * 0.55f - rr * 0.62f), Size(rr * 1.1f, rr * 1.24f))
        }
        val ir = rr * 0.62f
        for (k in 0 until 5) rotate(36f + k * 72f, Offset(22f, 22f)) {
            val tl = Offset(22f - ir * 0.55f, 22f - ir * 0.55f - ir * 0.62f)
            drawOval(if (k % 2 == 0) Color.White else Color(0xFFFDF0F0), tl, Size(ir * 1.1f, ir * 1.24f))
            drawOval(Color(0xFFE9C9C9), tl, Size(ir * 1.1f, ir * 1.24f), style = Stroke(width = 0.5f))
        }
        drawCircle(AMBER, 5f, Offset(22f, 22f))
        for (a in 0 until 8) drawCircle(Color(0xFFB9783A), 0.8f, Offset(22f + 3.4f * cos(a * PI.toFloat() / 4f), 22f + 3.4f * sin(a * PI.toFloat() / 4f)))
    }
}
