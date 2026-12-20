package com.churchdrive.app.ui

import android.content.Context
import com.churchdrive.app.ha.DiskCache
import org.json.JSONArray
import org.json.JSONObject

// What a card last showed, kept on the phone, so a card opens complete (the Off button, the graph) while the house is still answering.
// The live answer always replaces it within moments; nothing here is ever sent anywhere. Signing out clears it with the rest of the cache.

/** A thermostat's graph as JSON: the three lines and when it was read. */
fun climateHistoryToJson(h: ClimateHistory, savedAt: Long): String {
    fun line(l: List<Reading>) = JSONArray().also { a -> l.forEach { a.put(JSONArray().put(it.time).put(it.value)) } }
    return JSONObject().put("saved", savedAt).put("t", line(h.temps)).put("h", line(h.hums)).put("g", line(h.targets)).toString()
}

/** The graph back from [climateHistoryToJson], or null when it is unreadable or older than [maxAgeMs] (a graph from days ago would mislead). */
fun climateHistoryFromJson(text: String?, now: Long, maxAgeMs: Long = KEPT_GRAPH_MAX_AGE_MS): ClimateHistory? {
    val o = runCatching { JSONObject(text ?: return null) }.getOrNull() ?: return null
    if (now - o.optLong("saved", 0L) > maxAgeMs) return null
    fun line(key: String): List<Reading> {
        val a = o.optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val p = a.optJSONArray(i) ?: return@mapNotNull null
            if (p.length() < 2) null else Reading(p.optLong(0), p.optDouble(1))
        }
    }
    return ClimateHistory(line("t"), line("h"), line("g")).takeIf { it.temps.size > 1 || it.hums.size > 1 }
}

/** A kept graph is shown for up to this long after it was read; the live one replaces it as soon as the house answers. */
const val KEPT_GRAPH_MAX_AGE_MS = 12 * 3_600_000L

/** Whether this person may turn the heating off, as the house last said (kept as `{"can_turn_off": true}`), or null when it never has. */
fun guardStatusToJson(g: GuardStatus): String = JSONObject().put("can_turn_off", g.canTurnOff).toString()

fun guardStatusFromJson(text: String?): GuardStatus? = parseGuardStatus(runCatching { JSONObject(text ?: return null) }.getOrNull())

/** Reads and writes the kept cards on disk. */
object KeptCards {
    private fun file(id: String) = "graph-" + id.replace(Regex("[^A-Za-z0-9_.-]"), "_")

    fun graph(context: Context, id: String): ClimateHistory? =
        climateHistoryFromJson(DiskCache(context).read(file(id)), System.currentTimeMillis())

    fun keepGraph(context: Context, id: String, h: ClimateHistory) {
        DiskCache(context).write(file(id), climateHistoryToJson(h, System.currentTimeMillis()))
    }

    /** The last answer of the heating guard, held in memory after the first read so every thermostat card gets it at once. */
    @Volatile private var guard: GuardStatus? = null
    @Volatile private var guardRead = false

    fun guard(context: Context): GuardStatus? {
        if (!guardRead) { guard = guardStatusFromJson(DiskCache(context).read("heating-guard")); guardRead = true }
        return guard
    }

    /** The last raw answer of a house command (the Lights page's Automations cards), so they open complete while the house is still answering. */
    fun answer(context: Context, name: String): JSONObject? =
        runCatching { JSONObject(DiskCache(context).read("kept-$name") ?: return null) }.getOrNull()

    fun keepAnswer(context: Context, name: String, raw: Any?) {
        (raw as? JSONObject)?.let { DiskCache(context).write("kept-$name", it.toString()) }
    }

    /** Whether the house last said this person is an administrator, so the admin-only panels keep their place while it is asked again. */
    fun admin(context: Context): Boolean = DiskCache(context).read("kept-admin") == "true"

    fun keepAdmin(context: Context, isAdmin: Boolean) {
        DiskCache(context).write("kept-admin", isAdmin.toString())
    }

    /** Who this phone last knew was signed in (a person entity id), so restricted devices stay visible while the house is still answering. */
    fun person(context: Context): String? = DiskCache(context).read("kept-person")?.takeIf { it.startsWith("person.") }

    fun keepPerson(context: Context, person: String) { DiskCache(context).write("kept-person", person) }

    /** Signing out: the next person starts with nothing kept (the files go with the cache). */
    fun forget() { guard = null; guardRead = true; GraphCache.clear() }

    fun keepGuard(context: Context, g: GuardStatus) {
        guard = g
        guardRead = true
        DiskCache(context).write("heating-guard", guardStatusToJson(g))
    }
}
