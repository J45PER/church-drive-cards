package com.churchdrive.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.UpdateCheck
import com.churchdrive.app.ui.AppNavigationBar
import com.churchdrive.app.ui.navBarItemColors
import com.churchdrive.app.ui.AdminHome
import com.churchdrive.app.ui.CdVectors
import com.churchdrive.app.ui.acrylicBehind
import com.churchdrive.app.ui.rememberToTop
import com.churchdrive.app.ui.withoutBottom
import com.churchdrive.app.ui.sidesOnly
import com.churchdrive.app.ui.CliveTopBar
import dev.chrisbanes.haze.HazeState
import com.churchdrive.app.ui.ActivityPage
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.CliveColours
import com.churchdrive.app.ui.LocalPanelTone
import com.churchdrive.app.ui.OctopusCard
import com.churchdrive.app.ui.LocalHaApi
import com.churchdrive.app.ui.deviceHealthList
import com.churchdrive.app.ui.deviceHealthSummary
import com.churchdrive.app.ui.LiveColours
import com.churchdrive.app.ui.PersonButton
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneCard
import com.churchdrive.app.ui.ToneCardShape
import com.churchdrive.app.ui.ToneSectionHeader
import com.churchdrive.app.ui.glowBehind
import com.churchdrive.app.ui.toneFromColour
import org.json.JSONObject

/**
 * The signed-in app, laid out like the other Church Drive apps: a title bar with the person's button, the pages in a bar along the bottom,
 * and the account panel sliding in from the right (from the person's button or a swipe left).
 */
@Composable
fun AdminApp(vm: AdminModel) {
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    // The colours the house keeps for lights, listed (and managed) under Saved colours in the account panel.
    val savedColours = com.churchdrive.app.ui.rememberSavedColoursState(vm.api)
    // The blur source for the sidebar and the bottom bar: the page behind them.
    val acrylic = remember { HazeState() }
    // Swiping left anywhere that doesn't scroll sideways opens the account panel, as in the other apps, as well as the person's button.
    Box(
        Modifier.fillMaxSize().pointerInput(panel) {
            var swiped = 0f
            detectHorizontalDragGestures(
                onDragStart = { swiped = 0f },
                onDragEnd = { if (swiped < -120f && panel == null) panel = "account" },
            ) { _, delta -> swiped += delta }
        },
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalHaApi provides vm.api, com.churchdrive.app.ui.LocalBaseUrl provides vm.baseUrl,
            com.churchdrive.app.ui.LocalTemplates provides vm.templates, com.churchdrive.app.ui.LocalUserName provides vm.personName,
            com.churchdrive.app.ui.LocalIsAdmin provides vm.isAdmin, com.churchdrive.app.ui.LocalAreaNames provides vm.areaNames,
            com.churchdrive.app.ui.LocalSavedColours provides savedColours,
            // Artwork and app logos the house gives for what a TV or speaker is playing (its address is the house's, or already complete).
            com.churchdrive.app.ui.LocalArtwork provides { url, modifier ->
                coil.compose.AsyncImage(model = if (url.startsWith("http")) url else vm.baseUrl + url, contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = modifier)
            }) {
            AdminPages(vm, acrylic = acrylic, sidebarOpen = panel != null, onSidebar = { panel = if (panel == null) "account" else null }, onPage = { panel = null }, onPerson = { panel = "account" }, onPanel = { panel = it })
            // Inside the providers too: the side panel's pages (Notifications, People, Camera links, Watch) ask the house through them, and
            // outside them they had no line to the house and always said they couldn't be read.
            AdminPanel(panel, { panel = it }, vm, acrylic = acrylic, bottomInset = com.churchdrive.app.ui.sidebarBottomInset())
        }
    }
}

private const val HOME = 0
private const val MANAGER = 1
private const val ENERGY = 2
private const val ACTIVITY = 3
private const val DEVICES = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminPages(vm: AdminModel, acrylic: HazeState, sidebarOpen: Boolean, onSidebar: () -> Unit, onPage: () -> Unit, onPerson: () -> Unit, onPanel: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(HOME) }
    var messageOpen by rememberSaveable { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val pageScroll = rememberScrollState()
    val toTop = rememberToTop(pageScroll, scroll)
    val context = androidx.compose.ui.platform.LocalContext.current
    // Every way to a page, a bar button or a card on Home, shows it from its top.
    fun go(to: Int) { onPage(); tab = to; toTop() }
    // Back from any page goes to Home; on Home the activity asks before leaving.
    com.churchdrive.app.ui.BackToFirstPage(tab, HOME) { tab = it }
    Box(Modifier.fillMaxSize()) {
    val link by vm.link.collectAsState()
    // The pull is outside the Scaffold so the collapsing title bar hears the drag first and can open before a pull starts.
    com.churchdrive.app.ui.LinkRefresh(link, vm::refresh, Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = com.churchdrive.app.ui.pageColour(),
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            CliveTopBar(
                acrylic, when (tab) { HOME -> "Clive Admin"; MANAGER -> "Manager"; ENERGY -> "Energy"; DEVICES -> "Devices"; else -> "Activity log" }, scroll,
                bold = setOf("Clive"), logo = com.churchdrive.core.R.drawable.cd_logo_admin,
                leading = when (tab) { HOME -> null; MANAGER -> ({ Icon(CdVectors.Cog, null) }); ENERGY -> ({ Icon(CdVectors.Bolt, null) }); DEVICES -> ({ Icon(CdVectors.DeviceServer, null) }); else -> ({ Icon(CdVectors.History, null) }) }, actions = { PersonButton(vm.personName, onPerson) },
            )
        },
        floatingActionButton = { if (vm.connected && vm.isAdmin) MessageButton { messageOpen = true } },
        bottomBar = {
            AppNavigationBar(acrylic, sidebarOpen = sidebarOpen, onSidebar = onSidebar) {
                NavigationBarItem(
                    colors = navBarItemColors(),
                    selected = tab == HOME && !sidebarOpen, onClick = { go(HOME) },
                    icon = { Icon(CdVectors.Home, null) }, label = { Text("Home", fontSize = 11.sp) },
                )
                NavigationBarItem(
                    colors = navBarItemColors(),
                    selected = tab == MANAGER && !sidebarOpen, onClick = { go(MANAGER) },
                    icon = { Icon(CdVectors.Cog, null) }, label = { Text("Manager", fontSize = 11.sp) },
                )
                NavigationBarItem(
                    colors = navBarItemColors(),
                    selected = tab == ENERGY && !sidebarOpen, onClick = { go(ENERGY) },
                    icon = { Icon(CdVectors.Bolt, null) }, label = { Text("Energy", fontSize = 11.sp) },
                )
                NavigationBarItem(
                    colors = navBarItemColors(),
                    selected = tab == DEVICES && !sidebarOpen, onClick = { go(DEVICES) },
                    icon = { Icon(CdVectors.DeviceServer, null) }, label = { Text("Devices", fontSize = 11.sp) },
                )
                NavigationBarItem(
                    colors = navBarItemColors(),
                    selected = tab == ACTIVITY && !sidebarOpen, onClick = { go(ACTIVITY) },
                    icon = { Icon(CdVectors.History, null) }, label = { Text("Activity", fontSize = 11.sp) },
                )
            }
        },
    ) { padding ->
        // The page scrolls under the acrylic bar, so the bar's height is padding at the foot of the page, not around it.
        Box(Modifier.fillMaxSize().acrylicBehind(acrylic)) {
        Column(
            Modifier.fillMaxSize().padding(padding.sidesOnly()).verticalScroll(pageScroll).padding(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            com.churchdrive.app.ui.UpdateNotice(BuildConfig.PLAY, vm.updateAvailable, UpdateCheck.ADMIN_APK_URL, "Clive Admin", appKey = "admin", api = vm.api, appVersion = BuildConfig.VERSION_NAME)
            com.churchdrive.app.ui.CompatNotice(vm.api, BuildConfig.VERSION_NAME, "Clive Admin")
            when {
                // Nothing to show yet: say so rather than leave the page blank. The pill at the top says Connecting, No connection or Restarting.
                vm.entities.isEmpty() && (!vm.connected || !vm.userKnown) -> com.churchdrive.app.ui.LoadingNote("Loading from Home Assistant…")
                // While the line reconnects or refreshes, the last page stays on screen: Home Assistant briefly does not say who this is, and
                // that must not blank the page, so "not an administrator" is only said once it has said so.
                vm.userKnown && !vm.isAdmin -> Notice(
                    Tone.Red, "Administrators only",
                    "${vm.personName ?: "This account"} is not an administrator in Home Assistant, so Clive Admin has nothing to show. Sign in with an administrator's login.",
                )
                tab == MANAGER -> ManagerPage(ManagerSections.forManagerPage(vm.managerSections), vm.entities, vm.registry, vm.call)
                tab == ENERGY -> EnergyPage(vm)
                tab == DEVICES -> DevicesPage(vm)
                tab == ACTIVITY -> ActivityPage()
                else -> AdminHome(
                    vm.entities, vm.registry, vm.areaNames,
                    openManager = { go(MANAGER) }, openHealth = { onPanel("health") }, openEnergy = { go(ENERGY) }, openDevices = { go(DEVICES) },
                    openSecurity = { ChurchDriveLink.open(context, "Security") },
                    // The To-Do app where it is installed; the Manager (where the house's jobs are) when it isn't.
                    openTodo = { list, uid -> if (!ChurchDriveLink.openTodo(context, list, uid)) go(MANAGER) },
                )
            }
            // Room under the last row for the round message button, so it never covers it at the foot of a page.
            Spacer(Modifier.height(padding.calculateBottomPadding() + 72.dp))
        }
        }
    }
    if (messageOpen) MessageSheet(vm.api) { messageOpen = false }
    }
    }
}

/**
 * Energy, as the house's dashboard lays it out and as the Church Drive app shows it: the header lines, then each panel in order (Octopus
 * Electricity, Gas, Last 7 days, Car charging, Octoplus, and whatever the dashboard has), each with its own icon, colour and summary.
 * If the dashboard cannot be read, the Octopus cards alone.
 */
@Composable
private fun EnergyPage(vm: AdminModel) {
    val panels = vm.energyPanels
    if (panels == null) {
        EnergyFallback(vm.entities)
        return
    }
    vm.energyHeader?.let { com.churchdrive.app.ui.HeaderLines(it) }
    panels.forEach { panel -> EnergyPanelView(panel, vm) }
    // Laptops and PCs an administrator marked (press and hold a device under TVs and speakers): a plain status row each, out of Media.
    com.churchdrive.app.ui.SectionPanel("Personal devices", iconName = "cd:laptop", tone = com.churchdrive.app.ui.Tone.Teal) {
        com.churchdrive.app.ui.PersonalDevicesCard(vm.entities, vm.registry)
    }
}

/** Devices, as the house's dashboard lays it out and as the Church Drive app shows it: the TVs and speakers, and the devices and services. */
@Composable
private fun DevicesPage(vm: AdminModel) {
    val panels = vm.devicesPanels
    if (panels == null) {
        com.churchdrive.app.ui.LoadingNote("Loading this page from Home Assistant…")
        return
    }
    panels.forEach { panel -> EnergyPanelView(panel, vm) }
}

@Composable
private fun EnergyPanelView(panel: ManagerSection, vm: AdminModel) {
    val tone = toneFromColour(panel.color) ?: Tone.Grey
    com.churchdrive.app.ui.SectionPanel(
        panel.title, iconName = panel.icon, tone = tone,
        summary = com.churchdrive.app.ui.rememberTemplate(panel.summary),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalPanelTone provides tone) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                panel.cards.forEach { EnergyCardView(it, vm) }
            }
        }
    }
}

@Composable
private fun EnergyCardView(card: ManagerCard, vm: AdminModel) {
    when (card.type.removeSuffix("-beta")) {
        "custom:octopus-card" -> OctopusCard(card.config, vm.entities)
        "custom:car-card" -> com.churchdrive.app.ui.CarCard(card.config, vm.entities, vm.registry, vm.call)
        "custom:ev-charger-card" -> com.churchdrive.app.ui.ChargerCard(vm.entities, vm.call)
        "custom:octopus-plan-card" -> com.churchdrive.app.ui.OctopusPlanCard(vm.entities)
        "custom:media-card" -> com.churchdrive.app.ui.MediaCard(card.config, vm.entities, vm.registry, vm.call, manage = true)
        "custom:system-card" -> com.churchdrive.app.ui.SystemCard(vm.entities)
        else -> Unit
    }
}

/** The Octopus cards on their own, for when the dashboard cannot be read. */
@Composable
private fun EnergyFallback(entities: Map<String, EntityState>) {
    @Composable
    fun Block(title: String, icon: ImageVector, tone: Tone, show: String) {
        androidx.compose.runtime.CompositionLocalProvider(LocalPanelTone provides tone) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ToneSectionHeader(title, icon, tone)
                OctopusCard(JSONObject().put("show", show), entities)
            }
        }
    }
    Block("Octopus Electricity", CdVectors.Bolt, Tone.Energy, "electricity")
    Block("Octopus Gas", CdVectors.Bolt, Tone.Gas, "gas")
    Block("Last 7 days", CdVectors.History, Tone.Energy, "week")
    Block("Octoplus", CdVectors.Bolt, Tone.Energy, "octoplus")
}

/** A message in a card, in the tone that says how much it matters. */
@Composable
private fun Notice(tone: Tone, title: String, body: String) {
    ToneCard(tone) { ink, soft ->
        Text(title, style = MaterialTheme.typography.titleLarge, color = ink)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = soft)
    }
}

/** The palettes, view only: the built-in ones, each replaced by the one Home Assistant sent if that was changed. */
@Composable
internal fun ColoursPage() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Colour palettes", painterResource(R.drawable.mdi_palette), Tone.Indigo, "${CliveColours.byKey.size} palettes")
        Text(
            "Colour, Dark, Accent, Light, Deep. View only: change a palette on the website.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        CliveColours.byKey.keys.toList().forEach { key -> PaletteCard(key) }
    }
}

/** One palette on a card in its own colours (dark ground, the Clive glow behind), as the app's cards are, with its five colours under the name. */
@Composable
private fun PaletteCard(key: String) {
    val base = CliveColours.byKey[key] ?: return
    // Reads the live version, so the card redraws when the house changes the palette.
    val c = LiveColours.resolve(base)
    val changed = c !== base
    Column(
        Modifier.fillMaxWidth().clip(ToneCardShape).background(c.dark).glowBehind(c.dark).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(paletteName(key), style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f))
            if (changed) Text("Changed in Home Assistant", style = MaterialTheme.typography.labelMedium, color = c.colour)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Colour" to c.colour, "Dark" to c.dark, "Accent" to c.accent, "Light" to c.light, "Deep" to c.deep).forEach { (name, colour) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(colour)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                    )
                    Text(name, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
                }
            }
        }
    }
}

/** "alarm_home" shown as "Alarm home". */
internal fun paletteName(key: String): String =
    key.split('_').joinToString(" ").replaceFirstChar { it.uppercase() }
