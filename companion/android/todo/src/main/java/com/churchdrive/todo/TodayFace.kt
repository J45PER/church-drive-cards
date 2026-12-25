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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** How a special day dresses the Today button: the washed circle's colour, the number's colour, and what is drawn inside the circle. */
private data class Face(val wash: Color, val number: Color)

private val RED = Color(0xFFF28B82)
private val AMBER = Color(0xFFFDD663)
private val PURPLE = Color(0xFFC58AF9)
private val GREEN = Color(0xFF81C995)
private val BLUE = Color(0xFF8AB4F8)
private val ORANGE = Color(0xFFFFAB70)
private val CORAL = Color(0xFFFF9C8A)
private val EMBER = Color(0xFFFF8A65)

private fun faceOf(day: SpecialDay): Face = when (day) {
    SpecialDay.Christmas -> Face(RED.copy(alpha = 0.25f), RED)
    SpecialDay.NewYear -> Face(AMBER.copy(alpha = 0.25f), AMBER)
    SpecialDay.Easter -> Face(Color.Transparent, Color.White)
    SpecialDay.Halloween -> Face(Color(0xFF3A2210), ORANGE)
    SpecialDay.Bonfire -> Face(EMBER.copy(alpha = 0.25f), EMBER)
    SpecialDay.Remembrance -> Face(RED.copy(alpha = 0.25f), RED)
    SpecialDay.Valentines -> Face(CORAL.copy(alpha = 0.25f), CORAL)
    SpecialDay.MothersDay -> Face(CORAL.copy(alpha = 0.25f), CORAL)
    SpecialDay.FathersDay -> Face(BLUE.copy(alpha = 0.18f), BLUE)
    SpecialDay.Pancake -> Face(AMBER.copy(alpha = 0.25f), AMBER)
    SpecialDay.StGeorge -> Face(Color.White.copy(alpha = 0.55f), Color(0xFF8C1D18))
}

/** The Today button's circle: the plain one on an ordinary day, or the day's own face (still when the system's animations are off). */
@Composable
fun TodayFace(day: SpecialDay?, number: String, plain: Color, plainWash: Color, modifier: Modifier = Modifier) {
    if (day == null) {
        Box(modifier.fillMaxSize().background0(plainWash), contentAlignment = Alignment.Center) {
            Text(number, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = plain)
        }
        return
    }
    val context = LocalContext.current
    val moves = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    val clock = rememberInfiniteTransition(label = "today")
    val t by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val face = faceOf(day)
    Box(modifier.fillMaxSize().background0(face.wash), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { draw(day, if (moves) t * 12f else 3.2f) }
        Text(number, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = face.number)
    }
}

private fun Modifier.background0(c: Color): Modifier = this.then(Modifier.background(c))

/** Where a thing that loops every [period] seconds is, 0 to 1, [seconds] into the show (offset by [shift] of a loop). */
private fun phase(seconds: Float, period: Float, shift: Float = 0f): Float { val x = seconds / period + shift; return x - floor(x) }

private fun DrawScope.draw(day: SpecialDay, s: Float) {
    when (day) {
        SpecialDay.Christmas -> snow(s)
        SpecialDay.NewYear -> rockets(s)
        SpecialDay.Easter -> stripes(s)
        SpecialDay.Halloween -> glow(s)
        SpecialDay.Bonfire -> embers(s)
        SpecialDay.Remembrance -> poppy()
        SpecialDay.Valentines -> hearts(s)
        SpecialDay.MothersDay -> blossom(s)
        SpecialDay.FathersDay -> tie()
        SpecialDay.Pancake -> pancake(s)
        SpecialDay.StGeorge -> cross()
    }
}

private fun DrawScope.snow(s: Float) {
    val w = size.width; val h = size.height
    listOf(8, 20, 32, 44, 56, 68, 80, 90, 26, 62).forEachIndexed { i, x ->
        val y = phase(s, 2.4f + (i % 4) * 0.4f, i * 0.17f) * (h + 8f) - 4f
        drawCircle(Color.White.copy(alpha = 0.85f), radius = (1.3f + (i % 3) * 0.6f) * density, center = Offset(w * x / 100f, y))
    }
}

private fun DrawScope.rockets(s: Float) {
    val w = size.width; val h = size.height
    val cols = listOf(listOf(AMBER, RED), listOf(PURPLE, BLUE, AMBER), listOf(GREEN, AMBER, RED))
    listOf(0.24f, 0.78f, 0.5f).forEachIndexed { i, fx ->
        val c = phase(s, 2.6f, i * 0.34f)
        val x = w * fx
        if (c < 0.35f) {
            val y = h - (h * 0.72f) * (c / 0.35f)
            drawLine(Color.White, Offset(x, y), Offset(x, y + 6f * density), strokeWidth = 1.4f * density)
        } else if (c < 0.95f) {
            val p = (c - 0.35f) / 0.6f
            val r = w * 0.3f * p
            for (k in 0 until 10) {
                val a = 2 * PI.toFloat() * k / 10f
                drawCircle(cols[i][k % cols[i].size].copy(alpha = 1f - p), radius = 1.3f * density, center = Offset(x + r * cos(a), h * 0.28f + r * sin(a)))
            }
        }
    }
}

private fun DrawScope.stripes(s: Float) {
    val band = 6f * density
    val hue = (s / 8f) * 360f
    rotate(45f, Offset(size.width / 2, size.height / 2)) {
        var x = -size.width
        var k = 0
        while (x < size.width * 2) {
            val base = listOf(277f, 45f, 140f)[k % 3]
            drawRect(Color.hsv((base + hue) % 360f, 0.45f, 0.95f, 0.35f), Offset(x, -size.height), Size(band, size.height * 3))
            x += band; k++
        }
    }
}

private fun DrawScope.glow(s: Float) {
    val pulse = 0.5f + 0.5f * sin(s * 2f * PI.toFloat() / 1.3f)
    drawCircle(Brush.radialGradient(listOf(ORANGE.copy(alpha = 0.35f + 0.5f * pulse), Color.Transparent), center = center, radius = size.width * 0.62f))
}

private fun DrawScope.embers(s: Float) {
    val w = size.width; val h = size.height
    for (i in 0 until 8) {
        val p = phase(s, 2f + (i % 3) * 0.5f, i * 0.37f)
        val c = listOf(ORANGE, AMBER, RED)[i % 3]
        drawCircle(c.copy(alpha = 1f - p), radius = 1.5f * density, center = Offset(w * (0.1f + i * 0.11f), h - p * h * 1.1f))
    }
}

private fun DrawScope.poppy() {
    val r = size.width
    val petal = RED.copy(alpha = 0.55f)
    listOf(Offset(0f, -0.14f), Offset(0f, 0.14f), Offset(-0.14f, 0f), Offset(0.14f, 0f)).forEach { o ->
        drawOval(petal, Offset(center.x + o.x * r - r * 0.12f, center.y + o.y * r - r * 0.12f), Size(r * 0.24f, r * 0.24f))
    }
    drawCircle(Color(0xFF222222).copy(alpha = 0.8f), radius = r * 0.07f, center = center)
}

private fun heart(cx: Float, cy: Float, r: Float): Path = Path().apply {
    moveTo(cx, cy + r)
    cubicTo(cx - r * 1.6f, cy - r * 0.2f, cx - r * 0.7f, cy - r * 1.2f, cx, cy - r * 0.35f)
    cubicTo(cx + r * 0.7f, cy - r * 1.2f, cx + r * 1.6f, cy - r * 0.2f, cx, cy + r)
    close()
}

private fun DrawScope.hearts(s: Float) {
    val w = size.width; val h = size.height
    listOf(12, 34, 58, 78, 46).forEachIndexed { i, x ->
        val p = phase(s, 2.6f, i * 0.28f)
        drawPath(heart(w * x / 100f, h - p * h * 1.2f, 2.6f * density), (if (i % 2 == 0) RED else CORAL).copy(alpha = 1f - p))
    }
}

private fun DrawScope.blossom(s: Float) {
    val r = size.width * 0.15f
    for (k in 0 until 5) {
        val a = 2 * PI.toFloat() * k / 5f - PI.toFloat() / 2
        drawCircle(PURPLE.copy(alpha = 0.3f), radius = r * 0.8f, center = Offset(center.x + r * cos(a), center.y + r * sin(a)))
    }
    drawCircle(AMBER.copy(alpha = 0.5f), radius = r * 0.4f, center = center)
    listOf(14, 36, 58, 76, 46).forEachIndexed { i, x ->
        val p = phase(s, 3f, i * 0.23f)
        drawCircle((if (i % 2 == 0) CORAL else PURPLE), radius = 1.7f * density, center = Offset(size.width * x / 100f, p * (size.height + 8f) - 4f))
    }
}

private fun DrawScope.tie() {
    val band = 5f * density
    rotate(45f, Offset(size.width / 2, size.height / 2)) {
        var x = -size.width
        var k = 0
        while (x < size.width * 2) {
            drawRect(if (k % 2 == 0) BLUE.copy(alpha = 0.5f) else Color(0xFF1C3358).copy(alpha = 0.9f), Offset(x, -size.height), Size(band, size.height * 3))
            x += band; k++
        }
    }
}

private fun DrawScope.pancake(s: Float) {
    val p = phase(s, 1.6f)
    val lift = sin(p * PI.toFloat())
    val flip = abs(cos(p * 2f * PI.toFloat()))
    val w = size.width * 0.6f
    val h = size.height * 0.2f * (0.15f + 0.85f * flip)
    val y = size.height * 0.78f - lift * size.height * 0.45f
    drawOval(Brush.verticalGradient(listOf(Color(0xFFE2A857), Color(0xFFC98A3A))), Offset(center.x - w / 2, y - h / 2), Size(w, h))
}

private fun DrawScope.cross() {
    val bar = size.width * 0.23f
    val red = Color(0xFFD93025).copy(alpha = 0.75f)
    drawRect(red, Offset(center.x - bar / 2, 0f), Size(bar, size.height))
    drawRect(red, Offset(0f, center.y - bar / 2), Size(size.width, bar))
}
