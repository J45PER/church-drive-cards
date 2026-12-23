package com.churchdrive.app.ui

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.json.JSONObject

// The Calendar page in the Tasks app: what the house sends (church_drive/calendar/*), and the plain rules for showing it. The house keeps
// each person's Google and Outlook calendars; Clive finds which events are tasks (docs/CALENDAR.md). Nothing here draws.

/** The id the Home highlights give a task that comes from a calendar (its `list`). */
const val CALENDAR_LIST = "calendar"

/** An event's state for this person: [NONE] (just an event), [TASK], [DONE] (a task ticked off) or [NOT] (told it is not a task). */
object CalState { const val NONE = "none"; const val TASK = "task"; const val DONE = "done"; const val NOT = "not" }

/** The to-do task a Clive calendar event was written from: the list (a to-do entity) and the item in it. */
data class CalTask(val list: String, val uid: String)

data class CalEvent(
    val id: String, val cal: String, val title: String, val start: String, val end: String, val allDay: Boolean, val remind: Int?,
    val state: String, val why: String, val due: String, val colour: String,
    /** False when its calendar is set to "no tasks": the event has no circle and is never offered or marked as a task. */
    val tasks: Boolean = true,
    /** Set on an event Clive wrote from a task: "mine", "shared", "steps", "cleaning" or "bins" (what it is for). Empty for every other event. */
    val clive: String = "",
    /** For a bin day written by Clive ([clive] is "bins"): the kinds of bin that go out (general, recycling, garden, food). */
    val bins: List<String> = emptyList(),
    /** The email addresses of the other people invited to the event. */
    val people: List<String> = emptyList(),
    /** What an item that is not a task wears: its category key (payday, birthday, event...), who set it ([CatBy]) and why Clive thinks so. */
    val cat: String = CAL_CATEGORY_DEFAULT, val catBy: String = CatBy.NONE, val catWhy: String = "",
    /** The id of the repeating event this date belongs to (empty for a one-off): "not a task" and a category follow the whole series. */
    val series: String = "",
    /** For an event Clive wrote from a task: the task, so it can be ticked or opened from the calendar. */
    val task: CalTask? = null,
)

data class CalEntry(val id: String, val name: String, val on: Boolean, val colour: String, val writable: Boolean, val tasks: Boolean = true, val notify: Boolean = true)

data class CalAccount(val id: String, val provider: String, val email: String, val broken: Boolean, val calendars: List<CalEntry>,
    /** The primary account holds the Clive calendar ([clive] is its name), which is always on and has no switches. */
    val primary: Boolean = false, val clive: String = "",
    /** The shared house account (the house calendar everyone sees): it cannot be removed here or made primary. */
    val house: Boolean = false)

/** What can be signed in, the accounts and their calendars, and the colours a calendar can wear. */
data class CalSetup(val google: Boolean, val microsoft: Boolean, val accounts: List<CalAccount>, val swatches: List<String>, val redirect: String = "",
    /** The categories the house offers (empty from an older house: the apps then use [CAL_CATEGORIES]). */
    val categories: List<CalCategory> = emptyList(),
    /** The calendar a new task or event starts on in the + form ("" until one is chosen). */
    val default: String = "")

fun parseCalEvents(raw: Any?): List<CalEvent> {
    val arr = (raw as? JSONObject)?.optJSONArray("events") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        CalEvent(
            id, o.optString("cal"), o.optString("title"), o.optString("start"), o.optString("end"), o.optBoolean("all_day"),
            if (o.has("remind") && !o.isNull("remind")) o.optInt("remind") else null,
            o.optString("state", CalState.NONE), o.optString("why"), o.optString("due"), o.optString("colour"), o.optBoolean("tasks", true),
            o.optString("clive"),
            o.optJSONArray("bins")?.let { b -> (0 until b.length()).map { b.optString(it) } }.orEmpty(),
            o.optJSONArray("people")?.let { b -> (0 until b.length()).map { b.optString(it) } }.orEmpty(),
            o.optString("cat").ifEmpty { CAL_CATEGORY_DEFAULT }, o.optString("cat_by").ifEmpty { CatBy.NONE }, o.optString("cat_why"),
            o.optString("series"),
            o.optJSONObject("task")?.let { t -> t.optString("list").takeIf { it.isNotEmpty() }?.let { l -> CalTask(l, t.optString("uid")) } },
        )
    }
}

fun parseCalSetup(raw: Any?): CalSetup? {
    val o = raw as? JSONObject ?: return null
    val accounts = o.optJSONArray("accounts")?.let { a ->
        (0 until a.length()).mapNotNull { i ->
            val x = a.optJSONObject(i) ?: return@mapNotNull null
            val cals = x.optJSONArray("calendars")?.let { c ->
                (0 until c.length()).mapNotNull { j ->
                    val y = c.optJSONObject(j) ?: return@mapNotNull null
                    CalEntry(y.optString("id"), y.optString("name"), y.optBoolean("on", true), y.optString("colour"), y.optBoolean("writable"), y.optBoolean("tasks", true), y.optBoolean("notify", true))
                }
            }.orEmpty()
            CalAccount(x.optString("id"), x.optString("provider"), x.optString("email"), x.optBoolean("broken"), cals, x.optBoolean("primary"), x.optJSONObject("clive")?.optString("name").orEmpty(), x.optBoolean("house"))
        }
    }.orEmpty()
    val swatches = o.optJSONArray("swatches")?.let { s -> (0 until s.length()).map { s.optString(it) } }.orEmpty()
    return CalSetup(o.optBoolean("google"), o.optBoolean("microsoft"), accounts, swatches, o.optString("redirect"), parseCalCategories(o), o.optString("default"))
}

/** `#RRGGBB` as an ARGB int (a grey if it cannot be read). */
fun calColour(hex: String): Int = runCatching { (0xFF000000 or hex.removePrefix("#").toLong(16)).toInt() }.getOrDefault(0xFF9AA0A6.toInt())

// ---- when ------------------------------------------------------------------------------------------

/** The day an event starts on, in the person's time zone. */
fun eventDay(e: CalEvent, zone: ZoneId): LocalDate? =
    if (e.allDay) runCatching { LocalDate.parse(e.start.take(10)) }.getOrNull() else eventStart(e, zone)?.toLocalDate()

fun eventStart(e: CalEvent, zone: ZoneId): LocalDateTime? =
    if (e.allDay) eventDay(e, zone)?.atStartOfDay()
    else runCatching { OffsetDateTime.parse(e.start).atZoneSameInstant(zone).toLocalDateTime() }.getOrNull()

/** The last day an all-day event covers (the house sends an exclusive end date, as calendars do); a timed event is on one day. */
private fun lastDay(e: CalEvent, zone: ZoneId): LocalDate? {
    val first = eventDay(e, zone) ?: return null
    if (!e.allDay) return first
    val end = runCatching { LocalDate.parse(e.end.take(10)) }.getOrNull() ?: return first
    return if (end.isAfter(first)) end.minusDays(1) else first
}

/** The events on a day (an all-day one covers every day it lasts): all-day first, then by start time. */
fun eventsOn(events: List<CalEvent>, day: LocalDate, zone: ZoneId): List<CalEvent> =
    events.filter { e ->
        val first = eventDay(e, zone) ?: return@filter false
        val last = lastDay(e, zone) ?: first
        !day.isBefore(first) && !day.isAfter(last)
    }.sortedWith(compareBy({ !it.allDay }, { eventStart(it, zone) ?: LocalDateTime.MAX }, { it.title }))

/** "All day" or "12:00". */
fun eventTime(e: CalEvent, zone: ZoneId): String = if (e.allDay) "All day" else eventStart(e, zone)?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty()

/** The calendar colours of the events on a day, one dot each, at most [max] and no colour twice (for the dots under a day's number). */
fun dayDots(events: List<CalEvent>, day: LocalDate, zone: ZoneId, max: Int = 3): List<String> =
    eventsOn(events, day, zone).map { it.colour }.distinct().take(max)

/** The 6 weeks (42 days, Monday first) a month's grid shows, with the days of the neighbouring months that fill its first and last weeks. */
fun monthGrid(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
    return (0 until 42).map { start.plusDays(it.toLong()) }
}

// ---- the circle on each row --------------------------------------------------------------------

/** What a tap on the circle does: a task toggles done and back; any other state does nothing (press and hold chooses task / not a task). */
fun tapMark(state: String): String? = when (state) { CalState.TASK -> CalState.DONE; CalState.DONE -> CalState.TASK; else -> null }

/** The line shown after a mark is made. */
fun markMessage(state: String): String = when (state) {
    CalState.TASK -> "Marked as a task"
    CalState.DONE -> "Done. Ticked off in your calendar"
    CalState.NOT -> "Not a task. Clive will remember"
    else -> "Cleared"
}

// ---- the Tasks highlights ------------------------------------------------------------------------

/**
 * The calendar's tasks that are waiting: not done, not already more than [lookBackDays] old, and due in the next [lookAheadDays] days (a task
 * further away is on the calendar, not on the highlights). An event that has started and is still not done is overdue.
 */
fun calendarHighlights(
    events: List<CalEvent>, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault(), lookAheadDays: Long = 2, lookBackDays: Long = 14,
): List<Highlight> {
    val soon = now.plusDays(lookAheadDays)
    val old = now.minusDays(lookBackDays)
    return events.filter { it.state == CalState.TASK }.mapNotNull { e ->
        val at = eventStart(e, zone) ?: return@mapNotNull null
        if (at.isAfter(soon) || at.isBefore(old)) return@mapNotNull null
        val overdue = if (e.allDay) at.toLocalDate().isBefore(now.toLocalDate()) else at.isBefore(now)
        val time = if (e.allDay) "" else " · " + eventTime(e, zone)
        Highlight(e.id, CALENDAR_LIST, e.title + time, overdue, auto = false, icon = "cd:calendar-check", kind = "calendar", at = at)
    }.sortedBy { it.at }
}

/** The to-do highlights and the calendar's tasks as one list: overdue first, then soonest due. */
fun mergeHighlights(todo: List<Highlight>, calendar: List<Highlight>): List<Highlight> =
    (todo + calendar).withIndex()
        .sortedWith(compareBy({ !it.value.overdue }, { it.value.at ?: LocalDateTime.MAX }, { it.index }))
        .map { it.value }
