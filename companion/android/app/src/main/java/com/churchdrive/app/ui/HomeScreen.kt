package com.churchdrive.app.ui

import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import com.churchdrive.app.ui.acrylicBehind
import dev.chrisbanes.haze.HazeState
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.BuildConfig
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.ConnectionState
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry

/** The signed-in app: a page at a time, a collapsing title, and the page bar along the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    connection: ConnectionState,
    entities: Map<String, EntityState>,
    userName: String?,
    isAdmin: Boolean,
    statesLoaded: Boolean,
    /** The app is checking its connection after being away: shows the same pill as syncing. */
    refreshing: Boolean = false,
    /** Home Assistant has said it is restarting and its items are not all back yet: the pill says so. */
    restarting: Boolean = false,
    /** Home Assistant is up but Church Drive in it has not loaded yet: the pill says it is restarting until it has. */
    integrationLoading: Boolean = false,
    /** A Home Assistant update was announced and has not settled: the pill says it is updating, then restarting. */
    updatePlanned: Boolean = false,
    updateDropped: Boolean = false,
    /** Pull down to refresh the connection. */
    onRefresh: () -> Unit = {},
    updateAvailable: Boolean,
    account: AccountSettings,
    lights: LightLayout,
    areaNames: Map<String, String>,
    panels: Map<String, List<PanelSpec>>,
    managerPanels: List<PanelSpec> = emptyList(),
    registry: Registry,
    call: CallService,
    onSignOut: () -> Unit,
    /** A page a widget asked for (a [Page] name); [onOpened] says it has been opened. */
    openPage: String? = null,
    onOpened: () -> Unit = {},
    /** A camera (entity id) a widget asked to see live, until it is closed. */
    openCamera: String? = null,
    openCameraAnswer: Boolean = false,
    onCameraClosed: () -> Unit = {},
    /** Open Device Health (from the account panel). */
    onDeviceHealth: () -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf(Page.Home) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // The To-do page isn't on the bar: it is opened from the account panel, and opens Church Drive To-Do where that is installed.
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    val openTodo = { if (!com.churchdrive.app.TodoLink.open(context)) panel = "todo" }
    androidx.compose.runtime.LaunchedEffect(openPage) {
        if (openPage != null) {
            if (openPage == Page.Todo.name) openTodo()
            else Page.entries.firstOrNull { it.name == openPage }?.let { page = it }
            onOpened()
        }
    }
    val pages = Page.entries.filter { it != Page.Todo }
    if (page !in pages) page = Page.Home
    // The account panel (null shut, "account", "settings", "about" or "todo"), which slides in from the right: declared above.
    // Asked for from outside (Clive alone, or the app opened on its settings).
    androidx.compose.runtime.LaunchedEffect(openPage) { if (openPage == "settings") panel = "settings" }
    // A phone upright keeps the tall title bar and the bar at the bottom; on its side or on a tablet there is a rail down the side, and a
    // short screen has the slim title bar (the tall one would fill it). The cards go in as many columns as fit (AdaptiveColumns).
    val window = rememberAdaptiveWindow()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // Pressing a page's button shows it from its top; the page scrolls under the acrylic bar.
    val pageScroll = rememberScrollState()
    val acrylic = remember { HazeState() }
    val toTop = rememberToTop(pageScroll, scrollBehavior)
    // Opened from Upcoming: Back returns to Upcoming (and the page you were on), not to the app's pages. A bar button or any other way of
    // going to a page forgets it. (A device opened from Upcoming keeps the account panel open underneath, so closing the device shows it again.)
    var upcomingReturn by rememberSaveable { mutableStateOf<Page?>(null) }
    var todoBack by remember { mutableStateOf<String?>(null) }
    val openHeating = LocalOpenHeating.current
    androidx.compose.runtime.LaunchedEffect(panel) { if (panel != "todo") todoBack = null }
    fun go(to: Page) { upcomingReturn = null; panel = null; page = to; toTop() }
    fun goFromUpcoming(to: Page) { upcomingReturn = page; panel = null; page = to; toTop() }
    // Back goes to the page before, not straight to Home (Upcoming has its own return below).
    // The Background's "App colours" follow the page: the alarm's colour on Home and Security, heating or cooling on Climate, and so on.
    UsesBackgroundTone(when (page) {
        Page.Home, Page.Security -> alarmTone(entities[ALARM_ENTITY]?.state)
        Page.Lighting -> Tone.Lights
        Page.Climate -> climateTone(entities[CLIMATE_ENTITY])
        Page.Cleaning -> vacuumTone(entities[VACUUM_ENTITY])
        Page.Devices -> Tone.Media
        else -> Tone.Indigo
    })
    com.churchdrive.app.ui.PageHistory(page, enabled = upcomingReturn == null && panel == null) { page = it }
    androidx.activity.compose.BackHandler(enabled = upcomingReturn != null && panel == null) {
        upcomingReturn?.let { page = it }
        upcomingReturn = null
        panel = "upcoming"
    }
    val title = if (page == Page.Home) "Hello ${userName?.substringBefore(' ') ?: ""}".trim() else page.label

    // A task tapped on the Home page: a house job goes to the device (or place) it is about, a shopping or steps list to the in-app
    // page (the To-Do app doesn't have them), and any other task to that task in the To-Do app, or the in-app page.
    val openDeviceFor = com.churchdrive.app.ui.LocalOpenDevice.current
    val houseAddress = LocalBaseUrl.current
    val openTask: (Highlight) -> Unit = { h ->
        val haPath = houseTaskHaPath(h.kind)
        val inPage = houseTaskPage(h.kind)?.let { name -> Page.entries.firstOrNull { it.name == name } }
        when {
            // A job only Home Assistant itself can do (an update waiting) opens Home Assistant.
            h.house && haPath != null -> if (!com.churchdrive.app.HomeAssistantLink.open(context, houseAddress, haPath)) onDeviceHealth()
            h.house && inPage != null -> go(inPage)
            h.house -> deviceForHouseTask(h.text, deviceHealthList(entities, registry, areaNames))?.let { openDeviceFor(it.deviceId) } ?: onDeviceHealth()
            h.shopping || h.steps -> panel = "todo"
            else -> if (!com.churchdrive.app.TodoLink.open(context, h.list, h.uid)) panel = "todo"
        }
    }

    val barActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                    // Listening for the wake word: a small green microphone, so you can see it is on.
                    if (AssistWakeStatus.waiting) {
                        Box(Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            Icon(androidx.compose.ui.res.painterResource(com.churchdrive.core.R.drawable.cd_clive_mic), contentDescription = "Listening", tint = assistPalette().third, modifier = Modifier.size(20.dp))
                        }
                    }
                    // A round button with the person's initial: easy to see and to hit.
                    Box(
                        Modifier.padding(horizontal = 6.dp).size(44.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(onClickLabel = "Account and settings") { panel = "account" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            userName?.trim()?.firstOrNull()?.uppercase() ?: "?",
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
    }
    // The dashboard's icons, in the phone's own (wallpaper) colours. The Security icon follows the alarm.
    val alarmState = entities[ALARM_ENTITY]?.state
    @Composable
    fun navIcon(p: Page, selected: Boolean, ink: androidx.compose.ui.graphics.Color? = null) {
        val tint = ink ?: if (selected) NavPillInk else MaterialTheme.colorScheme.onSurfaceVariant
        // Cleaning shows the sparkles; the rest are the dashboard's icons.
        if (p == Page.Cleaning) HaIcon("cd:sparkles", p.fallback, tint = tint, size = 24.dp)
        else HaIcon(if (p == Page.Security) alarmIconName(alarmState) else p.mdi, p.fallback, tint = tint, size = 24.dp)
    }

    // Swiping left anywhere that doesn't scroll sideways opens the account panel, as well as its button.
    var swiped by remember { mutableStateOf(0f) }
    Box(
        Modifier.pointerInput(panel) {
            if (panel == null) {
                detectHorizontalDragGestures(
                    onDragStart = { swiped = 0f },
                    onDragEnd = { if (swiped < -120f) panel = "account" },
                    onHorizontalDrag = { _, dx -> swiped += dx },
                )
            }
        },
    ) {
    // The pull is outside the Scaffold so the collapsing title bar hears the drag first and can open before a pull starts.
    com.churchdrive.app.ui.LinkRefresh(
        com.churchdrive.app.ha.LinkStatus(connection, statesLoaded, refreshing, restarting, integrationLoading, updatePlanned, updateDropped), onRefresh, Modifier.fillMaxSize(), assistPalette(),
    ) {
    // The one-time Background walkthrough: the first open after the update, once the house has said it is not done and the designs are here.
    var walkthroughClosed by rememberSaveable { mutableStateOf(false) }
    if (!walkthroughClosed && !LiveBackgrounds.setting.value.walkthroughSeen && LiveBackgrounds.designs.value.isNotEmpty() && panel == null) {
        BackgroundWalkthrough(onFinished = { walkthroughClosed = true })
    }
    Scaffold(
        containerColor = com.churchdrive.app.ui.pageColour(),
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            // The slim acrylic bar on every screen, as the bottom bar; "Clive" and the person's name in bold, and the app's icon beside the title.
            CliveTopBar(acrylic, title, scrollBehavior, boldAll = true, logo = com.churchdrive.core.R.drawable.cd_logo_church_drive, leading = if (page == Page.Home) null else ({ navIcon(page, false, MaterialTheme.colorScheme.onSurface) }), actions = barActions)
        },
        bottomBar = {
            val ctl0 = LocalAssistant.current
            val clive0 = ctl0?.open == true && ctl0?.model != null
            // With the rail down the side the bottom bar is only there while Clive is open (his buttons take its place).
            if (!window.rail || clive0) AcrylicNavigationBar(acrylic) {
                // The same bar: while Clive is open its buttons change into his (and back).
                val assistantCtl = LocalAssistant.current
                val assistantModel = assistantCtl?.model
                androidx.compose.animation.Crossfade(assistantCtl?.open == true && assistantModel != null, Modifier.weight(1f), label = "bar") { assistantOpen ->
                    // A fixed height: the bar is laid out with room to grow, and a row that fills it would fill the whole screen.
                    Row(Modifier.fillMaxWidth().height(80.dp)) {
                        if (assistantOpen && assistantCtl != null && assistantModel != null) {
                            AssistantBarItems(assistantModel, assistantCtl.ui, onClose = assistantCtl.close, onSettings = { assistantCtl.close(); panel = "settings" })
                        } else {
                    pages.forEach { p ->
                        // Nothing is selected while the sidebar is open.
                        val selected = p == page && panel == null
                        NavigationBarItem(
                            colors = navBarItemColors(),
                            selected = selected,
                            onClick = { go(p) },
                            icon = { navIcon(p, selected) },
                            label = { Text(p.label, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                    // The same divider and sidebar button as every other app.
                    SidebarBarDivider()
                    SidebarBarButton(open = panel != null) { panel = if (panel == null) "account" else null }
            
                        }
                    }
                }
            }
        },
    ) { padding ->
        // Slide-up sheets start above this bar (BarSheet).
        val barFoot = padding.calculateBottomPadding()
        androidx.compose.runtime.SideEffect { SheetInset.bottom = barFoot }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { SheetInset.bottom = 0.dp } }
        // The pages scroll under the acrylic bar, so the bar's height is padding at the foot of the page, not around it.
        Box(Modifier.fillMaxSize().acrylicBehind(acrylic)) {
        Row(Modifier.fillMaxSize().padding(padding.sidesOnly()).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
        if (window.rail) {
            // The pages down the side (a phone on its side, a tablet). It scrolls, so all of them are reachable on a short screen.
            Column(
                Modifier.width(80.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer)
                    .verticalScroll(rememberScrollState()).padding(top = padding.calculateTopPadding() + 8.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                pages.forEach { p ->
                    // Nothing is selected while the sidebar is open.
                        val selected = p == page && panel == null
                    NavigationRailItem(
                        colors = navRailItemColors(),
                        selected = selected,
                        onClick = { go(p) },
                        icon = { navIcon(p, selected) },
                        label = { Text(p.label, fontSize = 11.sp, maxLines = 1) },
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(pageScroll)
                .padding(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            UpdatePrompt(updateAvailable, entities[ALARM_ENTITY], entities[ALARM_ACTOR_ENTITY], call)
            PhoneSetupPrompt(account)
            // Connecting, updating, no connection and restarting show as a pill at the top (LinkRefresh), over what was remembered from last time.
            when (connection) {
                ConnectionState.Connected -> Unit
                ConnectionState.AuthFailed ->
                    if (LocalCanRetrySignIn.current) LoadingNote("Can't sign in just now. Trying again…")
                    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sign-in failed. The token may have been deleted or have run out.", color = MaterialTheme.colorScheme.error)
                        TileRow(listOf(TileItem("mdi:login", "Sign in again", false) { onSignOut() }), toneColors(Tone.Grey), MaterialTheme.colorScheme.onSurface, perRow = 1)
                    }
                else -> Unit
            }

            androidx.compose.runtime.CompositionLocalProvider(LocalIsAdmin provides isAdmin) {
            ClockSync()
            AdaptiveColumns {
            if (page == Page.Home) {
                val houseHome = panels["home"].orEmpty()
                CustomisablePage("home", "Home", houseHome, entities, editCards = false, own = true) { shown ->
                    HomePage(lights, areaNames, shown, houseHome.isEmpty(), entities, registry, call, onOpen = { if (it == Page.Todo) openTodo() else go(it) }, onOpenTask = openTask, onOpenClock = { panel = "clock" })
                }
            } else if (page == Page.Lighting) {
                LightingPage(lights, entities, areaNames, call)
            } else if (page == Page.Security) {
                androidx.compose.runtime.CompositionLocalProvider(LocalIsAdmin provides isAdmin) {
                    CustomisablePage("security", "Security", panels["security"].orEmpty(), entities) { shown -> SecurityPage(shown, entities, registry, call) }
                }
            } else if (page == Page.Devices) {
                // The TVs and speakers this person may use (DeviceAccess); the devices and services are in Clive Admin.
                com.churchdrive.app.ui.MediaCard(org.json.JSONObject(), entities, registry, call)
            } else if (page == Page.Cleaning && entities[VACUUM_ENTITY] != null) {
                // Gregg's page is drawn by the app from his own entities, so every part of it looks the same. Its sections (the cleaning tasks, Gregg and the
                // heated airer) are put in this person's order by Customise this page, which only moves and hides them (their cards are the app's own).
                val sections = CLEANING_SECTIONS.filter { s -> when (s) { "Cleaning tasks" -> entities["todo.cleaning"] != null; "Heated Airer" -> entities["switch.heated_airer_plug"] != null; else -> true } }
                    .map { PanelSpec(it, null, null, null, null, emptyList()) }
                CustomisablePage("cleaning-app", "Cleaning", sections, entities, editCards = false) { shown -> CleaningPage(entities, call, shown.map { it.title }) }
            } else {
                val key = when (page) {
                    Page.Climate -> "climate"
                    Page.Cleaning -> "cleaning"
                    else -> "todo"
                }
                CustomisablePage(
                    key, when (page) { Page.Climate -> "Climate"; Page.Cleaning -> "Cleaning"; else -> "Tasks" },
                    panels[key].orEmpty().let { list -> if (page == Page.Cleaning) list.map { it.copy(icon = GREGG_IDLE_ICON) } else list }, entities,
                ) { shown -> DashboardPage(shown, entities, registry, call) }
            }
            }
            }
            // Room to scroll the last card clear of Clive's button.
            Spacer(Modifier.height(72.dp))
            Spacer(Modifier.height(padding.calculateBottomPadding()))
        }
        }
        }
    }
    }
    // Clive, over the page, and his round button over him: one button, the same one shut or open.
    AssistantOverlay(onSettings = { panel = "settings" })
    AssistantFab()
    if (openCamera != null && statesLoaded) CameraViewerFor(openCamera, entities, registry, call, onCameraClosed, answer = openCameraAnswer)
    // The bar is there unless the rail is down the side (then only while Clive is open): the sidebar stops above it.
    val barShown = !window.rail || (LocalAssistant.current?.let { it.open && it.model != null } == true)
    AccountOverlay(
        panel, { panel = it }, userName, isAdmin, account, updateAvailable, onSignOut,
        acrylic = acrylic,
        bottomInset = if (barShown) 80.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp,
        healthSummary = if (panel != null) deviceHealthSummary(deviceHealthList(entities, registry, areaNames)) else "",
        onDeviceHealth = { onDeviceHealth() },
        managerPages = if (isAdmin) managerPanels else emptyList(),
        managerContent = { panel ->
            androidx.compose.runtime.CompositionLocalProvider(LocalPanelTone provides toneFromColour(panel.color)) {
                androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    panel.cards.forEach { CardView(it, entities, registry, call) }
                }
            }
        },
        onTodo = openTodo,
        todoOpensApp = com.churchdrive.app.TodoLink.opensApp(context),
        pageContent = { p ->
            DashboardPage(panels["todo"].orEmpty(), entities, registry, call)
        },
        experimentalContent = { ExperimentalPage(entities, registry, call) },
        activityContent = { ActivityPage() },
        todoBackTo = todoBack,
        clockContent = { ClockListPage(isAdmin) },
        upcomingContent = {
            UpcomingPage(
                isAdmin, entities,
                onOpenPage = { name ->
                    when (name) {
                        // The To-Do app opens over this one with Upcoming still open under it; the in-app page comes back to Upcoming.
                        "todo" -> if (!com.churchdrive.app.TodoLink.open(context)) { todoBack = "upcoming"; panel = "todo" }
                        "security" -> goFromUpcoming(Page.Security)
                        // Heating details opens over Upcoming, so Back is Upcoming again.
                        "climate" -> openHeating?.invoke() ?: goFromUpcoming(Page.Climate)
                    }
                },
                // The panel stays open under the device's page, so Back from it is Upcoming again.
                onOpenDevice = { entity -> openDeviceFor(entity) },
            )
        },
    )
    }
}

/**
 * Home: the same five panels as the dashboard's Quick Actions page, each with a coloured icon,
 * a live one-line summary, and a tap through to its own page.
 */
@Composable
private fun HomePage(
    lights: LightLayout,
    areaNames: Map<String, String>,
    panels: List<PanelSpec>,
    houseEmpty: Boolean,
    entities: Map<String, EntityState>,
    registry: Registry,
    call: CallService,
    onOpen: (Page) -> Unit,
    onOpenTask: (Highlight) -> Unit,
    onOpenClock: () -> Unit = {},
) {
    val quality = entities[CLIMATE_QUALITY_ENTITY]?.state?.toIntOrNull()
    val alarm = entities[ALARM_ENTITY]
    val climate = entities[CLIMATE_ENTITY]
    val vacuum = entities[VACUUM_ENTITY]
    val byTitle = panels.filter { it.ownId == null }.associateBy { it.title }
    // What this person added to a house section (a light, a device, a card): drawn under what the app draws for the section itself.
    val extraByTitle = panels.filter { it.ownId == null }.associate { it.title to it.extra }

    /**
     * A Home panel: the icon is the nav bar's own for that page; the summary line and colour are the dashboard
     * panel's (rendered by Home Assistant), with the app's own as a fallback until they arrive.
     */
    @Composable
    fun HomePanel(
        title: String,
        icon: String,
        fallbackTone: Tone,
        fallbackSummary: String,
        page: Page?,
        iconSlot: (@Composable (ToneColors) -> Unit)? = null,
        content: @Composable () -> Unit,
    ) {
        val spec = byTitle[title]
        val summary = rememberTemplate(spec?.summaryTemplate) ?: fallbackSummary
        val colour = rememberTemplate(spec?.colorTemplate) ?: spec?.color
        SectionPanel(
            title,
            iconName = icon,
            // Security's colour is the alarm's own (green off, blue home, red away), whatever colour the dashboard panel carries.
            tone = if (title == "Security") alarmTone(alarm?.state) else if (title == "Climate" && quality != null) qualityTone(quality) else toneFromColour(colour) ?: fallbackTone,
            summary = summary,
            iconSlot = iconSlot,
            onClick = page?.let { { onOpen(it) } },
            content = {
                val extra = extraByTitle[title].orEmpty()
                if (extra.isEmpty()) content()
                else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    content()
                    extra.forEach { CardView(it, entities, registry, call) }
                }
            },
        )
    }

    // The panels are the dashboard's own, in its order, so a card added in Home Assistant appears here too. The ones the
    // app draws its own way (alarm, climate, lights, vacuum) keep that; any other panel shows its cards as they are.
    TodoHighlights(entities, call, onOpen = { onOpen(Page.Todo) }, onOpenTask = onOpenTask)
    // "Heating set by hand": the assistant has stepped back from a zone for a while; a reminder with a button to hand it back now.
    AssistantPauseCard(entities, call)
    // "Which car is plugged in?", only while a plugged-in car is waiting for an answer: above the panels (Security first).
    CarConfirmCard(entities, call)
    // Coming up: timers, alarms and what was asked of Clive at a set time. Always there, directly above the first section (Security).
    ComingUpCard(LocalIsAdmin.current, onOpenClock)
    // With every section switched off in this person's layout there is nothing to show; the built-in list is only for a dashboard that hasn't loaded.
    val sections = if (panels.isEmpty() && !houseEmpty) emptyList() else panels.ifEmpty {
        listOf("Security", "Climate", "Lights", "Cleaning", "Car charging").map { PanelSpec(it, null, null, null, null, emptyList()) }
    }
    sections.forEach { section ->
        // One of this person's own sections: the cards they chose, from any page.
        if (section.ownId != null) {
            OwnHomePanel(section, entities, registry, call)
            return@forEach
        }
        val title = section.title
        when (title) {
            "Security" -> HomePanel("Security", alarmIconName(alarm?.state), alarmTone(alarm?.state), alarmLabel(alarm?.state), Page.Security) {
                // Who's home is on the alarm card here too, for administrators, as on the Security page.
                CollapsibleCard("custom:alarm-panel-card|$ALARM_ENTITY", true) { AlarmCard(alarm, call, actor = entities[ALARM_ACTOR_ENTITY], people = if (LocalIsAdmin.current) peopleRows(entities, registry) else emptyList()) }
            }
            // The home's climate quality score (a sensor made in Home Assistant) leads the Climate panel, as on the dashboard.
            "Climate" -> HomePanel(
                "Climate", Page.Climate.mdi, if (quality != null) qualityTone(quality) else climateTone(climate),
                if (quality != null) "$quality/100 · ${qualityWord(quality)}" else "${temp(climate?.num("current_temperature"))} °C · ${climateWord(climate)}",
                Page.Climate,
            ) { CollapsibleCard("home-climate", true) { ClimateCard(climate, call, humidityPct = climate?.num("current_humidity"), outdoor = entities.values.firstOrNull { it.entityId.startsWith("weather.") }?.num("temperature"), quality = quality, zone = zoneControl(entities, CLIMATE_ENTITY)) } }
            "Lights" -> HomePanel("Lights", Page.Lighting.mdi, Tone.Amber, lightsSummary(lights.home, entities), Page.Lighting) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    lights.home.forEach { LightRoomCard(it, entities, areaNames, call) }
                }
            }
            "Cleaning" -> HomePanel(
                "Cleaning", Page.Cleaning.mdi, vacuumTone(vacuum), vacuumSummary(vacuum, entities[VACUUM_BATTERY]), Page.Cleaning,
                iconSlot = { colors -> GreggIcon(GreggState.Idle, colors.accent, 40.dp) },
            ) {
                VacuumCard(vacuum, entities[VACUUM_BATTERY], call, entities)
            }
            else -> {
                val spec = byTitle[title]
                if (spec != null) HomePanel(title, spec.icon ?: "mdi:view-dashboard-outline", Tone.Teal, "", null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        spec.cards.forEach { CardView(it, entities, registry, call) }
                    }
                } else if (title == "Car charging") HomePanel("Car charging", "mdi:ev-station", Tone.Teal, entities[ZAPPI_MODE]?.state ?: "", null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CollapsibleCard("custom:ev-charger-card|", true) { ChargerCard(entities, call) }
                        OctopusPlanCard(entities)
                    }
                }
            }
        }
    }
}

@Composable
fun NotBuiltCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(
            "Coming soon",
            modifier = Modifier.padding(20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The Experimental page: things being tried out before they replace what is there. Nothing is at the moment (the new camera live view is now the main one). */
@Composable
private fun ExperimentalPage(@Suppress("UNUSED_PARAMETER") entities: Map<String, EntityState>, @Suppress("UNUSED_PARAMETER") registry: Registry, @Suppress("UNUSED_PARAMETER") call: CallService) {
    Text(
        "Nothing is being tried out right now. The new camera live view (bigger and full-screen pictures, Answer on the doorbell, Talk) is now the main one, on the Security page and wherever a camera shows.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
