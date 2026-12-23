package com.churchdrive.todo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.churchdrive.app.ui.CAL_CATEGORIES
import com.churchdrive.app.ui.CalCategory
import com.churchdrive.app.ui.CalEvent
import com.churchdrive.app.ui.CatBy
import com.churchdrive.app.ui.byKey
import com.churchdrive.app.ui.CalSetup
import com.churchdrive.app.ui.CalTask
import com.churchdrive.app.ui.CalState
import com.churchdrive.app.ui.HaApi
import com.churchdrive.app.ui.ask
import com.churchdrive.app.ui.markMessage
import com.churchdrive.app.ui.parseCalEvents
import com.churchdrive.app.ui.parseCalSetup
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Someone in the house who has a calendar account: the name to show and the email an invite goes to. */
data class HousePerson(val name: String, val email: String)

/** An Outlook sign-in waiting for its code to be typed at the Microsoft page. */
data class OutlookSignIn(val code: String, val url: String)

/**
 * The Calendar page's state: the person's accounts and events as the house keeps them (its church_drive/calendar commands), the day and month shown,
 * and what is open. Marks are shown at once and then confirmed by the house; if it refuses, they go back.
 */
class CalendarController(private val api: HaApi, private val scope: CoroutineScope, private val local: CalendarLocal? = null) {
    /** Names of your own for calendars, and the calendars hidden from the sheet and the New event form (kept on this phone only). */
    var aliases by mutableStateOf(local?.aliases() ?: emptyMap())
        private set
    var hidden by mutableStateOf(local?.hidden() ?: emptySet())
        private set

    /** The name to show for a calendar: your own if you gave it one, else the account's. */
    fun nameOf(cal: com.churchdrive.app.ui.CalEntry): String = aliases[cal.id]?.takeIf { it.isNotBlank() } ?: cal.name
    /** An account's calendars that are not hidden. */
    fun visible(a: com.churchdrive.app.ui.CalAccount) = a.calendars.filter { it.id !in hidden }
    fun rename(id: String, name: String) {
        aliases = if (name.isBlank()) aliases - id else aliases + (id to name.trim())
        local?.saveAliases(aliases)
    }
    fun hide(id: String) { hidden = hidden + id; local?.saveHidden(hidden) }
    fun show(ids: Set<String>) { hidden = hidden - ids; local?.saveHidden(hidden) }

    var setup by mutableStateOf<CalSetup?>(null)
        private set
    var events by mutableStateOf<List<CalEvent>>(emptyList())
        private set
    /** True once the house has answered, so the page can say "Loading" before and "Nothing on" after. */
    var loaded by mutableStateOf(false)
        private set
    var month by mutableStateOf(YearMonth.now())
    var selected by mutableStateOf(LocalDate.now())
    var calendarsOpen by mutableStateOf(false)
    var addOpen by mutableStateOf(false)
    /** The event whose Category pop-up is open (tap the circle of an item that is not a task). */
    var categorising by mutableStateOf<CalEvent?>(null)
    /** The categories the house offers, or the built-in list until it has answered. */
    val categories: List<CalCategory> get() = setup?.categories?.takeIf { it.isNotEmpty() } ?: CAL_CATEGORIES
    /** The event whose Manage event sheet is open (press and hold on its card). */
    var managing by mutableStateOf<CalEvent?>(null)
    /** The people in the house who can be invited, read once when a form needs them. */
    var people by mutableStateOf<List<HousePerson>>(emptyList())
        private set
    /** The line shown briefly at the foot of the page ("Done. Ticked off in your calendar"). */
    var note by mutableStateOf<String?>(null)
    var outlook by mutableStateOf<OutlookSignIn?>(null)
        private set
    /** Events just told they are not tasks: their circle flashes coral, then fades to the calendar's colour. */
    var flashing by mutableStateOf(setOf<String>())
        private set
    private var poll: Job? = null

    fun load() {
        scope.launch {
            parseCalSetup(api.ask("church_drive/calendar/setup", JSONObject()))?.let { setup = it }
            val raw = api.ask("church_drive/calendar/events", JSONObject())
            if (raw != null) { events = withTicks(parseCalEvents(raw)); loaded = true }
        }
    }

    /** Ticks just made on Clive's tasks (event id -> done, until when): shown over what the house sends until its calendar has caught up. */
    private val ticked = mutableMapOf<String, Pair<Boolean, Long>>()

    private fun withTicks(list: List<CalEvent>): List<CalEvent> {
        val now = System.currentTimeMillis()
        ticked.entries.removeAll { it.value.second < now }
        if (ticked.isEmpty()) return list
        return list.map { e -> ticked[e.id]?.let { (done, _) -> e.copy(title = if (done) TICK + e.title.untick() else e.title.untick()) } ?: e }
    }

    /** Reads the events again from the house (no provider call), e.g. after a choice that applies to every date of a repeating event. */
    private fun reloadEvents() {
        scope.launch {
            val raw = api.ask("church_drive/calendar/events", JSONObject())
            if (raw != null) events = withTicks(parseCalEvents(raw))
        }
    }

    /** Asks the providers again (pull to refresh), then reads. */
    fun refresh() {
        scope.launch {
            val raw = api.ask("church_drive/calendar/refresh", JSONObject()) as? JSONObject
            if (raw != null) { setup = parseCalSetup(raw) ?: setup; events = withTicks(parseCalEvents(raw)); loaded = true }
        }
    }

    fun today() { selected = LocalDate.now(); month = YearMonth.now() }

    fun select(day: LocalDate) { selected = day; if (YearMonth.from(day) != month) month = YearMonth.from(day) }

    /** Shows a short message at the bottom, and takes it away again after a moment. */
    fun say(text: String) {
        note = text
        scope.launch { delay(3_500); if (note == text) note = null }
    }

    /** Ticks or unticks the task behind one of Clive's events: shown at once, done by [tick] (the to-do list), and the house rewrites the event a moment later. */
    var tick: (CalTask, Boolean) -> Unit = { _, _ -> }
    /** Opens the task behind one of Clive's events in the task editor. */
    var openTask: (CalTask) -> Unit = {}

    fun tickTask(event: CalEvent, done: Boolean) {
        val task = event.task ?: return
        ticked[event.id] = done to System.currentTimeMillis() + 90_000
        events = events.map { if (it.id == event.id) it.copy(title = if (done) TICK + it.title.untick() else it.title.untick()) else it }
        tick(task, done)
    }

    private fun replace(updated: CalEvent) { events = events.map { if (it.id == updated.id) updated else it } }

    /** Marks an event as a task, done, not a task, or clears it (null). */
    fun mark(event: CalEvent, state: String?) {
        val before = event
        val shown = state ?: CalState.NONE
        replace(event.copy(state = shown))
        if (state == CalState.NOT) {
            flashing = flashing + event.id
            scope.launch { delay(900); flashing = flashing - event.id }
        }
        scope.launch {
            val r = api.ask("church_drive/calendar/mark", JSONObject().put("event", event.id).put("state", state ?: JSONObject.NULL)) as? JSONObject
            val back = r?.optJSONObject("event")?.let { parseCalEvents(JSONObject().put("events", JSONArray().put(it))).firstOrNull() }
            if (back == null) { replace(before); say("Couldn't save that. Try again"); return@launch }
            replace(back)
            if (back.series.isNotEmpty() && state != CalState.TASK && state != CalState.DONE) reloadEvents()  // the other dates of a repeating event follow
            say(if (state == CalState.DONE && !r.optBoolean("written", true)) "Done in Clive. This calendar is read-only" else markMessage(shown))
        }
    }

    /** Gives an item that is not a task a category (null: let Clive guess again). Shown at once; the house remembers it for everyone. */
    fun setCategory(event: CalEvent, key: String?) {
        val before = event
        replace(event.copy(cat = key ?: event.cat, catBy = if (key != null) CatBy.YOU else CatBy.CLIVE))
        scope.launch {
            val r = api.ask("church_drive/calendar/category", JSONObject().put("event", event.id).put("category", key ?: JSONObject.NULL)) as? JSONObject
            val back = r?.optJSONObject("event")?.let { parseCalEvents(JSONObject().put("events", JSONArray().put(it))).firstOrNull() }
            if (back == null) { replace(before); say("Couldn't save that. Try again"); return@launch }
            replace(back)
            if (back.series.isNotEmpty()) reloadEvents()
            if (key != null) say("Clive will remember: \"${event.title.untick()}\" is ${categories.byKey(key).name}.")
        }
    }

    /** Shows or hides a calendar, or gives it a colour. */
    fun pref(calendar: String, on: Boolean? = null, colour: String? = null, tasks: Boolean? = null, notify: Boolean? = null) {
        // The switch or colour changes at once; the house is told after, and it goes back if the house says no.
        val before = setup
        setup = before?.copy(accounts = before.accounts.map { a ->
            a.copy(calendars = a.calendars.map { c -> if (c.id == calendar) c.copy(on = on ?: c.on, colour = colour ?: c.colour, tasks = tasks ?: c.tasks, notify = notify ?: c.notify) else c })
        })
        scope.launch {
            val p = JSONObject().put("calendar", calendar)
            if (on != null) p.put("on", on)
            if (colour != null) p.put("colour", colour)
            if (tasks != null) p.put("tasks", tasks)
            if (notify != null) p.put("notify", notify)
            val r = api.ask("church_drive/calendar/pref", p)
            if (r == null) { setup = before; say("Couldn't change that calendar"); return@launch }
            setup = parseCalSetup(r)?.let { new -> setup?.copy(accounts = new.accounts, swatches = new.swatches) ?: new } ?: setup
            delay(if (on == true) 2_500 else 300)
            load()
        }
    }

    /** Makes this account the primary: it gets the Clive calendar, and the old one is removed. */
    fun setPrimary(account: String) {
        scope.launch {
            val r = api.ask("church_drive/calendar/primary", JSONObject().put("account", account))
            if (r == null) { say("Couldn't change the primary account"); return@launch }
            setup = parseCalSetup(r)?.let { new -> setup?.copy(accounts = new.accounts, swatches = new.swatches, default = new.default) ?: new } ?: setup
            load()
        }
    }

    /** Puts the accounts in this order (shown at once, then kept by the house). */
    fun reorder(ids: List<String>) {
        val before = setup
        setup = setup?.let { s -> s.copy(accounts = ids.mapNotNull { id -> s.accounts.firstOrNull { it.id == id } } + s.accounts.filter { it.id !in ids }) }
        scope.launch {
            val r = api.ask("church_drive/calendar/order", JSONObject().put("accounts", JSONArray(ids)))
            if (r == null) { setup = before; say("Couldn't save the order") }
        }
    }

    /** Chooses the calendar a new task or event starts on (the + form opens on it). */
    fun setDefault(calendar: String) {
        val before = setup
        setup = setup?.copy(default = calendar)
        scope.launch {
            val r = api.ask("church_drive/calendar/default", JSONObject().put("calendar", calendar))
            if (r == null) { setup = before; say("Couldn't save the default calendar") }
        }
    }

    /** Adds an event to a calendar (the house writes it to Google or Outlook). [start] and [end] are local ISO date-times, or dates for an all-day event. */
    fun add(calendar: String, title: String, start: String, end: String, allDay: Boolean, remind: Int?, task: Boolean, invite: List<String> = emptyList(), noRemind: Boolean = false, category: String? = null) {
        scope.launch {
            val p = JSONObject().put("calendar", calendar).put("title", title).put("start", start).put("end", end).put("all_day", allDay).put("task", task)
            if (remind != null) p.put("remind", remind)
            if (noRemind) p.put("no_remind", true)
            if (invite.isNotEmpty()) p.put("people", JSONArray(invite))
            val r = api.ask("church_drive/calendar/add", p)
            if (r == null) { say("The calendar wouldn't take that"); return@launch }
            say("Added to your calendar")
            val id = (r as? JSONObject)?.optString("id").orEmpty()
            if (category != null && id.isNotEmpty() && !task) api.ask("church_drive/calendar/category", JSONObject().put("event", id).put("category", category))
            load()
        }
    }

    /** Reads who in the house can be invited to an event (once). */
    fun loadPeople() {
        if (people.isNotEmpty()) return
        scope.launch {
            val arr = (api.ask("church_drive/calendar/people", JSONObject()) as? JSONObject)?.optJSONArray("people") ?: return@launch
            people = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { o -> o.optString("email").takeIf { it.isNotEmpty() }?.let { HousePerson(o.optString("name").ifEmpty { it }, it) } } }
        }
    }

    /** Saves changes to an event (its calendar, title, time, reminder and people); the house writes them to the real calendar. */
    fun update(event: CalEvent, calendar: String, title: String, start: String, end: String, allDay: Boolean, remind: Int?, noRemind: Boolean, invite: List<String>) {
        scope.launch {
            val p = JSONObject().put("event", event.id).put("calendar", calendar).put("title", title).put("start", start).put("end", end).put("all_day", allDay).put("people", JSONArray(invite))
            if (remind != null) p.put("remind", remind)
            if (noRemind) p.put("no_remind", true)
            val r = api.ask("church_drive/calendar/update", p) as? JSONObject
            if (r == null) { say("The calendar wouldn't take that change"); return@launch }
            events = parseCalEvents(r)
            say("Event saved")
        }
    }

    /** Deletes an event from its real calendar (the card goes at once and comes back if the house cannot). */
    fun deleteEvent(event: CalEvent) {
        val before = events
        events = events.filter { it.id != event.id }
        scope.launch {
            val r = api.ask("church_drive/calendar/delete", JSONObject().put("event", event.id)) as? JSONObject
            if (r == null) { events = before; say("Couldn't delete that event"); return@launch }
            events = parseCalEvents(r)
            say("Event deleted")
        }
    }

    fun googleUrl(done: (String?) -> Unit) {
        scope.launch { done((api.ask("church_drive/calendar/google_start", JSONObject()) as? JSONObject)?.optString("url")?.ifEmpty { null }) }
    }

    /** Adds an Outlook account: opens Microsoft's page, which sends the person back to the app with the account added (like Google). Any code sign-in
     *  left waiting is dropped first, and a slow or failed answer says so; it never starts the code dialog behind the person's back. */
    fun addOutlook(open: (String) -> Unit) {
        cancelOutlook()
        scope.launch {
            val url = (api.ask("church_drive/calendar/microsoft_link", JSONObject()) as? JSONObject)?.optString("url")?.ifEmpty { null }
            if (url != null) open(url) else say("Couldn't start the Outlook sign-in. Try again in a moment")
        }
    }

    /** Starts an Outlook sign-in by code: shows its code, then waits for it to be typed. */
    fun startOutlook() {
        poll?.cancel()
        poll = scope.launch {
            val r = api.ask("church_drive/calendar/microsoft_start", JSONObject()) as? JSONObject
            if (r == null) { say("Outlook sign-in isn't set up yet"); return@launch }
            outlook = OutlookSignIn(r.optString("code"), r.optString("url"))
            val every = (r.optInt("interval", 5).coerceAtLeast(2) * 1000L)
            val until = System.currentTimeMillis() + r.optInt("expires_in", 900) * 1000L
            while (System.currentTimeMillis() < until && outlook != null) {
                delay(every)
                if (outlookCheck() != null) return@launch
            }
            if (outlook != null) { outlook = null; load(); say("The Outlook sign-in didn't finish") }
        }
    }

    /** Asks the house once whether the code has been used. Returns null while still waiting, else the sign-in is over. */
    private suspend fun outlookCheck(): Boolean? {
        val s = (api.ask("church_drive/calendar/microsoft_poll", JSONObject()) as? JSONObject)?.optString("state")
        return when (s) {
            "done" -> { outlook = null; say("Outlook connected"); load(); true }
            // The house may have finished it while the app was in the background: look before giving up.
            "failed", "none" -> { outlook = null; load(); say("The Outlook sign-in didn't finish"); false }
            else -> null
        }
    }

    /** The "I've signed in" button, and coming back to the app: checks now instead of waiting for the next tick. */
    fun checkOutlook() {
        if (outlook == null) { load(); return }
        scope.launch {
            if (outlookCheck() == null) say("Not finished yet. Type the code on the Microsoft page first.")
        }
    }

    fun cancelOutlook() { poll?.cancel(); outlook = null }

    fun removeAccount(id: String) {
        scope.launch {
            val r = api.ask("church_drive/calendar/remove_account", JSONObject().put("account", id))
            if (r != null) { setup = parseCalSetup(r)?.let { new -> setup?.copy(accounts = new.accounts) ?: new }; load() }
        }
    }
}
