package com.churchdrive.app.ui

import androidx.compose.runtime.compositionLocalOf
import com.churchdrive.app.ha.text
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** A scene's look chosen on the dashboards (the Scene Styles card on the Design Presets dashboard). */
data class SceneStyle(val colours: List<Int>, val icon: String?)

/** A scene in Church Drive's library: its colours (colour scenes), or colour temperature or colour (white scenes). */
data class LibraryScene(
    val key: String,
    val name: String,
    val hex: List<Int>,
    val kelvin: Int?,
    val xy: Pair<Double, Double>?,
    val icon: String?,
    val dynamic: Boolean,
    /** Made in the app or the Scene Builder (it can be changed and deleted), not one of the built-in scenes. */
    val custom: Boolean = false,
    /** Brightness as a percentage, for a colour scene. */
    val brightnessPct: Int? = null,
    /** The icon someone chose for the scene (it wins over a dashboard style's), and its colour: "white" or "black", or null for automatic. */
    val lookIcon: String? = null,
    val ink: String? = null,
)

/**
 * Where a scene tile gets its colours and icon, in the order the dashboard cards use: the look set in the
 * Scene Styles card, then the scene's own colours from the library. So a new scene, including one built in
 * the Scene Builder, looks right without the app being updated. Colours are ARGB ints.
 */
class SceneLooks(val library: Map<String, LibraryScene>, val styles: Map<String, SceneStyle>) {
    private fun lookup(key: String, name: String): LibraryScene? =
        library[key] ?: library.values.firstOrNull { sceneKey(it.name) == sceneKey(name) }

    /** A style's or the library's own colours for the scene, or null when neither has any. */
    fun colours(key: String, name: String): List<Int>? {
        styles[sceneKey(name)]?.colours?.takeIf { it.isNotEmpty() }?.let { return pair(it) }
        val scene = lookup(key, name) ?: return null
        if (scene.hex.isNotEmpty()) return pair(scene.hex)
        return null
    }

    /** A gradient for a white scene, from its colour temperature or colour: a lighter and a deeper shade. */
    fun whiteColours(key: String, name: String): List<Int>? {
        val scene = lookup(key, name) ?: return null
        val base = scene.kelvin?.let { kelvinToRgb(it) } ?: scene.xy?.let { xyToRgb(it.first, it.second) } ?: return null
        return listOf(shade(base, 1.0), shade(base, 0.55))
    }

    /** Whether the scene plays animated (a dynamic Hue scene) rather than a still look. */
    fun isDynamic(key: String, name: String): Boolean = lookup(key, name)?.dynamic == true

    fun icon(key: String, name: String): String? = lookup(key, name)?.lookIcon ?: styles[sceneKey(name)]?.icon ?: lookup(key, name)?.icon

    /** Whether a scene's icon and name are dark (true) or white (false) because someone chose it, or null to pick by the colours. */
    fun darkInk(key: String, name: String): Boolean? = when (lookup(key, name)?.ink) { "black" -> true; "white" -> false; else -> null }

    companion object {
        val Empty = SceneLooks(emptyMap(), emptyMap())

        /** "Natural light 2" -> "natural light": how the cards match a style to a scene. */
        fun sceneKey(name: String) = name.lowercase().replace(Regex("\\s+\\d+$"), "").trim()

        fun parse(libraryResult: Any?, dashboard: JSONObject?): SceneLooks {
            val library = (libraryResult as? JSONObject)?.optJSONArray("scenes")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { libraryScene(it) }
            }.orEmpty().associateBy { it.key }
            return SceneLooks(library, styles(dashboard))
        }

        private fun libraryScene(o: JSONObject): LibraryScene? {
            val key = o.optString("key").takeIf { it.isNotBlank() } ?: return null
            val hex = o.optJSONArray("hex")?.let { a -> (0 until a.length()).mapNotNull { parseColour(a.opt(it)) } }.orEmpty()
            val xy = o.optJSONArray("xy_color")?.takeIf { it.length() == 2 }?.let { it.optDouble(0) to it.optDouble(1) }
            return LibraryScene(
                key, o.optString("name", key), hex,
                kelvin = if (o.has("color_temp_kelvin")) o.optInt("color_temp_kelvin") else null,
                xy = xy,
                icon = o.text("icon"),
                dynamic = o.optBoolean("dynamic", false),
                custom = o.optBoolean("custom", false),
                brightnessPct = if (o.has("brightness")) (o.optInt("brightness") * 100 / 255.0).toInt().coerceIn(1, 100) else null,
                lookIcon = o.text("look_icon"),
                ink = o.text("ink")?.takeIf { it == "white" || it == "black" },
            )
        }

        private fun styles(dashboard: JSONObject?): Map<String, SceneStyle> {
            val out = mutableMapOf<String, SceneStyle>()
            fun walk(node: Any?) {
                when (node) {
                    is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i))
                    is JSONObject -> {
                        if (Regex("custom:scene-styles-card(-beta)?").matches(node.optString("type"))) {
                            val list = node.optJSONArray("styles")
                            for (i in 0 until (list?.length() ?: 0)) {
                                val s = list?.optJSONObject(i) ?: continue
                                val name = s.text("scene") ?: continue
                                val colours = listOf("colour_1", "colour_2", "colour_3").mapNotNull { parseColour(s.opt(it)) }
                                val icon = s.text("icon")
                                // The released card wins over a beta one, as in the cards.
                                if (colours.isNotEmpty() || icon != null) out.putIfAbsent(sceneKey(name), SceneStyle(colours, icon))
                            }
                        } else node.keys().forEach { walk(node.opt(it)) }
                    }
                }
            }
            walk(dashboard)
            return out
        }

        /** "#rrggbb", "#rgb" or [r, g, b] to an ARGB int. */
        fun parseColour(v: Any?): Int? = when (v) {
            is String -> {
                val h = v.trim().removePrefix("#")
                val full = if (h.length == 3) h.map { "$it$it" }.joinToString("") else h
                if (full.length == 6) full.toIntOrNull(16)?.let { 0xFF000000.toInt() or it } else null
            }
            is JSONArray -> if (v.length() >= 3) argb(v.optInt(0), v.optInt(1), v.optInt(2)) else null
            else -> null
        }

        /** Relative luminance of an ARGB colour (WCAG), 0 black to 1 white. */
        fun luminance(c: Int): Double {
            fun lin(v: Int): Double {
                val s = v / 255.0
                return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * lin(c shr 16 and 0xFF) + 0.7152 * lin(c shr 8 and 0xFF) + 0.0722 * lin(c and 0xFF)
        }

        /** The colour in the middle of an evenly spaced gradient (where a tile's icon and name sit), blended in sRGB. */
        fun middleColour(colours: List<Int>): Int {
            if (colours.size == 1) return colours[0]
            val n = colours.size - 1
            val t = 0.5 * n
            val i = min(t.toInt(), n - 1)
            val f = t - i
            fun channel(shift: Int): Int {
                val a = colours[i] shr shift and 0xFF
                val b = colours[i + 1] shr shift and 0xFF
                return (a + (b - a) * f).roundToInt()
            }
            return argb(channel(16), channel(8), channel(0))
        }

        /**
         * Whether dark text reads better than white on a tile with these colours. It's judged on the colour
         * in the middle of the gradient, where the text actually is, not the average (a scene that's orange,
         * purple and blue has a purple middle and wants white). The line is 0.32 luminance, higher than plain
         * contrast maths (0.18) because saturated blues and purples look darker than the maths says. Tuned on
         * the real library: Bright, Relax, Soho, Ruby glow and Phantom get dark text; Dimmed, Nightlight and
         * Cyber Fidelity keep white.
         */
        fun darkInkOn(colours: List<Int>): Boolean = luminance(middleColour(colours)) > 0.32

        private fun pair(c: List<Int>) = if (c.size == 1) listOf(c[0], c[0]) else c

        private fun argb(r: Int, g: Int, b: Int) =
            (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

        private fun shade(c: Int, by: Double): Int = argb(
            ((c shr 16 and 0xFF) * by).roundToInt(), ((c shr 8 and 0xFF) * by).roundToInt(), ((c and 0xFF) * by).roundToInt(),
        )

        /** A colour temperature as an sRGB colour (Tanner Helland's approximation). */
        fun kelvinToRgb(kelvin: Int): Int {
            val t = kelvin.coerceIn(1000, 40000) / 100.0
            val r = if (t <= 66) 255.0 else 329.698727446 * (t - 60).pow(-0.1332047592)
            val g = if (t <= 66) 99.4708025861 * ln(t) - 161.1195681661 else 288.1221695283 * (t - 60).pow(-0.0755148492)
            val b = if (t >= 66) 255.0 else if (t <= 19) 0.0 else 138.5177312231 * ln(t - 10) - 305.0447927307
            return argb(r.roundToInt(), g.roundToInt(), b.roundToInt())
        }

        /** A CIE xy colour as an sRGB colour at full brightness: the same sums as the integration's xy_to_hex. */
        fun xyToRgb(x: Double, yIn: Double): Int {
            val y = max(yIn, 1e-6)
            val bigX = x / y
            val bigZ = (1 - x - y) / y
            val r = bigX * 1.656492 - 0.354851 - bigZ * 0.255038
            val g = -bigX * 0.707196 + 1.655397 + bigZ * 0.036152
            val b = bigX * 0.051713 - 0.121364 + bigZ * 1.011530
            val top = max(max(r, g), max(b, 1e-6))
            fun gamma(v: Double): Int {
                val c = max(v / top, 0.0)
                val s = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
                return (min(s, 1.0) * 255).roundToInt()
            }
            return argb(gamma(r), gamma(g), gamma(b))
        }
    }
}

/** The scene looks for the whole app; set once in MainActivity. */
val LocalSceneLooks = compositionLocalOf { SceneLooks.Empty }
