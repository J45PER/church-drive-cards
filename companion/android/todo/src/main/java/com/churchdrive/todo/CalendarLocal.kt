package com.churchdrive.todo

import android.content.Context
import org.json.JSONObject

/**
 * What this phone remembers about calendars, never sent to the house: a name of your own for a calendar (so two accounts' "Calendar" can be told
 * apart) and which calendars are hidden from the Calendars sheet and the New event form (shown again from "Hidden calendars").
 */
class CalendarLocal(context: Context) {
    private val prefs = context.getSharedPreferences("church_drive_calendar_local", Context.MODE_PRIVATE)

    fun aliases(): Map<String, String> = runCatching {
        val o = JSONObject(prefs.getString("aliases", "{}") ?: "{}")
        o.keys().asSequence().associateWith { o.optString(it) }.filterValues { it.isNotBlank() }
    }.getOrDefault(emptyMap())

    fun hidden(): Set<String> = prefs.getStringSet("hidden", emptySet())?.toSet() ?: emptySet()

    fun saveAliases(map: Map<String, String>) {
        val o = JSONObject()
        map.forEach { (k, v) -> if (v.isNotBlank()) o.put(k, v) }
        prefs.edit().putString("aliases", o.toString()).apply()
    }

    fun saveHidden(ids: Set<String>) { prefs.edit().putStringSet("hidden", ids).apply() }
}
