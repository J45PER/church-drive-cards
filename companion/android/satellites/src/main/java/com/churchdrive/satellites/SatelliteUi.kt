package com.churchdrive.satellites

import com.churchdrive.app.ui.ask
import com.churchdrive.app.ui.rooms
import com.churchdrive.app.ui.AppDropdown
import androidx.activity.compose.BackHandler
import com.churchdrive.app.ui.AppSwitch
import com.churchdrive.app.ui.AppAlert
import com.churchdrive.app.ui.PickDialog
import com.churchdrive.app.ui.WashField
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.churchdrive.app.ui.AppNavigationBar
import com.churchdrive.app.ui.navBarItemColors
import com.churchdrive.app.ui.acrylicBehind
import com.churchdrive.app.ui.rememberToTop
import com.churchdrive.app.ui.withoutBottom
import com.churchdrive.app.ui.sidesOnly
import com.churchdrive.app.ui.CliveTopBar
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.PersonButton
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneCard
import com.churchdrive.app.ui.TonePill
import com.churchdrive.app.ui.ToneSectionHeader
import com.churchdrive.app.ui.ToneTallTileShape
import com.churchdrive.app.ui.ToneTile
import com.churchdrive.app.ui.ToneTileShape
import com.churchdrive.app.ui.toneColors

// The look is the main app's (companion/android/UI-STANDARDS.md): Material 3 in the phone's own colours, a medium top bar with the
// person's initial, section headers with a tone icon in a tinted circle, 28dp entity cards tinted by tone, 48dp tiles with the chosen
// one filled in the tone's strong colour, pills, and the bottom bar.

@Composable
private fun previewRes(design: SatDesign, state: PreviewState): Int {
    val context = LocalContext.current
    return context.resources.getIdentifier("prev_${design.prefix}_${state.key}", "drawable", context.packageName)
}

@Composable
private fun RoundPreview(design: SatDesign, state: PreviewState, size: Int) {
    val id = previewRes(design, state)
    if (id != 0) Image(painterResource(id), "${design.label} design, ${state.label.lowercase()}", Modifier.size(size.dp).clip(CircleShape), contentScale = ContentScale.Crop)
    else Box(Modifier.size(size.dp).clip(CircleShape).background(Color.Black))
}

// ---------------------------------------------------------------------------------------------------- the app

@Composable
fun SatellitesApp(vm: SatelliteModel) {
    val open = vm.open
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    // The blur source for the sidebar and the bottom bar: the page behind them.
    val acrylic = remember { HazeState() }
    BackHandler(enabled = vm.openSlug != null && panel == null) { vm.openSlug = null }
    LaunchedEffect(vm.openSlug) { vm.noteOpen(vm.openSlug) }
    // Swiping left anywhere that doesn't scroll sideways opens the account panel, as in the main app, as well as the person's button.
    Box(
        Modifier.fillMaxSize().pointerInput(panel) {
            var swiped = 0f
            detectHorizontalDragGestures(
                onDragStart = { swiped = 0f },
                onDragEnd = { if (swiped < -120f && panel == null) panel = "account" },
            ) { _, delta -> swiped += delta }
        },
    ) {
        if (open == null) ListPage(vm, acrylic, sidebarOpen = panel != null, onSidebar = { panel = if (panel == null) "account" else null }, onPage = { panel = null }) { panel = "account" } else DetailPage(vm, open) { panel = "account" }
        SatellitePanel(panel, { panel = it }, vm, acrylic = acrylic, bottomInset = com.churchdrive.app.ui.sidebarBottomInset())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListPage(vm: SatelliteModel, acrylic: HazeState, sidebarOpen: Boolean, onSidebar: () -> Unit, onPage: () -> Unit, onPerson: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    // Pressing a page's button shows it from its top; the page scrolls under the acrylic bar.
    val pageScroll = rememberScrollState()
    val toTop = rememberToTop(pageScroll, scroll)
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.notice) {
        vm.notice?.let { snackbar.showSnackbar(it); vm.notice = null }
    }
    val link by vm.link.collectAsState()
    // The pull is outside the Scaffold so the collapsing title bar hears the drag first and can open before a pull starts.
    com.churchdrive.app.ui.LinkRefresh(link, vm::refresh, Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = com.churchdrive.app.ui.pageColour(),
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CliveTopBar(acrylic, when (tab) { 0 -> "Satellites"; 1 -> "Add a satellite"; else -> "Panels" }, scroll, logo = com.churchdrive.core.R.drawable.cd_logo_satellites,
                leading = when (tab) { 0 -> null; 1 -> ({ Icon(painterResource(R.drawable.mdi_plus), null) }); else -> ({ com.churchdrive.app.ui.HaIcon("cd:view-dashboard", com.churchdrive.app.ui.CdVectors.Info, androidx.compose.material3.LocalContentColor.current, 24.dp) }) }, actions = { PersonButton(vm.personName, onPerson) })
        },
        bottomBar = {
            AppNavigationBar(acrylic, sidebarOpen = sidebarOpen, onSidebar = onSidebar) {
                NavigationBarItem(colors = navBarItemColors(), selected = tab == 0 && !sidebarOpen, onClick = { onPage(); tab = 0; toTop() }, icon = { Icon(painterResource(R.drawable.sat_device), null) }, label = { Text("Satellites", fontSize = 11.sp) })
                NavigationBarItem(colors = navBarItemColors(), selected = tab == 1 && !sidebarOpen, onClick = { onPage(); tab = 1; toTop() }, icon = { Icon(painterResource(R.drawable.mdi_plus), null) }, label = { Text("Add", fontSize = 11.sp) })
                // Wall panels (the entrance panel) are set up here, by an administrator: Home Assistant refuses these commands to anyone else.
                if (vm.isAdmin) NavigationBarItem(colors = navBarItemColors(), selected = tab == 2 && !sidebarOpen, onClick = { onPage(); tab = 2; toTop() }, icon = { com.churchdrive.app.ui.HaIcon("cd:view-dashboard", com.churchdrive.app.ui.CdVectors.Info, androidx.compose.material3.LocalContentColor.current, 24.dp) }, label = { Text("Panels", fontSize = 11.sp) })
            }
        },
    ) { padding ->
        // The page scrolls under the acrylic bar, so the bar's height is padding at the foot of the page, not around it.
        Box(Modifier.fillMaxSize().acrylicBehind(acrylic)) {
        Column(Modifier.fillMaxSize().padding(padding.sidesOnly()).verticalScroll(pageScroll).padding(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            com.churchdrive.app.ui.UpdateNotice(BuildConfig.PLAY, vm.updateAvailable, com.churchdrive.app.UpdateCheck.SATELLITES_APK_URL, "Clive Satellites", appKey = "satellites", api = vm.api, appVersion = BuildConfig.VERSION_NAME)
            com.churchdrive.app.ui.CompatNotice(vm.api, BuildConfig.VERSION_NAME, "Clive Satellites")
            when {
                tab == 0 -> SatelliteList(vm)
                tab == 1 -> AddPage(vm)
                vm.isAdmin -> com.churchdrive.app.ui.PanelsPage(vm.api)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(padding.calculateBottomPadding()))
        }
        }
    }
    }
}

@Composable
private fun SatelliteList(vm: SatelliteModel) {
    val sats = vm.satellites
    val online = sats.count { it.online }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Home", painterResource(com.churchdrive.core.R.drawable.cd_house), Tone.Indigo, if (sats.isEmpty()) null else "$online online")
        if (sats.isEmpty()) {
            ToneCard(null) { ink, soft ->
                SatelliteMark(androidx.compose.foundation.isSystemInDarkTheme(), height = 64.dp, animate = false)
                Text(if (vm.connected) "No satellites yet" else "Connecting to the house…", style = MaterialTheme.typography.titleMedium, color = ink)
                Text(
                    "A satellite appears here once it has been added to Home Assistant. Use the Add tab to pair a new one.",
                    style = MaterialTheme.typography.bodyMedium, color = soft,
                )
            }
        } else {
            ToneCard(null) { ink, soft ->
                sats.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clip(ToneTileShape).clickable { vm.openSlug = s.slug },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val tone = toneColors(Tone.Indigo)
                        Box(Modifier.size(40.dp).background(tone.accent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.sat_device), null, tint = tone.accent, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1)
                            Text(
                                if (!s.hasScreen) "No screen" else s.design?.let { "${it.label} design" } ?: "Round 3.4″ display",
                                style = MaterialTheme.typography.bodySmall, color = soft,
                            )
                        }
                        val warning = s.warning()
                        if (warning != null) TonePill(warning, if (s.online) Tone.Amber else Tone.Red) else TonePill("Online", Tone.Green)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPage(vm: SatelliteModel) {
    val context = LocalContext.current
    // Bluetooth is needed to send the Wi-Fi: on Android 12 and later its own permissions, before that location.
    val btNeeded = if (android.os.Build.VERSION.SDK_INT >= 31) arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
    else arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
    // The camera reads the QR code, in the app's own scanner screen.
    val needed = btNeeded + android.Manifest.permission.CAMERA
    var granted by remember { mutableStateOf(needed.all { androidx.core.content.ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }) }
    val askPermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { result ->
        granted = result.values.all { it }
    }
    var scanError by remember { mutableStateOf<String?>(null) }
    var typedName by remember { mutableStateOf("") }
    var typedCode by remember { mutableStateOf("") }

    var scanning by remember { mutableStateOf(false) }
    fun scan() { scanError = null; scanning = true }
    if (scanning) CliveScanner(
        onResult = { scanning = false; if (it.panel) vm.pairPanel(it) else vm.pairScanned(it) },
        onClose = { scanning = false },
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Add a satellite or panel", painterResource(R.drawable.sat_device_plus), Tone.Teal)
        when (val step = vm.pairStep) {
            is SatelliteModel.PairStep.Idle -> ToneCard(Tone.Teal) { ink, soft ->
                SetupBrand(ink)
                Text("1. On a satellite with a screen, open Settings > Pair or reset (a new one shows the code by itself). On one without a screen, hold its button for 3 seconds until it chimes. A wall panel shows its code when it starts.", color = ink, style = MaterialTheme.typography.bodyLarge)
                Text("2. Scan the QR code on its screen, or on its sticker if it has no screen.", color = ink, style = MaterialTheme.typography.bodyLarge)
                Text("3. A satellite is given the home Wi-Fi, joins and is added to Home Assistant for you. A wall panel is already on the network, so it is just paired.", color = ink, style = MaterialTheme.typography.bodyLarge)
                if (!granted) {
                    ToneTile("Allow Bluetooth and the camera to continue", false, Tone.Teal, ink, Modifier.fillMaxWidth()) { askPermission.launch(needed) }
                } else {
                    ToneTile("Scan the QR code", true, Tone.Teal, ink, Modifier.fillMaxWidth()) { scan() }
                }
                scanError?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            }
            is SatelliteModel.PairStep.Scanned -> if (step.code.room) RoomPairForm(vm, step.code) else PairForm(vm, step.code)
            is SatelliteModel.PairStep.Working -> ToneCard(Tone.Teal) { ink, soft ->
                androidx.compose.material3.CircularProgressIndicator()
                Text(step.message, color = ink, style = MaterialTheme.typography.titleMedium)
                Text("Keep phone next to the satellite with code visible, this may take a few minutes", style = MaterialTheme.typography.bodySmall, color = soft)
            }
            is SatelliteModel.PairStep.Done -> ToneCard(Tone.Green) { ink, soft ->
                Text("The ${step.what} is ${if (step.what == "panel") "paired" else "added"}", color = ink, style = MaterialTheme.typography.titleMedium)
                step.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = soft) }
                if (step.slug != null) ToneTile("Set it up", true, Tone.Green, ink, Modifier.fillMaxWidth()) { vm.pairReset(); vm.openSlug = step.slug }
                ToneTile("Done", false, Tone.Green, ink, Modifier.fillMaxWidth()) { vm.pairReset() }
            }
            is SatelliteModel.PairStep.Failed -> ToneCard(Tone.Red) { ink, soft ->
                Text("That didn't work", color = ink, style = MaterialTheme.typography.titleMedium)
                Text(step.message, style = MaterialTheme.typography.bodyMedium, color = soft)
                ToneTile("Try again", true, Tone.Red, ink, Modifier.fillMaxWidth()) { vm.pairReset() }
            }
        }
        if (vm.pairStep is SatelliteModel.PairStep.Idle) {
            ToneCard(null) { ink, soft ->
                Text("Can't scan?", color = ink, style = MaterialTheme.typography.titleMedium)
                WashField(typedName, { typedName = it.trim() }, "Name or ID", toneColors(Tone.Grey))
                WashField(typedCode, { typedCode = it.filter(Char::isDigit).take(6) }, "Code", toneColors(Tone.Grey), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                ToneTile("Continue", false, Tone.Teal, ink, Modifier.fillMaxWidth()) {
                    val typedId = DeviceId.parse(typedName)
                    if (typedName.isNotBlank() && typedCode.length == 6) vm.pairScanned(PairCode(typedId?.deviceName ?: typedName, typedCode, typedId))
                }
            }
        }
    }
}

/** The head of a setup step: Clive's name and the Satellites mark, as on the panel's own setup screen. */
@Composable
private fun SetupBrand(ink: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(
            painterResource(R.drawable.clive_wordmark), "Clive", Modifier.height(28.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(ink),
        )
        SatelliteMark(androidx.compose.foundation.isSystemInDarkTheme(), height = 40.dp, animate = false)
    }
}

/** A scanned room panel: which room it's for, and the Wi-Fi if it is new. */
@Composable
private fun RoomPairForm(vm: SatelliteModel, code: PairCode) {
    var rooms by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var area by remember { mutableStateOf<Pair<String, String>?>(null) }
    var name by remember { mutableStateOf("") }
    var colours by remember { mutableStateOf<List<String>>(emptyList()) }
    var colour by remember { mutableStateOf("") }
    var ssid by remember { mutableStateOf(vm.wifiName) }
    var password by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        rooms = vm.api.rooms()
        colours = com.churchdrive.app.ui.RoomPanelsData.parse(vm.api.ask("church_drive/room_panels", org.json.JSONObject()))?.colours?.map { it.name }.orEmpty()
    }
    ToneCard(Tone.Teal) { ink, soft ->
        val tone = toneColors(Tone.Grey)
        SetupBrand(ink)
        Text("Found a wall panel", color = ink, style = MaterialTheme.typography.titleMedium)
        Text("Check the code on its screen says ${code.spaced}.", style = MaterialTheme.typography.bodyMedium, color = soft)
        AppDropdown(area?.second ?: "Choose a room", rooms.map { it.second }, { picked -> area = rooms.firstOrNull { it.second == picked } }, tone, label = "Room")
        AppDropdown(colour.ifEmpty { "Choose a colour" }, colours, { colour = it }, tone, label = "Colour")
        WashField(name, { name = it.take(40) }, "Name (optional)", tone)
        Text("New panel? Send it the Wi-Fi. Leave the password empty if it's already connected.", style = MaterialTheme.typography.bodySmall, color = soft)
        WashField(ssid, { ssid = it }, "Home Wi-Fi name", tone)
        WashField(password, { password = it }, "Wi-Fi password", tone, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        area?.let { chosen -> ToneTile("Set it up", true, Tone.Teal, ink, Modifier.fillMaxWidth()) { vm.pairRoomPanel(code, name, chosen.first, colour, ssid, password) } }
        ToneTile("Cancel", false, Tone.Teal, ink, Modifier.fillMaxWidth()) { vm.pairReset() }
    }
}

@Composable
private fun PairForm(vm: SatelliteModel, code: PairCode) {
    var ssid by remember { mutableStateOf(vm.wifiName) }
    var password by remember { mutableStateOf("") }
    var key by remember { mutableStateOf(vm.apiKey) }
    ToneCard(Tone.Teal) { ink, soft ->
        Text("Found ${code.id?.text ?: code.device}", color = ink, style = MaterialTheme.typography.titleMedium)
        Text(if (code.code.isNotEmpty()) "Check the code on its screen says ${code.spaced}." else "Check the sticker says ${code.shown}. If the satellite has no screen, hold its button for 3 seconds until it chimes, then tap Pair.", style = MaterialTheme.typography.bodyMedium, color = soft)
        WashField(ssid, { ssid = it }, "Home Wi-Fi name", toneColors(Tone.Grey))
        WashField(
            password, { password = it }, "Wi-Fi password", toneColors(Tone.Grey),
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        )
        if (code.key == null) {
            WashField(
                key, { key = it }, "Satellite API key", toneColors(Tone.Grey),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            )
            Text("Kept on this phone. The Wi-Fi password is not.", style = MaterialTheme.typography.bodySmall, color = soft)
        } else {
            Text("Key came from the QR code. The Wi-Fi password is not kept.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
        ToneTile("Pair", true, Tone.Teal, ink, Modifier.fillMaxWidth()) { if (ssid.isNotBlank() && (code.key != null || key.isNotBlank())) vm.pair(code, ssid, password, key) }
        ToneTile("Cancel", false, Tone.Teal, ink, Modifier.fillMaxWidth()) { vm.pairReset() }
    }
}

// ---------------------------------------------------------------------------------------------------- one satellite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailPage(vm: SatelliteModel, sat: Satellite, onPerson: () -> Unit) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(sat.slug) { vm.loadRoom(sat) }
    LaunchedEffect(vm.notice) {
        vm.notice?.let { snackbar.showSnackbar(it); vm.notice = null }
    }
    val link by vm.link.collectAsState()
    // The pull is outside the Scaffold so the collapsing title bar hears the drag first and can open before a pull starts.
    com.churchdrive.app.ui.LinkRefresh(link, vm::refresh, Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = com.churchdrive.app.ui.pageColour(),
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CliveTopBar(
                androidx.compose.runtime.remember { dev.chrisbanes.haze.HazeState() }, sat.name, scroll, leading = { Icon(painterResource(R.drawable.sat_device), null) },
                navigationIcon = { IconButton(onClick = { vm.openSlug = null }) { Icon(painterResource(R.drawable.mdi_arrow_left), "Back") } },
                actions = { PersonButton(vm.personName, onPerson) },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            if (!sat.online) ToneCard(Tone.Amber) { ink, soft ->
                Text("Offline", style = MaterialTheme.typography.titleMedium, color = ink)
                Text("Home Assistant can't reach this satellite, so changes will wait until it is back.", style = MaterialTheme.typography.bodyMedium, color = soft)
            }
            // Anyone can see how a satellite is doing and give it a name and room; everything else changes how the house works, so it is for administrators.
            if (vm.isAdmin) {
                if (sat.hasScreen) {
                    DesignSection(vm, sat)
                    TemperatureSection(sat)
                    if ((vm.pendingDesign ?: sat.design) == SatDesign.Glance) GlanceSection(vm, sat)
                    BacklightSection(vm, sat)
                }
                SoundSection(vm, sat)
                VoiceSection(vm, sat)
                SwitchSection(vm, sat)
                PresetsSection(vm, sat)
            }
            StatusSection(sat)
            if (vm.isAdmin) UpdateSection(vm, sat)
            NameRoomSection(vm, sat)
            if (vm.isAdmin) ActionsSection(vm, sat)
        }
    }
    }
}

@Composable
private fun DesignSection(vm: SatelliteModel, sat: Satellite) {
    val current = vm.pendingDesign ?: sat.design ?: SatDesign.Glance
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Design", painterResource(R.drawable.mdi_palette), Tone.Indigo, current.label)
        ToneCard(Tone.Indigo) { ink, soft ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RoundPreview(current, vm.previewState, 176) }
            Text("Preview the flow", style = MaterialTheme.typography.bodySmall, color = soft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewState.entries.forEach { st -> ToneTile(st.label, vm.previewState == st, Tone.Indigo, ink, Modifier.weight(1f)) { vm.previewState = st } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val accent = toneColors(Tone.Indigo)
                SatDesign.entries.forEach { d ->
                    val selected = d == current
                    Column(
                        Modifier.weight(1f).clip(ToneTallTileShape).background(if (selected) accent.accent else ink.copy(alpha = 0.10f)).clickable(onClickLabel = d.label) { vm.chooseDesign(sat, d) }.padding(vertical = 8.dp, horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RoundPreview(d, PreviewState.Resting, 46)
                        Text(d.label, color = if (selected) accent.onAccent else ink, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
            Text("${current.blurb} Every screen follows the design: resting, listening, thinking, speaking and cards.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
}

@Composable
private fun TemperatureSection(sat: Satellite) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Temperatures", painterResource(R.drawable.mdi_thermometer), Tone.Amber, "From the house")
        ToneCard(null) { ink, soft ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Outside, from the weather feed", color = ink, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                TonePill("Always on", Tone.Green)
            }
            Text("The outside temperature is always the weather feed's, with no setting. The inside one shows in the Glance design only.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
}

@Composable
private fun GlanceSection(vm: SatelliteModel, sat: Satellite) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Glances", painterResource(R.drawable.mdi_tune), Tone.Teal, "3 of 3")
        ToneCard(null) { ink, soft ->
            (0..2).forEach { slot ->
                var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Glance ${slot + 1}", color = ink, style = MaterialTheme.typography.bodyLarge)
                    Box {
                        TonePill(sat.glances.getOrNull(slot)?.ifBlank { null } ?: "Choose", Tone.Teal) { menu = true }
                        if (menu) PickDialog("Glance ${slot + 1}", GLANCE_OPTIONS, sat.glances.getOrNull(slot), { it }, { menu = false }) { option -> vm.chooseGlance(sat, slot, option) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float?, range: ClosedFloatingPointRange<Float>, unit: String, ink: Color, soft: Color, onDone: (Float) -> Unit) {
    val span = (range.endInclusive - range.start).coerceAtLeast(1e-6f)
    val shown = value ?: range.start
    val accent = Color(0xFF8AB4F8)
    com.churchdrive.uikit.BarSlider(
        label, if (value == null) "–" else "${shown.toInt()}$unit", (shown - range.start) / span,
        androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.8f))),
        thumbOnly = false, enabled = value != null,
        valueOf = { f -> "${(range.start + f * span).toInt()}$unit" },
        onSet = { f -> onDone(range.start + f * span) },
    )
}

@Composable
private fun BacklightSection(vm: SatelliteModel, sat: Satellite) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Backlight", painterResource(R.drawable.mdi_brightness), Tone.Blue, if (sat.nightStart != null) "Dims at ${"%02d".format(sat.nightStart)}:00" else null)
        ToneCard(null) { ink, soft ->
            SliderRow("Day", sat.backlightDay, 8f..100f, "%", ink, soft) { vm.setNumber(sat, "backlight_day", it) }
            SliderRow("Night", sat.backlightNight, 1f..100f, "%", ink, soft) { vm.setNumber(sat, "backlight_night", it) }
            SliderRow("Night starts at", sat.nightStart?.toFloat(), 0f..23f, ":00", ink, soft) { vm.setNumber(sat, "night_starts_hour", it) }
            SliderRow("Night ends at", sat.nightEnd?.toFloat(), 0f..23f, ":00", ink, soft) { vm.setNumber(sat, "night_ends_hour", it) }
        }
    }
}

@Composable
private fun SwitchSection(vm: SatelliteModel, sat: Satellite) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("On the satellite", painterResource(R.drawable.sat_device), Tone.Purple, sat.signal?.let { "Wi-Fi $it dBm" })
        ToneCard(null) { ink, _ ->
            listOf(
                Triple("Microphone", sat.microphone, "microphone"), Triple("Spoken answers", sat.spokenAnswers, "spoken_answers"),
                Triple("Follow-up listening", sat.followUp, "follow_up_listening"), Triple("Night mode", sat.nightMode, "night_mode"),
            ).forEach { (label, on, suffix) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = ink, style = MaterialTheme.typography.bodyLarge)
                    AppSwitch(checked = on == true, enabled = on != null, onCheckedChange = { vm.setSwitch(sat, suffix, it) })
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- status, sound, name, actions

@Composable
private fun FactRow(label: String, value: String, ink: Color, soft: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = ink, style = MaterialTheme.typography.bodyLarge)
        Text(value, color = soft, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 16.dp))
    }
}

/** "31 Oct, 20:43" for a timestamp Home Assistant sent, or null if it can't be read. */
private fun whenText(iso: String?): String? = iso?.let {
    runCatching {
        java.time.OffsetDateTime.parse(it).atZoneSameInstant(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm"))
    }.getOrNull()
}

@Composable
private fun StatusSection(sat: Satellite) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Status", painterResource(wifiIcon(sat)), Tone.Green, if (sat.online) "Online" else "Offline")
        ToneCard(null) { ink, soft ->
            val dbm = sat.signal?.toIntOrNull()
            FactRow("Wi-Fi", dbm?.let { "${signalWords(it)} ($it dBm)" } ?: "–", ink, soft)
            sat.network?.let { FactRow("Network", it, ink, soft) }
            FactRow("Address", sat.ip ?: "–", ink, soft)
            FactRow("Firmware", sat.firmware?.let { "ESPHome $it" } ?: "–", ink, soft)
            FactRow("Running for", sat.uptimeSeconds?.let(::formatUptime) ?: "–", ink, soft)
            if (!sat.online) whenText(sat.lastChanged)?.let { FactRow("Went offline", it, ink, soft) }
        }
    }
}

@Composable
private fun UpdateSection(vm: SatelliteModel, sat: Satellite) {
    val update = sat.update ?: return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Firmware", painterResource(R.drawable.sat_device_update), Tone.Orange, if (update.available) "Update ready" else "Up to date")
        ToneCard(if (update.available) Tone.Orange else null) { ink, soft ->
            Text(
                if (update.available) "Version ${update.latest ?: "newer"} is ready. This one has ${update.installed ?: "an older version"}." else "Running ${update.installed ?: "the latest firmware"}.",
                color = ink, style = MaterialTheme.typography.bodyLarge,
            )
            if (update.available) {
                ToneTile(if (update.installing) "Installing…" else "Install the update", false, Tone.Orange, ink, Modifier.fillMaxWidth()) { if (!update.installing) vm.installUpdate(sat) }
                Text("Restarts when done.", style = MaterialTheme.typography.bodySmall, color = soft)
            }
        }
    }
}

@Composable
private fun SoundSection(vm: SatelliteModel, sat: Satellite) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Sound", painterResource(R.drawable.sat_device_volume), Tone.Coral, sat.volume?.let { "${it.toInt()}%" })
        ToneCard(null) { ink, soft ->
            SliderRow("Speaker volume", sat.volume, 0f..100f, "%", ink, soft) { vm.setNumber(sat, "volume", it) }
            if (sat.canSpeak) {
                ToneTile("Say hello", false, Tone.Coral, ink, Modifier.fillMaxWidth()) { vm.sayHello(sat) }
            }
        }
    }
}

@Composable
private fun NameRoomSection(vm: SatelliteModel, sat: Satellite) {
    var renaming by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val room = vm.roomOf[sat.slug]
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Name and room", painterResource(R.drawable.sat_device_pin), Tone.Teal)
        ToneCard(null) { ink, soft ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(sat.name, color = ink, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                TonePill("Rename", Tone.Teal) { renaming = true }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Room", color = ink, style = MaterialTheme.typography.bodyLarge)
                Box {
                    TonePill(vm.areas.firstOrNull { it.first == room }?.second ?: "No room", Tone.Teal) { menu = true }
                    if (menu) PickDialog("Room", listOf<String?>(null) + vm.areas.map { it.first }, room, { id -> if (id == null) "No room" else vm.areas.firstOrNull { it.first == id }?.second ?: id }, { menu = false }) { id -> vm.setRoom(sat, id) }
                }
            }
            Text("The room is how Clive will know which TV or lights \"here\" means. Anyone can set these when adding a satellite.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
    if (renaming) {
        var text by remember { mutableStateOf(sat.name) }
        AppAlert(
            onDismissRequest = { renaming = false },
            title = { Text("Rename satellite") },
            text = { WashField(text, { text = it }, "Name", toneColors(Tone.Grey)) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { renaming = false; vm.rename(sat, text) }) { Text("Rename") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ActionsSection(vm: SatelliteModel, sat: Satellite) {
    var confirmRestart by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Actions", painterResource(R.drawable.sat_device_tap), Tone.Red)
        ToneCard(null) { ink, soft ->
            if ("identify" in sat.buttons) {
                ToneTile("Flash the screen", false, Tone.Blue, ink, Modifier.fillMaxWidth()) { vm.press(sat, "identify") }
            }
            if ("clean_screen" in sat.buttons) {
                ToneTile("Clean screen (30 seconds)", false, Tone.Blue, ink, Modifier.fillMaxWidth()) { vm.press(sat, "clean_screen") }
            }
            if ("restart" in sat.buttons) {
                ToneTile("Restart", false, Tone.Red, ink, Modifier.fillMaxWidth()) { confirmRestart = true }
            }
            if ("reset_pairing" in sat.buttons) {
                ToneTile("Reset pairing (forget the Wi-Fi)", false, Tone.Red, ink, Modifier.fillMaxWidth()) { confirmReset = true }
            }
            ToneTile("Remove from Home Assistant", false, Tone.Red, ink, Modifier.fillMaxWidth()) { confirmRemove = true }
            if ("clean_screen" in sat.buttons) Text("Clean screen ignores touches for 30 seconds so the glass can be wiped.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
    if (confirmRemove) {
        AppAlert(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${sat.name}?") },
            confirmButton = { TextButton(onClick = { confirmRemove = false; vm.remove(sat) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
    if (confirmReset) {
        AppAlert(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset ${sat.name}'s pairing?") },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.press(sat, "reset_pairing") }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
    if (confirmRestart) {
        AppAlert(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Restart ${sat.name}?") },
            confirmButton = { TextButton(onClick = { confirmRestart = false; vm.press(sat, "restart") }) { Text("Restart") } },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------------------------------------------- voice, presets, copying

@Composable
private fun VoiceSection(vm: SatelliteModel, sat: Satellite) {
    if (sat.voice.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Voice", painterResource(R.drawable.sat_device_mic), Tone.Indigo)
        ToneCard(null) { ink, soft ->
            sat.voice.forEach { v ->
                var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(v.label, color = ink, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Box {
                        TonePill(v.state.ifBlank { "Choose" }, Tone.Indigo) { menu = true }
                        if (menu) PickDialog(v.label, v.options, v.state, { it }, { menu = false }) { o -> vm.chooseVoice(v, o) }
                    }
                }
            }
            Text("The assistant decides who answers and in which language. These are Home Assistant's own settings for this satellite.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
}

/** A list of satellites to tick, in a dialog. */
@Composable
private fun PickSatellites(title: String, confirm: String, choices: List<Satellite>, onDone: (List<Satellite>) -> Unit, onDismiss: () -> Unit) {
    var picked by remember { mutableStateOf(choices.map { it.slug }.toSet()) }
    AppAlert(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                choices.forEach { c ->
                    Row(Modifier.fillMaxWidth().clickable { picked = if (c.slug in picked) picked - c.slug else picked + c.slug }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = c.slug in picked, onCheckedChange = { picked = if (it) picked + c.slug else picked - c.slug })
                        Text(c.name)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = picked.isNotEmpty(), onClick = { onDone(choices.filter { it.slug in picked }) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PresetsSection(vm: SatelliteModel, sat: Satellite) {
    var naming by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf<Preset?>(null) }
    val others = vm.satellites.filter { it.slug != sat.slug }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneSectionHeader("Presets and copying", painterResource(R.drawable.sat_device_copy), Tone.Orange, if (vm.presets.isEmpty()) null else "${vm.presets.size} saved")
        ToneCard(null) { ink, soft ->
            ToneTile("Save these settings as a preset", false, Tone.Orange, ink, Modifier.fillMaxWidth()) { naming = true }
            if (others.isNotEmpty()) ToneTile("Copy these settings to other satellites", false, Tone.Orange, ink, Modifier.fillMaxWidth()) { copying = true }
            vm.presets.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(p.name, color = ink, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                    TonePill("Apply", Tone.Orange) { applying = p }
                    TonePill("Delete", Tone.Grey) { vm.deletePreset(p.name) }
                }
            }
            Text("A preset holds the design, glances, backlight, night hours, volume and the spoken-answers and follow-up switches. Parts a satellite doesn't have are skipped.", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
    if (naming) {
        var text by remember { mutableStateOf("") }
        AppAlert(
            onDismissRequest = { naming = false },
            title = { Text("Name the preset") },
            text = { WashField(text, { text = it }, "For example: Bedroom, dim", toneColors(Tone.Grey)) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { naming = false; vm.savePreset(text, sat) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
        )
    }
    if (copying) PickSatellites("Copy ${sat.name}'s settings to", "Copy", others, { copying = false; vm.copySettings(sat, it) }, { copying = false })
    applying?.let { preset ->
        PickSatellites("Apply \"${preset.name}\" to", "Apply", vm.satellites, { applying = null; vm.applyPreset(preset, it) }, { applying = null })
    }
}

/** The Status icon follows the signal: four bars down to one, or crossed out when the satellite is offline or has no reading. */
private fun wifiIcon(sat: Satellite): Int {
    val dbm = sat.signal?.toIntOrNull()
    return when {
        !sat.online || dbm == null -> R.drawable.mdi_wifi_off
        dbm >= -55 -> R.drawable.mdi_wifi_4
        dbm >= -67 -> R.drawable.mdi_wifi_3
        dbm >= -75 -> R.drawable.mdi_wifi_2
        else -> R.drawable.mdi_wifi_1
    }
}
