package com.churchdrive.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.churchdrive.app.BuildConfig
import com.churchdrive.app.UpdateCheck
import com.churchdrive.app.house.Permissions

/** What the Settings page shows and changes: the person's choices for notifications and location, and the checks behind About. */
class AccountSettings(
    val notifyOn: Boolean,
    val locationOn: Boolean,
    val onNotify: (Boolean) -> Unit,
    val onLocation: (Boolean) -> Unit,
    /** Whether this phone is the only one of the person's phones that says where they are; null when they have just the one. */
    val mainPhone: Boolean? = null,
    val onMainPhone: (Boolean) -> Unit = {},
    /** The notify service for this phone, shown to administrators for testing. */
    val notifyService: String?,
    val onCheckUpdate: ((Boolean) -> Unit) -> Unit,
)

/**
 * The account panel: it slides in from the right over the app, as Google's apps' account pages do. It holds Settings,
 * About and Sign out; Settings and About slide in over it. Back goes back one step.
 */
@Composable
fun AccountOverlay(
    panel: String?,
    onPanel: (String?) -> Unit,
    userName: String?,
    isAdmin: Boolean,
    settings: AccountSettings,
    updateAvailable: Boolean,
    onSignOut: () -> Unit,
    /** One line on the Device Health row, and what the row does (it opens the Device Health page over the app). */
    healthSummary: String = "",
    onDeviceHealth: () -> Unit = {},
    /** The To-do row: opens Church Drive To-Do where it is installed, else this app's own To-do page (a sub-page of the panel). */
    onTodo: () -> Unit = {},
    todoOpensApp: Boolean = false,
    pageContent: @Composable (Page) -> Unit = {},
    /** The Manager dashboard's panels (administrators): each is a sub-page, and [managerContent] draws its cards. */
    managerPages: List<PanelSpec> = emptyList(),
    managerContent: @Composable (PanelSpec) -> Unit = {},
    /** The Experimental page: things being tried out before they replace what is there. */
    experimentalContent: @Composable () -> Unit = {},
    /** The Activity log page (administrators): what people and the assistant did, and who came and went. */
    activityContent: @Composable () -> Unit = {},
    /** Where Back goes from the in-app To-do page when it was opened from another page of the panel (Upcoming), else the account page. */
    todoBackTo: String? = null,
    /** The Upcoming page: what the house does next at a set time, and the one-offs and routines behind it. */
    upcomingContent: @Composable () -> Unit = {},
    /** Timers and alarms: the list behind the Coming up card's "+N more". */
    clockContent: @Composable () -> Unit = {},
    /** The page behind the sidebar, to blur (the bar's acrylic). Null keeps the sidebar solid. */
    acrylic: HazeState? = null,
    /** The height of the bottom bar: the sidebar stops above it, so the bar stays in reach. */
    bottomInset: Dp = 0.dp,
) {
    SidebarHost(panel, onPanel, acrylic, bottomInset, back = { p -> if (p == "todo" && todoBackTo != null) todoBackTo else panelParent(p) }, depth = ::panelDepth) { which ->
        when (which) {
            "settings" -> SettingsPage(settings, isAdmin) { onPanel("account") }
            "about" -> AboutPage(settings, updateAvailable, isAdmin) { onPanel("account") }
            "background" -> BackgroundPage { onPanel("account") }
            // The administrator's pages open here, as sub-pages of the panel.
            "todo" -> AdminPage("Tasks", { onPanel("account") }) { pageContent(Page.Todo) }
            "manager" -> ManagerHub(managerPages, { onPanel("account") }, onPanel)
            "experimental" -> AdminPage("Experimental", { onPanel("account") }) { experimentalContent() }
            "activity" -> AdminPage("Activity log", { onPanel("account") }) { activityContent() }
            "upcoming" -> AdminPage("Upcoming", { onPanel("account") }) { upcomingContent() }
            "clock" -> AdminPage("Timers and alarms", { onPanel(null) }) { clockContent() }
            else -> if (which.startsWith("manager:")) {
                managerPages.firstOrNull { it.title == which.removePrefix("manager:") }?.let { p ->
                    AdminPage(p.title, { onPanel("manager") }) { managerContent(p) }
                }
            } else AccountPage(userName, isAdmin, managerPages, healthSummary, onDeviceHealth, todoOpensApp, { onPanel(null); onTodo() }, onClose = { onPanel(null) }, onOpen = onPanel, onSignOut = {
                onPanel(null)
                onSignOut()
            })
        }
    }
}

/** Where Back goes from a page of the account panel: the Manager's sections go back to the Manager, every other page to the account page. */
internal fun panelParent(panel: String?): String? = when {
    panel == null -> null
    panel == "account" || panel == "clock" -> null
    panel.startsWith("manager:") -> "manager"
    else -> "account"
}

/** How deep a page is in the account panel (the account page 0, its pages 1, a Manager section 2), for the slide direction. */
internal fun panelDepth(panel: String?): Int = when {
    panel == null || panel == "account" -> 0
    panel.startsWith("manager:") -> 2
    else -> 1
}

@Composable
private fun AccountPage(userName: String?, isAdmin: Boolean, managerPages: List<PanelSpec>, healthSummary: String, onDeviceHealth: () -> Unit, todoOpensApp: Boolean, onTodo: () -> Unit, onClose: () -> Unit, onOpen: (String) -> Unit, onSignOut: () -> Unit) {
    SidebarListPage(userName, if (isAdmin) "Administrator" else "Clive", onClose) {
        // To-do, for everyone: it moved here from the bar along the bottom. Opens Church Drive To-Do where that is installed.
        PanelCard {
            PanelRow(
                CdVectors.Todo, "Tasks",
                onClick = onTodo,
                leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_logo_todo), contentDescription = null) },
            )
        }
        // Clive Admin, for administrators: the separate app for Manager, Energy, Devices, Device Health and the colours (opens its Play page until it is installed).
        if (isAdmin) {
            val context = androidx.compose.ui.platform.LocalContext.current
            PanelCard {
                PanelRow(
                    CdVectors.Cog, "Open Clive Admin",
                    onClick = { com.churchdrive.app.AdminLink.openOrStore(context) },
                    leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_logo_admin), contentDescription = null) },
                )
            }
        }
        // Device Health, for everyone: batteries, filters and devices that stopped answering.
        PanelCard { PanelRow(CdVectors.BatteryCharging, "Device health", healthSummary.ifBlank { null }, onClick = onDeviceHealth) }
        // Upcoming, for everyone: what the house does next at a set time, whoever set it (Clive, a person, or a device's own schedule).
        PanelCard { PanelRow(CdVectors.History, "Upcoming", onClick = { onOpen("upcoming") }, leading = { HaIcon("cd:calendar-clock", CdVectors.History, MaterialTheme.colorScheme.onSurfaceVariant, 24.dp) }) }
        // The activity log (administrators): what people and the assistant did, and who came and went.
        if (isAdmin) {
            PanelCard { PanelRow(CdVectors.History, "Activity", onClick = { onOpen("activity") }) }
        }
        // Experimental (kept in the code, not shown): add its row back here when there is something to try out.
        PanelCard {
            PanelRow(CdVectors.Cog, "Personalisation", "Background and profile picture", onClick = { onOpen("background") }, leading = { HaIcon("cd:palette", CdVectors.Cog, MaterialTheme.colorScheme.onSurfaceVariant, 24.dp) })
            PanelRow(CdVectors.Cog, "Settings", onClick = { onOpen("settings") }, leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_cog_outline), contentDescription = null) })
            PanelRow(CdVectors.Info, "About", onClick = { onOpen("about") })
        }
        SignOutCard(borrowed = false, onSignOut = onSignOut)
    }
}

/** The Manager's sections as a page of buttons; each opens its own page. */
@Composable
private fun ManagerHub(managerPages: List<PanelSpec>, onBack: () -> Unit, onOpen: (String) -> Unit) {
    SidebarSubPage("Manager", onBack) {
        PanelCard {
            managerPages.forEach { p ->
                val summary = rememberTemplate(p.summaryTemplate)
                PanelRow(
                    CdVectors.Cog, p.title, summary?.takeIf { it.isNotBlank() }, onClick = { onOpen("manager:${p.title}") },
                    leading = { HaIcon(p.icon, CdVectors.Cog, MaterialTheme.colorScheme.onSurfaceVariant, 24.dp) },
                )
            }
        }
    }
}

/** One of the administrator's pages (Energy, Devices) as a sub-page of the panel. */
@Composable
private fun AdminPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        PanelTitle(title, onBack)
        content()
    }
}

@Composable
private fun SettingsPage(settings: AccountSettings, isAdmin: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }

    // "Allow all the time" is its own question, asked after the app is allowed to see the location at all.
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        if (Permissions.canLocate(context)) settings.onLocation(true)
        if (!Permissions.canLocateInBackground(context)) {
            message = "Location only updates while the app is open. For it to update while the app is closed, set Location to \"Allow all the time\" in Android's settings for this app."
        }
    }
    val foreground = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        when {
            !Permissions.canLocate(context) -> message = "Location is off for this app. Allow it in Android's settings."
            Permissions.canLocateInBackground(context) -> settings.onLocation(true)
            else -> background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) settings.onNotify(true) else message = "Notifications are off for this app. Allow them in Android's settings."
    }

    SidebarSubPage("Settings", onBack) {
        // Where there is a Church Drive To-Do app, the person can keep the To-do page in this app instead.
        if (com.churchdrive.app.TodoLink.installed(context)) PanelCard {
            var openApp by remember { mutableStateOf(com.churchdrive.app.TodoLink.preferApp(context)) }
            PanelRow(
                CdVectors.Todo, "Use Clive Tasks app",
                leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_logo_todo), contentDescription = null) },
                trailing = { AppSwitch(checked = openApp, onCheckedChange = { on -> openApp = on; com.churchdrive.app.TodoLink.setPreferApp(context, on) }) },
            )
        }
        else PanelCard {
            PanelRow(
                CdVectors.Todo, "Get Clive Tasks",
                onClick = { com.churchdrive.app.TodoLink.openStore(context) },
                leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_logo_todo), contentDescription = null) },
            )
        }
        PanelCard {
            PanelRow(
                CdVectors.Chat, "Notifications",
                "Doorbell, alarm and other alerts",
                leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_clive_chat), contentDescription = null) },
                trailing = {
                    AppSwitch(checked = settings.notifyOn, onCheckedChange = { on ->
                        message = null
                        if (!on) settings.onNotify(false)
                        else if (Permissions.canNotify(context)) settings.onNotify(true)
                        else notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    })
                },
            )
            var showStyles by remember { mutableStateOf(false) }
            PanelRow(
                CdVectors.Chat, "Notification styles",
                leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_clive_chat), contentDescription = null) },
                onClick = { showStyles = true },
            )
            if (showStyles) NoticeStylesPage(isAdmin) { showStyles = false }
            PanelRow(
                CdVectors.Mic, "Use phone theme colours",
                leading = CliveMic,
                trailing = { AppSwitch(checked = AssistColourSetting.phoneTheme, onCheckedChange = { on -> AssistColourSetting.set(context, on) }) },
            )
            val micAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) AssistWakeSetting.set(context, true) else message = "The microphone is off for this app. Allow it in Android's settings to use the wake word."
            }
            PanelRow(
                CdVectors.Mic, "Wake word",
                when {
                    AssistWakeSetting.enabled && AssistWakeStatus.problem.isNotEmpty() -> "Not listening: ${AssistWakeStatus.problem}"
                    AssistWakeSetting.enabled && AssistWakeStatus.waiting -> "Listening for \u201C${AssistWakeStatus.phrase.ifBlank { "the wake word" }}\u201D while the app is open."
                    AssistWakeSetting.enabled -> "On, but not listening yet" + (if (AssistWakeStatus.log.isEmpty()) "" else " (last: ${AssistWakeStatus.log.takeLast(4).joinToString(", ")})")
                    else -> "Say the wake word to open him while the app is open"
                },
                leading = CliveMic,
                trailing = {
                    AppSwitch(checked = AssistWakeSetting.enabled, onCheckedChange = { on ->
                        message = null
                        if (!on) AssistWakeSetting.set(context, false)
                        else if (hasMicrophone(context)) AssistWakeSetting.set(context, true)
                        else micAsk.launch(Manifest.permission.RECORD_AUDIO)
                    })
                },
            )
            if (AssistWakeStatus.timing.isNotEmpty()) PanelRow(
                CdVectors.Mic, "How long ${AssistantBrand.shown} took",
                "Last answer: ${AssistWakeStatus.timing}",
                leading = CliveMic,
            )
            PanelRow(
                CdVectors.Mic, "Ready to type",
                if (AssistStartSetting.typing) "Opens quietly" else "Starts listening",
                leading = CliveMic,
                trailing = { AppSwitch(checked = AssistStartSetting.typing, onCheckedChange = { on -> AssistStartSetting.set(context, on) }) },
            )
            PanelRow(
                CdVectors.Pin, "Share my location",
                trailing = {
                    AppSwitch(checked = settings.locationOn, onCheckedChange = { on ->
                        message = null
                        when {
                            !on -> settings.onLocation(false)
                            Permissions.canLocate(context) && Permissions.canLocateInBackground(context) -> settings.onLocation(true)
                            Permissions.canLocate(context) -> background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                            else -> foreground.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }
                    })
                },
            )
            if (settings.locationOn && settings.mainPhone != null) PanelRow(
                CdVectors.Pin, "My main phone",
                "Only this phone reports your location",
                trailing = { AppSwitch(checked = settings.mainPhone == true, onCheckedChange = { on -> settings.onMainPhone(on) }) },
            )
            // Google push is the house's own setup (its key lives in Home Assistant), so only administrators see it. Every phone
            // still gives the house its token by itself (House.sync); this row is just the status and a way to try again.
            if (isAdmin) {
                // The status changes as Google answers, so it is re-read while this page is open.
                var pushStatus by remember { mutableStateOf(com.churchdrive.app.house.GooglePush.status(context)) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    while (true) {
                        pushStatus = com.churchdrive.app.house.GooglePush.status(context)
                        kotlinx.coroutines.delay(1_000)
                    }
                }
                PanelRow(
                    CdVectors.Chat, "Push alerts",
                    "$pushStatus. Tap to try again.",
                    leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_google_g), contentDescription = null) },
                    onClick = { com.churchdrive.app.house.GooglePush.register(context) },
                )
            }
            if (isAdmin) {
                // Whether the phone is listening for the house (its messages and its location requests), and why not when it is not.
                val link by com.churchdrive.app.house.HouseLink.state.collectAsState()
                val (level, words) = com.churchdrive.app.house.HouseLink.words(link) { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)) }
                PanelRow(
                    CdVectors.Link, "House connection", words, dot = linkColour(level),
                    onClick = { com.churchdrive.app.house.HouseService.sync(context, true) },
                )
            }
            // Re-read while this page is open: the person changes it in Android's own settings and comes back.
            var unrestricted by remember { mutableStateOf(batteryUnrestricted(context)) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                while (true) {
                    unrestricted = batteryUnrestricted(context)
                    kotlinx.coroutines.delay(1_000)
                }
            }
            PanelRow(
                CdVectors.BatteryCharging, "Battery use",
                if (unrestricted) "Unrestricted." else "Restricted. Tap and set battery use to Unrestricted.",
                dot = if (unrestricted) linkColour(com.churchdrive.app.house.LinkLevel.Good) else linkColour(com.churchdrive.app.house.LinkLevel.Warn),
                onClick = { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            )
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 8.dp)) }
        if (isAdmin && settings.notifyService != null) {
            PanelCard {
                PanelRow(
                    CdVectors.Info, "This phone",
                    "Send it a notification with ${settings.notifyService}",
                )
            }
        }
    }
}

/** Whether Android lets this app run without battery limits (its "Unrestricted" setting). */
private fun batteryUnrestricted(context: android.content.Context): Boolean =
    runCatching {
        context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(false)

private fun linkColour(level: com.churchdrive.app.house.LinkLevel): Color = when (level) {
    com.churchdrive.app.house.LinkLevel.Good -> Color(0xFF4CC38A)
    com.churchdrive.app.house.LinkLevel.Warn -> Color(0xFFE8A33B)
    com.churchdrive.app.house.LinkLevel.Bad -> Color(0xFFE5534B)
    com.churchdrive.app.house.LinkLevel.Quiet -> Color(0xFF9AA0A6)
}

/** Clive's own microphone (his open-and-waiting mark) in place of Material's, for every row about him. */
private val CliveMic: @Composable () -> Unit = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_clive_mic), contentDescription = null) }

@Composable
private fun AboutPage(settings: AccountSettings, updateAvailable: Boolean, isAdmin: Boolean, onBack: () -> Unit) {
    SidebarAboutPage(
        version = BuildConfig.VERSION_NAME,
        houseApi = LocalHaApi.current,
        onBack = onBack,
        play = BuildConfig.PLAY,
        testBuildNote = "",
        updateAvailable = updateAvailable,
        onCheckUpdate = settings.onCheckUpdate,
        apkUrl = UpdateCheck.APK_URL,
        // For the allowed list in TrustedApps (the other Church Drive apps trust this app by this fingerprint): administrators only.
        showCertificate = isAdmin,
    )
}
