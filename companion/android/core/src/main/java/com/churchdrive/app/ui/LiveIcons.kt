package com.churchdrive.app.ui

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/**
 * The house's own icons (`cd:` names) as Home Assistant serves them (`/church_drive/clive/icons.json`, made from design/clive/house-icons.json). An icon changed or added in
 * Home Assistant shows in the apps without an app update. The compiled-in drawings ([CdIcons], [CdCommon]) stay as the built-in copy: used until anything has been
 * downloaded, for a name the served file does not have, and for an icon whose served markup is not plain filled paths. The last file Home Assistant sent is kept on the phone
 * with its revision, so nothing changes offline or while the house restarts, and a file is downloaded again only when the design `revision` is not the one kept.
 */
object LiveIcons {
    private const val FILE = "served-icons.json"
    private const val PREFS = "church_drive_live_icons"
    private const val REVISION = "revision"

    @Volatile
    var served: Map<String, List<CdIcons.Shape>> = emptyMap()
        private set

    /** Read while drawing, so icons redraw when the served drawings arrive. */
    val version = mutableIntStateOf(0)

    private val http by lazy { OkHttpClient() }
    @Volatile private var loading = false

    private val GROUP = Regex("<g transform='translate\\(100 100\\) scale\\(([0-9.]+)\\) translate\\(-100 -100\\)'(?: opacity='([0-9.]+)')?>")
    private val PATH = Regex("<path(?: fill-rule='evenodd')? d='([^']+)'/>")

    /** The shapes of one icon's served markup, or null when it is anything but plain filled paths (optionally in a scale group with an opacity). */
    fun parseMarkup(p: String): List<CdIcons.Shape>? {
        val out = ArrayList<CdIcons.Shape>()
        var rest = p
        while (rest.isNotEmpty()) {
            var scale = 1f
            var alpha = 1f
            GROUP.find(rest)?.takeIf { it.range.first == 0 }?.let { g ->
                scale = g.groupValues[1].toFloat(); alpha = g.groupValues[2].takeIf { it.isNotEmpty() }?.toFloat() ?: 1f
                rest = rest.substring(g.range.last + 1)
            }
            val m = PATH.find(rest)?.takeIf { it.range.first == 0 } ?: return null
            out += CdIcons.Shape(m.groupValues[1], scale, alpha)
            rest = rest.substring(m.range.last + 1)
            if (rest.startsWith("</g>")) rest = rest.substring(4) else if (scale != 1f || alpha != 1f) return null
        }
        return out.takeIf { it.isNotEmpty() }
    }

    /** The `cd:` icons of a served `icons.json`, by name without the prefix. Icons whose markup is not understood are left out (the compiled one is used). */
    fun parse(text: String): Map<String, List<CdIcons.Shape>> {
        val icons = JSONObject(text).optJSONObject("icons") ?: return emptyMap()
        val out = HashMap<String, List<CdIcons.Shape>>()
        for (key in icons.keys()) {
            if (!key.startsWith("cd:")) continue
            val shapes = icons.optJSONObject(key)?.optString("p")?.let { parseMarkup(it) } ?: continue
            out[key.removePrefix("cd:")] = shapes
        }
        return out
    }

    private fun use(text: String): Boolean {
        val parsed = runCatching { parse(text) }.getOrDefault(emptyMap())
        if (parsed.isEmpty()) return false
        served = parsed
        version.intValue++
        return true
    }

    /** The last file kept on the phone, read off the main thread. Called once at start-up. */
    fun load(context: Context) {
        if (served.isNotEmpty() || loading) return
        loading = true
        val dir = context.applicationContext.filesDir
        Thread {
            runCatching { File(dir, FILE).takeIf { it.isFile }?.readText() }.getOrNull()?.let { use(it) }
            loading = false
        }.start()
    }

    /**
     * What Home Assistant said about the design ([design] is its `church_drive/design` answer): download the icons only when their revision (the file's checksum) is not the
     * one kept. A house older than 1.17.0 has no `files.icons.sha256` and changes nothing.
     */
    fun update(context: Context, design: JSONObject, baseUrl: String, token: String) {
        val file = design.optJSONObject("files")?.optJSONObject("icons") ?: return
        val sha = file.optString("sha256").takeIf { it.isNotEmpty() } ?: return
        val path = file.optString("url").takeIf { it.startsWith("/") } ?: return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(REVISION, null) == sha && served.isNotEmpty()) return
        Thread {
            val text = runCatching {
                val request = Request.Builder().url(baseUrl.trim().trimEnd('/') + path).header("Authorization", "Bearer $token").build()
                http.newCall(request).execute().use { r -> if (r.isSuccessful) r.body?.string() else null }
            }.getOrNull() ?: return@Thread
            if (!use(text)) return@Thread
            runCatching {
                val tmp = File(app.filesDir, "$FILE.tmp")
                tmp.writeText(text)
                tmp.renameTo(File(app.filesDir, FILE))
                prefs.edit().putString(REVISION, sha).apply()
            }
        }.start()
    }

    /** For tests: uses a served file without keeping it. */
    fun useForTest(text: String): Boolean = use(text)

    /** For tests: forgets the served drawings. */
    fun clearForTest() { served = emptyMap() }
}
