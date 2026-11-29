package com.churchdrive.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp

private fun wheelColour(c: IntArray) = Color(c[0], c[1], c[2])

/** A "#rrggbb" colour as hue (0 to 360) and saturation (0 to 100), the pair the colour wheel and the saved colours use; null if it isn't a colour. */
fun hexToHs(hex: String): Pair<Double, Double>? {
    val argb = hexToArgb(hex) ?: return null
    val r = ((argb shr 16) and 0xFF) / 255.0
    val g = ((argb shr 8) and 0xFF) / 255.0
    val b = (argb and 0xFF) / 255.0
    val max = maxOf(r, g, b)
    val d = max - minOf(r, g, b)
    val hue = when {
        d == 0.0 -> 0.0
        max == r -> 60.0 * (((g - b) / d) % 6.0)
        max == g -> 60.0 * ((b - r) / d + 2.0)
        else -> 60.0 * ((r - g) / d + 4.0)
    }
    return ((hue + 360.0) % 360.0) to (if (max == 0.0) 0.0 else d / max * 100.0)
}

/** "#ff9a3c" as an opaque ARGB colour, or null if it isn't a hex colour. */
fun hexToArgb(hex: String): Int? {
    val v = hex.removePrefix("#")
    if (v.length != 6) return null
    val n = v.toIntOrNull(16) ?: return null
    return (0xFF shl 24) or n
}

/** A hue and saturation wheel: drag or tap to pick a colour; [onPick] is called when you let go. It starts on [initial] and follows it when that changes. */
@Composable
fun HsWheel(initial: Pair<Double, Double>, onPick: (Pair<Double, Double>) -> Unit) {
    var pick by remember(initial) { mutableStateOf(initial) }
    var sizePx by remember { mutableStateOf(1f) }
    fun at(o: Offset): Pair<Double, Double> {
        val r = sizePx / 2.0
        return wheelHueSat(o.x - r, o.y - r, r)
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier.size(260.dp)
                .onSizeChanged { sizePx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) { detectTapGestures { pick = at(it); onPick(pick) } }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { pick = at(it) },
                        onDragEnd = { onPick(pick) },
                    ) { change, _ -> pick = at(change.position) }
                },
        ) {
            val r = size.minDimension / 2f
            drawCircle(Brush.sweepGradient((0..6).map { Color.hsv((it * 60f) % 360f, 1f, 1f) }, center))
            drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center = center, radius = r))
            val (px, py) = wheelPoint(pick.first, pick.second)
            val at = Offset(center.x + (px * r).toFloat(), center.y + (py * r).toFloat())
            drawCircle(wheelColour(hsToRgb(pick.first, pick.second)), radius = 16.dp.toPx(), center = at)
            drawCircle(Color.White, radius = 16.dp.toPx(), center = at, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

