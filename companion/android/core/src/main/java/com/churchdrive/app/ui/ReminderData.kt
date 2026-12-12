package com.churchdrive.app.ui

import org.json.JSONObject

/** A place a task can be tied to: a Home Assistant zone and its name. */
data class Place(val zone: String, val name: String)

/** The places on offer and which task is tied to which (`church_drive/reminders`). */
data class PlaceReminders(val places: List<Place>, val zoneByTask: Map<String, String>, val people: List<String> = emptyList(), val assigned: Map<String, AssignedTo> = emptyMap())

/** A shared task made for named people (everyone when a task has none), and who made it. */
data class AssignedTo(val people: List<String>, val by: String)

const val NO_PLACE = "No place"

/** Reads `church_drive/reminders`; null if the house doesn't have place reminders (or didn't answer). */
fun parsePlaceReminders(result: Any?): PlaceReminders? {
    val o = result as? JSONObject ?: return null
    val zones = o.optJSONArray("zones") ?: return null
    val places = (0 until zones.length()).mapNotNull { zones.optJSONObject(it) }
        .mapNotNull { z -> z.optString("zone").takeIf { it.startsWith("zone.") }?.let { Place(it, z.optString("name").ifBlank { it.removePrefix("zone.") }) } }
    val byTask = mutableMapOf<String, String>()
    o.optJSONObject("reminders")?.let { r ->
        r.keys().forEach { k -> r.optJSONObject(k)?.optString("zone")?.takeIf { it.isNotEmpty() }?.let { byTask[k] = it } }
    }
    val people = o.optJSONArray("people")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
    return PlaceReminders(places, byTask, people, parseAssigned(o))
}

/** The shared tasks made for named people, from `church_drive/reminders` (`assigned`: {"list|uid": {for, by}}). */
fun parseAssigned(o: JSONObject): Map<String, AssignedTo> {
    val a = o.optJSONObject("assigned") ?: return emptyMap()
    val out = mutableMapOf<String, AssignedTo>()
    a.keys().forEach { k ->
        val e = a.optJSONObject(k) ?: return@forEach
        val who = e.optJSONArray("for")?.let { w -> (0 until w.length()).map { w.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
        if (who.isNotEmpty()) out[k] = AssignedTo(who, e.optString("by"))
    }
    return out
}

/**
 * Which shared tasks are for whom, kept for the whole app: a shared task made for named people is only seen by them (and by whoever made it).
 * Read with the reminders (see [rememberTaskExtras]); a task with no entry is for everyone.
 */
object TaskAssign {
    @Volatile var assigned: Map<String, AssignedTo> = emptyMap()
        private set
    /** Counts changes so a list redraws when who a task is for was changed. */
    val version = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun update(map: Map<String, AssignedTo>) { assigned = map; version.value++ }

    fun visible(listId: String, uid: String, first: String?): Boolean {
        if (listId != SHARED_LIST) return true
        val a = assigned[reminderKey(listId, uid)] ?: return true
        return first.isNullOrBlank() || a.people.any { it.equals(first, true) } || a.by.equals(first, true)
    }

    /** Reads the house's answer for the shared list (asked again when the list changes). */
    suspend fun refresh(api: HaApi?) {
        val found = (api?.ask("church_drive/reminders", JSONObject()) as? JSONObject) ?: return
        update(parseAssigned(found))
    }
}

/** The key a task is under: its list and its uid. */
fun reminderKey(list: String, uid: String) = "$list|$uid"

/** What the choice row shows: "No place", then each place by name. */
fun placeChoices(places: List<Place>): List<String> = listOf(NO_PLACE) + places.map { it.name }

/** The choice that is the given zone ("No place" when it isn't one of the places). */
fun placeChoiceOf(places: List<Place>, zone: String?): String = places.firstOrNull { it.zone == zone }?.name ?: NO_PLACE

/** The zone a choice stands for, or null for "No place". */
fun zoneOfChoice(places: List<Place>, choice: String): String? = places.firstOrNull { it.name == choice }?.zone
