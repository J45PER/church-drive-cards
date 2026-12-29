package com.churchdrive.satellites

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.churchdrive.app.Session
import com.churchdrive.app.SessionShare
import com.churchdrive.app.SharedLookup
import com.churchdrive.app.freshToken
import com.churchdrive.app.ha.ConnectionState
import com.churchdrive.app.ha.HaAuth
import com.churchdrive.app.ha.HaClient
import com.churchdrive.app.ha.asApi
import com.churchdrive.app.ui.ask
import com.churchdrive.app.ui.DashboardLights
import com.churchdrive.app.ui.PanelsData
import com.churchdrive.app.ui.RoomPanelsData
import org.json.JSONObject
import com.churchdrive.app.ha.LoginStep
import com.churchdrive.app.ha.data
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sign-in, the line to Home Assistant, the satellites in the house and the changes made to them. */
class SatelliteModel(app: Application) : AndroidViewModel(app) {
    private val session = Session(app)
    private val client = HaClient(viewModelScope)
    val api: com.churchdrive.app.ui.HaApi = client.asApi()

    /** Reads the whole house again after a minute away and every five minutes while open, so anything that missed a live event does not stay stale. */
    private val freshness = com.churchdrive.app.ha.FreshnessWatcher(viewModelScope, client, onDead = { if (signedIn) connect() })
    fun onBackground() = freshness.onBackground()
    private val settings = SatelliteSettings(app)
    private val presetStore = SatellitePresets(app)

    /** Adding a satellite changes Home Assistant's devices, so it is for administrators only. */
    var isAdmin by mutableStateOf(false)
        private set
    var signedIn by mutableStateOf(session.signedIn)
        private set
    /** The line's state, for the status pill at the top of the page. */
    val link get() = client.link

    /** Pull down to refresh: asks the house for everything again, or connects afresh when the line has gone quiet. */
    fun refresh() {
        if (!signedIn) return
        if (!connected) { connect(); return }
        client.recheckTasks()
        client.refreshStates { alive -> if (!alive) connect() }
    }

    var connected by mutableStateOf(false)
        private set
    /** Signed in through the Church Drive app: signing out is done there. */
    var borrowed by mutableStateOf(session.borrowed)
        private set
    var personName by mutableStateOf(session.personName)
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

    /** The satellites found in the house, newest state. */
    var satellites by mutableStateOf<List<Satellite>>(emptyList())
        private set

    /** The slug of the satellite whose page is open, or null for the list. */
    var openSlug by mutableStateOf<String?>(if (settings.rememberSatellite) settings.lastSatellite else null)
    var previewState by mutableStateOf(PreviewState.Resting)
    /** A design tapped but not yet confirmed by the house, so the preview follows the finger at once. */
    var pendingDesign by mutableStateOf<SatDesign?>(null)
        private set

    /** Settings > Open on the satellite I left. */
    var rememberSatellite by mutableStateOf(settings.rememberSatellite)
        private set

    fun changeRememberSatellite(on: Boolean) {
        rememberSatellite = on
        settings.rememberSatellite = on
        settings.lastSatellite = if (on) openSlug else null
    }

    /** Called as pages change, so the last one looked at can be reopened. */
    fun noteOpen(slug: String?) { if (rememberSatellite) settings.lastSatellite = slug }

    val open: Satellite? get() = satellites.firstOrNull { it.slug == openSlug }

    init {
        viewModelScope.launch {
            client.userName.collect {
                if (it != null) {
                    session.savePerson(it)
                    personName = it
                }
            }
        }
        viewModelScope.launch {
            client.entities.collect { states -> satellites = findSatellites(states) }
        }
        viewModelScope.launch { client.isAdmin.collect { isAdmin = it } }
        viewModelScope.launch {
            var failures = 0
            client.connection.collect { state ->
                connected = state == ConnectionState.Connected
                if (connected) failures = 0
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

    /** A newer test build of this app is out (not asked more than every ten minutes; a Play install is told by Google Play instead). */
    var updateAvailable by mutableStateOf(false)
        private set
    private var lastUpdateCheck = 0L

    private fun checkForUpdate() {
        if (BuildConfig.PLAY) return
        lastUpdateCheck = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            val newer = com.churchdrive.app.UpdateCheck.check(okhttp3.OkHttpClient(), BuildConfig.BUILD.toIntOrNull() ?: 0, com.churchdrive.app.UpdateCheck.SATELLITES_RELEASE_API)
            withContext(Dispatchers.Main) { updateAvailable = newer }
        }
    }

    /** The app came to the front: pick up the Church Drive app's sign-in, and connect again if the line has gone. */
    fun onForeground() {
        if (com.churchdrive.app.UpdateCheck.due(System.currentTimeMillis(), lastUpdateCheck)) checkForUpdate()
        importSignIn()
        freshness.onForeground()
        if (signedIn && !connected) connect()
    }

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
        satellites = emptyList()
        house = House()
        openSlug = null
    }

    // ---- Changing a satellite: each is one Home Assistant service call on one of its entities ----

    fun chooseDesign(sat: Satellite, design: SatDesign) {
        pendingDesign = design
        client.callService("select", "select_option", sat.select("design"), data("option" to design.label))
        viewModelScope.launch {
            delay(4_000)
            pendingDesign = null
        }
    }

    fun chooseGlance(sat: Satellite, slot: Int, option: String) =
        client.callService("select", "select_option", sat.select("glance_${slot + 1}"), data("option" to option))

    fun setNumber(sat: Satellite, suffix: String, value: Float) =
        client.callService("number", "set_value", sat.number(suffix), data("value" to value.toDouble()))

    /** The Customise box's changes; a null is left as it is. */
    fun saveSatellite(sat: Satellite, name: String?, area: String?, design: SatDesign?) {
        setUp(sat, SatelliteSetup(name.orEmpty(), area, design))
        viewModelScope.launch { delay(1_500); loadHouse() }
    }

    /** Presses one of the satellite's buttons (restart, identify, clean_screen). */
    fun press(sat: Satellite, suffix: String) = client.callService("button", "press", sat.button(suffix))

    /** Makes the satellite say a short line, to hear it and to find out which one it is. */
    fun sayHello(sat: Satellite) =
        client.callService("assist_satellite", "announce", "assist_satellite.${sat.slug}", data("message" to "Hello, this is ${sat.name}. Can you hear me?", "preannounce" to false))

    fun installUpdate(sat: Satellite) {
        val u = sat.update ?: return
        client.callService("update", "install", u.entity)
    }

    /** A short line to show the person after something that may be refused, such as renaming without administrator rights. */
    var notice by mutableStateOf<String?>(null)

    /** The rooms (areas) in the house, by id and name, and which one each satellite is in; loaded when a satellite is opened. */
    var areas by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    var roomOf by mutableStateOf<Map<String, String?>>(emptyMap())
        private set
    private val deviceOf = mutableMapOf<String, String>()

    /** Finds the satellite's room and the rooms there are. Church Drive answers this for anyone; an older house falls back to the registries (administrators only). */
    fun loadRoom(sat: Satellite) {
        client.request("church_drive/satellite/room", org.json.JSONObject().put("entity_id", sat.select("design"))) { res ->
            val o = res as? org.json.JSONObject
            if (o != null) {
                val arr = o.optJSONArray("areas") ?: org.json.JSONArray()
                areas = (0 until arr.length()).map { arr.getJSONObject(it) }.map { it.optString("area_id") to it.optString("name") }.sortedBy { it.second.lowercase() }
                roomOf = roomOf + (sat.slug to o.optString("area_id").ifBlank { null })
                viaChurchDrive = true
            } else if (client.lastErrorCode == "unknown_command") loadRoomFromRegistries(sat)
        }
    }

    /** True once the house has answered the Church Drive room command, so naming and rooms work for anyone. */
    private var viaChurchDrive = false

    private fun loadRoomFromRegistries(sat: Satellite) {
        client.request("config/area_registry/list") { res ->
            val arr = res as? org.json.JSONArray ?: return@request
            areas = (0 until arr.length()).map { arr.getJSONObject(it) }.map { it.optString("area_id") to it.optString("name") }.sortedBy { it.second.lowercase() }
        }
        client.request("config/entity_registry/get", org.json.JSONObject().put("entity_id", sat.select("design"))) { res ->
            val device = (res as? org.json.JSONObject)?.optString("device_id").orEmpty().ifBlank { return@request }
            deviceOf[sat.slug] = device
            client.request("config/device_registry/list") { list ->
                val arr = list as? org.json.JSONArray ?: return@request
                val dev = (0 until arr.length()).map { arr.getJSONObject(it) }.firstOrNull { it.optString("id") == device } ?: return@request
                roomOf = roomOf + (sat.slug to dev.optString("area_id").ifBlank { null })
            }
        }
    }

    fun setRoom(sat: Satellite, areaId: String?) {
        if (viaChurchDrive) {
            client.request("church_drive/satellite/place", org.json.JSONObject().put("entity_id", sat.select("design")).put("area_id", areaId ?: org.json.JSONObject.NULL)) { res ->
                if (res == null) notice = "The house refused the change."
                else roomOf = roomOf + (sat.slug to areaId)
            }
            return
        }
        val device = deviceOf[sat.slug] ?: run { notice = "Home Assistant wouldn't say which device this is."; return }
        client.request("config/device_registry/update", org.json.JSONObject().put("device_id", device).put("area_id", areaId ?: org.json.JSONObject.NULL)) { res ->
            if (res == null) notice = "Moving a satellite to a room needs an administrator."
            else roomOf = roomOf + (sat.slug to areaId)
        }
    }

    fun rename(sat: Satellite, name: String) {
        if (viaChurchDrive) {
            client.request("church_drive/satellite/place", org.json.JSONObject().put("entity_id", sat.select("design")).put("name", name.trim())) { res ->
                notice = if (res == null) "The house refused the change. Use a name of up to 60 characters." else "Renamed."
            }
            return
        }
        val device = deviceOf[sat.slug] ?: run { notice = "Home Assistant wouldn't say which device this is."; return }
        client.request("config/device_registry/update", org.json.JSONObject().put("device_id", device).put("name_by_user", name.trim())) { res ->
            if (res == null) notice = "Renaming needs an administrator."
            else notice = "Renamed."
        }
    }

    /** Asks the house to add the satellite to Home Assistant (open to anyone signed in). Null means the house is too old to have the command. */
    private suspend fun addViaChurchDrive(host: String, key: String): AddOutcome? {
        val done = kotlinx.coroutines.CompletableDeferred<AddOutcome?>()
        val params = org.json.JSONObject().put("host", host).apply { if (key.isNotBlank()) put("key", key) }
        client.request("church_drive/satellite/add", params) { res ->
            val o = res as? org.json.JSONObject
            done.complete(
                if (o != null) AddOutcome(o.optString("error").ifBlank { null }, o.optBoolean("already_there"))
                else when (client.lastErrorCode) {
                    "unknown_command" -> null
                    "bad_host" -> AddOutcome("That isn't a satellite on the local network.")
                    "bad_key" -> AddOutcome("Key must be 43 characters ending in =.")
                    else -> AddOutcome("Couldn't save. Try again.")
                },
            )
        }
        return done.await()
    }

    // ---- Pairing: send the Wi-Fi over Bluetooth, add to Home Assistant, wait for it to appear, then name and place it ----

    sealed interface PairStep {
        data object Idle : PairStep
        data class Working(val message: String) : PairStep
        data class Done(val note: String?, val what: String) : PairStep
        data class Failed(val message: String) : PairStep
    }

    var pairStep by mutableStateOf<PairStep>(PairStep.Idle)
        private set
    var wifiName by mutableStateOf(settings.wifiName)
    var apiKey by mutableStateOf(settings.apiKey)

    fun pairReset() { pairStep = PairStep.Idle }

    /** An entrance panel is already on the network: add it if the house doesn't know it, pair it with its code, then put it in its room. */
    fun pairEntrance(id: String, code: String, area: String?) {
        pairStep = PairStep.Working("Pairing the panel…")
        viewModelScope.launch {
            fun fail() { pairStep = PairStep.Failed(PanelsData.errorText(api.lastErrorCode)) }
            val known = PanelsData.parse(api.ask("church_drive/panel/list", JSONObject())) ?: return@launch fail()
            if (known.none { it.id == id }) {
                val added = api.ask("church_drive/panel/add", JSONObject().put("panel", id).put("name", PanelsData.nameFor(id)))
                if (added == null && api.lastErrorCode != "exists") return@launch fail()
            }
            api.ask("church_drive/panel/pair", JSONObject().put("panel", id).put("code", code)) ?: return@launch fail()
            val placed = area == null || api.ask("church_drive/panel/place", JSONObject().put("panel", id).put("area_id", area)) != null
            pairStep = PairStep.Done(if (placed) null else "It is paired, but couldn't be put in that room.", "Entrance panel")
            loadHouse()
        }
    }

    /** Sends a new room panel the Wi-Fi (when a password is given), then has Home Assistant pair it for [area] with the code it shows. */
    fun pairRoomPanel(device: String, code: String, name: String, area: String, colour: String, lightsOnly: Boolean, ssid: String, password: String) {
        pairStep = PairStep.Working("Setting up the panel…")
        viewModelScope.launch {
            if (password.isNotEmpty()) {
                settings.wifiName = ssid.trim()
                wifiName = ssid.trim()
                val sent = ImprovBle(getApplication()).provision(device, ssid.trim(), password) { pairStep = PairStep.Working(it) }
                if (sent.error != null) { pairStep = PairStep.Failed(sent.error); return@launch }
            }
            // A panel that has just joined takes a moment to show up; the house doesn't count that as a wrong code.
            var attempt = 0
            while (true) {
                pairStep = PairStep.Working("Pairing…")
                val paired = api.ask("church_drive/room_panels/pair", RoomPanelsData.pairFields(code, name, area, colour))
                if (paired != null) {
                    if (lightsOnly) {
                        val id = (paired as? JSONObject)?.optString("panel").orEmpty()
                        RoomPanelsData.parse(paired)?.panels?.firstOrNull { it.id == id }?.let { p ->
                            val items = RoomPanelsData.itemsJson(p.items.filter { it.type == "slider" })
                            api.ask("church_drive/room_panels/set", JSONObject().put("panel", id).put("settings", JSONObject().put("items", items)))
                        }
                    }
                    pairStep = PairStep.Done(null, "Room panel")
                    loadHouse()
                    return@launch
                }
                if (api.lastErrorCode != "no_panel" || ++attempt >= 6) break
                delay(8_000)
            }
            pairStep = PairStep.Failed(RoomPanelsData.pairError(api.lastErrorCode))
        }
    }

    /** What to set on a new satellite once Home Assistant has it. An empty value is left as it is. */
    data class SatelliteSetup(val name: String = "", val area: String? = null, val design: SatDesign? = null, val assistant: String? = null)

    fun pair(code: PairCode, ssid: String, password: String, key: String, setup: SatelliteSetup) {
        settings.wifiName = ssid.trim()
        wifiName = ssid.trim()
        // A sticker carries the satellite's own key, which is used for it alone; only a key typed in is the shared one kept for next time.
        val useKey = code.key ?: key.trim()
        if (code.key == null) { settings.apiKey = key.trim(); apiKey = key.trim() }
        val known = satellites.map { it.slug }.toSet()
        viewModelScope.launch(Dispatchers.IO) {
            fun say(m: String) { pairStep = PairStep.Working(m) }
            say("Starting…")
            val ble = withContext(Dispatchers.Main) { ImprovBle(getApplication()) }
            val sent = ble.provision(code.device, ssid.trim(), password, ::say)
            if (sent.error != null) { pairStep = PairStep.Failed(sent.error); return@launch }
            val device = code.device.ifBlank { sent.name.orEmpty() }
            if (device.isBlank()) { pairStep = PairStep.Failed("The Wi-Fi was sent, but it didn't give its name. Scan its QR code to finish adding it."); return@launch }

            say("Adding $device to Home Assistant…")
            val url = session.url
            var added = AddOutcome("Not signed in.")
            // The satellite needs a little time to join the Wi-Fi and announce itself, so the first tries may not find it.
            for (attempt in 1..6) {
                val token = session.freshToken()
                if (url == null || token == null) break
                added = addViaChurchDrive("$device.local", useKey) ?: AddToHouse.add(url, token, "$device.local", useKey)
                if (added.error == null) break
                if (!(added.error!!.contains("find") || added.error!!.contains("reach"))) break
                delay(8_000)
            }
            if (added.error != null) { pairStep = PairStep.Failed(added.error!!); return@launch }

            say("Waiting for it to appear…")
            var sat: Satellite? = null
            for (i in 1..30) {
                sat = satellites.firstOrNull { it.slug !in known }
                if (sat != null || added.alreadyThere) break
                delay(2_000)
            }
            val found = sat
            if (found != null) withContext(Dispatchers.Main) { setUp(found, setup) }
            pairStep = PairStep.Done(
                when {
                    added.alreadyThere -> "Home Assistant already had it. Its Wi-Fi is updated."
                    found == null -> "Added. It will show on the list when it has finished starting; set its name and room there."
                    else -> null
                },
                "Satellite",
            )
            loadHouse()
        }
    }

    private fun setUp(sat: Satellite, setup: SatelliteSetup) {
        val entity = if (sat.hasScreen) sat.select("design") else sat.switch("follow_up_listening")
        val place = JSONObject().put("entity_id", entity)
        if (setup.name.isNotBlank()) place.put("name", setup.name.trim())
        if (setup.area != null) place.put("area_id", setup.area)
        if (place.length() > 1) client.request("church_drive/satellite/place", place) { res -> if (res == null) notice = "Its name and room weren't saved." }
        if (sat.hasScreen) setup.design?.let { client.callService("select", "select_option", sat.select("design"), data("option" to it.label)) }
        setup.assistant?.let { client.callService("select", "select_option", "select.${sat.slug}_assistant", data("option" to it)) }
    }

    // ---- The house: its rooms, floors and panels, for the three pages ----

    var house by mutableStateOf(House())
        private set

    /** A device's code from outside the app (its QR code read by the phone's camera), waiting for the add flow to take it. */
    var linked by mutableStateOf<PairCode?>(null)
    /** Counts the links, so one that arrives while the add flow is open starts it again. */
    var links by mutableStateOf(0)
        private set

    fun openLink(text: String?) {
        linked = PairCode.parse(text) ?: return
        links++
        openSlug = null
    }

    /** Why the rooms couldn't be read (Home Assistant's code, or null when they could), for the room picker to say. */
    var roomsError by mutableStateOf<String?>(null)
        private set

    private suspend fun loadAreas() {
        val list = api.ask("config/area_registry/list", JSONObject())
        val refused = api.lastErrorCode
        // Without the floors the rooms are still listed.
        val areas = House.areas(list, api.ask("config/floor_registry/list", JSONObject()))
        roomsError = if (areas == null) refused ?: "no_answer" else null
        // Shown at once: the reads that follow can be slow, and the room picker shouldn't wait for them.
        if (areas != null) house = house.copy(areas = areas)
    }

    /** Just the rooms, for a box that is waiting on them. */
    fun loadRooms() { viewModelScope.launch { loadAreas() } }

    /** Reads the rooms and every panel, and the Lighting page's floors once (again when [all]). What a read can't get keeps its last answer. */
    fun loadHouse(all: Boolean = false) {
        viewModelScope.launch {
            loadAreas()
            val dashboard = if (!all && house.floors.isNotEmpty()) null else api.ask("lovelace/config", JSONObject().put("url_path", DashboardLights.DASHBOARD)) as? JSONObject
            val devices = HaDevice.parse(api.ask("church_drive/devices", JSONObject()))
            val panels = if (isAdmin) RoomPanelsData.parse(api.ask("church_drive/room_panels", JSONObject())) else null
            house = House(
                areas = house.areas,
                floors = dashboard?.let { House.floors(DashboardLights.parse(it)) } ?: house.floors,
                devices = devices ?: house.devices,
                panels = panels ?: house.panels,
            )
        }
    }

    /** One command that changes a panel, then the house read again; a refusal is said. */
    fun panelCommand(type: String, params: JSONObject, done: String? = null) {
        viewModelScope.launch {
            val result = api.ask(type, params)
            notice = if (result != null) done else PanelsData.errorText(api.lastErrorCode)
            loadHouse()
        }
    }

    /** Presses a panel's button or installs its update, by the entity the house gave. */
    fun entityCommand(domain: String, service: String, entity: String) = client.callService(domain, service, entity)

    /** Removes the satellite from Home Assistant (its ESPHome entry), and from the list. */
    fun remove(sat: Satellite) {
        client.request("config/entity_registry/get", org.json.JSONObject().put("entity_id", sat.select("design").takeIf { sat.hasScreen } ?: "switch.${sat.slug}_follow_up_listening")) { res ->
            val entry = (res as? org.json.JSONObject)?.optString("config_entry_id").orEmpty()
            val url = session.url
            if (entry.isBlank() || url == null) { notice = "Home Assistant wouldn't say how this satellite was added."; return@request }
            viewModelScope.launch(Dispatchers.IO) {
                val token = session.freshToken()
                val ok = token != null && AddToHouse.remove(url, token, entry)
                withContext(Dispatchers.Main) {
                    if (ok) { notice = "${sat.name} was removed from Home Assistant."; openSlug = null }
                    else notice = "Removing a device needs an administrator."
                }
            }
        }
    }

    fun chooseVoice(setting: VoiceSetting, option: String) =
        client.callService("select", "select_option", setting.entity, data("option" to option))

    // ---- Presets, and one satellite's settings on others ----

    var presets by mutableStateOf(presetStore.all())
        private set

    fun savePreset(name: String, from: Satellite) {
        if (name.isBlank()) return
        presets = presetStore.save(Preset(name.trim(), SatSettings.of(from)))
        notice = "Saved \"${name.trim()}\"."
    }

    fun deletePreset(name: String) {
        presets = presetStore.delete(name)
    }

    /** Applies settings to a satellite, only the parts it has (a satellite without a screen ignores the design and backlight). */
    fun apply(settings: SatSettings, to: Satellite) {
        if (to.hasScreen) {
            settings.design?.let { client.callService("select", "select_option", to.select("design"), data("option" to it.label)) }
            settings.glances.forEachIndexed { i, g -> if (g.isNotBlank() && to.glances.getOrNull(i) != null) chooseGlance(to, i, g) }
            settings.backlightDay?.let { setNumber(to, "backlight_day", it) }
            settings.backlightNight?.let { setNumber(to, "backlight_night", it) }
            settings.nightStart?.let { setNumber(to, "night_starts_hour", it.toFloat()) }
            settings.nightEnd?.let { setNumber(to, "night_ends_hour", it.toFloat()) }
        }
        settings.volume?.let { if (to.volume != null) setNumber(to, "volume", it) }
        settings.spokenAnswers?.let { setSwitch(to, "spoken_answers", it) }
        settings.followUp?.let { setSwitch(to, "follow_up_listening", it) }
    }

    fun applyPreset(preset: Preset, targets: List<Satellite>) {
        targets.forEach { apply(preset.settings, it) }
        notice = "Applied \"${preset.name}\" to ${targets.size} satellite${if (targets.size == 1) "" else "s"}."
    }

    fun copySettings(from: Satellite, targets: List<Satellite>) {
        val settings = SatSettings.of(from)
        targets.forEach { apply(settings, it) }
        notice = "Copied ${from.name}'s settings to ${targets.size} satellite${if (targets.size == 1) "" else "s"}."
    }

    fun setSwitch(sat: Satellite, suffix: String, on: Boolean) =
        client.callService("switch", if (on) "turn_on" else "turn_off", sat.switch(suffix))
}
