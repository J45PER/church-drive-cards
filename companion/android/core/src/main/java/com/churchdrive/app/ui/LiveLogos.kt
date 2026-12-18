package com.churchdrive.app.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/**
 * Our own logos and which make a model name belongs to, as Home Assistant serves them (`/church_drive/clive/logos.json`, made from design/clive/logos.json). A logo changed or
 * added in Home Assistant shows in the apps without an app update. The built-in copy ([OwnLogos], from assets/own-logos.json, and [CAR_MODEL_MAKES]) is used until anything has
 * been downloaded and for a name the served file does not have; a served logo wins over a built-in one. The last file Home Assistant sent is kept on the phone with its
 * revision, so nothing changes offline or while the house restarts, and a file is downloaded again only when its checksum is not the one kept.
 */
object LiveLogos {
    private const val FILE = "served-logos.json"
    private const val PREFS = "church_drive_live_logos"
    private const val REVISION = "revision"

    private val state = mutableStateOf<Served?>(null)
    class Served(val own: Map<String, String>, val carMakes: Map<String, String>)

    /** The served logos by name (read while drawing, so logos redraw when they arrive), or empty. */
    val own: Map<String, String> get() = state.value?.own.orEmpty()

    /** The make a model name stands for, from the served file, by lower-case first word. */
    val carMakes: Map<String, String> get() = state.value?.carMakes.orEmpty()

    private val http by lazy { OkHttpClient() }
    @Volatile private var loading = false

    /** The logos and car makes of a served `logos.json`, or null when it is not that. */
    fun parse(text: String): Served? {
        val o = JSONObject(text)
        val own = o.optJSONObject("own")?.let { l -> l.keys().asSequence().mapNotNull { k -> l.optString(k).takeIf { it.startsWith("M") }?.let { k to it } }.toMap() }.orEmpty()
        val makes = o.optJSONObject("car_makes")?.let { m -> m.keys().asSequence().mapNotNull { k -> m.optString(k).takeIf { it.isNotBlank() }?.let { k.lowercase() to it } }.toMap() }.orEmpty()
        return if (own.isEmpty() && makes.isEmpty()) null else Served(own, makes)
    }

    private fun use(text: String): Boolean {
        val parsed = runCatching { parse(text) }.getOrNull() ?: return false
        state.value = parsed
        return true
    }

    /** The last file kept on the phone, read off the main thread. Called once at start-up. */
    fun load(context: Context) {
        if (state.value != null || loading) return
        loading = true
        val dir = context.applicationContext.filesDir
        Thread {
            runCatching { File(dir, FILE).takeIf { it.isFile }?.readText() }.getOrNull()?.let { use(it) }
            loading = false
        }.start()
    }

    /** What Home Assistant said about the design ([design] is its `church_drive/design` answer): download the logos only when their checksum is not the one kept. A house older than the file has no `files.logos` and changes nothing. */
    fun update(context: Context, design: JSONObject, baseUrl: String, token: String) {
        val file = design.optJSONObject("files")?.optJSONObject("logos") ?: return
        val sha = file.optString("sha256").takeIf { it.isNotEmpty() } ?: return
        val path = file.optString("url").takeIf { it.startsWith("/") } ?: return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(REVISION, null) == sha && state.value != null) return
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

    /** For tests: forgets the served logos. */
    fun clearForTest() { state.value = null }
}
