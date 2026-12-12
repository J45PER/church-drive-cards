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
