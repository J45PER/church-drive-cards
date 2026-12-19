package com.churchdrive.app.ui

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import com.churchdrive.app.ha.BackgroundHook
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** The Background setting (docs/BACKGROUNDS.md): a page design, where the wash of colour comes from, and how strong each is. */
data class BackgroundSetting(
    val design: String = "none",
    val source: String = "page",
    val sample: String = "teal",
    val colour: Int = 25,
    val strength: Int = 16,
    /** The design's opacity as a level, 1 to 10: level 10 is 5% and level 1 is 0.5% (more than that is too much). Replaces [strength], which older apps still read. */
    val level: Int = 4,
    /** The person's slug, for "My colour" (their palette `person_<slug>`). */
    val person: String = "",
    /** The one-time walkthrough has been done or skipped. True until the house says otherwise (an older house doesn't know it, so nothing is shown). */
    val walkthroughSeen: Boolean = true,
    /** The picture in the profile button: "none" (the initial), "upload" (their own photo) or a premade avatar id (design/clive/avatars.json). */
    val avatar: String = "none",
) {
    /** Nothing is drawn: no design and no colour. */
    val off: Boolean get() = design == "none" && source == "none"

    fun toJson(): JSONObject = JSONObject().put("design", design).put("source", source).put("sample", sample).put("colour", colour).put("strength", strength).put("level", level).put("person", person).put("walkthrough_seen", walkthroughSeen).put("avatar", avatar)

    companion object {
        val COLOUR_RANGE = 10..40
        val STRENGTH_RANGE = 4..40
        val LEVEL_RANGE = 1..10
        val SOURCES = listOf("none" to "None", "page" to "App colours", "user" to "My colour", "sample" to "Sample")
        val SAMPLES = listOf("indigo", "purple", "green", "blue", "red", "amber", "orange", "teal", "lime", "coral")

        fun parse(o: JSONObject?): BackgroundSetting? {
            o ?: return null
            if (!o.has("design")) return null
            return BackgroundSetting(
                design = o.optString("design", "none"), source = o.optString("source", "page"), sample = o.optString("sample", "teal"),
                colour = o.optInt("colour", 25).coerceIn(COLOUR_RANGE), strength = o.optInt("strength", 16).coerceIn(STRENGTH_RANGE), level = o.optInt("level", 4).coerceIn(LEVEL_RANGE), person = o.optString("person", ""), walkthroughSeen = o.optBoolean("walkthrough_seen", true), avatar = o.optString("avatar", "none").ifBlank { "none" },
            )
        }
    }
}

/** One drawing of a design: its own size and the shapes as path data with an opacity (drawn in the page ink over the background colour). */
class BackgroundArt(val w: Float, val h: Float, val shapes: List<Pair<String, Float>>) {
    /** The most opaque shape, so a level means the same on every design: the strongest part of it is level x 0.5%. */
    val maxOpacity: Float = shapes.maxOfOrNull { it.second }?.takeIf { it > 0f } ?: 0.1f
}

class BackgroundDesign(val id: String, val name: String, val phone: BackgroundArt, val wide: BackgroundArt)

/**
 * The person's Background: the setting (kept in the house and on the phone) and the designs (served as `backgrounds.json`, like [LiveLogos]). Off until a design or a colour
 * is chosen, so nothing looks different before then. [ChurchDriveTheme] draws it behind every app's pages.
 */
object LiveBackgrounds {
    private const val FILE = "served-backgrounds.json"
    private const val PREFS = "church_drive_live_backgrounds"
    private const val REVISION = "revision"
    private const val SETTING = "setting"

    val setting = mutableStateOf(BackgroundSetting())
    val designs = mutableStateOf<List<BackgroundDesign>>(emptyList())
    /** The tone of the page showing, which "App colours" uses (a page sets it with [UsesBackgroundTone]); Indigo when no page says. */
    val tone = mutableStateOf<Tone?>(null)
    /** The person's own photo for the profile button (when their avatar is "upload"), kept on the phone. */
    val photo = mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    private const val PHOTO_FILE = "avatar-photo.jpg"

    private val http by lazy { OkHttpClient() }
    @Volatile private var loading = false

    private fun art(o: JSONObject?): BackgroundArt? {
        o ?: return null
        val list = o.optJSONArray("shapes") ?: return null
        val shapes = (0 until list.length()).mapNotNull { i -> list.optJSONArray(i)?.let { s -> s.optString(0).takeIf { it.startsWith("M") }?.let { it to s.optDouble(1, 0.1).toFloat() } } }
        return if (shapes.isEmpty()) null else BackgroundArt(o.optDouble("w", 200.0).toFloat(), o.optDouble("h", 400.0).toFloat(), shapes)
    }

    /** The designs of a served `backgrounds.json`, or null when it is not that. */
    fun parse(text: String): List<BackgroundDesign>? {
        val list = JSONObject(text).optJSONArray("designs") ?: return null
        val out = (0 until list.length()).mapNotNull { i ->
            val d = list.optJSONObject(i) ?: return@mapNotNull null
            val phone = art(d.optJSONObject("phone")) ?: return@mapNotNull null
            val wide = art(d.optJSONObject("wide")) ?: phone
            BackgroundDesign(d.optString("id"), d.optString("name", d.optString("id")), phone, wide)
        }.filter { it.id.isNotEmpty() }
        return out.takeIf { it.isNotEmpty() }
    }

    private fun use(text: String): Boolean {
        val parsed = runCatching { parse(text) }.getOrNull() ?: return false
        designs.value = parsed
        return true
    }

    /** The last setting and designs kept on the phone, and where the connection delivers a fresh setting. Called once at start-up. */
    fun load(context: Context) {
        val app = context.applicationContext
        BackgroundHook.onPhoto = { b64 -> usePhoto(app, b64) }
        BackgroundHook.onSetting = { o -> BackgroundSetting.parse(o)?.let { remember(app, it) } }
        runCatching { BackgroundSetting.parse(JSONObject(app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SETTING, "") ?: ""))?.let { setting.value = it } }
        runCatching { File(app.filesDir, PHOTO_FILE).takeIf { it.isFile }?.readBytes()?.let { decode(it) }?.let { photo.value = it } }
        if (designs.value.isNotEmpty() || loading) return
        loading = true
        Thread {
            runCatching { File(app.filesDir, FILE).takeIf { it.isFile }?.readText() }.getOrNull()?.let { use(it) }
            loading = false
        }.start()
    }

    private fun decode(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? =
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()

    /** The photo the house sent (base64 JPEG): shown and kept on the phone. */
    private fun usePhoto(app: Context, base64: String) {
        val bytes = runCatching { android.util.Base64.decode(base64, android.util.Base64.DEFAULT) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return
        decode(bytes)?.let { photo.value = it }
        runCatching { File(app.filesDir, PHOTO_FILE).writeBytes(bytes) }
    }

    /** Makes [picture] (cropped square from its middle) the person's avatar: shown at once and sent to the house, which keeps it against the person. */
    fun savePhoto(context: Context, api: HaApi, picture: android.graphics.Bitmap) {
        val app = context.applicationContext
        val side = minOf(picture.width, picture.height)
        val square = android.graphics.Bitmap.createBitmap(picture, (picture.width - side) / 2, (picture.height - side) / 2, side, side)
        val small = android.graphics.Bitmap.createScaledBitmap(square, 256, 256, true)
        val out = java.io.ByteArrayOutputStream()
        small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
        val bytes = out.toByteArray()
        val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        usePhoto(app, base64)
        remember(app, setting.value.copy(avatar = "upload"))
        api.request("church_drive/avatar/set", JSONObject().put("image", base64)) { r -> (r as? JSONObject)?.let { BackgroundSetting.parse(it) }?.let { remember(app, it) } }
    }

    /** Chooses a premade avatar ("none" goes back to the initial): shown at once, then settled by the house's answer. */
    fun saveAvatar(context: Context, api: HaApi, id: String) {
        val app = context.applicationContext
        remember(app, setting.value.copy(avatar = id))
        api.request("church_drive/background/set", JSONObject().put("avatar", id)) { r -> (r as? JSONObject)?.let { BackgroundSetting.parse(it) }?.let { remember(app, it) } }
    }

    private fun remember(app: Context, s: BackgroundSetting) {
        setting.value = s
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(SETTING, s.toJson().toString()).apply()
    }

    /** Asks the house to change the setting (a field at a time); it shows at once and the house's answer settles it. */
    fun save(context: Context, api: HaApi, patch: BackgroundSetting, markWalkthroughSeen: Boolean = false) {
        val app = context.applicationContext
        val next = if (markWalkthroughSeen) patch.copy(walkthroughSeen = true) else patch
        remember(app, next)
        val params = JSONObject().put("design", patch.design).put("source", patch.source).put("sample", patch.sample).put("colour", patch.colour).put("strength", patch.strength).put("level", patch.level)
        if (markWalkthroughSeen) params.put("walkthrough_seen", true)
        api.request("church_drive/background/set", params) { r -> (r as? JSONObject)?.let { BackgroundSetting.parse(it) }?.let { remember(app, it) } }
    }

    /** What Home Assistant said about the design ([design] is its `church_drive/design` answer): download the file only when its checksum is not the one kept. */
    fun update(context: Context, design: JSONObject, baseUrl: String, token: String) {
        val file = design.optJSONObject("files")?.optJSONObject("backgrounds") ?: return
        val sha = file.optString("sha256").takeIf { it.isNotEmpty() } ?: return
        val path = file.optString("url").takeIf { it.startsWith("/") } ?: return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(REVISION, null) == sha && designs.value.isNotEmpty()) return
        Thread {
            // A download that fails (a weak signal, the house still starting) is tried again a few times, then left until the next connection.
            var text: String? = null
            for (wait in longArrayOf(0, 5_000, 15_000, 45_000)) {
                if (wait > 0) Thread.sleep(wait)
                text = runCatching {
                    val request = Request.Builder().url(baseUrl.trim().trimEnd('/') + path).header("Authorization", "Bearer $token").build()
                    http.newCall(request).execute().use { r -> if (r.isSuccessful) r.body?.string() else null }
                }.getOrNull()
                if (text != null && use(text)) break
                text = null
            }
            if (text == null) return@Thread
            runCatching {
                val tmp = File(app.filesDir, "$FILE.tmp")
                tmp.writeText(text)
                tmp.renameTo(File(app.filesDir, FILE))
                prefs.edit().putString(REVISION, sha).apply()
            }
        }.start()
    }

    /** For tests. */
    fun useForTest(text: String): Boolean = use(text)
    fun clearForTest() { designs.value = emptyList(); setting.value = BackgroundSetting(); tone.value = null }
}

private val SAMPLE_COLOURS = mapOf(
    "indigo" to 0xFF6366F1, "purple" to 0xFFA855F7, "green" to 0xFF22C55E, "blue" to 0xFF3B82F6, "red" to 0xFFEF4444,
    "amber" to 0xFFF59E0B, "orange" to 0xFFF97316, "teal" to 0xFF14B8A6, "lime" to 0xFF84CC16, "coral" to 0xFFFB7185,
)

/**
 * The colours of the wash for a setting: one for a sample or a person, and for "App colours" the showing page's own tone (so Lights are amber, Security follows the alarm,
 * Climate follows heating or cooling), as a soft wash of its strong colour and its card colour.
 */
fun backgroundWash(s: BackgroundSetting, tone: Tone?): List<Color> = when (s.source) {
    "none" -> emptyList()
    "sample" -> listOf(Color(SAMPLE_COLOURS[s.sample] ?: SAMPLE_COLOURS.getValue("teal")))
    "user" -> toneForKey("person_${s.person.removePrefix("person.")}")?.let { listOf(toneColorsFor(it, false).accent) } ?: listOf(Color(SAMPLE_COLOURS.getValue("teal")))
    else -> toneColorsFor(tone ?: Tone.Indigo, false).let { listOf(it.accent, it.container, it.accent) }
}

/** The colour of a sample, for its tile in the Background page. */
fun backgroundSampleColour(name: String): Color = Color(SAMPLE_COLOURS[name] ?: SAMPLE_COLOURS.getValue("teal"))

/** Tells the layer which tone the showing page has, so "App colours" follows it. Give it the live tone (the alarm's, the heating's) for a page that has one. */
@Composable
fun UsesBackgroundTone(tone: Tone) {
    androidx.compose.runtime.DisposableEffect(tone) {
        val before = LiveBackgrounds.tone.value
        LiveBackgrounds.tone.value = tone
        onDispose { if (LiveBackgrounds.tone.value == tone) LiveBackgrounds.tone.value = before }
    }
}

/** True when a page's own fill should be see-through so the Background shows: use as a root Surface's colour. */
@Composable
fun pageColour(): Color = if (LiveBackgrounds.setting.value.off) MaterialTheme.colorScheme.background else Color.Transparent

private fun BackgroundArt.paths(): List<Pair<Path, Float>> = shapes.map { (d, o) -> PathParser().parsePathString(d).toPath() to o }

/**
 * The Background: the page colour, a slow drifting wash of the chosen colours, and the design as one picture covering the page (the wide drawing on a wide screen),
 * drawn in the page ink at the design's strength. Draws nothing when the setting is off.
 */
@Composable
fun BackgroundLayer(modifier: Modifier = Modifier) {
    val s = LiveBackgrounds.setting.value
    if (s.off) return
    val tone = LiveBackgrounds.tone.value
    val base = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val wash = backgroundWash(s, tone)
    val design = LiveBackgrounds.designs.value.firstOrNull { it.id == s.design }
    val drift = rememberInfiniteTransition(label = "background").animateFloat(0f, 1f, infiniteRepeatable(tween(45_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    // The parsed shapes are kept in a plain holder (not state): writing state while drawing would redraw for ever.
    val art = remember { arrayOfNulls<Pair<String, List<Pair<Path, Float>>>>(1) }
    Canvas(modifier.fillMaxSize()) {
        drawRect(base)
        val a = s.colour / 100f
        val t = drift.value
        wash.forEachIndexed { i, c ->
            val k = if (wash.size == 1) i + 1 else i
            // Each colour is a soft blob that wanders a little around its own corner.
            val cx = size.width * (listOf(0.15f, 0.85f, 0.5f)[k % 3] + (if (i % 2 == 0) 0.08f else -0.08f) * (t - 0.5f))
            val cy = size.height * (listOf(0.1f, 0.55f, 0.95f)[k % 3] + (if (i % 2 == 0) -0.06f else 0.06f) * (t - 0.5f))
            val r = maxOf(size.width, size.height) * 0.75f
            drawRect(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center = Offset(cx, cy), radius = r))
        }
        if (design != null) {
            val shape = if (size.width > size.height) design.wide else design.phone
            val key = design.id + if (shape === design.wide) "w" else "p"
            val paths = art[0]?.takeIf { it.first == key }?.second ?: shape.paths().also { art[0] = key to it }
            drawBackgroundArt(shape, paths, ink, (s.level * 0.005f) / shape.maxOpacity)
        }
    }
}


/** A design drawn as one picture covering the draw area (cropped, never repeated); [strength] scales each shape's own opacity (1 = as drawn). */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBackgroundArt(shape: BackgroundArt, paths: List<Pair<Path, Float>>, ink: Color, strength: Float) {
    val scale = maxOf(size.width / shape.w, size.height / shape.h)
    val dx = (size.width - shape.w * scale) / 2f
    val dy = (size.height - shape.h * scale) / 2f
    withTransform({ translate(dx, dy); scale(scale, scale, Offset.Zero) }) {
        paths.forEach { (p, o) -> drawPath(p, ink, alpha = (o * strength).coerceIn(0f, 1f)) }
    }
}

/** A design's path objects, parsed once per design and size. */
@Composable
fun rememberBackgroundPaths(art: BackgroundArt?): List<Pair<Path, Float>> = remember(art) { art?.paths().orEmpty() }
