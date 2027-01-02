package com.churchdrive.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max

/** The glow colours of a button that is waiting: [base] is the button's own colour (most of the glow); [a] and [b] are the two tones that drift round it (decided 2026-01-02). */
class GlowTones(val base: Color, val a: Color, val b: Color)

/** The Xbox power button: its green, with a near-white green and a teal drifting round it. */
val XboxGlow = GlowTones(Color(0xFF6FCF4F), Color(0xFFEFFFD9), Color(0xFF12B5A4))

/** A source tile on the grey card: a deeper blue than its grey fill (so its edge stays clear), with a strong violet and a bright sky blue drifting round it. */
val TileGlow = GlowTones(Color(0xFF7F94D8), Color(0xFFC77DFF), Color(0xFF3CC3FF))

private const val LAYERS = 7
private val REACH = 6.5.dp
private const val LAP_MS = 3200

/**
 * A soft glow round a button or tile while something it started is still happening ("Turning on…"). It is the same width all the way round (half the size first drawn in the mock-up),
 * mostly in the button's colour; only the tint drifts, as two strongly contrasting tones (they reach their full colour) that go round the edge once every few seconds. Put it before `clip` and `background` in the modifier chain: it is
 * drawn behind the button and spreads outside its edge. [corner] is the button's corner radius (half its size for a circle).
 */
fun Modifier.waitingGlow(active: Boolean, tones: GlowTones, corner: Dp): Modifier = if (!active) this else composed {
    val phase by rememberInfiniteTransition(label = "waitingGlow").animateFloat(0f, 1f, infiniteRepeatable(tween(LAP_MS, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    drawBehind {
        val reach = REACH.toPx()
        val cr = corner.toPx()
        // Twelve colours round the edge: the base, lifted towards one tone where it passes, and the other tone on the opposite side.
        val turn = phase * 2 * PI
        val stops = (0..12).map { i ->
            val angle = i / 12.0 * 2 * PI
            fun pull(centre: Double) = max(0.0, cos(angle - centre)).let { it * it }.toFloat()
            lerp(lerp(tones.base, tones.a, pull(turn)), tones.b, pull(turn + PI))
        }
        val brush = Brush.sweepGradient(*stops.mapIndexed { i, c -> i / 12f to c }.toTypedArray(), center = center)
        for (i in LAYERS downTo 1) {
            val e = reach * i / LAYERS
            drawRoundRect(brush, Offset(-e, -e), Size(size.width + 2 * e, size.height + 2 * e), CornerRadius(cr + e), alpha = 0.12f)
        }
    }
}
