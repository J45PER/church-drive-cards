package com.churchdrive.app.ui

import org.json.JSONObject

// The categories an item that is not a task can wear on the Calendar (Payday, Birthday, Visit...): a name and an icon of the house's own set.
// The house keeps the real list (church_drive/calendar/setup sends it as `categories`, so a new one needs no app release); this is the list
// the apps use until the house has answered. Clive guesses one from the title and a person can change it (docs/CALENDAR.md).

data class CalCategory(val key: String, val name: String, val icon: String)

/** The key of the category an item gets when Clive cannot place it. */
const val CAL_CATEGORY_DEFAULT = "event"

/** Who chose an event's category: "you", "clive" (he guessed) or "none" (he could not place it, so it is an Event). */
object CatBy { const val YOU = "you"; const val CLIVE = "clive"; const val NONE = "none" }

val CAL_CATEGORIES: List<CalCategory> = listOf(
    CalCategory("payday", "Payday", "cd:pound"),
    CalCategory("birthday", "Birthday", "cd:gift"),
    CalCategory("anniversary", "Anniversary", "cd:heart-sparkle"),
    CalCategory("visit", "Visit", "cd:pin-person"),
    CalCategory("holiday", "Holiday", "cd:plane"),
    CalCategory("appointment", "Appointment", "cd:calendar-clock"),
    CalCategory("bills", "Bills", "cd:receipt"),
    CalCategory("school", "School", "cd:book"),
    CalCategory("work", "Work", "cd:briefcase"),
    CalCategory("travel", "Travel", "cd:pin"),
    CalCategory("bins", "Bins", "cd:wheelie-bin"),
    CalCategory("medical", "Medical", "cd:medical"),
    CalCategory("event", "Event", "cd:calendar"),
    CalCategory("meeting", "Meeting", "cd:group"),
    CalCategory("call", "Call", "cd:phone"),
    CalCategory("exercise", "Exercise", "cd:dumbbell"),
    CalCategory("shopping", "Shopping", "cd:cart"),
    CalCategory("car", "Car", "cd:car"),
    CalCategory("pet", "Pet and vet", "cd:paw"),
    CalCategory("repairs", "Repairs", "cd:home-repair"),
    CalCategory("music", "Music", "cd:music-note"),
    CalCategory("film", "Film and TV", "cd:television-play"),
    CalCategory("meal", "Meal", "cd:fork-knife"),
    CalCategory("delivery", "Delivery", "cd:parcel"),
    CalCategory("garden", "Garden", "cd:room-garden"),
    CalCategory("catchup", "Catch-up", "cd:cup-of-tea"),
)

/** The categories the house sent (key, name, icon), or empty if it sent none. */
fun parseCalCategories(raw: Any?): List<CalCategory> {
    val arr = (raw as? JSONObject)?.optJSONArray("categories") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val key = o.optString("key").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        CalCategory(key, o.optString("name").ifEmpty { key.replaceFirstChar { it.uppercase() } }, o.optString("icon").ifEmpty { "cd:calendar" })
    }
}

/** The category with this key (the Event one if there is none like it). */
fun List<CalCategory>.byKey(key: String): CalCategory =
    firstOrNull { it.key == key } ?: firstOrNull { it.key == CAL_CATEGORY_DEFAULT } ?: CalCategory(CAL_CATEGORY_DEFAULT, "Event", "cd:calendar")

/** The line under a category in a form: what made it this one. */
fun catSub(by: String, why: String): String = when (by) {
    CatBy.YOU -> "You chose this"
    CatBy.CLIVE -> "Clive guessed from $why"
    else -> why.ifEmpty { "Clive wasn't sure, so it's an Event" }
}
