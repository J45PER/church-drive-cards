package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import org.json.JSONArray
import org.json.JSONObject

// The Admin app's TV setup (decided 2026-12-27, mock-up "Admin: TV setup"): each TV is one management row (no power, volume or remote: that is the Media page),
// and a row opens a sheet to name and icon each input, say what is on it, pick the four quick apps and see which devices are joined.

/** The icons an input can wear. */
private val INPUT_ICONS = listOf(
    "cd:hdmi", "cd:google-tv", "si:xbox", "cd:television-play", "cd:television", "cd:cast", "cd:fire-stick", "cd:remote",
    "cd:speaker", "cd:smart-speaker", "cd:laptop", "cd:video", "cd:music-note", "cd:phone",
)

/** A TV's inputs by the TV's own names, as the Media card lists them (what the TV offers, minus apps). */
fun tvInputKeys(tv: EntityState): List<String> =
    splitSources(tv.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()).first

/** The Admin app's TV list: one management row for each TV. */
@Composable
fun TvManageRows(tvs: List<TvUnit>, entities: Map<String, EntityState>, registry: Registry) {
    val tone = toneColors(Tone.Tv)
    var editing by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tvs.forEach { unit ->
            val lit = unit.tv.state !in setOf("off", "unavailable", "unknown")
            val palette = if (lit) tone else toneColors(Tone.Grey)
            val ink = palette.onContainer
            EntityCard(palette.container, ink) {
                Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Set up ${unit.tv.friendlyName}") { editing = unit.tv.entityId }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToneIconName(if (lit) "cd:television-play" else "cd:television", CdVectors.Info, tone, 44)
                    Column(Modifier.weight(1f)) {
                        Text(unit.tv.friendlyName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        val inputs = tvSourceTiles(unit.tv, tvInputKeys(unit.tv), unit.setup).size
                        Text(
                            listOfNotNull(unit.streamer?.friendlyName ?: "No streamer", "$inputs inputs").joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f), maxLines = 1,
                        )
                    }
                    if (lit) Box(Modifier.clip(CircleShape).background(tone.accent.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 5.dp)) { Text("On", style = MaterialTheme.typography.labelMedium, color = tone.accent) }
                    CdIcon("cd:chevron", ink.copy(alpha = 0.7f), 20.dp, Modifier.rotate(-90f))
                }
            }
        }
    }
    editing?.let { id -> tvs.firstOrNull { it.tv.entityId == id }?.let { TvSetupSheet(it, entities, registry) { editing = null } } }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TvSetupSheet(unit: TvUnit, entities: Map<String, EntityState>, registry: Registry, onClose: () -> Unit) {
    val tone = toneColors(Tone.Tv)
    val ink = tone.onContainer
    val api = LocalHaApi.current
    val keys = remember(unit.tv.entityId) { tvInputKeys(unit.tv) }
    val saved = unit.setup ?: TvSetup()
    // What is being edited: every input starts as the TV and the house have it now, so saving never loses a name that came from the TV.
    val inputs = remember { mutableStateMapOf<String, TvInputSetup>().also { m -> keys.forEach { k -> m[k] = saved.inputs[k] ?: TvInputSetup(name = inputLabel(unit.tv, k), hidden = k.trim().equals("AV", ignoreCase = true)) } } }
    val apps = remember { mutableStateListOf<String>().also { l -> l.addAll(tvApps(unit.tv, TvMode.Streamer, saved).map { tvAppKey(it) }.filter { it.isNotBlank() }.take(4)) } }
    var streamer by remember { mutableStateOf(saved.streamer) }
    var pickIcon by remember { mutableStateOf<String?>(null) }
    var pickDevice by remember { mutableStateOf<String?>(null) }
    var pickApp by remember { mutableStateOf<Int?>(null) }
    var pickStreamer by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    BarSheet(onDismissRequest = onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToneIconName("cd:television-play", CdVectors.Info, tone, 44)
                Text("${unit.tv.friendlyName} setup", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }

            SetupLabel("Devices")
            DeviceLine("TV", unit.tv.friendlyName, "cd:television-play", ink, null)
            DeviceLine(
                "Streamer",
                when (streamer) { NO_STREAMER -> "None"; "" -> unit.streamer?.friendlyName?.let { "$it, joined by its name" } ?: "None found"; else -> entities[streamer]?.friendlyName ?: streamer },
                "cd:google-tv", ink, "Change",
            ) { pickStreamer = true }

            SetupLabel("Inputs")
            keys.forEach { key ->
                val one = inputs[key] ?: TvInputSetup()
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = if (one.hidden) 0.05f else 0.10f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(Ui.TileHeight).clip(RoundedCornerShape(14.dp)).background(tone.accent.copy(alpha = 0.18f)).clickable(onClickLabel = "Change the icon for $key") { pickIcon = key }, contentAlignment = Alignment.Center) {
                            HaIcon(one.icon.ifBlank { tvSourceIcon(one.name.ifBlank { key }) }, CdVectors.Info, tone.accent, 26.dp)
                        }
                        Box(Modifier.weight(1f)) { WashField(one.name, { inputs[key] = one.copy(name = it) }, "", tone, placeholder = key) }
                        AppSwitch(!one.hidden, { inputs[key] = one.copy(hidden = !it) }, tone = tone)
                    }
                    PickerBox(one.device.ifBlank { NO_DEVICE }.takeIf { !it.equals(NO_DEVICE, ignoreCase = true) }, "What is on this input?", ink, tone.accent) { pickDevice = key }
                    Text("$key · ${if (one.hidden) "hidden" else "shown"}", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
                }
            }
            if (keys.isEmpty()) Text("This TV lists no inputs.", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.7f))

            SetupLabel("Quick apps")
            val grid = (0 until 4).map { i -> apps.getOrNull(i)?.let { tvAppDef(it) } }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                grid.forEachIndexed { i, def ->
                    Box(Modifier.weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent).clickable(onClickLabel = "Change app ${i + 1}") { pickApp = i }, contentAlignment = Alignment.Center) {
                        if (def != null) HaIcon(def.icon, CdVectors.Info, tone.onAccent, 34.dp) else HaIcon("cd:plus", CdVectors.Info, tone.onAccent, 34.dp)
                    }
                }
            }

            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            TileRow(
                listOf(
                    TileItem("mdi:close", "Cancel", false) { onClose() },
                    TileItem("mdi:check", if (saving) "Saving…" else "Save", true) {
                        if (saving || api == null) return@TileItem
                        saving = true; problem = null
                        val patch = JSONObject().put("streamer", streamer)
                            .put("inputs", JSONObject().also { o -> inputs.forEach { (k, v) -> o.put(k, v.toJson()) } })
                            .put("apps", JSONArray(apps.toList()))
                        TvSetups.save(api, unit.tv.entityId, patch) { ok -> saving = false; if (ok) onClose() else problem = "Couldn't save. Try again." }
                    },
                ),
                tone, ink,
            )
            Box(Modifier.padding(bottom = 8.dp))
        }
    }

    pickIcon?.let { key ->
        val one = inputs[key] ?: TvInputSetup()
        AppDialog(onDismiss = { pickIcon = null }) { t ->
            Text("Choose an icon", style = MaterialTheme.typography.titleLarge, color = t.onContainer)
            PickGrid(INPUT_ICONS.map { PickCell(it, "", one.icon == it) }, t) { inputs[key] = one.copy(icon = it); pickIcon = null }
        }
    }
    pickDevice?.let { key ->
        val one = inputs[key] ?: TvInputSetup()
        DevicePicker(key, one.device, onDismiss = { pickDevice = null }) { device ->
            // Choosing a device gives the input its icon, and its name when the person has not named it.
            inputs[key] = if (device == null) one.copy(device = "") else one.copy(device = device.name, icon = device.icon, name = inputNameForDevice(one.name, key, device))
            pickDevice = null
        }
    }
    pickApp?.let { slot ->
        AppDialog(onDismiss = { pickApp = null }) { t ->
            Text("Choose an app", style = MaterialTheme.typography.titleLarge, color = t.onContainer)
            PickGrid(TV_APP_CATALOGUE.map { PickCell(it.key, it.name, apps.getOrNull(slot) == it.key, it.icon) }, t) { key ->
                if (slot < apps.size) apps[slot] = key else apps.add(key)
                pickApp = null
            }
        }
    }
    if (pickStreamer) {
        val options = buildList {
            add("" to "Join by name")
            add(NO_STREAMER to "None")
            tvPlayers(entities.values.filter { it.entityId.startsWith("media_player.") }, registry).filter { registry.platformOf(it.entityId) == "androidtv_remote" }.forEach { add(it.entityId to it.friendlyName) }
        }
        PickDialog("Streamer", options, options.firstOrNull { it.first == streamer }, { it.second }, { pickStreamer = false }) { streamer = it.first; pickStreamer = false }
    }
}

@Composable
private fun SetupLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
}

@Composable
private fun DeviceLine(title: String, line: String, icon: String, ink: Color, action: String?, onAction: () -> Unit = {}) {
    val tone = toneColors(Tone.Tv)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ToneIconName(icon, CdVectors.Info, tone, 36)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(line, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
        }
        if (action != null) Box(Modifier.clip(RoundedCornerShape(14.dp)).background(ink.copy(alpha = 0.10f)).clickable(onClickLabel = action, onClick = onAction).padding(horizontal = 14.dp, vertical = 10.dp)) { Text(action, style = MaterialTheme.typography.labelLarge) }
    }
}

/** A box showing a choice (or a quiet prompt) with a chevron: a tap opens the list. */
@Composable
private fun PickerBox(value: String?, prompt: String, ink: Color, accent: Color, onClick: () -> Unit) {
    val device = value?.let { tvDevice(it) }
    Row(Modifier.fillMaxWidth().heightIn(min = Ui.TileHeight).clip(RoundedCornerShape(14.dp)).background(ink.copy(alpha = 0.10f)).clickable(onClickLabel = prompt, onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (device != null) HaIcon(device.icon, CdVectors.Info, ink, 24.dp)
        Text(value ?: prompt, style = MaterialTheme.typography.bodyLarge, color = if (value != null) ink else ink.copy(alpha = 0.6f), modifier = Modifier.weight(1f), maxLines = 1)
        CdIcon("cd:chevron", ink.copy(alpha = 0.7f), 18.dp)
    }
}

private class PickCell(val key: String, val label: String, val selected: Boolean, val icon: String = key)

/** A grid of icon cells (four to a row), the chosen one in the strong colour. */
@Composable
private fun PickGrid(cells: List<PickCell>, tone: ToneColors, onPick: (String) -> Unit) {
    Column(Modifier.padding(top = 12.dp).verticalScroll(rememberScrollState()).heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    val fg = if (c.selected) tone.onAccent else tone.onContainer
                    Column(
                        Modifier.weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(18.dp)).background(if (c.selected) tone.accent else tone.onContainer.copy(alpha = 0.10f)).clickable(onClickLabel = c.label.ifBlank { c.key }) { onPick(c.key) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        HaIcon(c.icon, CdVectors.Info, fg, 30.dp)
                        if (c.label.isNotBlank()) CentredText(c.label, fg, Ui.TileTextStacked, Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp))
                    }
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** What is on an input: a search box and the long list of devices, in groups; typing narrows it. [null] means nothing is connected. */
@Composable
private fun DevicePicker(key: String, current: String, onDismiss: () -> Unit, onPick: (TvDevice?) -> Unit) {
    AppDialog(onDismiss = onDismiss) { t ->
        var query by remember { mutableStateOf("") }
        Text("What is on $key?", style = MaterialTheme.typography.titleLarge, color = t.onContainer)
        TitledField(query, { query = it }, "Search", t, Modifier.padding(top = 8.dp), placeholder = "Type to search")
        Column(Modifier.padding(top = 12.dp).verticalScroll(rememberScrollState()).heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (query.isBlank()) DeviceRow("Nothing connected", "mdi:minus", current.isBlank(), t) { onPick(null) }
            var group = ""
            tvDevicesMatching(query).forEach { d ->
                if (d.group != group) { group = d.group; Text(group.uppercase(), style = MaterialTheme.typography.labelSmall, color = t.onContainer.copy(alpha = 0.7f), modifier = Modifier.padding(start = 4.dp, top = 6.dp)) }
                DeviceRow(d.name, d.icon, d.name.equals(current, ignoreCase = true), t) { onPick(d) }
            }
            if (query.isNotBlank() && tvDevicesMatching(query).isEmpty()) Text("Nothing matches. Choose Other device.", style = MaterialTheme.typography.bodyMedium, color = t.onContainer.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun DeviceRow(name: String, icon: String, selected: Boolean, t: ToneColors, onClick: () -> Unit) {
    val fg = if (selected) t.onAccent else t.onContainer
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) t.accent else t.onContainer.copy(alpha = 0.10f)).clickable(onClickLabel = name, onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HaIcon(icon, CdVectors.Info, fg, 26.dp)
        Text(name, style = MaterialTheme.typography.bodyLarge, color = fg)
    }
}
