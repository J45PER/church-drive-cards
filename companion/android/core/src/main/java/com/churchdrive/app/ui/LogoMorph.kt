package com.churchdrive.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** When the logo starts to change and how long it takes; the splash's words use the same times so they move together. */
const val SPLASH_MORPH_DELAY_MS = 350L
const val SPLASH_MORPH_MS = 1100L

/** The house changes the most, so its change is slower; the words use the same time as their logo so the two finish together. */
fun morphMillis(kind: LogoKind): Long = if (kind == LogoKind.Church) 1400L else SPLASH_MORPH_MS

/** Which app's logo the splash turns the assistant into. */
enum class LogoKind { Church, Todo, Satellites, Admin, Reference }

private class Glow(val purple: Triple<Float, Float, Float>, val green: Triple<Float, Float, Float>, val indigo: Triple<Float, Float, Float>, val white: Triple<Float, Float, Float>)

// Each logo's glow, as in its own drawable (200 unit frame). the assistant's start uses the Satellites one, which sits the same way on the same two squares.
private val SatGlow = Glow(Triple(150f, 70f, 88f), Triple(70f, 170f, 110f), Triple(40f, 40f, 130f), Triple(100f, 100f, 60f))
private val HouseGlow = Glow(Triple(144.48f, 81.4f, 79.2f), Triple(62.4f, 168.2f, 100.8f), Triple(26.4f, 60.32f, 115.2f), Triple(91.2f, 93.8f, 40.32f))
private val TodoGlow = Glow(Triple(145.2f, 83.5f, 71.5f), Triple(82.5f, 174.5f, 91f), Triple(55f, 61.4f, 104f), Triple(104.5f, 96.5f, 36.4f))

// The Reference app's glow, placed on its fan of cards as the house logo's sits on its shapes (written by tools/gen-reference-logo.py into LogoRings).
private val RefGlow: Glow
    get() = LogoRings.refGlow.let { g -> Glow(Triple(g[0], g[1], g[2]), Triple(g[3], g[4], g[5]), Triple(g[6], g[7], g[8]), Triple(g[9], g[10], g[11])) }

private val Base = Color(0xFF6A5BC2)
private val Purple = Color(0xFFAB47BC)
private val Green = Color(0xFF4FD08A)
private val Indigo = Color(0xFF5C6BC0)

/** The width of the cut round the To Do clip, in the 200 unit frame. */
private const val CLIP_GAP = 6f

private const val SAT_CIRCLE_X = 81.3f
private const val SAT_CIRCLE_Y = 118.7f
private val Ripples = listOf(
    "M89.37,61.26 A58,58 0 0,1 138.74,110.63 A5.5,5.5 0 0 1 127.84,112.16 A47,47 0 0,0 87.84,72.16 A5.5,5.5 0 0 1 89.37,61.26Z",
    "M89.98,39.17 A80,80 0 0,1 160.83,110.02 A5.5,5.5 0 0 1 149.89,111.21 A69,69 0 0,0 88.79,50.11 A5.5,5.5 0 0 1 89.98,39.17Z",
    "M90.66,17.13 A102,102 0 0,1 182.87,109.34 A5.5,5.5 0 0 1 171.92,110.35 A91,91 0 0,0 89.65,28.08 A5.5,5.5 0 0 1 90.66,17.13Z"
)
private val Ticks = listOf("M75.52,96 L80.56,101.04 L89.2,90.24", "M96,96 H118", "M75.52,122 L80.56,127.04 L89.2,116.24", "M96,122 H118")

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: Triple<Float, Float, Float>, b: Triple<Float, Float, Float>, t: Float) =
    Triple(lerp(a.first, b.first, t), lerp(a.second, b.second, t), lerp(a.third, b.third, t))
private fun pathOf(d: String) = PathParser().parsePathString(d).toPath().apply { fillType = PathFillType.EvenOdd }
private val InOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/** Adds the 160 point shape that is [t] of the way from [a] to [b] to [p]. */
private fun addRing(p: Path, a: FloatArray, b: FloatArray, t: Float) {
    for (i in 0 until a.size / 2) {
        val x = lerp(a[2 * i], b[2 * i], t)
        val y = lerp(a[2 * i + 1], b[2 * i + 1], t)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

/** The ring [a] scaled by [s] about its middle; with [gap] the outline is pushed out by that many units (scaled by [s] too), for the cut around the clip. */
private fun addScaledRing(p: Path, a: FloatArray, s: Float, gap: Float = 0f) {
    var cx = 0f
    var cy = 0f
    val n = a.size / 2
    for (i in 0 until n) { cx += a[2 * i]; cy += a[2 * i + 1] }
    cx /= n; cy /= n
    var w = 0f
    var h = 0f
    for (i in 0 until n) { w = maxOf(w, Math.abs(a[2 * i] - cx)); h = maxOf(h, Math.abs(a[2 * i + 1] - cy)) }
    val sx = s * (1f + gap / w)
    val sy = s * (1f + gap / h)
    for (i in 0 until n) {
        val x = cx + (a[2 * i] - cx) * sx
        val y = cy + (a[2 * i + 1] - cy) * sy
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

/**
 * The splash mark that starts as the assistant's idle logo and changes shape into an app's own logo (satellite/design/splash-ideas.html, the "Together"
 * idea): the assistant's two squares become the logo's two shapes; then the Satellites ripples go out, or the To Do clip grows and its ticks are
 * drawn. It plays once and stays on the logo. With [animate] false it is just the logo. In the light theme it carries the logo's glow; in the
 * dark theme it is all white. The canvas is square, and sized so the logo ends up [height] tall at the start of its box.
 */
@Composable
fun LogoMorph(kind: LogoKind, dark: Boolean, modifier: Modifier = Modifier, height: Dp = defaultHeight(kind), animate: Boolean = true) {
    val morph = remember { Animatable(if (animate) 0f else 1f) }
    val extra = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animate) {
        if (animate) {
            delay(SPLASH_MORPH_DELAY_MS)
            morph.animateTo(1f, tween(morphMillis(kind).toInt(), easing = InOut))
            extra.animateTo(1f, tween(1250, easing = LinearEasing))
        }
    }
    val ripples = remember { Ripples.map(::pathOf) }
    val tickPaths = remember { Ticks.map { PathParser().parsePathString(it).toPath() } }
    val tickMeasures = remember { tickPaths.map { PathMeasure().apply { setPath(it, false) } } }
    val clipCentre = remember { Offset(90f, 57f) }
    Canvas(modifier.height(height).aspectRatio(1f)) {
        val t = morph.value
        val x = extra.value * 1.25f // seconds since the shapes settled
        val end = when (kind) { LogoKind.Church -> floatArrayOf(8f, 24f, 152f); LogoKind.Todo -> floatArrayOf(14f, 18f, 170f); LogoKind.Satellites -> floatArrayOf(21f, 17f, 162f); LogoKind.Admin -> floatArrayOf(20f, 20f, 160f); LogoKind.Reference -> LogoRings.refCamera }
        val camT = t.coerceIn(0f, 1f)
        val bx = lerp(42f, end[0], camT)
        val by = lerp(42f, end[1], camT)
        val bs = lerp(116f, end[2], camT)
        val to = when (kind) { LogoKind.Church -> LogoRings.houseA to LogoRings.houseB; LogoKind.Todo -> LogoRings.todoA to LogoRings.todoB; LogoKind.Satellites -> LogoRings.satA to LogoRings.satB; LogoKind.Admin -> LogoRings.adminA to LogoRings.adminB; LogoKind.Reference -> LogoRings.refA to LogoRings.refB }
        val glowEnd = when (kind) { LogoKind.Church -> HouseGlow; LogoKind.Todo -> TodoGlow; LogoKind.Satellites -> SatGlow; LogoKind.Admin -> SatGlow; LogoKind.Reference -> RefGlow }
        fun glow(g: (Glow) -> Triple<Float, Float, Float>) = lerp(g(SatGlow), g(glowEnd), camT)
        val purple = glow { it.purple }
        val green = glow { it.green }
        val indigo = glow { it.indigo }
        val white = glow { it.white }

        fun DrawScope.paint(path: Path, alpha: Float, style: androidx.compose.ui.graphics.drawscope.DrawStyle = androidx.compose.ui.graphics.drawscope.Fill) {
            if (alpha <= 0f) return
            if (dark) {
                drawPath(path, Color.White, alpha = alpha, style = style)
            } else {
                drawPath(path, Base, alpha = alpha, style = style)
                drawPath(path, Brush.radialGradient(listOf(Purple, Purple.copy(alpha = 0f)), Offset(purple.first, purple.second), purple.third), alpha = alpha, style = style)
                drawPath(path, Brush.radialGradient(listOf(Green, Green.copy(alpha = 0f)), Offset(green.first, green.second), green.third), alpha = alpha, style = style)
                drawPath(path, Brush.radialGradient(listOf(Indigo, Indigo.copy(alpha = 0f)), Offset(indigo.first, indigo.second), indigo.third), alpha = alpha, style = style)
                drawPath(path, Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0f)), Offset(white.first, white.second), white.third), alpha = alpha, style = style)
            }
        }

        scale(size.width / bs, pivot = Offset.Zero) {
            translate(-bx, -by) {
                val main = Path().apply { fillType = PathFillType.EvenOdd }
                addRing(main, LogoRings.assistantA, to.first, t)
                addRing(main, LogoRings.assistantB, to.second, t)
                // Admin: the shield is the first square and the cut-out is the second; then Clive's other small square pops into the cut-out (the
                // two overlap, so where they cross the shield is solid again, as in Clive's own mark).
                if (kind == LogoKind.Admin) {
                    val pop = spring((x - 0.17f) / 0.5f)
                    if (pop > 0.002f) addRingAbout(main, LogoRings.adminC, pop, 100f, 93f)
                }
                // The clip is solid, with a gap cut round it where it sits over the board (as in the logo itself), not part of the board's
                // even-odd fill, which would leave it half hollow where the two shapes cross.
                if (kind == LogoKind.Reference) {
                    // The two shapes become the back two cards; the cut-out where they cross fills in as the cards settle one over the other
                    // (each edged in the screen's own colour), then a third card springs in and the two lines on it are drawn.
                    val edge = if (dark) Color(0xFF0B0F11) else Color.White
                    val fill = ((t - 0.62f) / 0.38f).coerceIn(0f, 1f).let { f -> InOut.transform(f) }
                    if (fill < 1f) paint(main, 1f - fill)
                    if (fill > 0f) {
                        val a = Path().apply { addRing(this, LogoRings.assistantA, LogoRings.refA, t) }
                        val b = Path().apply { addRing(this, LogoRings.assistantB, LogoRings.refB, t) }
                        for (ring in listOf(a, b)) {
                            paint(ring, fill)
                            drawPath(ring, edge, alpha = fill, style = Stroke(width = 2.4f, join = StrokeJoin.Round))
                        }
                    }
                    val card = LogoRings.refCard
                    val cx = card[0] + card[2] / 2f
                    val cy = card[1] + card[3] / 2f
                    val pop = spring((x - 0.05f) / 0.45f)
                    if (pop > 0.01f) {
                        val third = Path().apply { addRingAbout(this, LogoRings.refC, pop, cx, cy) }
                        paint(third, 1f)
                        drawPath(third, edge, style = Stroke(width = 2.4f, join = StrokeJoin.Round))
                        val ln = easeOut((x - 0.5f) / 0.45f)
                        if (ln > 0.02f) rotate(card[4], Offset(cx, cy)) {
                            drawRoundRect(edge, Offset(card[0] + 14f, card[1] + card[3] * 0.55f), Size(card[2] * 0.42f * ln, 6f), CornerRadius(3f))
                            drawRoundRect(edge, Offset(card[0] + 14f, card[1] + card[3] * 0.55f + 13f), Size((card[2] - 28f) * ln, 6f), CornerRadius(3f), alpha = 0.6f)
                        }
                    }
                }
                val g = if (kind == LogoKind.Todo) easeOut((x - 0.05f) / 0.5f) else 0f
                if (g > 0.001f) {
                    val gap = Path().apply { fillType = PathFillType.NonZero }
                    addScaledRing(gap, LogoRings.todoClip, g, CLIP_GAP)
                    clipPath(gap, ClipOp.Difference) { paint(main, 1f) }
                    val clip = Path().apply { fillType = PathFillType.NonZero }
                    addScaledRing(clip, LogoRings.todoClip, g)
                    paint(clip, 1f)
                } else if (kind != LogoKind.Reference) paint(main, 1f)
                when (kind) {
                    LogoKind.Satellites -> ripples.forEachIndexed { i, p ->
                        val a = easeOut((x - 0.12f - i * 0.28f) / 0.35f)
                        scale(lerp(0.82f, 1f, a), pivot = Offset(SAT_CIRCLE_X, SAT_CIRCLE_Y)) { paint(p, (a * 1.6f).coerceIn(0f, 1f)) }
                    }
                    LogoKind.Todo -> {
                        val stroke = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        tickMeasures.forEachIndexed { i, m ->
                            val a = easeOut((x - 0.5f - i * 0.17f) / 0.4f)
                            if (a > 0f) {
                                val part = Path()
                                m.getSegment(0f, m.length * a, part, true)
                                paint(part, 1f, stroke)
                            }
                        }
                    }
                    LogoKind.Church, LogoKind.Admin, LogoKind.Reference -> Unit
                }
            }
        }
    }
}

/** Overshoots a little and settles: 0 before the start, 1 at the end. */
private fun spring(t: Float): Float { val c = t.coerceIn(0f, 1f); val k = c - 1f; return 1f + 2.9f * k * k * k + 1.9f * k * k }

/** The ring [a] scaled by [s] about ([cx], [cy]) rather than about its own middle. */
private fun addRingAbout(p: Path, a: FloatArray, s: Float, cx: Float, cy: Float) {
    for (i in 0 until a.size / 2) {
        val x = cx + (a[2 * i] - cx) * s
        val y = cy + (a[2 * i + 1] - cy) * s
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

private fun easeOut(t: Float): Float { val c = t.coerceIn(0f, 1f); val k = 1f - c; return 1f - k * k * k }

/** The canvas height that puts each logo at about the size the apps' still marks had on the splash. */
fun defaultHeight(kind: LogoKind): Dp = when (kind) { LogoKind.Church -> 118.dp; LogoKind.Todo -> 136.dp; LogoKind.Satellites -> 84.dp; LogoKind.Admin -> 112.dp; LogoKind.Reference -> 118.dp }
