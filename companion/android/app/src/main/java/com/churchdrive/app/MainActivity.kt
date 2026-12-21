package com.churchdrive.app

import android.os.Bundle
import com.churchdrive.app.ui.AppAlert
import androidx.activity.ComponentActivity
import com.churchdrive.app.ui.installExitGuard
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.churchdrive.app.ui.AccountSettings
import com.churchdrive.app.ui.ChurchDriveTheme
import com.churchdrive.app.ui.HomeScreen
import com.churchdrive.app.ui.LocalBaseUrl
import com.churchdrive.app.ui.LocalCameraHost
import com.churchdrive.app.ui.LocalHaApi
import com.churchdrive.app.ui.LocalHistory
import com.churchdrive.app.ui.LocalUserName
import com.churchdrive.app.ui.LocalSceneLooks
import com.churchdrive.app.ui.LocalTemplates
import com.churchdrive.app.ui.LoginScreen

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    /** The crash screen is up instead of the app (nothing that may have crashed has been started). */
    private var showingCrash = false

    /** The page a widget asked for, until the app has opened it. */
    private var openPage by mutableStateOf<String?>(null)

    /** The camera a widget asked to see live, until it is closed. */
    private var openCamera by mutableStateOf<String?>(null)

    /** The camera was opened from a doorbell notification's Answer. */
    private var openCameraAnswer by mutableStateOf(false)

    /** Text shared or highlighted in another app, until it has been sent to be read for tasks. */
    private var shareText by mutableStateOf<String?>(null)
    private var shareSource = "Share"
    private var shareAutoAdd by mutableStateOf(false)

    /** The shopping list a reminder asked to open, until it is closed. */
    private var openShopping by mutableStateOf<String?>(null)

    /** Device Health is open (a notification, a long press on a card or the account panel opened it), on [openDevice] if it names one. */
    private var deviceHealthOpen by mutableStateOf(false)
    private var openDevice by mutableStateOf<String?>(null)

    /** Heating details is open (a thermostat was pressed and held). */
    private var heatingOpen by mutableStateOf(false)

    /** A house job (its words) the To-Do app asked to see the device for: worked out once the house's devices have arrived. */
    private var openHouseTask by mutableStateOf<String?>(null)

    /** The charger widget's Start charge asked the app to ask: "Charge at 00:30" or "Charge now". */
    private var chargePrompt by mutableStateOf(false)

    /** True each time the app comes to the front, to show tasks waiting to be checked (from the "Tasks to check" notice or a voice request). */
    private var showInbox by mutableStateOf(false)

    /** A tap on a to-do notice: the To-Do app opens on that task when it is on the phone (and the person hasn't turned that off). */
    private fun openTodoFromNotice(intent: android.content.Intent?) {
        if (intent?.getStringExtra("page") != com.churchdrive.app.ui.Page.Todo.name) return
        val list = intent.getStringExtra(EXTRA_TODO_LIST)
        val uid = intent.getStringExtra(EXTRA_TODO_UID)
        if (com.churchdrive.app.TodoLink.open(this, list, uid)) {
            intent.removeExtra("page")
            intent.removeExtra(EXTRA_TODO_LIST)
            intent.removeExtra(EXTRA_TODO_UID)
            openPage = null
        }
    }

    private fun readShare(intent: android.content.Intent?) {
        intent?.getStringExtra(EXTRA_SHARE_TEXT)?.let {
            shareText = it
            shareSource = intent.getStringExtra(EXTRA_SHARE_SOURCE) ?: "Share"
            shareAutoAdd = intent.getBooleanExtra(EXTRA_SHARE_AUTO_ADD, false)
            intent.removeExtra(EXTRA_SHARE_TEXT)
        }
        intent?.getStringExtra(EXTRA_SHOPPING_LIST)?.let {
            // A shop-arrival or reminder notification asks for Shopping mode, which is in the To-Do app: go there when it is on this phone.
            val shopMode = intent.getBooleanExtra(EXTRA_SHOPPING_MODE, false)
            if (!(shopMode && TodoLink.open(this, shop = true))) openShopping = it
            intent.removeExtra(EXTRA_SHOPPING_LIST)
            intent.removeExtra(EXTRA_SHOPPING_MODE)
        }
        intent?.getStringExtra(EXTRA_DEVICE)?.let {
            openDevice = it
            deviceHealthOpen = true
            intent.removeExtra(EXTRA_DEVICE)
        }
        intent?.getStringExtra(EXTRA_HOUSE_TASK)?.let {
            openHouseTask = it
            intent.removeExtra(EXTRA_HOUSE_TASK)
        }
        if (intent?.getBooleanExtra(EXTRA_DEVICE_HEALTH, false) == true) {
            openDevice = null
            deviceHealthOpen = true
            intent.removeExtra(EXTRA_DEVICE_HEALTH)
        }
        if (intent?.getBooleanExtra("charge_prompt", false) == true) {
            chargePrompt = true
            intent.removeExtra("charge_prompt")
        }
    }

    override fun onStart() {
        super.onStart()
        if (showingCrash) return  // starting the model is what may have crashed
        vm.onForeground()
        showInbox = true
    }

    override fun onStop() {
        super.onStop()
        if (showingCrash) return
        // When it went away, so coming back after a minute or more reads the house again.
        vm.onBackground()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openPage = intent.getStringExtra("page")
        openCamera = intent.getStringExtra("camera")
        openCameraAnswer = intent.getBooleanExtra("answer", false)
        openTodoFromNotice(intent)
        readShare(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash screen (the icon on its dark background) shows until the first screen is ready; this also puts the normal theme back.
        val started = android.os.SystemClock.uptimeMillis()
        CrashReport.install(this)
        val lastCrash = CrashReport.take(this)
        // If the app crashed last time, say what happened on a plain screen before starting anything that could crash again.
        showingCrash = lastCrash != null  // any abnormal exit Android recorded (a crash, native crash, not responding, killed, failed to start)
        installSplashScreen().setKeepOnScreenCondition { !showingCrash && !vm.cachesReady && android.os.SystemClock.uptimeMillis() - started < 1_500L }
        super.onCreate(savedInstanceState)
        if (showingCrash && lastCrash != null) {
            setContent { CrashScreen(lastCrash) { recreate() } }
            return
        }
        enableEdgeToEdge()
        openPage = intent?.getStringExtra("page")
        openCamera = intent?.getStringExtra("camera")
        openCameraAnswer = intent?.getBooleanExtra("answer", false) == true
        openTodoFromNotice(intent)
        readShare(intent)
        com.churchdrive.app.ha.IconPack.prepare()
        com.churchdrive.app.ui.MdiAll.load(this)
        com.churchdrive.app.ui.AssistWakeSetting.load(this)
        val exitGuard = installExitGuard()
        setContent {
            var crash by remember { mutableStateOf(lastCrash) }
            // The crash report is for administrators only.
            val admin by vm.isAdmin.collectAsStateWithLifecycle()
            crash?.takeIf { admin }?.let { text ->
                val clipboard = LocalClipboardManager.current
                AppAlert(
                    onDismissRequest = { crash = null },
                    title = { Text("The app crashed last time") },
                    text = { Text(text, fontSize = 11.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
                    confirmButton = { TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Copy") } },
                    dismissButton = { TextButton(onClick = { crash = null }) { Text("Close") } },
                )
            }
            ChurchDriveTheme {
                com.churchdrive.app.ui.ExitGuardDialog(exitGuard, "Clive")
                // Edge to edge: the surface fills the window, and each screen keeps its content clear of the system bars.
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = com.churchdrive.app.ui.pageColour(),
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    Box {
                        val signedIn by vm.signedIn.collectAsStateWithLifecycle()
                        val connection by vm.connection.collectAsStateWithLifecycle()
                        val entities by vm.entities.collectAsStateWithLifecycle()
                        val userName by vm.userName.collectAsStateWithLifecycle()
                        val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
                        // Remember whether the house last said this person is an administrator, so admin-only panels keep their place while it is asked again.
                        val keepContext = androidx.compose.ui.platform.LocalContext.current
                        androidx.compose.runtime.LaunchedEffect(isAdmin, userName) { if (userName != null) com.churchdrive.app.ui.KeptCards.keepAdmin(keepContext, isAdmin) }
                        // Remember who is signed in too, so restricted devices (TVs, blinds) stay visible after a restart until the house says who it is.
                        androidx.compose.runtime.remember(keepContext) {
                            com.churchdrive.app.ui.DeviceAccess.kept = com.churchdrive.app.ui.KeptCards.person(keepContext)
                            com.churchdrive.app.ui.DeviceAccess.onKnown = { com.churchdrive.app.ui.KeptCards.keepPerson(keepContext, it) }
                        }
                        val statesLoaded by vm.statesLoaded.collectAsStateWithLifecycle()
                        val refreshing by vm.refreshing.collectAsStateWithLifecycle()
                        val restarting by vm.restarting.collectAsStateWithLifecycle()
                        val integrationLoading by vm.integrationLoading.collectAsStateWithLifecycle()
                        val updatePlanned by vm.updatePlanned.collectAsStateWithLifecycle()
                        val updateDropped by vm.updateDropped.collectAsStateWithLifecycle()
                        val updateAvailable by vm.updateAvailable.collectAsStateWithLifecycle()
                        val notifyOn by vm.notifyOn.collectAsStateWithLifecycle()
                        val locationOn by vm.locationOn.collectAsStateWithLifecycle()
                        val mainPhone by vm.mainPhone.collectAsStateWithLifecycle()
                        androidx.compose.runtime.LaunchedEffect(statesLoaded) { if (statesLoaded) vm.refreshMainPhone() }
                        val lights by vm.lights.collectAsStateWithLifecycle()
                        val sceneLooks by vm.sceneLooks.collectAsStateWithLifecycle()
                        val panels by vm.panels.collectAsStateWithLifecycle()
                        val managerPanels by vm.managerPanels.collectAsStateWithLifecycle()
                        val registry by vm.registry.collectAsStateWithLifecycle()
                        val areaNames by vm.areaNames.collectAsStateWithLifecycle()
                        val assistantCtl = remember { com.churchdrive.app.ui.AssistantController() }
                        val hybrids = com.churchdrive.app.ui.rememberHybridList(vm.haApi)
                        val presence = com.churchdrive.app.ui.rememberPresence(vm.haApi)
                        // The saved colours live in the house now; the ones this phone kept before are sent up the first time the house has none.
                        val appContext = androidx.compose.ui.platform.LocalContext.current
                        val legacyColours = remember { com.churchdrive.app.ui.decodeSavedColours(appContext.getSharedPreferences("church_drive_light", android.content.Context.MODE_PRIVATE).getString("saved_colours", null)) }
                        val savedColours = com.churchdrive.app.ui.rememberSavedColoursState(vm.haApi, legacyColours) {
                            appContext.getSharedPreferences("church_drive_light", android.content.Context.MODE_PRIVATE).edit().remove("saved_colours").apply()
                        }
                        val userLayout = com.churchdrive.app.ui.rememberUserLayoutState(vm.haApi)
                        val lightScenes = com.churchdrive.app.ui.rememberLightScenesState(vm.haApi)
                        // A person who is away needs an administrator's approval for some changes: the app asks the house first.
                        val approvals = com.churchdrive.app.ui.rememberApprovals(vm.haApi, isAdmin, { id -> entities[id]?.friendlyName ?: id }, vm::call)
                        val account = com.churchdrive.app.ui.AccountSettings(
                            notifyOn = notifyOn,
                            locationOn = locationOn,
                            onNotify = vm::setNotifications,
                            onLocation = vm::setLocation,
                            mainPhone = mainPhone,
                            onMainPhone = vm::setMainPhone,
                            notifyService = vm.notifyService,
                            onCheckUpdate = vm::checkUpdateNow,
                        )
                        CompositionLocalProvider(
                            com.churchdrive.app.ui.LocalAssistant provides assistantCtl,
                            // The Security page's status lines and base station tiles, shown on its Details pages.
                            com.churchdrive.app.ui.LocalSecurityDetails provides panels[com.churchdrive.app.ui.DashboardPanels.SECURITY_DETAILS].orEmpty(),
                            LocalSceneLooks provides sceneLooks,
                            com.churchdrive.app.ui.LocalHybrids provides hybrids,
                            com.churchdrive.app.ui.LocalPresence provides presence,
                            com.churchdrive.app.ui.LocalSavedColours provides savedColours,
                            com.churchdrive.app.ui.LocalLightScenes provides lightScenes,
                            com.churchdrive.app.ui.LocalUserLayout provides userLayout,
                            com.churchdrive.app.ui.LocalHousePages provides panels,
                            LocalTemplates provides vm.templates,
                            LocalBaseUrl provides vm.baseUrl,
                            // Artwork the house gives for what a TV or speaker is playing (its address is the house's, or already complete).
                            com.churchdrive.app.ui.LocalArtwork provides { url, modifier ->
                                coil.compose.AsyncImage(
                                    model = if (url.startsWith("http")) url else vm.baseUrl + url, contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = modifier,
                                )
                            },
                            LocalCameraHost provides vm.cameraHost,
                            LocalHistory provides vm::history,
                            com.churchdrive.app.ui.LocalOpenDevice provides { ref -> openDevice = ref; deviceHealthOpen = true },
                            com.churchdrive.app.ui.LocalOpenHeating provides { heatingOpen = true },
                            LocalHaApi provides vm.haApi,
                            com.churchdrive.app.ui.LocalRefreshLibrary provides { vm.refreshLibrary() },
                            LocalUserName provides userName,
                            com.churchdrive.app.ui.LocalAreaNames provides areaNames,
                            com.churchdrive.app.ui.LocalRegistry provides registry,
                            com.churchdrive.app.ui.LocalCanRetrySignIn provides vm.canRetrySignIn,
                        ) {
                            if (signedIn) {
                                HomeScreen(
                                    connection = connection,
                                    entities = entities,
                                    userName = userName,
                                    isAdmin = isAdmin,
                                    statesLoaded = statesLoaded,
                                    refreshing = refreshing,
                                    restarting = restarting,
                                    integrationLoading = integrationLoading,
                                    updatePlanned = updatePlanned,
                                    updateDropped = updateDropped,
                                    onRefresh = vm::refresh,
                                    updateAvailable = updateAvailable,
                                    account = account,
                                    lights = lights,
                                    areaNames = areaNames,
                                    panels = panels,
                                    managerPanels = managerPanels,
                                    registry = registry,
                                    call = approvals.guard,
                                    onSignOut = vm::signOut,
                                    openPage = openPage,
                                    onOpened = { openPage = null },
                                    openCamera = openCamera,
                                    openCameraAnswer = openCameraAnswer,
                                    onCameraClosed = { openCamera = null; openCameraAnswer = false },
                                    onDeviceHealth = { openDevice = null; deviceHealthOpen = true },
                                )
                                com.churchdrive.app.ui.ApprovalHost(approvals, isAdmin)
                                com.churchdrive.app.ui.AirerHost(isAdmin)
                                androidx.compose.runtime.LaunchedEffect(openHouseTask, statesLoaded) {
                                    val task = openHouseTask
                                    if (task != null && statesLoaded) {
                                        openDevice = com.churchdrive.app.ui.deviceForHouseTask(task, com.churchdrive.app.ui.deviceHealthList(entities, registry, areaNames))?.deviceId
                                        deviceHealthOpen = true
                                        openHouseTask = null
                                    }
                                }
                                if (deviceHealthOpen && statesLoaded) {
                                    // A device's page in the phone app also has its schedules (a blind's), for an administrator.
                                    CompositionLocalProvider(
                                        com.churchdrive.app.ui.LocalIsAdmin provides isAdmin,
                                        com.churchdrive.app.ui.LocalDeviceExtras provides { item ->
                                            com.churchdrive.app.ui.AlarmDetailsExtras(item)
                                            com.churchdrive.app.ui.DeviceScheduleRows(item, entities)
                                        },
                                    ) {
                                        com.churchdrive.app.ui.DeviceHealthOverlay(openDevice, entities, registry, areaNames) { deviceHealthOpen = false; openDevice = null }
                                    }
                                }
                                if (heatingOpen) {
                                    com.churchdrive.app.ui.HeatingDetailsOverlay(entities, registry, areaNames, approvals.guard, isAdmin) { heatingOpen = false }
                                }
                                openShopping?.let { com.churchdrive.app.ui.ShoppingScreen(it) { openShopping = null } }
                                if (chargePrompt) {
                                    com.churchdrive.app.ui.ChargePromptHost(entities, statesLoaded, vm::call) { chargePrompt = false }
                                }
                                // Text sent from another app, or tasks waiting from earlier: checked here before they go on a list.
                                com.churchdrive.app.ui.AssistWakeHost(
                                    controller = assistantCtl,
                                    connected = connection == com.churchdrive.app.ha.ConnectionState.Connected,
                                    base = vm.baseUrl, api = vm.haApi, userName = userName.orEmpty(),
                                    onTask = { said -> shareText = said; shareSource = "Voice"; shareAutoAdd = true },
                                )
                                if (shareText != null || showInbox) {
                                    com.churchdrive.app.ui.InboxDialog(shareText, shareSource, shareAutoAdd) { shareText = null; showInbox = false }
                                }
                                // On top of everything: the app stops here while this phone is missing a setting the house needs (it can be put off a few times).
                                com.churchdrive.app.ui.PhoneSetupGate(account)
                            } else {
                                LoginScreen(onSignIn = vm::signIn, onLogin = vm::login, onCode = vm::loginCode)
                            }
                        }
                    }
                }
            }
            // The first screen the person sees after the system splash: the logo, the name and "Powered by Home Assistant", for a moment.
            com.churchdrive.app.ui.BrandSplash(com.churchdrive.app.ui.LogoKind.Church, "Home Manager")
        }
    }

    companion object {
        const val EXTRA_SHOPPING_LIST = "shopping_list"
        const val EXTRA_SHOPPING_MODE = "shopping_mode"
        /** A to-do notice's task: the list and the task's uid, opened in the To-Do app. */
        const val EXTRA_TODO_LIST = "todo_list"
        const val EXTRA_TODO_UID = "todo_uid"
        /** A notification asked for a device's health page (an entity id or a device id), or for the Device Health list. */
        const val EXTRA_DEVICE = "device"
        const val EXTRA_DEVICE_HEALTH = "device_health"

        /** Sent by the To-Do app: the words of a house job, to open the device it is about (or Device Health). */
        const val EXTRA_HOUSE_TASK = "house_task"
        const val EXTRA_SHARE_TEXT = "share_text"
        const val EXTRA_SHARE_SOURCE = "share_source"
        const val EXTRA_SHARE_AUTO_ADD = "share_auto_add"
    }
}

/** A plain screen (no theme, no house, no model) that says what stopped the app last time, so it can be sent or copied. */
@androidx.compose.runtime.Composable
private fun CrashScreen(text: String, tryAgain: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color(0xFF14181E), contentColor = androidx.compose.ui.graphics.Color(0xFFE6E8EC)) {
            androidx.compose.foundation.layout.Column(
                Modifier.statusBarsPadding().padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                Text("The app stopped last time", style = MaterialTheme.typography.titleLarge)
                Text("Send a screenshot or copy this.", style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(text, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, modifier = Modifier.verticalScroll(rememberScrollState()))
                    }
                }
                TextButton(onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Crash", text))
                }, modifier = Modifier.fillMaxWidth()) { Text("Copy") }
                TextButton(onClick = tryAgain, modifier = Modifier.fillMaxWidth()) { Text("Try the app again") }
            }
        }
    }
}
