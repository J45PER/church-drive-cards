package com.churchdrive.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a task has besides its words and day, kept by the house (decided 2026-12-12): who a shared task is for (everyone unless named; only they see it
 * and are reminded) and the place it reminds at. The Clive app's and the Tasks app's edit pages share this, so both have the same two sections.
 */
@Stable
class TaskExtras(private val listId: String, private val uid: String, private val first: String?) {
    /** Null until the house answers; a house without place reminders never does, and its sections stay hidden. */
    var places by mutableStateOf<List<Place>?>(null)
        private set
    var people by mutableStateOf<List<String>>(emptyList())
        private set

    /** Who the task is for; empty is everyone. */
    var forWho by mutableStateOf<Set<String>>(emptySet())
    var place by mutableStateOf(NO_PLACE)
    private var forWas: Set<String> = emptySet()
    private var placeWas = NO_PLACE

    val shared get() = listId == SHARED_LIST

    fun load(found: PlaceReminders) {
        places = found.places
        people = found.people
        forWas = found.assigned[reminderKey(listId, uid)]?.people.orEmpty().toSet()
        forWho = forWas
        placeWas = placeChoiceOf(found.places, found.zoneByTask[reminderKey(listId, uid)])
        place = placeWas
        TaskAssign.update(found.assigned)
    }

    /** Who a place reminder goes to: the people the task is for, else everyone on the shared list or just this person on their own list. */
    private fun whoWords(): JSONArray =
        if (shared) JSONArray(forWho.toList()) else JSONArray().apply { first?.let { put(it) } }

    /** Sends what changed. */
    fun save(api: HaApi?) {
        if (api == null) return
        if (shared && forWho != forWas) {
            api.request("church_drive/task_assign/set", JSONObject().put("list", listId).put("uid", uid).put("who", JSONArray(forWho.toList())).put("by", first.orEmpty())) {
                if (it != null) TaskAssign.update(
                    TaskAssign.assigned.toMutableMap().also { m -> if (forWho.isEmpty()) m.remove(reminderKey(listId, uid)) else m[reminderKey(listId, uid)] = AssignedTo(forWho.toList(), first.orEmpty()) },
                )
            }
        }
        val list = places ?: return
        if ((place != placeWas || (shared && forWho != forWas && place != NO_PLACE)) && (first != null || shared)) {
            api.request(
                "church_drive/reminders/set",
                JSONObject().put("list", listId).put("uid", uid).put("zone", zoneOfChoice(list, place) ?: JSONObject.NULL).put("who", whoWords()),
            ) { }
        }
    }

    /** The task was deleted: drop what the house kept for it. */
    fun forget(api: HaApi?) {
        if (api == null) return
        if (placeWas != NO_PLACE) api.request("church_drive/reminders/set", JSONObject().put("list", listId).put("uid", uid).put("zone", JSONObject.NULL).put("who", JSONArray())) { }
        if (forWas.isNotEmpty()) api.request("church_drive/task_assign/set", JSONObject().put("list", listId).put("uid", uid).put("who", JSONArray()).put("by", "")) { }
    }
}

@Composable
fun rememberTaskExtras(listId: String, uid: String, first: String?): TaskExtras {
    val api = LocalHaApi.current
    val extras = remember(listId, uid, first) { TaskExtras(listId, uid, first) }
    LaunchedEffect(listId, uid) {
        (api?.ask("church_drive/reminders", JSONObject()))?.let(::parsePlaceReminders)?.let { extras.load(it) }
    }
    return extras
}

/** The two sections: "For" (the shared list only) and "Remind me at a place". Nothing for a house that doesn't have them. */
@Composable
fun TaskExtrasFields(extras: TaskExtras, tone: ToneColors, first: String?) {
    if (extras.shared && extras.people.isNotEmpty()) {
        Text("For", style = MaterialTheme.typography.labelLarge)
        val chosen = extras.forWho
        AppMultiDropdown(
            summary = if (chosen.isEmpty()) "Everyone" else extras.people.filter { it in chosen }.joinToString(", "),
            everyone = "Everyone", options = extras.people, selected = chosen,
            onToggle = { p -> extras.forWho = if (p in chosen) chosen - p else chosen + p },
            onEveryone = { extras.forWho = emptySet() }, tone = tone, label = "Who it is for",
        )
        if (chosen.isNotEmpty()) Text("Only ${chosen.joinToString(" and ")} see this task and are reminded of it.", style = MaterialTheme.typography.bodySmall)
    }
    extras.places?.takeIf { it.isNotEmpty() && (first != null || extras.shared) }?.let { all ->
        Text("Remind me at a place", style = MaterialTheme.typography.labelLarge)
        AppDropdown(extras.place, placeChoices(all), { extras.place = it }, tone, label = "Place")
        if (extras.place != NO_PLACE) {
            val words = when {
                !extras.shared -> "Reminds you each time you arrive, until it's done."
                extras.forWho.isEmpty() -> "Reminds everyone each time they arrive, until it's done."
                else -> "Reminds ${extras.forWho.joinToString(" and ")} each time they arrive, until it's done."
            }
            Text(words, style = MaterialTheme.typography.bodySmall)
        }
    }
}
