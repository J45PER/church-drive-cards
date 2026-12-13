package com.churchdrive.app.ha

import android.content.Context
import org.json.JSONObject

/**
 * The Home Assistant entities the apps look for by role (`design/clive/entities.json`, served with the other design files): the vacuum, the car charger, the to-do lists and
 * so on. A renamed or replaced entity is a Home Assistant release and needs no app update. Each use names its role and the id the app was built with, which is the
 * answer until Home Assistant says otherwise (and for any role it does not list); a test keeps those built-in ids and the file the same. The last answer is kept on the
 * phone, so the right ids are used offline and while the house restarts. Only a well-formed entity id is taken.
 */
object LiveEntities {
    private const val PREFS = "church_drive_live_entities"
    private const val KEY = "ids"
    private const val REVISION = "revision"
    private val ENTITY = Regex("^[a-z_]+\\.[a-z0-9_]+$")

    @Volatile private var ids: Map<String, String> = emptyMap()
    @Volatile private var loaded = false

    /** The entity for [role]: Home Assistant's, or [default] (the id this app was built with). */
    fun id(role: String, default: String): String = ids[role] ?: default

    /** Uses the `ids` of an `entities.json` ([o]), keeping only well-formed ones. */
    fun use(o: JSONObject): Boolean {
        val given = o.optJSONObject("ids") ?: return false
        val next = HashMap<String, String>()
        for (role in given.keys()) given.optString(role).takeIf { ENTITY.matches(it) }?.let { next[role] = it }
        if (next.isEmpty()) return false
        ids = next
        return true
    }

    /** The last answer kept on the phone, and the listener that takes the next one. Called once at start-up (and again harmlessly). */
    fun load(context: Context) {
        val app = context.applicationContext
        DesignHook.listen("entities") { design, _, _ -> update(app, design) }
        if (loaded) return
        loaded = true
        runCatching { app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)?.let { use(JSONObject(it)) } }
    }

    private fun update(context: Context, design: JSONObject) {
        val entities = design.optJSONObject("inline")?.optJSONObject("entities") ?: return
        val revision = design.optString("revision").takeIf { it.isNotEmpty() && it != "null" }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (revision != null && revision == prefs.getString(REVISION, null) && ids.isNotEmpty()) return
        if (!use(entities)) return
        prefs.edit().putString(KEY, entities.toString()).apply { if (revision != null) putString(REVISION, revision) }.apply()
    }

    /** For tests: forgets what Home Assistant said. */
    fun clearForTest() { ids = emptyMap() }
}
