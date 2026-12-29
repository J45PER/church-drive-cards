package com.churchdrive.satellites

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.AppDialog
import com.churchdrive.app.ui.AppDropdown
import com.churchdrive.app.ui.PanelsData
import com.churchdrive.app.ui.ToneColors
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.ask
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

// One way to add any device: the + button opens the scanner; "Can't scan?" opens a box to type the code. The code says what kind of
// device it is, then come its name and room, then what that kind needs.

/** What is being added. [code]'s device is empty when the code was typed. [entrance] is the entrance panel's id. */
private data class Adding(val kind: DeviceKind, val code: PairCode, val entrance: String? = null)

private enum class Step { Scan, Type, Which, Name, Yours }

private fun addingFor(code: PairCode) = when {
    code.panel -> Adding(DeviceKind.Entrance, code, code.device)
    code.room -> Adding(DeviceKind.Room, code)
    else -> Adding(DeviceKind.Satellite, code)
}

@Composable
/** [scanner] places the camera step on the page; the steps after it are boxes over the page. */
fun AddFlow(vm: SatelliteModel, scanner: Modifier = Modifier, onClose: () -> Unit) {
    val context = LocalContext.current
    // The camera reads the code; Bluetooth (on Android 12 and later its own permissions, before that location) sends a new device the Wi-Fi.
    val needed = remember {
        (if (android.os.Build.VERSION.SDK_INT >= 31) arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)) + android.Manifest.permission.CAMERA
    }
    fun granted(p: String) = androidx.core.content.ContextCompat.checkSelfPermission(context, p) == android.content.pm.PackageManager.PERMISSION_GRANTED
    var asked by remember { mutableStateOf(needed.all(::granted)) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { asked = true }
    LaunchedEffect(Unit) { if (!asked) ask.launch(needed) }

    // Opened by a QR code read outside the app: the code is already known, so it starts at the name and room.
    val from = remember { vm.linked }
    LaunchedEffect(Unit) { if (from != null) vm.linked = null }
    var step by remember { mutableStateOf(if (from == null) Step.Scan else Step.Name) }
    var adding by remember { mutableStateOf(from?.let(::addingFor)) }
    var typed by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var area by remember { mutableStateOf<String?>(null) }
    fun close() { vm.pairReset(); onClose() }
    fun start(found: Adding) { adding = found; step = Step.Name }

    val working = vm.pairStep
    if (working != SatelliteModel.PairStep.Idle) {
        ProgressBox(working, adding?.kind ?: DeviceKind.Satellite, onBack = vm::pairReset, onDone = ::close)
        return
    }
    if (!asked) return
    when (step) {
        // Without the camera the code is typed instead.
        Step.Scan -> if (!granted(android.Manifest.permission.CAMERA)) LaunchedEffect(Unit) { step = Step.Type } else CliveScanner(
            onResult = { code -> start(addingFor(code)) },
            onType = { step = Step.Type },
            onClose = ::close,
            modifier = scanner,
        )
        Step.Type -> CodeBox(vm, typed, { typed = it }, onCancel = ::close) { kind, entrance ->
            val code = PairCode("", typed)
            if (kind == null) step = Step.Which else start(Adding(kind, code.copy(room = kind == DeviceKind.Room, panel = kind == DeviceKind.Entrance), entrance))
        }
        Step.Which -> Box(::close) { tone ->
            Text("Which is it?", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("This code is from older software, so it doesn't say.", style = MaterialTheme.typography.bodyMedium, color = tone.onContainer)
            listOf(DeviceKind.Satellite, DeviceKind.Room).forEach { kind ->
                PageButton(kind.label, Modifier.fillMaxWidth(), accentOf(kind)) { start(Adding(kind, PairCode("", typed, room = kind == DeviceKind.Room))) }
            }
            PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = ::close)
        }
        Step.Name -> adding?.let { a ->
            Box(::close) { tone ->
                BoxHead(a.kind, "New ${a.kind.label.lowercase()}", tone.onContainer, if (a.kind == DeviceKind.Entrance) "Which room is it in?" else "Step 1 of 2: name and room")
                if (a.kind != DeviceKind.Entrance) WashField(name, { name = it.take(40) }, "Name", tone, placeholder = vm.house.area(area)?.name ?: a.kind.label)
                RoomPicker(vm, area, tone) { area = it }
                if (a.kind == DeviceKind.Entrance) {
                    PageButton("Set it up", Modifier.fillMaxWidth(), accentOf(a.kind)) { vm.pairEntrance(a.entrance.orEmpty(), a.code.code, area) }
                } else {
                    PageButton("Next", Modifier.fillMaxWidth(), accentOf(a.kind), enabled = area != null) { step = Step.Yours }
                }
                PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = ::close)
            }
        }
        Step.Yours -> adding?.let { a ->
            if (a.kind == DeviceKind.Satellite) SatelliteYours(vm, a.code, name, area, ::close) else RoomYours(vm, a.code, name, area.orEmpty(), ::close)
        }
    }
}

@Composable
private fun Box(onDismiss: () -> Unit, dismissible: Boolean = true, body: @Composable (ToneColors) -> Unit) {
    AppDialog(onDismiss, dismissible = dismissible) { tone -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { body(tone) } }
}

/** The six characters under the QR code, one to a box. It is one field underneath, so backspace and paste work as anywhere else. */
@Composable
private fun CodeBox(vm: SatelliteModel, code: String, onCode: (String) -> Unit, onCancel: () -> Unit, onNext: (DeviceKind?, String?) -> Unit) {
    var looking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val complete = PanelsData.isCode(code)
    Box(onCancel) { tone ->
        Text("Enter the code", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text("The six characters under the QR code on its screen", style = MaterialTheme.typography.bodyMedium, color = tone.onContainer.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        BasicTextField(
            value = TextFieldValue(code, TextRange(code.length)),
            onValueChange = { onCode(PanelsData.cleanCode(it.text)) },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
            singleLine = true,
            decorationBox = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    repeat(6) { i ->
                        val here = i == code.length.coerceAtMost(5)
                        androidx.compose.foundation.layout.Box(
                            Modifier.weight(1f).widthIn(max = 44.dp).height(56.dp).clip(RoundedCornerShape(14.dp)).background(tone.onContainer.copy(alpha = 0.10f))
                                .border(2.dp, if (here) appAccent().solid else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text(code.getOrNull(i)?.toString().orEmpty(), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = tone.onContainer) }
                    }
                }
            },
        )
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        val badge = when (code.firstOrNull()) { 'S' -> DeviceKind.Satellite; 'P' -> DeviceKind.Room; else -> null }
        Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                DeviceDot(badge, 32.dp)
                Text(if (badge == DeviceKind.Room) "Panel" else badge.label, style = MaterialTheme.typography.titleMedium, color = accentOf(badge).ink)
            } else if (code.firstOrNull()?.isLetter() == true) {
                Text("Codes start with S or P", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        PageButton(if (looking) "Looking…" else "Next", Modifier.fillMaxWidth(), appAccent(), enabled = complete && !looking) {
            if (code.startsWith('S')) onNext(DeviceKind.Satellite, null) else {
                looking = true
                scope.launch {
                    // The house knows which panel is showing the code, if it is on the network already.
                    val found = vm.api.ask("church_drive/pair/identify", JSONObject().put("code", code)) as? JSONObject
                    looking = false
                    when (found?.optString("kind")) {
                        "entrance" -> onNext(DeviceKind.Entrance, found.optString("panel"))
                        "room" -> onNext(DeviceKind.Room, null)
                        // A new room panel may not be on the Wi-Fi yet, so a "P" code is one even when the house hasn't seen it.
                        else -> onNext(if (code.startsWith('P')) DeviceKind.Room else null, null)
                    }
                }
            }
        }
        PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = onCancel)
    }
}

@Composable
private fun Wifi(vm: SatelliteModel, note: String, tone: ToneColors, ssid: String, onSsid: (String) -> Unit, password: String, onPassword: (String) -> Unit) {
    Text(note, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.7f))
    WashField(ssid, onSsid, "Home Wi-Fi name", tone)
    WashField(password, onPassword, "Wi-Fi password", tone, visualTransformation = PasswordVisualTransformation())
}

@Composable
private fun SatelliteYours(vm: SatelliteModel, code: PairCode, name: String, area: String?, onCancel: () -> Unit) {
    var design by remember { mutableStateOf<SatDesign?>(null) }
    var assistants by remember { mutableStateOf<List<String>>(emptyList()) }
    var assistant by remember { mutableStateOf<String?>(null) }
    var ssid by remember { mutableStateOf(vm.wifiName) }
    var password by remember { mutableStateOf("") }
    var key by remember { mutableStateOf(vm.apiKey) }
    LaunchedEffect(Unit) {
        val list = (vm.api.ask("assist_pipeline/pipeline/list", JSONObject()) as? JSONObject)?.optJSONArray("pipelines") ?: JSONArray()
        assistants = (0 until list.length()).mapNotNull { list.optJSONObject(it)?.optString("name") }
    }
    Box(onCancel) { tone ->
        BoxHead(DeviceKind.Satellite, "Make it yours", tone.onContainer, "Step 2 of 2")
        AppDropdown(design?.label ?: "Its usual design", SatDesign.entries.map { it.label }, { design = SatDesign.from(it) }, tone, label = "Screen design")
        if (assistants.size > 1) AppDropdown(assistant ?: "The usual one", assistants, { assistant = it }, tone, label = "Which assistant it talks to")
        Wifi(vm, "Wi-Fi, for the new satellite. The password is not kept.", tone, ssid, { ssid = it }, password, { password = it })
        if (code.key == null) {
            WashField(key, { key = it }, "Satellite API key", tone, visualTransformation = PasswordVisualTransformation())
            Text("The key is kept on this phone.", style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.7f))
        }
        PageButton("Set it up", Modifier.fillMaxWidth(), satelliteAccent(), enabled = ssid.isNotBlank() && (code.key != null || key.isNotBlank())) {
            vm.pair(code, ssid, password, key, SatelliteModel.SatelliteSetup(name, area, design, assistant))
        }
        PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = onCancel)
    }
}

@Composable
private fun RoomYours(vm: SatelliteModel, code: PairCode, name: String, area: String, onCancel: () -> Unit) {
    val colours = vm.house.panels.colours.map { it.name }
    var colour by remember { mutableStateOf("") }
    var lightsOnly by remember { mutableStateOf(false) }
    var ssid by remember { mutableStateOf(vm.wifiName) }
    var password by remember { mutableStateOf("") }
    val shows = listOf("Lights and airer (suggested)", "Lights only")
    Box(onCancel) { tone ->
        BoxHead(DeviceKind.Room, "Make it yours", tone.onContainer, "Step 2 of 2")
        AppDropdown(colour.ifEmpty { "Choose a colour" }, colours, { colour = it }, tone, label = "Room colour")
        AppDropdown(shows[if (lightsOnly) 1 else 0], shows, { lightsOnly = it == shows[1] }, tone, label = "What it shows")
        Wifi(vm, "Wi-Fi, only for a new panel. Leave the password empty if it is already connected.", tone, ssid, { ssid = it }, password, { password = it })
        PageButton("Set it up", Modifier.fillMaxWidth(), panelAccent()) { vm.pairRoomPanel(code.device, code.code, name, area, colour, lightsOnly, ssid, password) }
        PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = onCancel)
    }
}

@Composable
private fun ProgressBox(step: SatelliteModel.PairStep, kind: DeviceKind, onBack: () -> Unit, onDone: () -> Unit) {
    Box(if (step is SatelliteModel.PairStep.Working) ({}) else onDone, dismissible = step !is SatelliteModel.PairStep.Working) { tone ->
        when (step) {
            is SatelliteModel.PairStep.Working -> {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = accentOf(kind).ink) }
                Text(step.message, style = MaterialTheme.typography.titleMedium, color = tone.onContainer, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Keep the phone next to it with its code showing. This may take a few minutes.", style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.7f), textAlign = TextAlign.Center)
            }
            is SatelliteModel.PairStep.Done -> {
                BoxHead(kind, "${step.what} added", tone.onContainer, step.note)
                PageButton("Done", Modifier.fillMaxWidth(), accentOf(kind), onClick = onDone)
            }
            is SatelliteModel.PairStep.Failed -> {
                BoxHead(kind, "That didn't work", tone.onContainer, step.message)
                PageButton("Try again", Modifier.fillMaxWidth(), accentOf(kind), onClick = onBack)
                PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = onDone)
            }
            SatelliteModel.PairStep.Idle -> Unit
        }
    }
}
