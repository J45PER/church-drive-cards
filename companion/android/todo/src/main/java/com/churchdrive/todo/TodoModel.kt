package com.churchdrive.todo

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.churchdrive.app.Session
import com.churchdrive.app.SessionShare
import com.churchdrive.app.UpdateCheck
import com.churchdrive.app.SharedLookup
import com.churchdrive.app.freshToken
import com.churchdrive.app.ha.ConnectionState
import com.churchdrive.app.ha.HaAuth
import com.churchdrive.app.ha.HaClient
import com.churchdrive.app.ha.LoginStep
import com.churchdrive.app.ha.asApi
import com.churchdrive.app.ha.data
import com.churchdrive.app.ui.AssistantBrand
import com.churchdrive.app.ui.AssistantList
import com.churchdrive.app.ui.AssistantMatch
import com.churchdrive.app.ui.AssistantTodoCommand
import com.churchdrive.app.ui.ShoppingItem
import com.churchdrive.app.ui.ShoppingList
import com.churchdrive.app.ui.ShoppingState
import com.churchdrive.app.ui.TodoItem
import com.churchdrive.app.ui.parseShopping
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ask
import com.churchdrive.app.ui.houseTask
import com.churchdrive.app.ui.houseTaskFor
import com.churchdrive.app.ui.sortedHouseTasks
import com.churchdrive.app.ui.matchOpenTask
import com.churchdrive.app.ui.myTodoList
import com.churchdrive.app.ui.parseAssistantTodo
import com.churchdrive.app.ui.spokenList
import com.churchdrive.app.ui.parseTodoItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** A list the app reads: the person's own, the shared one, the house's jobs, the shopping list and the cleaning chores. */
enum class TodoSection(val title: String, val tone: Tone, val canAdd: Boolean) {
    Mine("My list", Tone.Tasks, true),
    Shared("Shared", Tone.TodoShared, true),
    House("From the house", Tone.TodoHouse, false),
    Shopping("Shopping list", Tone.Shopping, true),
    Cleaning("Cleaning Tasks", Tone.Gregg, true),
}

/** The pages along the bottom, as in the main app's to-do page: Home, Shopping, Cleaning and Projects. */
enum class TodoTab(val label: String, val title: String, val tone: Tone, val sections: List<TodoSection>) {
    Home("Home", "Clive Tasks", Tone.Tasks, listOf(TodoSection.Mine, TodoSection.Shared, TodoSection.House)),
    Calendar("Calendar", "Calendar", Tone.Agenda, emptyList()),
    Shopping("Shopping", "Shopping", Tone.Shopping, listOf(TodoSection.Shopping)),
    Cleaning("Cleaning", "Cleaning", Tone.Gregg, listOf(TodoSection.Cleaning)),
    Projects("Projects", "Projects", Tone.Lights, emptyList()),
}

val SHARED_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_shared", "todo.priorities_everyone")
val CLEANING_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_cleaning", "todo.cleaning")
val HOUSE_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_house", "todo.priorities_automatic")
val SHOPPING_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_shopping", "todo.shopping_list")

/** Sign-in, the line to Home Assistant, the to-do lists and the tasks in the open one. */
class TodoModel(app: Application) : AndroidViewModel(app) {
    private val session = Session(app)
    private val client = HaClient(viewModelScope)

    /** Reads the whole house again after a minute away and every five minutes while open, so anything that missed a live event does not stay stale. */
    private val freshness = com.churchdrive.app.ha.FreshnessWatcher(
        viewModelScope, client,
        onChecked = { visible, changed -> if (visible || changed) refreshAll() },
        onDead = { if (signedIn) connect() },
    )
    fun onBackground() = freshness.onBackground()
    val api = client.asApi()
    /** The Calendar page: the person's Google and Outlook calendars, as the house keeps them. */
    val calendar = CalendarController(api, viewModelScope, CalendarLocal(app)).also { c ->
        c.tick = { t, done -> tickByUid(t.list, t.uid, done) }
        c.openTask = { t -> returnTo = tab; openFromLink(t.list, t.uid) }
    }
    /** The house line, for the full-page shopping list the trips open into. */
    val haApi get() = api

    var signedIn by mutableStateOf(session.signedIn)
        private set
    /** The line's state, for the status pill at the top of the page. */
    val link get() = client.link

    /** Pull down to refresh: asks the house for everything again, or connects afresh when the line has gone quiet. */
    fun refresh() {
        if (!signedIn) return
        if (!connected) { connect(); return }
        client.recheckTasks()
        client.refreshStates { alive -> if (!alive) connect() else refreshAll() }
    }

    var connected by mutableStateOf(false)
        private set
    /** Signed in through the Church Drive app: signing out is done there. */
    var borrowed by mutableStateOf(session.borrowed)
        private set

    // Signing in.
    var busy by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set
    var needCode by mutableStateOf(false)
        private set
    private var flowId = ""
    private var flowUrl = ""

    /** The house's address, for the link to Home Assistant when the Church Drive app isn't on the phone. */
    val houseAddress: String? get() = session.url

    /** A task another app asked to open (from the Church Drive app's Home page): shown on its page once its list has arrived. */
    var pendingUid by mutableStateOf<String?>(null)
        private set

    /** Opens the page of the task's list, and the task itself once it has loaded. */
    fun openFromLink(list: String, uid: String) {
        tab = when (list) {
            SHOPPING_LIST -> TodoTab.Shopping
            CLEANING_LIST -> TodoTab.Cleaning
            else -> TodoTab.Home
        }
        pendingUid = uid
    }

    /** A tapped notice asked for one tab (a [TodoTab] name); an unknown name changes nothing. */
    fun openTab(name: String) {
        TodoTab.entries.firstOrNull { it.name == name }?.let { tab = it }
    }

    fun clearPending() {
        pendingUid = null
    }

    /** The page a task was opened from (the Calendar), so closing its editor goes back there instead of staying on the list's page. */
    var returnTo: TodoTab? = null

    fun finishEdit() {
        returnTo?.let { tab = it }
        returnTo = null
    }

    /** Who is signed in (their name in Home Assistant); only their own list is ever shown. */
    var personName by mutableStateOf(session.personName)
        private set

    val settings = TodoSettings(app)
    var showDone by mutableStateOf(settings.showDone)
    var rememberPage by mutableStateOf(settings.rememberPage)
    var iconCount by mutableStateOf(settings.iconCount)
        private set

    fun changeIconCount(on: Boolean) {
        iconCount = on
        settings.iconCount = on
    }

    /** Tasks due today and overdue on the person's own list and the shared one: the number for the app icon. */
    fun dueCount(): Int =
        com.churchdrive.app.ui.tasksDueCount(listOf(TodoSection.Mine, TodoSection.Shared).mapNotNull { s -> listId(s)?.let { loaded[it] } }, java.time.LocalDate.now().toString())

    /** How long before its due time each task reminds, by "list|uid" (minutes; 0 is at the time): kept by the house. */
    private val leads = mutableStateMapOf<String, Int>()

    fun leadOf(section: TodoSection, item: TodoItem): Int? = listId(section)?.let { leads["$it|${item.uid}"] }

    /** Sets (or with null clears) a task's reminder lead. The house sends the reminder to the phone. */
    fun setLead(section: TodoSection, item: TodoItem, lead: Int?) {
        val id = listId(section) ?: return
        if (leadOf(section, item) == lead) return
        if (lead == null) leads.remove("$id|${item.uid}") else leads["$id|${item.uid}"] = lead
        api.request("church_drive/task_alerts/set", JSONObject().put("list", id).put("uid", item.uid).put("lead", lead ?: JSONObject.NULL)) { }
    }

    private fun loadLeads() {
        api.request("church_drive/task_alerts", JSONObject()) { r ->
            val o = (r as? JSONObject)?.optJSONObject("leads") ?: return@request
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                leads.clear()
                o.keys().forEach { k -> leads[k] = o.optInt(k) }
            }
        }
    }

    /** The page shown: My to-do, or the one last looked at when the person has asked for that. */
    var tab by mutableStateOf(if (settings.rememberPage) TodoTab.entries.firstOrNull { it.name == settings.lastPage } ?: TodoTab.Home else TodoTab.Home)
        private set

    /** The step of the Shopping walk-through showing (null when it is not). It starts by itself once; Settings replays it. */
    var tourStep by mutableStateOf<Int?>(null)
        private set

    /** Starts the walk-through from the first step, from the Home page, and counts it as seen. */
    fun startShoppingTour() {
        settings.shoppingTourSeen = true
        openTab(TodoTab.Home)
        tourStep = 0
    }

    /** Starts it by itself, once per phone, when the house has the shopping list ready. */
    fun maybeStartShoppingTour() {
        if (tourStep == null && !settings.shoppingTourSeen && connected && shopping?.main != null) startShoppingTour()
    }

    /** The next step, or the end after the last of [count]. */
    fun nextTourStep(count: Int) {
        val now = tourStep ?: return
        tourStep = if (now + 1 >= count) null else now + 1
    }

    fun endTour() { tourStep = null }

    fun openTab(t: TodoTab) {
        returnTo = null
        tab = t
        settings.lastPage = t.name
    }

    fun changeShowDone(on: Boolean) {
        showDone = on
        settings.showDone = on
    }

    fun changeRememberPage(on: Boolean) {
        rememberPage = on
        settings.rememberPage = on
    }

    // A newer test build of this app, asked about when the app comes to the front (not more than every ten minutes).
    var updateAvailable by mutableStateOf(false)
        private set
    private var lastUpdateCheck = 0L

    fun checkForUpdate(then: (Boolean) -> Unit = {}) {
        if (BuildConfig.PLAY) { then(false); return }
        lastUpdateCheck = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            val newer = UpdateCheck.check(okhttp3.OkHttpClient(), BuildConfig.BUILD.toIntOrNull() ?: 0, UpdateCheck.TODO_RELEASE_API)
            withContext(Dispatchers.Main) {
                updateAvailable = newer
                then(newer)
            }
        }
    }
    /** The tasks of each of the four lists, by entity id; a list is absent until it has arrived. */
    private val loaded = mutableStateMapOf<String, List<TodoItem>>()
    var problem by mutableStateOf<String?>(null)
        private set

    /** Why the last task could not be saved ("no answer from the house"), shown by the add box until the next try; null when it went well. */
    var notice by mutableStateOf<String?>(null)
        private set
    private val counts = HashMap<String, String?>()
    /** Tasks added while there was no line, waiting to be sent: (list, text, the uid shown meanwhile). */
    private val queuedAdds = mutableListOf<Triple<String, String, String>>()

    /** Every steps list and project, null until they arrive. */
    var shopping by mutableStateOf<ShoppingState?>(null)
        private set
    private var shoppingSub = -1

    init {
        viewModelScope.launch {
            client.userName.collect {
                if (it != null) {
                    session.savePerson(it)
                    personName = it
                    refreshAll()
                }
            }
        }
        // A list is read again whenever its count changes in the house, as the main app does.
        viewModelScope.launch {
            client.entities.collect { states ->
                listIds().forEach { id ->
                    val count = states[id]?.state
                    if (states.containsKey(id) && counts[id] != count) {
                        counts[id] = count
                        loadItems(id)
                    }
                }
            }
        }
        viewModelScope.launch {
            var failures = 0
            client.connection.collect { state ->
                connected = state == ConnectionState.Connected
                if (connected) {
                    failures = 0
                    refreshAll()
                    flushQueuedAdds()
                    // Steps lists and projects change in the house when anyone ticks one: read them again then.
                    if (shoppingSub >= 0) api.close(shoppingSub)
                    shoppingSub = api.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_shopping_changed")) { loadShoppingSoon() }
                }
                // Not given up on at once: Home Assistant may be restarting. A pasted token that is refused is just wrong.
                if (state == ConnectionState.AuthFailed && signedIn) {
                    if (session.refreshToken == null) {
                        signOut()
                    } else {
                        failures++
                        delay((2_000L * failures).coerceAtMost(30_000L))
                        if (signedIn) connect()
                    }
                }
            }
        }
        if (signedIn) connect()
    }

    private fun connect() {
        viewModelScope.launch(Dispatchers.IO) {
            val url = session.url ?: return@launch
            val token = session.freshToken() ?: return@launch
            withContext(Dispatchers.Main) { client.connect(url, token) }
        }
    }

    /** The app came to the front: connect again if the line has gone. */
    fun onForeground() {
        if (UpdateCheck.due(System.currentTimeMillis(), lastUpdateCheck)) checkForUpdate()
        importSignIn()
        freshness.onForeground()
        if (signedIn && !connected) connect()
    }

    /** Signs in with the Church Drive app's sign-in when it is on this phone, and follows it when it signs out or in as someone else. */
    private fun importSignIn() {
        if (signedIn && !session.borrowed) return
        viewModelScope.launch(Dispatchers.IO) {
            val found = SessionShare.read(getApplication())
            withContext(Dispatchers.Main) {
                when {
                    found is SharedLookup.Found -> {
                        val changed = !signedIn || session.url != found.session.url || session.refreshToken != found.session.refresh
                        session.saveBorrowed(found.session)
                        borrowed = true
                        signedIn = true
                        if (changed) {
                            client.disconnect()
                            connect()
                        }
                    }
                    found is SharedLookup.SignedOut && signedIn -> signOut()
                    else -> Unit
                }
            }
        }
    }

    // ---- Signing in ----

    fun login(url: String, username: String, password: String) {
        busy = true
        loginError = null
        flowUrl = url.trim().let { if ("://" in it) it else "http://$it" }
        viewModelScope.launch(Dispatchers.IO) {
            val opened = HaAuth.start(flowUrl)
            val step = if (opened is LoginStep.Credentials) {
                flowId = opened.flowId
                HaAuth.submit(flowUrl, opened.flowId, mapOf("username" to username.trim(), "password" to password))
            } else {
                opened
            }
            onStep(step)
        }
    }

    fun submitCode(code: String) {
        busy = true
        loginError = null
        viewModelScope.launch(Dispatchers.IO) { onStep(HaAuth.submit(flowUrl, flowId, mapOf("code" to code.trim()))) }
    }

    private suspend fun onStep(step: LoginStep) {
        when (step) {
            is LoginStep.Done -> {
                val tokens = HaAuth.exchange(flowUrl, step.code)
                withContext(Dispatchers.Main) {
                    busy = false
                    if (tokens == null) {
                        loginError = "Home Assistant didn't give a sign-in. Try again."
                    } else {
                        session.saveSignIn(flowUrl, tokens.access, tokens.refresh)
                        needCode = false
                        borrowed = false
                        signedIn = true
                        connect()
                    }
                }
            }
            is LoginStep.Credentials -> withContext(Dispatchers.Main) {
                flowId = step.flowId
                loginError = step.error ?: "Sign-in didn't work."
                busy = false
            }
            is LoginStep.Mfa -> withContext(Dispatchers.Main) {
                flowId = step.flowId
                needCode = true
                loginError = step.error
                busy = false
            }
            is LoginStep.Failed -> withContext(Dispatchers.Main) {
                loginError = step.message
                busy = false
            }
        }
    }

    fun signOut() {
        val url = session.url
        val refresh = session.refreshToken
        // A borrowed sign-in belongs to the Church Drive app: revoking it here would sign that app out too.
        if (url != null && refresh != null && !session.borrowed) viewModelScope.launch(Dispatchers.IO) { HaAuth.revoke(url, refresh) }
        client.disconnect()
        session.clear()
        borrowed = false
        signedIn = false
        personName = null
        loaded.clear()
        counts.clear()
    }

    // ---- Lists and tasks ----

    /** The signed-in person's own list: no one else's list is ever asked for. */
    private fun mineId() = myTodoList(personName)

    fun listId(section: TodoSection): String? = when (section) {
        TodoSection.Mine -> mineId()
        TodoSection.Shared -> SHARED_LIST
        TodoSection.Cleaning -> CLEANING_LIST
        TodoSection.House -> HOUSE_LIST
        TodoSection.Shopping -> SHOPPING_LIST
    }

    private fun listIds() = TodoSection.entries.mapNotNull { listId(it) }

    private fun refreshAll() {
        listIds().forEach { loadItems(it) }
        loadShopping()
        loadBins()
        loadLeads()
        calendar.load()
    }

    private fun loadItems(id: String) {
        viewModelScope.launch {
            // A failed or slow answer is asked for again; it is not taken for an empty list.
            var tries = 0
            while (tries < 4) {
                val result = api.ask("todo/item/list", data("entity_id" to id))
                if (result != null) {
                    problem = null
                    if (id == com.churchdrive.app.ui.SHARED_LIST) com.churchdrive.app.ui.TaskAssign.refresh(api)
                    loaded[id] = parseTodoItems(result)
                    return@launch
                }
                tries++
                delay(2_000L * tries)
            }
            if (loaded[id] == null) problem = "Couldn't read that list."
        }
    }

    /** The tasks of a list, null until they arrive. The house's list shows only the jobs for this person or for everyone. */
    fun items(section: TodoSection): List<TodoItem>? {
        val all = listId(section)?.let { loaded[it] }?.let { seen(listId(section).orEmpty(), it) } ?: return null
        if (section != TodoSection.House) return all
        val first = personName?.trim()?.substringBefore(' ')
        return sortedHouseTasks(all.map { it to houseTask(it) }.filter { houseTaskFor(it.second, first) }).map { it.first }
    }

    /** A shared task made for named people is only shown to them and to whoever made it. */
    private fun seen(id: String, all: List<TodoItem>): List<TodoItem> {
        val first = personName?.trim()?.substringBefore(' ')
        return all.filter { com.churchdrive.app.ui.TaskAssign.visible(id, it.uid, first) }
    }

    /** What the highlights card at the top shows: every list's tasks by entity id (the house's already filtered to this person). */
    fun highlightLists(): Map<String, List<TodoItem>> = buildMap {
        TodoSection.entries.filter { it != TodoSection.Shopping }.forEach { s ->
            val id = listId(s) ?: return@forEach
            val list = if (s == TodoSection.House) loaded[id]?.let { items(s) } else loaded[id]?.let { seen(id, it) }
            if (list != null) put(id, list)
        }
    }

    /** Whether the lists the highlights use have arrived. */
    val highlightsLoaded: Boolean get() = TodoSection.entries.any { it != TodoSection.Shopping && listId(it)?.let { id -> loaded.containsKey(id) } == true }

    /** How many tasks are still open on a page (for the badge on its button). */
    fun openCount(tab: TodoTab): Int =
        if (tab == TodoTab.Projects) projectsOpen().size
        else tab.sections.filter { it != TodoSection.House }.sumOf { s -> items(s)?.count { !it.done } ?: 0 }

    fun setDone(section: TodoSection, item: TodoItem, done: Boolean) {
        val id = listId(section) ?: return
        // Shown at once; the house's list is read again a moment later.
        loaded[id] = loaded[id].orEmpty().map { if (it.uid == item.uid) it.copy(done = done) else it }
        client.callService("todo", "update_item", id, data("item" to item.uid, "status" to if (done) "completed" else "needs_action"))
        changed(id)
    }

    /** "It's off" on a not-responding house task: it goes from the list now, and stays gone until the device has been back for a couple of minutes. */
    fun confirmOff(item: TodoItem) {
        loaded[HOUSE_LIST] = loaded[HOUSE_LIST].orEmpty().filter { it.uid != item.uid }
        client.confirmOff(item.summary) { changed(HOUSE_LIST) }
    }

    /** Ticks a task off from the highlights card, whichever list it is on. */
    fun tickByUid(list: String, uid: String, done: Boolean = true) {
        loaded[list] = loaded[list].orEmpty().map { if (it.uid == uid) it.copy(done = done) else it }
        client.callService("todo", "update_item", list, data("item" to uid, "status" to if (done) "completed" else "needs_action"))
        changed(list)
    }

    /** Saves an edited task (the fields `todo.update_item` takes: see `updateFields`). */
    fun save(section: TodoSection, fields: Map<String, Any?>) {
        val id = listId(section) ?: return
        client.callService("todo", "update_item", id, data(*fields.map { it.key to (it.value ?: JSONObject.NULL) }.toTypedArray()))
        changed(id)
    }

    fun remove(section: TodoSection, item: TodoItem) {
        val id = listId(section) ?: return
        loaded[id] = loaded[id].orEmpty().filter { it.uid != item.uid }
        client.callService("todo", "remove_item", id, data("item" to item.uid))
        changed(id)
    }

    fun add(section: TodoSection, text: String) {
        val id = listId(section) ?: return
        if (text.isBlank() || !section.canAdd) return
        val summary = text.trim()
        notice = null
        // Shown at once, and kept only if the house says it has it: a task sent down a line that was down used to vanish without a word.
        val local = TodoItem("local-${System.nanoTime()}", summary, false, null, null)
        loaded[id] = loaded[id].orEmpty() + local
        if (!connected) {
            // No line to the house right now: the task stays on screen and is sent as soon as the line is back.
            queuedAdds += Triple(id, summary, local.uid)
            notice = "No line to the house yet. \"$summary\" will be saved when it is back."
            connect()
            return
        }
        sendAdd(id, summary, local.uid)
    }

    private fun flushQueuedAdds() {
        val now = queuedAdds.toList()
        queuedAdds.clear()
        now.forEach { (list, text, uid) -> sendAdd(list, text, uid) }
    }

    private fun sendAdd(id: String, summary: String, localUid: String) {
        val body = JSONObject().put("domain", "todo").put("service", "add_item").put("service_data", data("item" to summary)).put("target", JSONObject().put("entity_id", id))
        client.request("call_service", body, 15_000L) { result ->
            viewModelScope.launch {
                if (result == null) {
                    loaded[id] = loaded[id].orEmpty().filter { it.uid != localUid }
                    // Say why: the house refused it (and what it said), or there was no line, or no answer came.
                    val why = when (val code = client.lastErrorCode) {
                        "no_line" -> "there is no line to the house"
                        "no_answer", null -> "the house didn't answer"
                        else -> "the house refused it (${listOfNotNull(code, client.lastErrorMessage).joinToString(": ")})"
                    }
                    notice = "Couldn't save \"$summary\": $why. Try again."
                } else {
                    notice = null
                    changed(id)
                }
            }
        }
    }

    // ---- Steps lists and projects (the house's own lists, kept by Church Drive) ----

    // ---- Bin days ----

    /** The bin schedule the house keeps (null until it has answered). */
    var bins by mutableStateOf<com.churchdrive.app.ui.BinSchedule?>(null)
        private set

    /** The Bins page is open. */
    var binsOpen by mutableStateOf(false)

    /** True while the house reads a photo or the council's dates. */
    var binsBusy by mutableStateOf(false)
        private set

    /** What was found (from a photo or the council) or is being edited, for the person to check before it is kept; null when nothing is. */
    var binsDraft by mutableStateOf<List<com.churchdrive.app.ui.BinDay>?>(null)

    /** A line about how the last bins step went (shown on the page). */
    var binsNote by mutableStateOf<String?>(null)

    fun loadBins() {
        viewModelScope.launch { com.churchdrive.app.ui.parseBinSchedule(api.ask("church_drive/bins", JSONObject()))?.let { bins = it } }
    }

    private fun binsWhy(): String = when (api.lastErrorCode) {
        "no_line" -> "There is no line to the house."
        "no_answer" -> "The house didn't answer. Try again."
        else -> client.lastErrorMessage?.takeIf { it.isNotBlank() } ?: "That didn't work. Try again."
    }

    private fun finishBinsRead(raw: Any?) {
        binsBusy = false
        val o = raw as? JSONObject
        val days = com.churchdrive.app.ui.parseBinDays(o?.optJSONArray("collections"))
        if (o == null) binsNote = binsWhy()
        else if (days.isEmpty()) binsNote = "Couldn't find any collection days. Try again closer, in better light."
        else { binsDraft = days; binsNote = null }
    }

    /** A photo of the council's calendar (base64 JPEG): the days it shows come back to be checked. */
    fun readBinPhoto(image: String) {
        binsBusy = true
        binsNote = null
        viewModelScope.launch { finishBinsRead(api.ask("church_drive/bins/photo", JSONObject().put("image", image))) }
    }

    /** The council's dates for an address number, to be checked. */
    fun lookupBins(uprn: String) {
        binsBusy = true
        binsNote = null
        viewModelScope.launch { finishBinsRead(api.ask("church_drive/bins/lookup", JSONObject().put("uprn", uprn))) }
    }

    /** Keeps the days the person checked (they replace the old schedule), with the address number and reminder hour when given. */
    fun saveBins(days: List<com.churchdrive.app.ui.BinDay>, hour: Int? = null, uprn: String? = null) {
        binsBusy = true
        val body = JSONObject().put("collections", com.churchdrive.app.ui.binDaysJson(days))
        hour?.let { body.put("hour", it) }
        uprn?.let { body.put("uprn", it) }
        viewModelScope.launch {
            val r = com.churchdrive.app.ui.parseBinSchedule(api.ask("church_drive/bins/save", body))
            binsBusy = false
            if (r != null) { bins = r; binsDraft = null; binsNote = null } else binsNote = binsWhy()
        }
    }

    private fun loadShopping() {
        viewModelScope.launch {
            parseShopping(api.ask("church_drive/shopping", JSONObject()))?.let { shopping = it }
        }
    }

    private fun first() = personName?.trim()?.substringBefore(' ').orEmpty()

    /** Steps lists on the Home page: those assigned to this person or shared with them, still open. */
    fun stepsLists(): List<ShoppingList> = shopping?.lists.orEmpty().filter { it.isSteps && !it.done && first() in it.people }

    private fun projectsOpen(): List<ShoppingList> = shopping?.lists.orEmpty().filter { it.isProject && !it.done && first() in it.people }

    fun projects(): List<ShoppingList> = projectsOpen().sortedWith(compareBy<ShoppingList>({ it.date.isEmpty() }, { it.date }))

    fun finishedProjects(): List<ShoppingList> = shopping?.lists.orEmpty().filter { it.isProject && it.done && first() in it.people }

    /** A list belongs to its person alone ("Mine") or to several ("Shared"). */
    fun shareLabel(l: ShoppingList): String = if (l.people.size > 1) "Shared" else "Mine"

    private fun sendList(type: String, body: JSONObject) {
        api.request(type, body) { loadShoppingSoon() }
    }

    private fun loadShoppingSoon() {
        android.os.Handler(android.os.Looper.getMainLooper()).post { loadShopping() }
    }

    /** Ticks a step or project step (shown at once; the house is then asked again). */
    fun tickStep(list: ShoppingList, item: ShoppingItem, done: Boolean) {
        val status = if (done) "bought" else "open"
        shopping = shopping?.let { st -> st.copy(lists = st.lists.map { l -> if (l.id == list.id) l.copy(items = l.items.map { if (it.id == item.id) it.copy(status = status) else it }, done = l.items.all { (if (it.id == item.id) status else it.status) != "open" } && l.items.isNotEmpty()) else l }) }
        sendList("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", status))
    }

    fun addStep(list: ShoppingList, text: String) {
        val steps = text.split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (steps.isEmpty()) return
        sendList("church_drive/shopping/add", JSONObject().put("list", list.id).put("items", JSONArray(steps)))
    }

    /** Changes the words of a step (shown at once; the house is then asked again). */
    fun renameStep(list: ShoppingList, item: ShoppingItem, text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || clean == item.text) return
        shopping = shopping?.let { st -> st.copy(lists = st.lists.map { l -> if (l.id == list.id) l.copy(items = l.items.map { if (it.id == item.id) it.copy(text = clean) else it }) else l }) }
        sendList("church_drive/shopping/rename", JSONObject().put("list", list.id).put("item", item.id).put("text", clean))
    }

    // ---- Snap to Shop: a barcode or a photo onto the right shopping list (docs/SNAP-TO-SHOP.md) ----

    /** What the house last said about a snap, or null. The screens that ask (which list, make a list, tick the items) and the Undo toast read it. */
    var snapOutcome by mutableStateOf<SnapOutcome?>(null)
        private set

    /** True while the house is looking a snap up. */
    var snapBusy by mutableStateOf(false)
        private set

    private fun snapWhy(): String = when (api.lastErrorCode) {
        "no_line" -> "There is no line to the house."
        "no_answer" -> "The house didn't answer. Try again."
        else -> "Clive couldn't do that. Try again."
    }

    private fun finishSnap(raw: Any?) {
        snapBusy = false
        snapOutcome = parseSnap(raw, snapWhy())
        if (snapOutcome is SnapOutcome.Added) loadShoppingSoon()
    }

    /** A scanned barcode: the house names it and, when the list is clear, puts it on. */
    fun snapBarcode(code: String) {
        snapBusy = true
        viewModelScope.launch { finishSnap(api.ask("church_drive/snap/barcode", JSONObject().put("code", code))) }
    }

    /** A photo of a product ("product") or of a list or receipt ("list"), as a base64 JPEG. */
    fun snapPhoto(image: String, mode: String, ean: String = "") {
        snapBusy = true
        viewModelScope.launch {
            finishSnap(api.ask("church_drive/snap/photo", JSONObject().put("image", image).put("mode", mode).apply { if (ean.isNotEmpty()) put("ean", ean) }))
            // A photo taken for an unknown barcode that couldn't be read: ask again (retake or type) instead of just failing.
            if (ean.isNotEmpty() && snapOutcome is SnapOutcome.Failed) snapOutcome = SnapOutcome.Unknown(ean)
        }
    }

    /** The barcode the camera is open for, to photograph the product it belongs to (a barcode the house did not know), or null. */
    var snapAskPhotoFor by mutableStateOf<String?>(null)
        private set

    /** Opens the camera on Product mode for an unknown barcode. */
    fun snapTakePhotoFor(ean: String) { snapOutcome = null; snapAskPhotoFor = ean }

    /** The camera opened by [snapTakePhotoFor] has closed. */
    fun snapPhotoClosed() { snapAskPhotoFor = null }

    /** Puts items ([text] with its barcode, or "") on a list the person chose, or on a new list with this name. */
    fun snapAdd(listId: String?, newList: String?, items: List<Pair<String, String>>) {
        snapBusy = true
        val list = JSONArray()
        items.forEach { (text, ean) -> list.put(JSONObject().put("text", text).apply { if (ean.isNotEmpty()) put("ean", ean) }) }
        val body = JSONObject().put("items", list)
        if (listId != null) body.put("list", listId)
        if (newList != null) body.put("new_list", newList)
        val known = when (val o = snapOutcome) {
            is SnapOutcome.Choose -> o.lists
            is SnapOutcome.Make -> o.lists
            is SnapOutcome.Added -> o.lists
            else -> emptyList()
        }
        viewModelScope.launch {
            val raw = api.ask("church_drive/snap/add", body)
            snapBusy = false
            val r = raw as? JSONObject
            snapOutcome = if (r == null) SnapOutcome.Failed(snapWhy()) else if (items.size == 1) {
                val ids = (0 until (r.optJSONArray("item_ids")?.length() ?: 0)).map { r.getJSONArray("item_ids").getString(it) }
                SnapOutcome.Added(items[0].first, r.optString("list"), r.optString("list_name"), ids, (r.optJSONArray("already")?.length() ?: 0) > 0, items[0].second, known)
            } else null
            loadShoppingSoon()
        }
    }

    /** The items ticked on a list or receipt photo: each goes on the list the house chose for it (one it wasn't sure of, or that needs a new list, goes on the main list). */
    fun snapAddMany(found: SnapOutcome.Found, picked: List<SnapFound>) {
        val main = found.lists.firstOrNull()?.id ?: shopping?.main?.id ?: return
        snapOutcome = null
        picked.groupBy { it.listId ?: main }.forEach { (list, items) -> snapAdd(list, null, items.map { it.name to "" }) }
        snapOutcome = null
    }

    /** Takes back what a snap added. */
    fun snapUndo(added: SnapOutcome.Added) {
        added.itemIds.forEach { sendList("church_drive/shopping/item", JSONObject().put("list", added.listId).put("item", it).put("status", "remove")) }
        snapOutcome = null
    }

    /** Names a barcode nobody online knew (or corrects a name); the house keeps it, then puts the item on its list. */
    fun snapName(ean: String, name: String) {
        snapBusy = true
        viewModelScope.launch {
            api.ask("church_drive/snap/fix", JSONObject().put("ean", ean).put("name", name))
            finishSnap(api.ask("church_drive/snap/barcode", JSONObject().put("code", ean)))
        }
    }

    fun snapDismiss() { snapOutcome = null }

    // ---- Scan to update: a barcode scanned for an item already on the list (see ItemScan) ----

    /** The scan in progress for one item, or null. */
    var itemScan by mutableStateOf<ItemScan?>(null)
        private set

    /** Opens the camera to read the barcode of [item]. */
    fun startItemScan(list: ShoppingList, item: ShoppingItem) { itemScan = ItemScan.Scanning(list.id, item) }

    /** The camera closed. A scan that was still waiting for a barcode is dropped. */
    fun itemScanClosed() {
        if (itemScan is ItemScan.Scanning) itemScan = null
        substituteAsk?.let { if (it.scanning) substituteAsk = it.copy(scanning = false) }
    }

    fun itemScanAgain() { itemScan?.let { itemScan = ItemScan.Scanning(it.listId, it.item) } }

    fun itemScanDismiss() { itemScan = null }

    /** A barcode was read: ask the house what it is (nothing is changed yet). */
    fun itemScanCode(code: String) {
        val sub = substituteAsk
        if (sub != null && sub.scanning) {
            viewModelScope.launch {
                val r = api.ask("church_drive/snap/lookup", JSONObject().put("code", code)) as? JSONObject
                val found = r?.takeIf { it.optString("status") == "found" }
                substituteAsk = substituteAsk?.copy(
                    scanning = false, text = found?.optString("name") ?: sub.text, ean = found?.optString("ean") ?: sub.ean,
                    message = if (found == null) "Clive doesn't know that barcode. Type what you bought." else "",
                )
            }
            return
        }
        val cur = itemScan ?: return
        itemScan = ItemScan.Looking(cur.listId, cur.item)
        viewModelScope.launch {
            val r = api.ask("church_drive/snap/lookup", JSONObject().put("code", code)) as? JSONObject
            itemScan = when (r?.optString("status")) {
                "found" -> ItemScan.Found(cur.listId, cur.item, r.optString("ean"), r.optString("name"), r.optString("size"), r.optInt("pack", 1).coerceAtLeast(1))
                "unknown" -> ItemScan.Failed(cur.listId, cur.item, "Clive doesn't know that barcode yet.")
                "invalid" -> ItemScan.Failed(cur.listId, cur.item, "That isn't a barcode Clive can read.")
                else -> ItemScan.Failed(cur.listId, cur.item, snapWhy())
            }
        }
    }

    /** The person said yes: a typed item takes the product's name and details, a photo item is linked to the barcode. */
    fun applyItemScan(found: ItemScan.Found) {
        itemScan = null
        viewModelScope.launch {
            api.ask("church_drive/snap/apply", JSONObject().put("list", found.listId).put("item", found.item.id).put("code", found.ean).put("mode", if (found.item.photo.isNotEmpty()) "link" else "update"))
            loadShopping()
        }
    }

    // ---- Shopping: the main list and its trips ----

    /** Adds what was typed to the main shopping list: one item per line or comma, each with an optional quantity ("milk 2") and note. */
    fun addShopping(text: String) {
        val main = shopping?.main ?: return
        val items = com.churchdrive.app.ui.splitItems(text)
        if (items.isEmpty()) return
        sendList("church_drive/shopping/add", JSONObject().put("list", main.id).put("items", JSONArray(items)))
    }

    /** Marks a main-list item bought, not available or open again (shown at once; the house is then asked again). */
    fun setShoppingItem(list: ShoppingList, item: ShoppingItem, status: String) {
        shopping = shopping?.let { st ->
            st.copy(lists = st.lists.map { l ->
                if (l.id != list.id) l else if (status == "unavailable") l.copy(items = l.items.filter { it.id != item.id })
                else l.copy(items = l.items.map { if (it.id == item.id) it.copy(status = status) else it })
            })
        }
        sendList("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", status))
    }

    /**
     * Saves an edit of a main-list item: its words, how many to buy, the pack size (1 = not a multipack) and its note. Shown at once; the house
     * is then asked (a rename, and the other fields in one call), and its answer replaces the list.
     */
    fun editShoppingItem(list: ShoppingList, item: ShoppingItem, text: String, qty: Int, pack: Int, note: String, cat: String = item.cat, packAsked: Boolean = true) {
        val clean = text.trim().ifEmpty { item.text }
        val q = qty.coerceIn(1, 99)
        val p = pack.coerceIn(1, 99)
        shopping = shopping?.let { st ->
            st.copy(lists = st.lists.map { l ->
                if (l.id != list.id) l else l.copy(items = l.items.map { if (it.id == item.id) it.copy(text = clean, qty = q, pack = p, note = note.trim(), cat = cat, psize = if (packAsked) "known" else it.psize) else it })
            })
        }
        if (clean != item.text) sendList("church_drive/shopping/rename", JSONObject().put("list", list.id).put("item", item.id).put("text", clean))
        val body = JSONObject().put("list", list.id).put("item", item.id).put("qty", q).put("note", note.trim())
        if (packAsked) body.put("pack", p)
        if (cat != item.cat) body.put("cat", cat)  // the house remembers the aisle for this product, on every list
        sendList("church_drive/shopping/fields", body)
    }

    /**
     * Chooses the shopping aisles, in shop order (the catch-all "Unsorted" is always last and is not sent). [renames] says which old name became which
     * new one, so the items follow it. Shown at once; the house's answer replaces it.
     */
    fun setAisles(aisles: List<String>, renames: Map<String, String> = emptyMap()) {
        val clean = aisles.map { it.trim() }.filter { it.isNotEmpty() && !it.equals("Unsorted", true) && !it.equals("Other", true) }.distinctBy { it.lowercase() }
        shopping = shopping?.let { it.copy(aisles = clean, categories = clean + "Unsorted") }
        val rn = JSONObject().also { o -> renames.forEach { (a, b) -> o.put(a, b) } }
        sendList("church_drive/shopping/aisles", JSONObject().put("aisles", org.json.JSONArray(clean)).put("renames", rn))
    }

    /** Stops always putting a product in the aisle that was chosen for it. */
    fun forgetAisle(key: String) {
        shopping = shopping?.let { st -> st.copy(remembered = st.remembered.filter { it.key != key }) }
        sendList("church_drive/shopping/forget_aisle", JSONObject().put("key", key))
    }

    /** Takes an item off the main list for good (not "not available": that one is remembered for next time). */
    fun deleteShoppingItem(list: ShoppingList, item: ShoppingItem) {
        shopping = shopping?.let { st -> st.copy(lists = st.lists.map { l -> if (l.id != list.id) l else l.copy(items = l.items.filter { it.id != item.id }) }) }
        sendList("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", "remove"))
    }

    // ---- Shopping mode: tick things into the trolley as you go round the shop ----

    /** Whether Shopping mode is showing (it covers the app). Opened by its button on the summary card or by a notification's tap. */
    var shopMode by mutableStateOf(false)

    fun openShoppingMode() { shopMode = true; loadShopping() }

    /** How many of [item] are in the trolley so far (the stepper). Shown at once; all of them puts it in the trolley. */
    fun setGot(list: ShoppingList, item: ShoppingItem, got: Int) {
        val n = got.coerceIn(0, item.qty)
        if (n >= item.qty) { setShoppingItem(list, item.copy(got = n), "bought"); return }
        shopping = shopping?.let { st -> st.copy(lists = st.lists.map { l -> if (l.id != list.id) l else l.copy(items = l.items.map { if (it.id == item.id) it.copy(got = n) else it }) }) }
        sendList("church_drive/shopping/fields", JSONObject().put("list", list.id).put("item", item.id).put("got", n))
    }

    /** Confirm on a part-done item: what is in the trolley is bought and the rest is carried over for next time. */
    fun confirmPartial(list: ShoppingList, item: ShoppingItem) {
        val rest = item.qty - item.got
        shopping = shopping?.let { st ->
            st.copy(
                lists = st.lists.map { l -> if (l.id != list.id) l else l.copy(items = l.items.map { if (it.id == item.id) it.copy(status = "bought", qty = item.got, orig = item.qty, got = 0) else it }) },
                missed = if (list.main && rest > 0 && item.text !in st.missed) st.missed + item.text else st.missed,
                missedQty = if (list.main && rest > 1) st.missedQty + (item.text to rest) else st.missedQty,
            )
        }
        sendList("church_drive/shopping/split", JSONObject().put("list", list.id).put("item", item.id))
    }

    /** Found the part that was missing: on the main list it is in the trolley with the rest of that item; on a trip it was an item of its own. */
    fun foundMissing(list: ShoppingList, text: String, item: ShoppingItem? = null) {
        if (item != null) { setShoppingItem(list, item, "bought"); return }
        shopping = shopping?.let { st -> st.copy(missed = st.missed.filter { it != text }, missedQty = st.missedQty - text) }
        sendList("church_drive/shopping/found", JSONObject().put("list", list.id).put("text", text))
    }

    /** Shopping mode's Finish: part-done items are confirmed and the open items in [drop] (not wanted next week) are removed. */
    fun finishShopping(list: ShoppingList, drop: List<String>) {
        sendList("church_drive/shopping/finish", JSONObject().put("list", list.id).put("drop", JSONArray(drop)))
    }

    /** Puts what wasn't available last time back on the main list. */
    fun addBackMissed() {
        val st = shopping ?: return
        val main = st.main ?: return
        if (st.missed.isEmpty()) return
        sendList("church_drive/shopping/add", JSONObject().put("list", main.id).put("items", JSONArray(st.missed.map { JSONObject().put("text", it).put("label", "missed") })))
    }

    /** Puts the substitute Clive remembers on the list in place of a missed item. */
    fun useSubstitute(swap: com.churchdrive.app.ui.ShoppingSwap) {
        val main = shopping?.main ?: return
        sendList("church_drive/shopping/use_substitute", JSONObject().put("list", main.id).put("original", swap.original))
    }

    // ---- Substitute purchased: asked only after an item is marked Not available (see SubstituteSheet) ----

    /** The question after Not available, or null. [text] and [ean] fill in when a barcode is scanned or the name is typed. */
    var substituteAsk by mutableStateOf<SubstituteAsk?>(null)
        private set

    /** Marks an item not available in shopping mode, then asks if something else was bought instead. */
    fun markUnavailable(list: ShoppingList, item: ShoppingItem) {
        setShoppingItem(list, item, "unavailable")
        substituteAsk = SubstituteAsk(list.id, item.text, item.qty.coerceAtLeast(1))
    }

    fun substituteEdit(ask: SubstituteAsk) { substituteAsk = ask }

    fun substituteDismiss() { substituteAsk = null }

    /** Records what was bought instead: it goes in the trolley and Clive remembers the swap. */
    fun substituteConfirm() {
        val ask = substituteAsk ?: return
        substituteAsk = null
        if (ask.text.isBlank()) return
        sendList("church_drive/shopping/substitute", JSONObject().put("list", ask.listId).put("original", ask.original).put("text", ask.text.trim()).put("qty", ask.qty).apply { if (ask.ean.isNotEmpty()) put("ean", ask.ean) })
    }

    /** Puts an item of the Last shop back on the main list, marked From last shop. */
    fun addFromLastShop(item: com.churchdrive.app.ui.LastShopItem) {
        val main = shopping?.main ?: return
        sendList("church_drive/shopping/add", JSONObject().put("list", main.id).put("items", JSONArray().put(JSONObject().put("text", item.text).put("cat", item.cat).put("qty", item.qty).put("label", "last"))))
    }

    /** Takes a Frequently purchased item off the list: Clive leaves it out for a few weeks. */
    fun removeFrequent(list: ShoppingList, item: ShoppingItem) {
        shopping = shopping?.copy(lists = shopping!!.lists.map { l -> if (l.id == list.id) l.copy(items = l.items.filter { it.id != item.id }) else l })
        sendList("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", "remove"))
    }

    /** Answers Clive's offer of the weekly grocery shop: true makes the trip (the open items move onto it), false turns it down. */
    fun answerOffer(accept: Boolean) {
        shopping = shopping?.copy(offer = null)
        sendList("church_drive/shopping/offer", JSONObject().put("accept", accept))
    }

    /** Says this person has started (or finished) shopping, so the others see it. */
    fun setShoppingNow(on: Boolean) {
        sendList("church_drive/shopping/now", JSONObject().put("on", on))
    }

    fun removeStep(list: ShoppingList, item: ShoppingItem) {
        sendList("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", "remove"))
    }

    /** Starts a project for this person, or for everyone in the house when [shared]. */
    fun createProject(name: String, shared: Boolean, date: String, steps: List<String>) {
        if (name.isBlank()) return
        val who = if (shared) shopping?.people.orEmpty().ifEmpty { listOf(first()) } else listOf(first())
        sendList(
            "church_drive/shopping/create",
            JSONObject().put("name", name.trim()).put("kind", "project").put("people", JSONArray(who)).put("date", date).put("items", JSONArray(steps)).put("include_missed", false),
        )
    }

    /** Changes a project's name, who it is for (Mine or Shared) and its target date ("" for none). */
    fun updateProject(list: ShoppingList, name: String, shared: Boolean, date: String) {
        if (name.isBlank()) return
        val who = if (shared) shopping?.people.orEmpty().ifEmpty { list.people } else listOf(first())
        shopping = shopping?.let { st -> st.copy(lists = st.lists.map { if (it.id == list.id) it.copy(name = name.trim(), people = who, date = date) else it }) }
        sendList("church_drive/shopping/update", JSONObject().put("list", list.id).put("name", name.trim()).put("people", JSONArray(who)).put("date", date))
    }

    fun deleteProject(list: ShoppingList) {
        shopping = shopping?.let { st -> st.copy(lists = st.lists.filter { it.id != list.id }) }
        sendList("church_drive/shopping/delete", JSONObject().put("list", list.id))
    }

    private fun tabOf(l: AssistantList): TodoSection = when (l) {
        AssistantList.Mine -> TodoSection.Mine
        AssistantList.Shared -> TodoSection.Shared
        AssistantList.Cleaning -> TodoSection.Cleaning
    }

    private fun listName(t: TodoSection) = when (t) {
        TodoSection.Mine -> "your list"
        TodoSection.Shared -> "the shared list"
        TodoSection.Cleaning -> "the cleaning list"
        TodoSection.House -> "the house list"
        TodoSection.Shopping -> "the shopping list"
    }

    /**
     * Clive To Do: does one typed or spoken sentence and says what happened. It can only add a task to the person's own, the shared or
     * the cleaning list, or tick one off there; every other sentence is turned down, so nothing else in the house is reachable from here.
     */
    /** Asks the house what the assistant is called (remembered, so it is right before the house answers next time). */
    fun refreshAssistantName(context: android.content.Context) {
        api.request("church_drive/assist/info", JSONObject()) { r ->
            if (r is JSONObject) android.os.Handler(android.os.Looper.getMainLooper()).post { AssistantBrand.update(context, r.optString("name"), null) }
        }
    }

    fun askAssistant(input: String): String {
        if (!connected) return "I can't reach the house right now."
        return when (val c = parseAssistantTodo(input)) {
            is AssistantTodoCommand.Add -> {
                val tab = tabOf(c.list)
                if (listId(tab) == null) return "I can't find that list."
                c.items.forEach { add(tab, it) }
                "Added ${spokenList(c.items)} to ${listName(tab)}."
            }
            is AssistantTodoCommand.Done -> {
                val tabs = c.list?.let { listOf(tabOf(it)) } ?: listOf(TodoSection.Mine, TodoSection.Shared, TodoSection.Cleaning)
                val found = tabs.flatMap { t ->
                    when (val m = matchOpenTask(items(t).orEmpty(), c.text)) {
                        is AssistantMatch.One -> listOf(t to m.item)
                        is AssistantMatch.Several -> m.items.map { t to it }
                        AssistantMatch.None -> emptyList()
                    }
                }
                when {
                    found.isEmpty() -> "I can't find \"${c.text}\" on your open lists."
                    found.size == 1 -> {
                        setDone(found[0].first, found[0].second, true)
                        "Ticked off ${found[0].second.summary}."
                    }
                    else -> "Which one? " + spokenList(found.map { "${it.second.summary} (${listName(it.first)})" }) + ". Say a bit more of its name."
                }
            }
            AssistantTodoCommand.Unknown -> "I can only add things and tick them off here. Try \"add milk\" or \"tick off the bins\"."
        }
    }

    private fun changed(id: String) {
        viewModelScope.launch {
            // The house needs a moment to apply the change before the list is read again.
            delay(400)
            loadItems(id)
        }
    }
}
