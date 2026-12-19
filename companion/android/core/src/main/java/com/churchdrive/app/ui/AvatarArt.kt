package com.churchdrive.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import org.json.JSONObject

/** One drawn piece of an avatar: path data with a colour token, drawn on a 100 x 100 badge (design/clive/avatars.json, made by tools/gen-avatars.mjs). */
class AvatarShape(
    val path: String, val fill: String?, val stroke: String?, val strokeWidth: Float, val cap: String?, val join: String?,
    val opacity: Float, val clips: List<String>, val tx: Float, val ty: Float, val scale: Float,
)

class AvatarDrawing(val id: String, val name: String, val group: String, val shapes: List<AvatarShape>)

/**
 * The sixteen premade avatars (the Personalisation page): drawn on a badge from a person's own five palette colours (Colour, Dark, Accent, Light, Deep),
 * so every person's set looks like theirs. The drawings are read once from the app's assets.
 */
object AvatarArt {
    @Volatile private var drawings: List<AvatarDrawing>? = null

    fun parse(text: String): List<AvatarDrawing> {
        val list = JSONObject(text).optJSONArray("avatars") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            val a = list.optJSONObject(i) ?: return@mapNotNull null
            val shapes = a.optJSONArray("shapes") ?: return@mapNotNull null
            AvatarDrawing(a.optString("id"), a.optString("name"), a.optString("group"), (0 until shapes.length()).mapNotNull { j ->
                val s = shapes.optJSONObject(j) ?: return@mapNotNull null
                val t = s.optJSONArray("t")
                val k = s.optJSONArray("k")
                AvatarShape(
                    s.optString("d"), s.optString("f").takeIf { it.isNotEmpty() }, s.optString("s").takeIf { it.isNotEmpty() }, s.optDouble("w", 1.0).toFloat(),
                    s.optString("c").takeIf { it.isNotEmpty() }, s.optString("j").takeIf { it.isNotEmpty() }, s.optDouble("o", 1.0).toFloat(),
                    (0 until (k?.length() ?: 0)).map { k!!.optString(it) },
                    t?.optDouble(0, 0.0)?.toFloat() ?: 0f, t?.optDouble(1, 0.0)?.toFloat() ?: 0f, t?.optDouble(2, 1.0)?.toFloat() ?: 1f,
                )
            })
        }
    }

    fun all(context: Context): List<AvatarDrawing> = drawings ?: runCatching {
        parse(context.applicationContext.assets.open("avatars.json").bufferedReader().use { it.readText() })
    }.getOrDefault(emptyList()).also { drawings = it }

    /** A colour token of the drawing: "@2" is the person's third colour, "~dk0.2" / "~lt0.4" darken or lighten it, "#RRGGBB" is a plain colour. */
    fun colour(token: String, palette: List<Color>): Color {
        val base = token.substringBefore('~')
        val c = if (base.startsWith("@")) palette.getOrElse(base.drop(1).toIntOrNull() ?: 0) { Color.Gray } else runCatching { Color(android.graphics.Color.parseColor(base)) }.getOrDefault(Color.Gray)
        val tweak = token.substringAfter('~', "")
        val amount = tweak.drop(2).toFloatOrNull() ?: return c
        return when {
            tweak.startsWith("dk") -> lerp(c, Color.Black, amount)
            tweak.startsWith("lt") -> lerp(c, Color.White, amount)
            else -> c
        }
    }

    /** The person's five colours (Colour, Dark, Accent, Light, Deep) from the Manager palette `person_<slug>`; [person] is the entity id (`person.jamie`) or the slug. */
    fun palette(person: String): List<Color> {
        val slug = person.removePrefix("person.")
        val set = LiveColours.resolve(CliveColours.byKey["person_$slug"] ?: CliveColours.TodoHouse)
        return listOf(set.colour, set.dark, set.accent, set.light, set.deep)
    }
}

/** Draws one avatar over the whole of this scope, clipped to a circle. */
fun DrawScope.drawAvatar(drawing: AvatarDrawing, palette: List<Color>) {
    val k = size.minDimension / 100f
    val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)) }
    clipPath(circle) {
        withTransform({ scale(k, k, androidx.compose.ui.geometry.Offset.Zero) }) {
            drawing.shapes.forEach { s ->
                withTransform({ translate(s.tx, s.ty); scale(s.scale, s.scale, androidx.compose.ui.geometry.Offset.Zero) }) {
                    fun paint() {
                        val path = PathParser().parsePathString(s.path).toPath()
                        s.fill?.let { drawPath(path, AvatarArt.colour(it, palette), alpha = s.opacity) }
                        s.stroke?.let {
                            drawPath(
                                path, AvatarArt.colour(it, palette), alpha = s.opacity,
                                style = Stroke(
                                    width = s.strokeWidth,
                                    cap = when (s.cap) { "round" -> StrokeCap.Round; "square" -> StrokeCap.Square; else -> StrokeCap.Butt },
                                    join = when (s.join) { "round" -> StrokeJoin.Round; "bevel" -> StrokeJoin.Bevel; else -> StrokeJoin.Miter },
                                ),
                            )
                        }
                    }
                    fun clipped(rest: List<String>) {
                        if (rest.isEmpty()) paint() else clipPath(PathParser().parsePathString(rest.first()).toPath()) { clipped(rest.drop(1)) }
                    }
                    clipped(s.clips)
                }
            }
        }
    }
}

/** A premade avatar as a round picture of [size]. */
@Composable
fun AvatarBadge(drawing: AvatarDrawing, palette: List<Color>, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawAvatar(drawing, palette) }
}

/**
 * The round profile picture used in every app: the person's avatar when they chose one (a premade drawing or their own photo), otherwise their initial
 * on [fallback] in [ink]. [person] is the person's entity id (`person.jamie`), which gives the colours of a premade avatar.
 */
@Composable
fun AvatarCircle(name: String?, size: Dp, fallback: Color, ink: Color, textSize: TextUnit, modifier: Modifier = Modifier) {
    val setting = LiveBackgrounds.setting.value
    val context = LocalContext.current
    val drawing = remember(setting.avatar) { if (setting.avatar == "none" || setting.avatar == "upload") null else AvatarArt.all(context).firstOrNull { it.id == setting.avatar } }
    val photo = if (setting.avatar == "upload") LiveBackgrounds.photo.value else null
    when {
        photo != null -> Image(photo, null, modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
        drawing != null -> AvatarBadge(drawing, AvatarArt.palette(setting.person), size, modifier)
        else -> Box(modifier.size(size).background(fallback, CircleShape), contentAlignment = Alignment.Center) {
            Text(name?.trim()?.firstOrNull()?.uppercase() ?: "?", color = ink, fontSize = textSize, fontWeight = FontWeight.Normal, style = MaterialTheme.typography.titleMedium)
        }
    }
}
