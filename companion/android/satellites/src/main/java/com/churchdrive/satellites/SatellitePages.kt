package com.churchdrive.satellites

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.AppDialog
import com.churchdrive.app.ui.AssistPalette
import com.churchdrive.app.ui.AssistantRound
import com.churchdrive.app.ui.AppDropdown
import com.churchdrive.app.ui.CdVectors
import com.churchdrive.app.ui.HaIcon
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneCard
import com.churchdrive.app.ui.ToneColors
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.toneColors
import org.json.JSONObject

// The three pages: Satellites (aqua), Panels (indigo) and Status (brass, the app's own colour). Devices are grouped by floor as the
// Lighting page has them, each on a card of its own.

val SatelliteAqua = Color(0xFF4DD0E1)
val PanelIndigo = Color(0xFF5C6BC0)
val AppBrass = Color(0xFFC9A96A)

/** A colour with what goes on it, and the shade of it that reads as text and line icons on the page. */
data class Accent(val solid: Color, val onSolid: Color, val ink: Color)

@Composable
fun satelliteAccent() = if (isSystemInDarkTheme()) Accent(SatelliteAqua, Color(0xFF06272C), SatelliteAqua) else Accent(Color(0xFF00838F), Color.White, Color(0xFF006A75))

@Composable
fun panelAccent() = Accent(PanelIndigo, Color.White, if (isSystemInDarkTheme()) PanelIndigo else Color(0xFF3F4EA8))

@Composable
fun appAccent() = if (isSystemInDarkTheme()) Accent(AppBrass, Color(0xFF231A07), AppBrass) else Accent(Color(0xFF80652E), Color.White, Color(0xFF6B5325))

@Composable
fun accentOf(kind: DeviceKind) = if (kind == DeviceKind.Satellite) satelliteAccent() else panelAccent()

private val Good = Tone.Green
private val Bad = Tone.Red

/** The device's icon in a filled circle of its colour. */
@Composable
fun DeviceDot(kind: DeviceKind, size: Dp = 48.dp) {
    val accent = accentOf(kind)
    Box(Modifier.size(size).clip(CircleShape).background(accent.solid), contentAlignment = Alignment.Center) {
        val icon = kind.icon
        if (icon == null) Icon(painterResource(R.drawable.sat_device), null, tint = accent.onSolid, modifier = Modifier.size(size * 0.54f))
        else HaIcon(icon, CdVectors.Info, accent.onSolid, size * 0.54f)
    }
}

@Composable
private fun Pill(text: String, colour: Color) {
    Text(
        text, color = colour, style = MaterialTheme.typography.labelMedium, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(colour.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** A full-width button: filled with [fill] when given, otherwise a wash of the text colour. */
@Composable
fun PageButton(text: String, modifier: Modifier = Modifier, fill: Accent? = null, ink: Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).clip(com.churchdrive.app.ui.ToneTileShape).background(fill?.solid?.copy(alpha = if (enabled) 1f else 0.4f) ?: ink.copy(alpha = 0.10f))
            .clickable(enabled = enabled, onClickLabel = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fill?.onSolid ?: ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

/** A floor's or section's heading: its icon in a filled circle, its name and a pill. Not a card. */
@Composable
private fun Heading(title: String, icon: String?, accent: Accent, pill: String?) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(accent.solid), contentAlignment = Alignment.Center) { HaIcon(icon ?: "cd:home", CdVectors.Info, accent.onSolid, 20.dp) }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1)
        if (pill != null) Pill(pill, accent.ink)
    }
}

@Composable
private fun Empty(title: String, text: String) {
    ToneCard(null) { ink, soft ->
        Text(title, style = MaterialTheme.typography.titleMedium, color = ink)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = soft)
    }
}

/** A satellites or panels page: a heading for each floor with its devices' cards under it. */
@Composable
fun DevicesPage(vm: SatelliteModel, devices: List<Device>, accent: Accent, emptyTitle: String, onCustomise: (Device) -> Unit, onSettings: (Device) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (devices.isEmpty()) Empty(if (vm.connected) emptyTitle else "Connecting to the house…", "Add one with the + button: scan the QR code on its screen.")
        Devices.byFloor(devices, vm.house).forEach { floor ->
            Heading(floor.title, floor.icon, accent, "${floor.devices.count { it.online }} of ${floor.devices.size} online")
            floor.devices.forEach { d -> DeviceCard(vm, d, onCustomise, onSettings) }
        }
    }
}

@Composable
private fun DeviceCard(vm: SatelliteModel, d: Device, onCustomise: (Device) -> Unit, onSettings: (Device) -> Unit) {
    ToneCard(null) { ink, soft ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DeviceDot(d.kind)
            Column(Modifier.weight(1f)) {
                Text(d.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                Text(d.kind.label, style = MaterialTheme.typography.bodySmall, color = soft)
            }
            val tone = toneColors(if (!d.paired) Tone.Amber else if (d.online) Good else Bad)
            Pill(if (!d.paired) "Not paired" else if (d.online) "Online" else "Offline", tone.accent)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val area = vm.house.area(d.area)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Room", style = MaterialTheme.typography.bodyMedium, color = soft, modifier = Modifier.weight(1f))
                if (area?.icon != null) HaIcon(area.icon, CdVectors.Info, ink, 18.dp)
                Text(area?.name ?: "No room", style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (d.kind == DeviceKind.Satellite) "Screen" else "Shows", style = MaterialTheme.typography.bodyMedium, color = soft)
                Text(d.shows, style = MaterialTheme.typography.bodyMedium, color = ink, textAlign = TextAlign.End, maxLines = 2, modifier = Modifier.weight(1f))
            }
        }
        if (d.kind != DeviceKind.Satellite) SoftwareRow(vm, d, ink, soft)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PageButton("Customise", Modifier.weight(1f), ink = ink) { onCustomise(d) }
            PageButton("Settings", Modifier.weight(1f), ink = ink) { onSettings(d) }
        }
    }
}

/** A panel's software: its version, and newer software applied from here once confirmed. */
@Composable
private fun SoftwareRow(vm: SatelliteModel, d: Device, ink: Color, soft: Color) {
    val update = d.update ?: return
    var confirm by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Software", style = MaterialTheme.typography.bodyMedium, color = soft)
            val text = when {
                update.installing -> "Installing…"
                update.available -> update.latest?.let { "Version $it is ready" } ?: "An update is ready"
                else -> "Up to date"
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = ink)
        }
        if (update.available && !update.installing && vm.isAdmin) PageButton("Update", Modifier.size(width = 96.dp, height = 36.dp), accentOf(d.kind)) { confirm = true }
    }
    if (confirm) DeviceBox({ confirm = false }) { tone ->
        BoxHead(d.kind, "Update ${d.name}?", tone.onContainer, "It restarts when done. Keep its power on.")
        PageButton("Update now", Modifier.fillMaxWidth(), accentOf(d.kind)) {
            confirm = false
            vm.entityCommand("update", "install", update.entity)
            vm.loadHouse()
        }
        PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer) { confirm = false }
    }
}

/** Software, connections and room readings for every device. */
@Composable
fun StatusPage(vm: SatelliteModel, devices: List<Device>) {
    val accent = appAccent()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (devices.isEmpty()) { Empty(if (vm.connected) "Nothing to show yet" else "Connecting to the house…", "A device's software, connection and room temperature show here."); return@Column }
        val updates = devices.count { it.update?.available == true }
        Heading("Software", "cd:update", accent, if (updates == 0) "Up to date" else "$updates update${if (updates == 1) "" else "s"} ready")
        ToneCard(null) { ink, soft ->
            devices.forEach { d ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1)
                        Text(d.version?.let { "Version $it" } ?: "Data not available", style = MaterialTheme.typography.bodySmall, color = soft)
                    }
                    val u = d.update
                    when {
                        u?.installing == true -> Pill("Installing…", accent.ink)
                        u?.available == true && vm.isAdmin -> PageButton("Update", Modifier.size(width = 96.dp, height = 36.dp), accent) { vm.entityCommand("update", "install", u.entity); vm.loadHouse() }
                        u?.available == true -> Pill("Update ready", accent.ink)
                        u != null -> Pill("Up to date", toneColors(Good).accent)
                    }
                }
            }
        }
        Heading("Connection", "cd:device-health", accent, "${devices.count { it.online }} of ${devices.size} online")
        devices.forEach { d ->
            ToneCard(null) { ink, soft ->
                val word = d.signal?.let(::signalWords)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    DeviceDot(d.kind, 32.dp)
                    Text(d.name, style = MaterialTheme.typography.titleMedium, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
                    val tone = if (!d.online) Bad else if (word == "Weak") Tone.Amber else Good
                    Pill(if (!d.online) "Offline" else word ?: "Online", toneColors(tone).accent)
                }
                if (d.online) {
                    Fact("Wi-Fi", d.signal?.let { "$word ($it dBm)" }, ink, soft)
                    Fact("Address", d.ip, ink, soft)
                    Fact("Running for", d.uptime?.let(::formatUptime), ink, soft)
                } else {
                    val since = vm.satellites.firstOrNull { d.kind == DeviceKind.Satellite && it.slug == d.id }?.warning()
                    Text(since ?: "Home Assistant can't reach it.", style = MaterialTheme.typography.bodyMedium, color = soft)
                }
            }
        }
        Heading("Room readings", "cd:thermometer", accent, null)
        ToneCard(null) { ink, soft ->
            devices.forEach { d -> Fact(d.name, d.temperature?.toFloatOrNull()?.takeIf { d.online }?.let { "%.1f°".format(it) }, ink, soft) }
        }
    }
}

@Composable
private fun Fact(label: String, value: String?, ink: Color, soft: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = soft, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value ?: "Data not available", style = MaterialTheme.typography.bodyMedium, color = ink)
    }
}

/** The round add button: the same drifting cloud as the other apps' floating buttons, in the satellite, panel and app colours. */
@Composable
fun AddButton(onClick: () -> Unit) {
    AssistantRound("Add a device", onClick, AssistPalette(SatelliteAqua, PanelIndigo, Color(0xFFB8975A))) {
        HaIcon("cd:plus", CdVectors.Info, Color.White, 28.dp)
    }
}

// ---------------------------------------------------------------------------------------------------- Customise and Settings

/** The head of a box about one device. */
@Composable
fun BoxHead(kind: DeviceKind, title: String, ink: Color, note: String? = null) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DeviceDot(kind)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = ink, textAlign = TextAlign.Center)
        if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.7f), textAlign = TextAlign.Center)
    }
}

@Composable
private fun DeviceBox(onDismiss: () -> Unit, body: @Composable (ToneColors) -> Unit) {
    AppDialog(onDismiss) { tone -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { body(tone) } }
}

/** A room to choose, "No room" included. */
@Composable
fun RoomPicker(vm: SatelliteModel, area: String?, tone: ToneColors, onPick: (String?) -> Unit) {
    val house = vm.house
    // An empty list is read again for as long as the box is open, and says why rather than opening onto nothing.
    LaunchedEffect(house.areas.isEmpty()) {
        while (vm.house.areas.isEmpty()) { vm.loadRooms(); kotlinx.coroutines.delay(3_000) }
    }
    if (house.areas.isEmpty()) {
        Text(
            vm.roomsError?.let { "Couldn't read the rooms ($it). Trying again…" } ?: "Reading the rooms…",
            style = MaterialTheme.typography.bodyMedium, color = tone.onContainer, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    AppDropdown(house.area(area)?.name ?: "Choose a room", house.areas.map { it.name }, { picked -> onPick(house.areas.firstOrNull { it.name == picked }?.id) }, tone, label = "Room")
}

/** Name, room and what it looks like, for a satellite or an entrance panel. A satellite's other settings are a page of their own ([onMore]). */
@Composable
fun CustomiseBox(vm: SatelliteModel, d: Device, onMore: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(d.name) }
    var area by remember { mutableStateOf(d.area) }
    val sat = if (d.kind == DeviceKind.Satellite) vm.satellites.firstOrNull { it.slug == d.id } else null
    var design by remember { mutableStateOf(sat?.design) }
    DeviceBox(onDismiss) { tone ->
        BoxHead(d.kind, "Customise ${d.name}", tone.onContainer)
        // An entrance panel's name is set where it is added.
        if (d.kind != DeviceKind.Entrance) WashField(name, { name = it.take(40) }, "Name", tone)
        RoomPicker(vm, area, tone) { area = it }
        if (sat != null && sat.hasScreen && vm.isAdmin) AppDropdown(design?.label ?: "Choose a design", SatDesign.entries.map { it.label }, { design = SatDesign.from(it) }, tone, label = "Screen design")
        if (d.kind != DeviceKind.Entrance) PageButton("All its settings", Modifier.fillMaxWidth(), ink = tone.onContainer) { onMore() }
        PageButton("Save", Modifier.fillMaxWidth(), accentOf(d.kind), enabled = name.isNotBlank()) {
            when (d.kind) {
                DeviceKind.Satellite -> if (sat != null) vm.saveSatellite(sat, name.takeIf { it.trim() != d.name }, area.takeIf { it != d.area }, design.takeIf { it != sat.design })
                DeviceKind.Room -> {}  // its own card (RoomPanelEditor)
                DeviceKind.Entrance -> if (area != d.area) vm.panelCommand("church_drive/panel/place", JSONObject().put("panel", d.id).put("area_id", area ?: JSONObject.NULL))
            }
            onDismiss()
        }
        PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer, onClick = onDismiss)
    }
}

private val Brightness = listOf(100, 75, 50, 25)
private val NightTimes = listOf("21:00" to "07:00", "22:00" to "07:00", "23:00" to "06:00", "00:00" to "07:00")

/** Version and address, the screen's brightness and night time, restart and remove. */
@Composable
fun SettingsBox(vm: SatelliteModel, d: Device, onDismiss: () -> Unit) {
    val sat = if (d.kind == DeviceKind.Satellite) vm.satellites.firstOrNull { it.slug == d.id } else null
    val panel = if (d.kind == DeviceKind.Room) vm.house.panels.panels.firstOrNull { it.id == d.id } else null
    var confirm by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    // The panel takes a few seconds to look; the list is read again until it has had time to answer.
    LaunchedEffect(checking) {
        if (checking) {
            repeat(5) { kotlinx.coroutines.delay(3_000); vm.loadHouse() }
            checking = false
        }
    }
    var brightness by remember { mutableStateOf(sat?.backlightDay?.toInt() ?: panel?.brightness) }
    var night by remember {
        mutableStateOf(
            if (sat?.nightStart != null && sat.nightEnd != null) "%02d:00".format(sat.nightStart) to "%02d:00".format(sat.nightEnd)
            else panel?.let { it.nightFrom to it.nightTo },
        )
    }
    fun times(t: Pair<String, String>) = "${t.first} to ${t.second}"
    fun panelScreen(screen: JSONObject) = vm.panelCommand("church_drive/room_panels/set", JSONObject().put("panel", d.id).put("settings", JSONObject().put("screen", screen)))
    DeviceBox(onDismiss) { tone ->
        BoxHead(d.kind, "${d.name} settings", tone.onContainer)
        Fact("Version", d.version, tone.onContainer, tone.onContainer.copy(alpha = 0.7f))
        Fact("Address", d.ip, tone.onContainer, tone.onContainer.copy(alpha = 0.7f))
        val software = d.update
        if (software != null) Fact(
            "Software",
            when {
                software.installing -> "Installing…"
                software.available -> software.latest?.let { "Version $it is ready" } ?: "An update is ready"
                checking -> "Checking…"
                else -> "Up to date"
            },
            tone.onContainer, tone.onContainer.copy(alpha = 0.7f),
        )
        if (vm.isAdmin && brightness != null) AppDropdown("$brightness%", Brightness.map { "$it%" }, { picked ->
            val value = picked.removeSuffix("%").toInt()
            brightness = value
            if (sat != null) vm.setNumber(sat, "backlight_day", value.toFloat()) else panelScreen(JSONObject().put("brightness", value))
        }, tone, label = "Screen brightness")
        val now = night
        if (vm.isAdmin && now != null) AppDropdown(times(now), NightTimes.map(::times), { picked ->
            val chosen = NightTimes.first { times(it) == picked }
            night = chosen
            if (sat != null) {
                vm.setNumber(sat, "night_starts_hour", chosen.first.take(2).toInt().toFloat())
                vm.setNumber(sat, "night_ends_hour", chosen.second.take(2).toInt().toFloat())
            } else panelScreen(JSONObject().put("night_from", chosen.first).put("night_to", chosen.second))
        }, tone, label = "Night time")
        if (vm.isAdmin && software != null && !software.installing) {
            if (software.available) PageButton("Update now", Modifier.fillMaxWidth(), accentOf(d.kind)) { confirm = "update" }
            else if (d.check != null) PageButton(if (checking) "Checking…" else "Check for update", Modifier.fillMaxWidth(), ink = tone.onContainer, enabled = !checking) {
                checking = true
                vm.entityCommand("button", "press", d.check)
            }
        }
        if (vm.isAdmin && d.restart != null) PageButton("Restart", Modifier.fillMaxWidth(), ink = tone.onContainer) { confirm = "restart" }
        if (vm.isAdmin && d.kind == DeviceKind.Entrance && d.paired) PageButton("Reset pairing", Modifier.fillMaxWidth(), ink = tone.onContainer) { confirm = "reset" }
        if (vm.isAdmin) PageButton("Remove", Modifier.fillMaxWidth(), ink = toneColors(Bad).accent) { confirm = "remove" }
        PageButton("Done", Modifier.fillMaxWidth(), accentOf(d.kind), onClick = onDismiss)
    }
    confirm?.let { what ->
        DeviceBox({ confirm = null }) { tone ->
            val note = when (what) { "reset" -> "It shows a new pairing code."; "update" -> "It restarts when done. Keep its power on."; else -> null }
            BoxHead(d.kind, "${what.replaceFirstChar { it.uppercase() }} ${d.name}?", tone.onContainer, note)
            PageButton(if (what == "update") "Update now" else what.replaceFirstChar { it.uppercase() }, Modifier.fillMaxWidth(), accentOf(d.kind)) {
                when (what) {
                    "update" -> d.update?.let { vm.entityCommand("update", "install", it.entity); vm.loadHouse() }
                    "restart" -> d.restart?.let { vm.entityCommand("button", "press", it) }
                    "reset" -> vm.panelCommand("church_drive/panel/reset", JSONObject().put("panel", d.id), "Reset. The panel shows a new code.")
                    else -> when (d.kind) {
                        DeviceKind.Satellite -> sat?.let(vm::remove)
                        DeviceKind.Room -> vm.panelCommand("church_drive/room_panels/remove", JSONObject().put("panel", d.id), "${d.name} was removed.")
                        DeviceKind.Entrance -> vm.panelCommand("church_drive/panel/remove", JSONObject().put("panel", d.id), "${d.name} was removed.")
                    }
                }
                confirm = null
                onDismiss()
            }
            PageButton("Cancel", Modifier.fillMaxWidth(), ink = tone.onContainer) { confirm = null }
        }
    }
}
