package com.churchdrive.todo

import com.churchdrive.app.ui.sidebarBottomInset
import com.churchdrive.app.ui.CdVectors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import kotlinx.coroutines.launch
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.AssistantBrand
import com.churchdrive.app.ui.AppNavigationBar
import com.churchdrive.app.ui.navBarItemColors
import com.churchdrive.app.ui.acrylicBehind
import com.churchdrive.app.ui.rememberToTop
import com.churchdrive.app.ui.withoutBottom
import com.churchdrive.app.ui.sidesOnly
import com.churchdrive.app.ui.CliveTopBar
import dev.chrisbanes.haze.HazeState
import com.churchdrive.app.ui.HouseTask
import com.churchdrive.app.ui.PersonButton
import com.churchdrive.app.ui.TodoItem
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneColors
import com.churchdrive.app.ui.ShoppingList
import com.churchdrive.app.ui.ShoppingTourOverlay
import com.churchdrive.app.ui.TourFacts
import com.churchdrive.app.ui.TourHost
import com.churchdrive.app.ui.TourTarget
import com.churchdrive.app.ui.TourTargets
import com.churchdrive.app.ui.shoppingTourSteps
import com.churchdrive.app.ui.tourStepDone
import com.churchdrive.app.ui.tourTarget
import com.churchdrive.app.ui.houseTask
import com.churchdrive.app.ui.canConfirmOff
import com.churchdrive.app.ui.houseTaskHaPath
import com.churchdrive.app.ui.houseTaskPage
import com.churchdrive.app.ui.isStepsTask
import com.churchdrive.app.ui.shoppingIdOf
import com.churchdrive.app.ui.taskLine
import com.churchdrive.app.ui.glowBehind
import com.churchdrive.app.ui.toneColors

/** A page's icon on the bottom bar: the house's own house for Home, the sparkles for Cleaning, the cart, and a board of columns for Projects. */
@Composable
private fun TabIcon(tab: TodoTab) {
    when (tab) {
        TodoTab.Home -> Icon(androidx.compose.ui.res.painterResource(com.churchdrive.core.R.drawable.cd_house), contentDescription = null)
        TodoTab.Calendar -> com.churchdrive.app.ui.CdIcon("cd:calendar", androidx.compose.material3.LocalContentColor.current, 24.dp)
        TodoTab.Shopping -> Icon(CdVectors.Cart, contentDescription = null)
        TodoTab.Cleaning -> com.churchdrive.app.ui.CdIcon("cd:sparkles", androidx.compose.material3.LocalContentColor.current, 24.dp)
        TodoTab.Projects -> com.churchdrive.app.ui.CdIcon("cd:board", androidx.compose.material3.LocalContentColor.current, 24.dp)
    }
}

/** A section's icon, in the section's colour. */
@Composable
private fun SectionIcon(section: TodoSection, tint: androidx.compose.ui.graphics.Color) {
    when (section) {
        TodoSection.Mine -> Icon(CdVectors.Person, contentDescription = null, tint = tint)
        TodoSection.Shared -> Icon(CdVectors.Group, contentDescription = null, tint = tint)
        TodoSection.House -> Icon(androidx.compose.ui.res.painterResource(com.churchdrive.core.R.drawable.cd_house), contentDescription = null, tint = tint)
        TodoSection.Shopping -> Icon(CdVectors.Cart, contentDescription = null, tint = tint)
        TodoSection.Cleaning -> com.churchdrive.app.ui.CdIcon("cd:sparkles", tint, 24.dp)
    }
}

/**
 * The signed-in app, laid out like the main Church Drive app: a collapsing white title with the person's initial, the to-do
 * highlights, then each page's sections (a heading outside, a card of tasks inside), and the pages along the bottom
 * (Home, Shopping, Cleaning and Projects).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoApp(vm: TodoModel) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    // Pressing a page's button shows it from its top; the page scrolls under the acrylic bar.
    val pageScroll = rememberScrollState()
    val acrylic = remember { HazeState() }
    val toTop = rememberToTop(pageScroll, scroll)
    // The account panel (null shut, "account", "settings" or "about"), which slides in from the right.
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    // Clive To Do: the small add-and-tick-off assistant.
    var assistantOpen by rememberSaveable { mutableStateOf(false) }
    // Snap to Shop: the camera, opened by the button above Clive's.
    var snapOpen by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { AssistantBrand.load(context) }
    androidx.compose.runtime.LaunchedEffect(vm.connected) { if (vm.connected) vm.refreshAssistantName(context) }
    val tab = vm.tab
    // Back from any page goes to Home; on Home the activity asks before leaving.
    com.churchdrive.app.ui.UsesBackgroundTone(tab.tone)
    com.churchdrive.app.ui.BackToFirstPage(tab, TodoTab.Home, enabled = panel == null) { vm.openTab(it) }
    val tourTargets = remember { TourTargets() }
    // The number of tasks due on the app icon, when the person has asked for it.
    val due = vm.dueCount()
    androidx.compose.runtime.LaunchedEffect(due, vm.iconCount) { TaskBadge.update(context, due, vm.iconCount) }
    // Swiping left anywhere that doesn't scroll sideways opens the account panel, as in the main app, as well as its button.
    var swiped by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0f) }
    TourHost(tourTargets) {
    Box(
        Modifier.fillMaxSize().pointerInput(panel) {
            if (panel == null) {
                detectHorizontalDragGestures(
                    onDragStart = { swiped = 0f },
                    onDragEnd = { if (swiped < -120f) panel = "account" },
                    onHorizontalDrag = { _, dx -> swiped += dx },
                )
            }
        },
    ) {
    val link by vm.link.collectAsState()
    // The pull is outside the Scaffold so the collapsing title bar hears the drag first and can open before a pull starts.
    com.churchdrive.app.ui.LinkRefresh(link, vm::refresh, Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = com.churchdrive.app.ui.pageColour(),
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            // The slim acrylic bar, as the bottom bar: the app's icon beside the title.
            CliveTopBar(
                acrylic, tab.title, scroll, bold = setOf("Clive"), logo = com.churchdrive.core.R.drawable.cd_logo_todo, leading = if (tab == TodoTab.Home) null else ({ TabIcon(tab) }),
                actions = {
                    if (tab == TodoTab.Calendar) CalendarActions(vm.calendar)
                    // A round button with the person's initial opens the account panel, as in the main app.
                    PersonButton(vm.personName) { panel = "account" }
                },
            )
        },
        floatingActionButton = {
            if (vm.connected && tab != TodoTab.Calendar) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.tourTarget(TourTarget.Camera)) { SnapButton { snapOpen = true } }
                    AssistantButton { assistantOpen = true }
                }
            }
        },
        bottomBar = {
            AppNavigationBar(acrylic, sidebarOpen = panel != null, onSidebar = { panel = if (panel == null) "account" else null }) {
                TodoTab.entries.forEach { t ->
                    // No count on the buttons: the summary at the top of every page already says what is waiting.
                    NavigationBarItem(
                        modifier = if (t == TodoTab.Shopping) Modifier.tourTarget(TourTarget.ShoppingTab) else Modifier,
                        colors = navBarItemColors(),
                        selected = t == tab && panel == null,
                        onClick = { panel = null; vm.openTab(t); toTop() },
                        icon = { TabIcon(t) },
                        label = { Text(t.label, fontSize = 11.sp, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        // The page scrolls under the acrylic bar, so the bar's height is padding at the foot of the page, not around it.
        Box(Modifier.fillMaxSize().acrylicBehind(acrylic)) {
        if (tab == TodoTab.Calendar) {
            // The calendar lays itself out (a month and a sliding agenda), so it is not inside the scrolling page.
            Box(Modifier.fillMaxSize().padding(padding.withoutBottom()).padding(bottom = padding.calculateBottomPadding())) { CalendarPage(vm.calendar) }
        } else
        Column(
            modifier = Modifier.fillMaxSize().imePadding().padding(padding.sidesOnly()).verticalScroll(pageScroll).padding(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            com.churchdrive.app.ui.UpdateNotice(BuildConfig.PLAY, vm.updateAvailable, com.churchdrive.app.UpdateCheck.TODO_APK_URL, "Clive Tasks", appKey = "todo", api = vm.api, appVersion = BuildConfig.VERSION_NAME)
            com.churchdrive.app.ui.CompatNotice(vm.api, BuildConfig.VERSION_NAME, "Clive Tasks")
            if (tab != TodoTab.Calendar) TodoSummary(vm) { panel = null; vm.openTab(TodoTab.Home); toTop() }
            when (tab) {
                TodoTab.Calendar -> {}
                TodoTab.Home -> {
                    Section(vm, TodoSection.Mine)
                    Section(vm, TodoSection.Shared)
                    StepsSection(vm)
                    Section(vm, TodoSection.House)
                }
                TodoTab.Shopping -> ShoppingPage(vm)
                TodoTab.Cleaning -> {
                    Section(vm, TodoSection.Cleaning)
                    BinsCard(vm)
                }
                TodoTab.Projects -> ProjectsPage(vm)
            }
            Spacer(Modifier.height(16.dp))
            Spacer(Modifier.height(padding.calculateBottomPadding()))
        }
        }
    }
    }
    TodoPanel(panel, { panel = it }, vm, acrylic = acrylic, bottomInset = sidebarBottomInset())
    if (assistantOpen) AssistantSheet(vm) { assistantOpen = false }
    SnapResults(vm)
    ItemScanSheet(vm)
    SubstituteSheet(vm)
    if (vm.itemScan is ItemScan.Scanning || vm.substituteAsk?.scanning == true) SnapScreen(vm, scanOnly = true) { vm.itemScanClosed() }
    if (snapOpen || vm.snapAskPhotoFor != null) SnapScreen(vm, vm.snapAskPhotoFor) { snapOpen = false; vm.snapPhotoClosed() }
    if (vm.shopMode) ShoppingModeScreen(vm)
    if (vm.binsOpen) BinsPage(vm)
    ShoppingTour(vm, tourTargets)
    }
    }
}

/** The Shopping walk-through over the page: starts by itself once, moves on when the person does the step, and ends on Skip or Done. */
@Composable
private fun ShoppingTour(vm: TodoModel, targets: TourTargets) {
    androidx.compose.runtime.LaunchedEffect(vm.connected, vm.shopping?.main != null) { vm.maybeStartShoppingTour() }
    val index = vm.tourStep ?: return
    val state = vm.shopping
    val openCount = state?.main?.items?.count { it.status == "open" } ?: 0
    val steps = remember(openCount > 0, state?.main?.items?.any { it.status == "open" && it.label == "frequent" } == true) { shoppingTourSteps(TourFacts(openCount > 0, state?.main?.items?.any { it.status == "open" && it.label == "frequent" } == true)) }
    val startCount = remember(index) { openCount }
    androidx.compose.runtime.LaunchedEffect(index, vm.tab, openCount) {
        val step = steps.getOrNull(index) ?: return@LaunchedEffect
        if (step.doIt && tourStepDone(step, vm.tab == TodoTab.Shopping, openCount, startCount)) {
            kotlinx.coroutines.delay(600)
            vm.nextTourStep(steps.size)
        }
    }
    ShoppingTourOverlay(targets, steps, index, onNext = {
        // Next on the first step opens Shopping itself, so the next step has its page.
        if (steps.getOrNull(index)?.target == TourTarget.ShoppingTab) vm.openTab(TodoTab.Shopping)
        vm.nextTourStep(steps.size)
    }, onSkip = { vm.endTour() }, demo = { SnapDemo() })
}

/** The highlights card at the top of every page, as on the main app's Home page: what is waiting for this person, and a tile to the lists. */
@Composable
private fun TodoSummary(vm: TodoModel, onOpen: () -> Unit) {
    val first = vm.personName?.trim()?.substringBefore(' ')
    var ticked by remember { mutableStateOf(setOf<String>()) }
    val all = com.churchdrive.app.ui.mergeHighlights(
        com.churchdrive.app.ui.todoHighlights(vm.highlightLists(), first),
        com.churchdrive.app.ui.calendarHighlights(vm.calendar.events),
    ).filter { it.uid !in ticked }
    val shown = all.take(3)
    com.churchdrive.app.ui.TodoHighlightsView(shown, all.size - shown.size, vm.highlightsLoaded, onOpen, { onOpen() }, showOpen = false, below = { ShoppingModeRow(vm) }) { h ->
        ticked = ticked + h.uid
        if (h.list == com.churchdrive.app.ui.CALENDAR_LIST) vm.calendar.events.firstOrNull { it.id == h.uid }?.let { vm.calendar.mark(it, com.churchdrive.app.ui.CalState.DONE) }
        else vm.tickByUid(h.list, h.uid)
    }
}

/** A heading that sits outside its cards, so a section can hold several cards later. */
@Composable
internal fun SectionHeader(title: String, count: String?, tone: ToneColors, icon: @Composable () -> Unit) {
    // The shared section heading (core): the icon in the tinted circle, the title, the count as a pill.
    com.churchdrive.app.ui.SectionHeaderRow(title, count, tone.accent, icon)
}

/** One of a page's lists: its heading, then its card. */
@Composable
private fun Section(vm: TodoModel, section: TodoSection) {
    val tone = toneColors(section.tone)
    val open = vm.items(section)?.count { !it.done }
    SectionHeader(section.title, open?.let { if (section == TodoSection.House) "$it jobs" else "$it to do" }, tone) { SectionIcon(section, tone.accent) }
    TaskCard(vm, section)
}

/** A page's card of tasks, in the section's colour like the main app's task cards. */
@Composable
private fun TaskCard(vm: TodoModel, section: TodoSection) {
    val tone = toneColors(section.tone)
    // Redraws when who a shared task is for changes.
    val assignRev by com.churchdrive.app.ui.TaskAssign.version.collectAsState()
    val items = if (assignRev >= 0) vm.items(section) else null
    val context = androidx.compose.ui.platform.LocalContext.current
    var text by rememberSaveable(section) { mutableStateOf("") }
    var showDone by rememberSaveable(section) { mutableStateOf(vm.showDone) }
    var editing by remember(section) { mutableStateOf<TodoItem?>(null) }
    var openList by remember(section) { mutableStateOf<String?>(null) }
    openList?.let { id -> com.churchdrive.app.ui.ShoppingScreen(id) { openList = null } }
    // A task asked for from the Church Drive app's Home page opens for editing as soon as its list has arrived.
    val pending = vm.pendingUid
    androidx.compose.runtime.LaunchedEffect(pending, items, section) {
        if (pending != null && items != null && section != TodoSection.House) {
            items.firstOrNull { it.uid == pending }?.let {
                editing = it
                vm.clearPending()
            }
        }
    }
    editing?.let { item ->
        TodoEditDialog(
            item, vm.listId(section).orEmpty(), vm.personName?.trim()?.substringBefore(' '), tone, vm.leadOf(section, item), section != TodoSection.House,
            onSave = { fields, lead -> vm.save(section, fields); vm.setLead(section, item, lead); editing = null; vm.finishEdit() },
            onDelete = { vm.remove(section, item); editing = null; vm.finishEdit() },
            onClose = { editing = null; vm.finishEdit() },
        )
    }
    Surface(shape = RoundedCornerShape(28.dp), color = tone.container, contentColor = tone.onContainer, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.glowBehind(tone.container).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (vm.listId(section) == null) {
                Text("Your list isn't ready yet.", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            val open = items.orEmpty().filter { !it.done }.sortedWith(compareBy<TodoItem>({ it.due == null }, { it.due }))
            when {
                items == null -> Text(vm.problem ?: "Loading…", style = MaterialTheme.typography.bodyMedium)
                open.isEmpty() -> Text(if (section == TodoSection.House) "Nothing from the house right now." else "All done", style = MaterialTheme.typography.titleMedium)
            }
            open.forEach { item ->
                if (section == TodoSection.House) HouseRow(item, houseTask(item), tone, onOff = { vm.confirmOff(item) }) { ChurchDriveLinkOpen(context, item, vm.houseAddress) } else TaskRow(item, tone, onEdit = { editing = item }, onOpenList = { openList = it }) { vm.setDone(section, item, true) }
            }
            // Finished tasks, kept out of the way until asked for; tick one to bring it back.
            val finished = items.orEmpty().filter { it.done }
            if (finished.isNotEmpty() && section != TodoSection.House) {
                Row(Modifier.fillMaxWidth().clickable { showDone = !showDone }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Done (${finished.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    com.churchdrive.app.ui.HaIcon(if (showDone) "cd:eye-off" else "cd:eye", CdVectors.Info, MaterialTheme.colorScheme.onSurfaceVariant, 24.dp)
                }
                if (showDone) finished.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Checkbox(checked = true, onCheckedChange = { vm.setDone(section, item, false) }, colors = checks(tone))
                        Text(
                            item.summary, style = MaterialTheme.typography.bodyLarge, textDecoration = TextDecoration.LineThrough,
                            color = tone.onContainer.copy(alpha = 0.6f), modifier = Modifier.weight(1f).clickable { editing = item },
                        )
                    }
                }
            }
            if (section.canAdd) vm.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            if (section.canAdd) AddRow(
                when (section) {
                    TodoSection.Shopping -> "Add an item"
                    TodoSection.Cleaning -> "Add a cleaning task"
                    TodoSection.Shared -> "Add a shared task"
                    else -> "Add a task"
                },
                text, { text = it }, tone,
            ) { vm.add(section, text); text = "" }
        }
    }
}

/** The text box and round plus button at the foot of a card. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun AddRow(hint: String, text: String, onText: (String) -> Unit, tone: ToneColors, onAdd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        androidx.compose.material3.TextField(
            value = text, onValueChange = onText, placeholder = { Text(hint) }, singleLine = true,
            modifier = Modifier.weight(1f).bringIntoViewRequester(bring).onFocusEvent { if (it.isFocused) scope.launch { kotlinx.coroutines.delay(300); bring.bringIntoView() } },
            shape = RoundedCornerShape(16.dp),
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedContainerColor = tone.onContainer.copy(alpha = 0.12f), unfocusedContainerColor = tone.onContainer.copy(alpha = 0.08f),
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedTextColor = tone.onContainer, unfocusedTextColor = tone.onContainer,
                focusedPlaceholderColor = tone.onContainer.copy(alpha = 0.6f), unfocusedPlaceholderColor = tone.onContainer.copy(alpha = 0.6f),
                cursorColor = tone.accent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
        )
        FilledIconButton(
            onClick = onAdd,
            enabled = text.isNotBlank(),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = tone.accent, contentColor = tone.onAccent),
        ) { Icon(CdVectors.Plus, contentDescription = "Add") }
    }
}

// ---- Steps lists and projects ----

/** Steps lists assigned to this person or shared with them, on the Home page: a card with a button for each, and one to make another. Each opens its own page. */
@Composable
private fun StepsSection(vm: TodoModel) {
    val lists = vm.stepsLists()
    val tone = toneColors(Tone.Calendar)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    open?.let { id -> com.churchdrive.app.ui.ShoppingScreen(id) { open = null } }
    SectionHeader("Steps", "${lists.size} ${if (lists.size == 1) "list" else "lists"}", tone) { Icon(CdVectors.Steps, contentDescription = null, tint = tone.accent) }
    ListsCard(tone) {
        if (lists.isEmpty()) Text(if (vm.shopping == null) vm.problem ?: "Loading…" else "No steps lists right now.", style = MaterialTheme.typography.bodyMedium)
        lists.forEach { l -> com.churchdrive.app.ui.ChecklistButton(l, tone) { open = l.id } }
        com.churchdrive.app.ui.TileRow(listOf(com.churchdrive.app.ui.TileItem("cd:plus", "New steps list", false) { open = com.churchdrive.app.ui.NEW_STEPS }), tone, tone.onContainer, perRow = 1)
    }
}

/** A card of list buttons, in the section's colour. */
@Composable
private fun ListsCard(tone: ToneColors, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = tone.container, contentColor = tone.onContainer, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.glowBehind(tone.container).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** The Projects page: what is under way, a way to start another, and what has been finished; each project opens its own page. */
@Composable
private fun ProjectsPage(vm: TodoModel) {
    val tone = toneColors(TodoTab.Projects.tone)
    val active = vm.projects()
    val finished = vm.finishedProjects()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    open?.let { id -> com.churchdrive.app.ui.ShoppingScreen(id) { open = null } }
    if (creating) NewProjectDialog(tone, onCreate = { name, shared, date, steps -> vm.createProject(name, shared, date, steps); creating = false }, onClose = { creating = false })
    SectionHeader("Active projects", if (vm.shopping == null) null else active.size.toString(), tone) { Icon(CdVectors.Todo, contentDescription = null, tint = tone.accent) }
    if (vm.shopping == null) Text(vm.problem ?: "Loading…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    ListsCard(tone) {
        active.forEach { l -> com.churchdrive.app.ui.ChecklistButton(l, tone) { open = l.id } }
        com.churchdrive.app.ui.TileRow(listOf(com.churchdrive.app.ui.TileItem("cd:plus", "New project", false) { creating = true }), tone, tone.onContainer, perRow = 1)
    }
    if (finished.isNotEmpty()) {
        SectionHeader("Finished", finished.size.toString(), tone) { Icon(CdVectors.Todo, contentDescription = null, tint = tone.accent) }
        ListsCard(tone) { finished.forEach { l -> com.churchdrive.app.ui.ChecklistButton(l, tone) { open = l.id } } }
    }
}


/** Starts a project: its name, whether it is Mine or Shared, a target date and its first steps (one a line), on a page like Edit task. */
@Composable
private fun NewProjectDialog(tone: ToneColors, onCreate: (String, Boolean, String, List<String>) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var shared by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var steps by remember { mutableStateOf("") }
    val day = runCatching { java.time.LocalDate.parse(date) }.getOrNull()
    com.churchdrive.app.ui.FullPage("New project", onClose, tone = tone) {
        com.churchdrive.app.ui.WashField(name, { name = it }, "Name", tone)
        Text("For", style = MaterialTheme.typography.labelLarge)
        com.churchdrive.app.ui.OptionRow(listOf("Mine", "Shared"), if (shared) "Shared" else "Mine", tone) { shared = it == "Shared" }
        Text("Aim to finish by", style = MaterialTheme.typography.labelLarge)
        if (day != null) Text(com.churchdrive.app.ui.dateWords(day, java.time.LocalDate.now()), style = MaterialTheme.typography.bodySmall)
        com.churchdrive.app.ui.TileRow(
            listOf(
                com.churchdrive.app.ui.TileItem("mdi:calendar-edit", "Pick a date", day != null) { picking = true },
                com.churchdrive.app.ui.TileItem("mdi:calendar-remove", "No date", day == null) { date = "" },
            ),
            tone, tone.onContainer,
        )
        if (picking) com.churchdrive.app.ui.DatePickDialog(day, { date = it.toString(); picking = false }, { picking = false })
        com.churchdrive.app.ui.WashField(steps, { steps = it }, "First steps, one a line", tone, singleLine = false, minLines = 3)
        com.churchdrive.app.ui.TileRow(
            listOf(
                com.churchdrive.app.ui.TileItem("mdi:close", "Cancel", false) { onClose() },
                com.churchdrive.app.ui.TileItem("mdi:check", "Create", true) {
                    if (name.isNotBlank()) onCreate(name, shared, date, steps.lines().map { it.trim() }.filter { it.isNotEmpty() })
                },
            ),
            tone, tone.onContainer,
        )
    }
}

@Composable
internal fun checks(tone: ToneColors) = CheckboxDefaults.colors(checkedColor = tone.accent, uncheckedColor = tone.onContainer.copy(alpha = 0.7f))

@Composable
private fun TaskRow(item: TodoItem, tone: ToneColors, onEdit: () -> Unit, onOpenList: (String) -> Unit, onTick: () -> Unit) {
    // Each task sits on a faint wash of the text colour, like the main app's to-do items; icons and text are light.
    Row(
        Modifier.fillMaxWidth().background(tone.onContainer.copy(alpha = 0.08f), RoundedCornerShape(16.dp)).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val list = shoppingIdOf(item.description)
        if (list.isNotEmpty()) {
            // A shopping or steps list has no tick of its own: it is finished by finishing its items, in the main Church Drive app.
            Box(Modifier.padding(12.dp)) {
                Icon(if (isStepsTask(item.description)) CdVectors.Steps else CdVectors.Cart, contentDescription = null, tint = if (isStepsTask(item.description)) toneColors(Tone.Calendar).accent else tone.onContainer)
            }
        } else {
            Checkbox(checked = false, onCheckedChange = { onTick() }, colors = checks(tone))
        }
        // Tap a task to change it (its day, repeat, next date, who is reminded, notes); the box on its left ticks it.
        Column(Modifier.weight(1f).clickable(onClickLabel = if (list.isEmpty()) "Edit the task" else "Open the list") { if (list.isEmpty()) onEdit() else onOpenList(list) }) {
            Text(item.summary, style = MaterialTheme.typography.bodyLarge)
            taskLine(item).takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f))
            }
        }
    }
}

/** A job the house spotted: it clears itself once sorted, so it has no tick. */
@Composable
private fun HouseRow(item: TodoItem, task: HouseTask, tone: ToneColors, onOff: () -> Unit, onOpen: () -> Unit) {
    // Tap a job to go to the part of the house it is about: the device's page in the Church Drive app, or Home Assistant.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open the device") { onOpen() }.padding(vertical = 4.dp)) {
        Icon(androidx.compose.ui.res.painterResource(com.churchdrive.core.R.drawable.cd_house), contentDescription = null, tint = tone.onContainer)
        Column(Modifier.weight(1f)) {
            Text(item.summary, style = MaterialTheme.typography.bodyLarge)
            val sub = listOf(task.kind, task.detail).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f))
            // A device that is simply switched off: say so, and the task goes until it has been back on for a couple of minutes.
            if (canConfirmOff(item, task)) {
                Spacer(Modifier.height(8.dp))
                com.churchdrive.app.ui.TileRow(listOf(com.churchdrive.app.ui.TileItem("mdi:power", "It's off", false, true, onOff)), tone, tone.onContainer)
            }
        }
    }
}

private fun ChurchDriveLinkOpen(context: android.content.Context, item: TodoItem, houseAddress: String?) {
    val kind = houseTask(item).kind
    ChurchDriveLink.openHouseJob(context, item.summary, houseTaskPage(kind), houseTaskHaPath(kind), houseAddress)
}
