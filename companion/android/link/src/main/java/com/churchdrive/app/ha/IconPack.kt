package com.churchdrive.app.ha

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * The `phu:` icons (the Hue-style set from the Custom Brand Icons HACS pack that Home Assistant
 * already serves). The pack is one JS file of icon names and SVG path data; it is fetched once
 * from the user's own Home Assistant and cached, so nothing is bundled and the app always shows
 * the same icon the dashboards do.
 */
object IconPack {
    private const val FILE = "custom-brand-icons.js"
    private const val FOLDER = "/hacsfiles/custom-brand-icons/"
    private const val PATH = FOLDER + "custom-brand-icons.js"
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    private const val REFRESH_MISSING_MS = 30L * 60 * 1000

    /** The whole pack once loaded; read by icons so they redraw when it arrives. */
    var text: String? by mutableStateOf(null)
        private set

    /** Counts the chunks that have arrived, so an icon that was waiting for its chunk is drawn again when it lands. */
    var revision: Int by mutableStateOf(0)
        private set

    private val http = OkHttpClient()

    // Since the pack's 2026.12.0 release it is a small loader (`MANIFEST`: icon name to chunk number, `CHUNKS`: the chunk files) and 33 chunk files that hold the
    // drawings (`export default {"name":[0,0,24,24,"path"]}`); before that it was one file with all of them. Both are read: the loader's chunks are fetched the first time
    // one of their icons is wanted, and kept on the phone.
    private var manifestOf: String? = null
    private var manifest: Map<String, Int> = emptyMap()
    private var chunkFiles: List<String> = emptyList()
    private val chunks = mutableMapOf<Int, String>()
    private val loading = java.util.Collections.synchronizedSet(mutableSetOf<Int>())

    /** The loader's manifest and chunk list, read from its text once for each text. */
    private fun readLoader(pack: String) {
        if (manifestOf === pack) return
        manifestOf = pack
        manifest = runCatching { parseManifest(pack) }.getOrDefault(emptyMap())
        chunkFiles = runCatching { parseChunks(pack) }.getOrDefault(emptyList())
    }

    /** `var MANIFEST = {"name":0,...}` in the loader: icon name to chunk number. Empty for the old single-file pack. */
    fun parseManifest(pack: String): Map<String, Int> {
        val at = pack.indexOf("MANIFEST = {")
        if (at < 0) return emptyMap()
        val start = pack.indexOf('{', at)
        val end = pack.indexOf('}', start)
        if (start < 0 || end < 0) return emptyMap()
        val json = org.json.JSONObject(pack.substring(start, end + 1))
        return json.keys().asSequence().associateWith { json.optInt(it, -1) }.filterValues { it >= 0 }
    }

    /** `var CHUNKS = ["cbi-0.js?v=…",...]` in the loader: the chunk files, by number. */
    fun parseChunks(pack: String): List<String> {
        val at = pack.indexOf("CHUNKS = [")
        if (at < 0) return emptyList()
        val start = pack.indexOf('[', at)
        val end = pack.indexOf(']', start)
        if (start < 0 || end < 0) return emptyList()
        val arr = org.json.JSONArray(pack.substring(start, end + 1))
        return (0 until arr.length()).map { arr.optString(it) }
    }

    private fun fetchChunk(index: Int) {
        val src = source ?: return
        val file = chunkFiles.getOrNull(index) ?: return
        if (!loading.add(index)) return
        src.scope.launch(Dispatchers.IO) {
            val local = File(src.dir, "cbi-" + file.replace('?', '-').replace('=', '-').replace('&', '-'))
            val body = (if (local.exists()) runCatching { local.readText() }.getOrNull() else null)
                ?: runCatching { get(src.baseUrl, src.token, FOLDER + file) }.getOrNull()?.also { runCatching { local.writeText(it) } }
            if (body != null) withContext(Dispatchers.Main) { chunks[index] = body; revision++ } else loading.remove(index)
        }
    }

    /**
     * Makes sure the pack's state exists before any screen is composed. If the first thing to touch [IconPack] is an icon in the
     * middle of drawing the screen, the state is created inside that drawing pass and the app crashes the next time it is read
     * ("Reading a state that was created after the snapshot was taken"). Called once at start-up.
     */
    fun prepare() = Unit

    private class Source(val scope: CoroutineScope, val dir: File, val baseUrl: String, val token: String)

    private var source: Source? = null
    private var lastRefreshAt = 0L

    fun load(scope: CoroutineScope, dir: File, baseUrl: String, token: String) {
        source = Source(scope, dir, baseUrl, token)
        if (text != null) return
        scope.launch(Dispatchers.IO) {
            val cached = File(dir, FILE)
            if (cached.exists()) text = runCatching { cached.readText() }.getOrNull()
            val stale = !cached.exists() || System.currentTimeMillis() - cached.lastModified() > MAX_AGE_MS
            if (stale) {
                val fresh = runCatching { download(baseUrl, token) }.getOrNull()
                if (fresh != null && isPack(fresh)) {
                    runCatching { cached.writeText(fresh) }
                    withContext(Dispatchers.Main) { text = fresh }
                }
            }
        }
    }

    /** Whether a download is the pack: the old single file (`var icons`) or the new loader (`MANIFEST = {`), and not an error page. */
    fun isPack(text: String): Boolean = text.contains("var icons") || text.contains("MANIFEST = {")

    private fun download(baseUrl: String, token: String): String? = get(baseUrl, token, PATH)

    private fun get(baseUrl: String, token: String, path: String): String? {
        val request = Request.Builder()
            .url(baseUrl.trim().trimEnd('/') + path)
            .header("Authorization", "Bearer $token")
            .build()
        http.newCall(request).execute().use { r -> return if (r.isSuccessful) r.body?.string() else null }
    }

    /** An icon's viewBox size and SVG path data, or null when it isn't in the pack. */
    fun find(name: String): Pair<Float, String>? {
        val t = text ?: return null
        revision // read so an icon waiting for its chunk is drawn again when the chunk lands
        parse(t, name)?.let { return it }
        readLoader(t)
        val index = manifest[name]
        if (index != null) {
            val chunk = chunks[index]
            if (chunk == null) { fetchChunk(index); return null }
            return parse(chunk, name)
        }
        refreshForMissing()
        return null
    }

    /**
     * The pack is kept on the phone for a week, so an icon added to it since (an updated pack on Home Assistant) is missing and its place stays blank
     * or falls back. When an icon is asked for and not found, fetch the pack again (at most once every half hour) and redraw if it has changed.
     */
    private fun refreshForMissing() {
        val src = source ?: return
        val now = System.currentTimeMillis()
        if (now - lastRefreshAt < REFRESH_MISSING_MS) return
        lastRefreshAt = now
        src.scope.launch(Dispatchers.IO) {
            val fresh = runCatching { download(src.baseUrl, src.token) }.getOrNull()
            if (fresh != null && isPack(fresh) && fresh != text) {
                runCatching { File(src.dir, FILE).writeText(fresh) }
                withContext(Dispatchers.Main) { text = fresh }
            }
        }
    }

    /** `"name":[0,0,24,24,"path…"]`: pulled out of the pack text without parsing all of it. */
    fun parse(pack: String, name: String): Pair<Float, String>? {
        val key = "\"$name\":["
        val start = pack.indexOf(key)
        if (start < 0) return null
        val numbersStart = start + key.length
        val quote = pack.indexOf('"', numbersStart)
        if (quote < 0) return null
        val box = pack.substring(numbersStart, quote).trim().trimEnd(',').split(',').mapNotNull { it.trim().toFloatOrNull() }
        val end = pack.indexOf("\"]", quote + 1)
        if (end < 0) return null
        return (box.getOrNull(2) ?: 24f) to pack.substring(quote + 1, end)
    }
}
