package com.churchdrive.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The timing of the scene card's icon (the Clive animations page, mock-up signed off 2026-12-12): Clive's logo really morphs into the bulb (the morph engine's
 * frames, baked into `scene-morph.json` by `tools/bake-scene-morph.mjs`), the bulb shrinks to the lit bulb's shape while the whole icon settles back a little,
 * then the lit bulb's five rays and the scene's badge pop in together. [progress] is 0 to 1 over [TOTAL_MS].
 */
object SceneMotion {
    const val MORPH_MS = 1100
    /** The shrink starts this long after the bulb has arrived. */
    const val SHRINK_AT = 300
    const val SHRINK_MS = 450
    /** The settle back starts with the shrink and is a little quicker. */
    const val SETTLE_MS = 350
    /** The rays and the badge pop in together this long after the bulb has arrived. */
    const val POP_AT = 750
    const val POP_MS = 380
    const val TOTAL_MS = MORPH_MS + POP_AT + POP_MS
    const val SETTLE_SCALE = 0.813f
    /** Where the icon settles towards (of 200), where the lit bulb keeps its centre. */
    const val SETTLE_CENTRE = 86f

    fun ms(progress: Float): Float = progress.coerceIn(0f, 1f) * TOTAL_MS
    /** How far through the logo-to-bulb morph (0 to 1). */
    fun morph(ms: Float): Float = (ms / MORPH_MS).coerceIn(0f, 1f)
    /** How far the bulb has shrunk to its lit shape (0 to 1, eased). */
    fun shrink(ms: Float): Float = ClockMotion.ease(((ms - MORPH_MS - SHRINK_AT) / SHRINK_MS).coerceIn(0f, 1f))
    /** How far the whole icon has settled back (0 to 1, eased). */
    fun settle(ms: Float): Float = ClockMotion.ease(((ms - MORPH_MS - SHRINK_AT) / SETTLE_MS).coerceIn(0f, 1f))
    /** How far through the pop of the rays and the badge (0 to 1); 0 until it starts. */
    fun pop(ms: Float): Float = ((ms - MORPH_MS - POP_AT) / POP_MS).coerceIn(0f, 1f)
}

/** The baked pieces of the scene card's icon, read from the app's assets before the card is shown, so it never waits. */
object SceneMorph {
    @Volatile var frames: List<Path>? = null
        private set
    @Volatile var body: Path? = null
        private set
    @Volatile var base: Path? = null
        private set
    @Volatile var globe: Path? = null
        private set
    @Volatile var litBase: Path? = null
        private set
    @Volatile var rays: List<Path> = emptyList()
        private set
    @Volatile var ringOuter: Path? = null
        private set
    @Volatile var ringInner: Path? = null
        private set
    @Volatile var ringBase: Path? = null
        private set
    @Volatile var lock: Path? = null
        private set

    private fun path(d: String) = PathParser().parsePathString(d).toPath().apply { fillType = PathFillType.EvenOdd }

    suspend fun load(context: Context) {
        if (frames != null) return
        withContext(Dispatchers.IO) {
            val json = JSONObject(context.assets.open("scene-morph.json").bufferedReader().use { it.readText() })
            val list = json.getJSONArray("frames")
            val parsed = (0 until list.length()).map { i ->
                val parts = list.getJSONArray(i)
                path((0 until parts.length()).joinToString(" ") { parts.getJSONObject(it).getString("d") })
            }
            ringOuter = path(json.getString("ringOuter"))
            ringInner = path(json.getString("ringInner"))
            ringBase = path(json.getString("ringBase"))
            lock = path(json.getString("lock"))
            body = path(json.getString("body"))
            base = path(json.getString("base"))
            globe = path(json.getString("globe"))
            litBase = path(json.getString("litBase"))
            val r = json.getJSONArray("rays")
            rays = (0 until r.length()).map { path(r.getString(it)) }
            frames = parsed
        }
    }
}

/** Reading the scene card's fields (a "done" card with a `scene_key`, so the watch and every older app still show a plain receipt); pure, so it is tested without a phone. */
object SceneCards {
    fun isScene(card: AssistantCard) = card.kind == "done" && card.fields.optString("scene_key").isNotBlank()

    /** Where the badge sits and how big it is, in the 200 unit icon grid (the signed-off look: 62, 4 in and 4 up at 110 px). */
    const val BADGE_CENTRE = 162f
    const val BADGE_SIZE = 113f
    const val BADGE_RADIUS = 40f
    /** The clear ring round the badge, in the same grid. */
    const val BADGE_RING = 9f

    /** The box a piece of the icon moves from and to: it scales about its centre and its centre moves, so it ends exactly on the target. */
    data class Box2(val cx: Float, val cy: Float, val w: Float, val h: Float)

    fun between(from: Box2, to: Box2, e: Float): Box2 = Box2(from.cx + (to.cx - from.cx) * e, from.cy + (to.cy - from.cy) * e, from.w + (to.w - from.w) * e, from.h + (to.h - from.h) * e)
}

/** The icon at the top of the scene card, at [progress] (0 to 1) through [SceneMotion.TOTAL_MS]. [scene] is the scene's own icon, knocked out of the badge. */
@Composable
fun SceneCardIcon(card: AssistantCard, tint: Color, size: Dp, progress: Float, badgeInk: Color, sceneIcon: String) {
    val frames = SceneMorph.frames
    val body = SceneMorph.body
    val base = SceneMorph.base
    val globe = SceneMorph.globe
    val litBase = SceneMorph.litBase
    if (frames == null || body == null || base == null || globe == null || litBase == null) {
        HaIcon("cd:bulb-lit", CdVectors.Info, tint, size)
        return
    }
    val t = SceneMotion.ms(progress)
    val u = SceneMotion.morph(t)
    val shrink = SceneMotion.shrink(t)
    val settle = SceneMotion.settle(t)
    val pop = SceneMotion.pop(t)
    val k = ClockMotion.pop(pop).coerceAtLeast(0f)
    Box(Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val s = this.size.minDimension / 200f
            scale(s, s, pivot = Offset.Zero) {
                if (u < 1f) {
                    drawPath(frames[Math.round(u * (frames.size - 1))], tint)
                } else {
                    val sc = 1f - (1f - SceneMotion.SETTLE_SCALE) * settle
                    val tx = 100f + (SceneMotion.SETTLE_CENTRE - 100f) * settle
                    withTransform({ translate(tx, tx); scale(sc, sc, pivot = Offset.Zero); translate(-100f, -100f) }) {
                        drawMoving(body, globe, shrink, tint)
                        drawMoving(base, litBase, shrink, tint)
                        if (pop > 0f) {
                            for (ray in SceneMorph.rays) {
                                val b = ray.getBounds()
                                scale(k, k, pivot = b.center) { drawPath(ray, tint) }
                            }
                        }
                    }
                }
            }
        }
        // The badge: the scene's icon knocked out of a squircle in the light's own colour, with a clear ring round it (the card's own colour).
        if (pop > 0f && k > 0f) {
            val unit = size / 200f
            val ring = unit * SceneCards.BADGE_RING
            val side = unit * SceneCards.BADGE_SIZE
            val outer = side + ring * 2
            val corner = unit * SceneCards.BADGE_RADIUS
            val half = outer / 2
            val c = unit * SceneCards.BADGE_CENTRE
            Box(
                Modifier.offset(c - half, c - half).size(outer).graphicsLayer { scaleX = k; scaleY = k }
                    .clip(RoundedCornerShape(corner + ring)).background(badgeInk),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(side).clip(RoundedCornerShape(corner)).background(tint), contentAlignment = Alignment.Center) {
                    HaIcon(sceneIcon, CdVectors.Info, badgeInk, side * 0.52f)
                }
            }
        }
    }
}

/** [from] drawn as it changes shape into [to] ([e] is 0 to 1): it scales about its own centre and its centre moves. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMoving(from: Path, to: Path, e: Float, tint: Color) {
    val a = from.getBounds()
    val b = to.getBounds()
    val m = SceneCards.between(SceneCards.Box2(a.center.x, a.center.y, a.width, a.height), SceneCards.Box2(b.center.x, b.center.y, b.width, b.height), e)
    val sx = if (a.width == 0f) 1f else m.w / a.width
    val sy = if (a.height == 0f) 1f else m.h / a.height
    withTransform({ translate(m.cx - sx * a.center.x, m.cy - sy * a.center.y); scale(sx, sy, pivot = Offset.Zero) }) { drawPath(from, tint) }
}

/** The name and the place under the scene card's icon: the scene big, the room or zone it went to small. */
@Composable
fun SceneCardBody(card: AssistantCard, ink: Color, soft: Color) {
    val f = card.fields
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(f.optString("name"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ink, textAlign = TextAlign.Center)
        if (f.optString("detail").isNotBlank()) Text(f.optString("detail"), style = MaterialTheme.typography.bodySmall, color = soft, textAlign = TextAlign.Center)
    }
}

/** The lights and the padlock on a "done" card: the same pieces as the scene card (mock-up signed off 2026-12-12), so these do not just crossfade. */
enum class RichDone(val ms: Int) {
    /** The ring fills in and shrinks to the lit bulb, then the rays pop out. */
    LightOn(1100),
    /** The rays go, the glass grows a little and its centre knocks out. */
    LightOff(900),
    /** The shackle pops down onto the fixed base. */
    Lock(1100),
    /** The shackle lifts off the base. */
    Unlock(1100);

    companion object {
        /** Which of these a swap is (by the icons it swaps), or null for any other swap. */
        fun of(motion: DoneMotion): RichDone? = (motion as? DoneMotion.Swap)?.let { s ->
            when (s.from to s.to) {
                "cd:bulb-off" to "cd:bulb-lit" -> LightOn
                "cd:bulb-lit" to "cd:bulb-off" -> LightOff
                "cd:lock-open" to "cd:lock" -> Lock
                "cd:lock" to "cd:lock-open" -> Unlock
                else -> null
            }
        }
    }
}

/** The numbers behind [RichDone]; pure, so they are tested without a phone. [u] is 0 to 1 through the motion. */
object RichMotion {
    private fun cl(x: Float) = x.coerceIn(0f, 1f)
    fun inOut(x: Float): Float { val v = cl(x); return if (v < 0.5f) 4f * v * v * v else 1f - Math.pow((-2.0 * v + 2.0), 3.0).toFloat() / 2f }
    /** A move that overshoots a little and settles (the same pop as the alarm's badge, a little stronger). */
    fun back(x: Float): Float { val v = cl(x); val c = 1.9f; val c3 = c + 1f; val t = v - 1f; return 1f + c3 * t * t * t + c * t * t }

    /** Where the light is: [shape] 0 is the unlit ring and 1 the lit bulb, [hole] how open the ring's centre is, [rays] how far the rays have popped. */
    data class Light(val shape: Float, val hole: Float, val rays: Float)
    fun lightOn(u: Float) = Light(inOut((u - 0.2f) / 0.45f), 1f - inOut(u / 0.3f), back((u - 0.62f) / 0.38f))
    fun lightOff(u: Float) = Light(1f - inOut((u - 0.2f) / 0.5f), back((u - 0.55f) / 0.45f), 1f - inOut(u / 0.35f))

    /** How far the padlock's shackle is lifted above the locked position, in the 200 grid (29 when open, 0 when locked). */
    const val LIFT = 29f
    fun lockLift(u: Float) = LIFT * (1f - back((cl(u) - 0.2f) / 0.6f))
}

/** One of the [RichDone] motions drawn at [progress] (0 to 1). */
@Composable
fun RichDoneIcon(kind: RichDone, tint: Color, size: Dp, progress: Float) {
    val globe = SceneMorph.globe; val litBase = SceneMorph.litBase; val outer = SceneMorph.ringOuter
    val inner = SceneMorph.ringInner; val ringBase = SceneMorph.ringBase; val lock = SceneMorph.lock
    if (globe == null || litBase == null || outer == null || inner == null || ringBase == null || lock == null) {
        HaIcon(if (kind == RichDone.LightOn) "cd:bulb-lit" else if (kind == RichDone.LightOff) "cd:bulb-off" else if (kind == RichDone.Lock) "cd:lock" else "cd:lock-open", CdVectors.Info, tint, size)
        return
    }
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension / 200f
        scale(s, s, pivot = Offset.Zero) {
            when (kind) {
                RichDone.LightOn, RichDone.LightOff -> {
                    val u = progress.coerceIn(0f, 1f)
                    val l = if (kind == RichDone.LightOn) RichMotion.lightOn(u) else RichMotion.lightOff(u)
                    if ((kind == RichDone.LightOff && u >= 1f) || (kind == RichDone.LightOn && u <= 0f)) {
                        // At rest the unlit bulb is the real icon: the ring (its centre cut out) and its base.
                        drawPath(Path().apply { addPath(outer); addPath(inner); fillType = PathFillType.EvenOdd }, tint)
                        drawPath(ringBase, tint)
                    } else drawLight(l, tint, globe, litBase, outer, inner, ringBase)
                }
                else -> {
                    val u = if (kind == RichDone.Lock) progress else 1f - progress
                    if (u >= 1f) drawPath(lock, tint) else drawShackle(lock, RichMotion.lockLift(u), tint)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLight(l: RichMotion.Light, tint: Color, globe: Path, litBase: Path, outer: Path, inner: Path, ringBase: Path) {
    val g = globe.getBounds(); val o = outer.getBounds(); val lb = litBase.getBounds(); val rb = ringBase.getBounds()
    val e = l.shape
    // The glass: the lit globe scaled up to the ring's outside (0) or as it is (1), with the ring's centre knocked out of it.
    val gb = SceneCards.between(SceneCards.Box2(o.center.x, o.center.y, o.width, o.height), SceneCards.Box2(g.center.x, g.center.y, g.width, g.height), e)
    val bb = SceneCards.between(SceneCards.Box2(rb.center.x, rb.center.y, rb.width, rb.height), SceneCards.Box2(lb.center.x, lb.center.y, lb.width, lb.height), e)
    drawIntoCanvas { canvas ->
        val paint = androidx.compose.ui.graphics.Paint()
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(-40f, -40f, 240f, 240f), paint)
        withTransform({ boxTransform(g, gb) }) { drawPath(globe, tint) }
        if (l.hole > 0.001f) {
            val c = inner.getBounds().center
            withTransform({ translate(c.x, c.y); scale(l.hole, l.hole, pivot = Offset.Zero); translate(-c.x, -c.y) }) { drawPath(inner, Color.Black, blendMode = androidx.compose.ui.graphics.BlendMode.Clear) }
        }
        canvas.restore()
    }
    withTransform({ boxTransform(lb, bb) }) { drawPath(litBase, tint) }
    if (l.rays > 0.001f) for (ray in SceneMorph.rays) {
        val c = ray.getBounds().center
        withTransform({ translate(c.x, c.y); scale(l.rays, l.rays, pivot = Offset.Zero); translate(-c.x, -c.y) }) { drawPath(ray, tint) }
    }
}

/** Moves and stretches what is drawn in [from] so it fills [to]. */
private fun androidx.compose.ui.graphics.drawscope.DrawTransform.boxTransform(from: androidx.compose.ui.geometry.Rect, to: SceneCards.Box2) {
    val sx = if (from.width == 0f) 1f else to.w / from.width
    val sy = if (from.height == 0f) 1f else to.h / from.height
    translate(to.cx - sx * from.center.x, to.cy - sy * from.center.y)
    scale(sx, sy, pivot = Offset.Zero)
}

/** The padlock with its shackle [lift] above the locked position: the base is the real locked icon below the shackle line and never moves; the shackle (right leg in the base, left end shorter and rounded, long enough to slide into the base and blend in) is drawn over it. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShackle(lock: Path, lift: Float, tint: Color) {
    clipRect(left = -40f, top = 90.4f, right = 240f, bottom = 240f) { drawPath(lock, tint) }
    val cy = 73f - lift
    val shackle = Path().apply {
        moveTo(64f, 100f); lineTo(64f, cy)
        arcTo(androidx.compose.ui.geometry.Rect(64f, cy - 36f, 136f, cy + 36f), 180f, 180f, false)
        lineTo(136f, cy + 24f)
    }
    withTransform({ translate(200f, 0f); scale(-1f, 1f, pivot = Offset.Zero) }) {
        drawPath(shackle, tint, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 24f))
        drawCircle(tint, radius = 12f, center = Offset(136f, cy + 24f))
    }
}
