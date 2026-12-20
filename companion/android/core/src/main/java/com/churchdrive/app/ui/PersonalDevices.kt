package com.churchdrive.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import org.json.JSONObject

// Personal devices (Jamie, 2026-12-20): a laptop or PC that shows up in Home Assistant as a media player (a Cast device) is not a TV or speaker. An
// administrator presses and holds it and chooses "Personal device / computer": the house keeps the choice (`church_drive/people/computer`), Media
// leaves it out everywhere, and Admin > Devices lists it under Personal devices with a plain status row.

/** Tells the house to treat [entityId] as a personal device ([computer] true) or as a TV or speaker again. */
fun setComputer(api: HaApi?, entityId: String, computer: Boolean) {
    api?.request("church_drive/people/computer", JSONObject().put("entity_id", entityId).put("computer", computer)) { }
}

/** The category menu of one device: Media (a TV or speaker) or Personal device / computer; the current one says Now. */
@Composable
fun CategoryMenu(entityId: String, name: String, computer: Boolean, onClose: () -> Unit) {
    val api = LocalHaApi.current
    val tvTone = toneColors(Tone.Media)
    val pcTone = toneColors(Tone.Teal)
    PopupWindow(onDismissRequest = onClose, shape = PopupShape.Card) { close ->
        Card(Modifier.padding(horizontal = 24.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                CategoryOption("cd:television", CdVectors.Info, "Media (TV or speaker)", "Shows in Media and TVs and speakers", !computer, tvTone) {
                    if (computer) setComputer(api, entityId, false); close()
                }
                CategoryOption("cd:laptop", CdVectors.Laptop, "Personal device / computer", "Laptop or PC: out of Media, status only", computer, pcTone) {
                    if (!computer) setComputer(api, entityId, true); close()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryOption(icon: String, fallback: androidx.compose.ui.graphics.vector.ImageVector, title: String, hint: String, now: Boolean, tone: ToneColors, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = onPick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ToneIconName(icon, fallback, tone, 40)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (now) Text("Now", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The status line of a personal device: online, or when it was last seen, then its battery when it reports one. */
fun computerLine(player: EntityState?, battery: Int?, now: Long = System.currentTimeMillis()): String {
    val state = when {
        player == null -> "Not found"
        player.available -> "Online"
        else -> "Offline · last seen ${heardAgo(player.lastChanged, now)}"
    }
    return if (battery != null) "$state · Battery $battery%" else state
}

private fun batteryOf(id: String, entities: Map<String, EntityState>, registry: Registry): Int? =
    registry.siblings(id).mapNotNull { entities[it] }
        .firstOrNull { it.entityId.startsWith("sensor.") && it.str("device_class") == "battery" }
        ?.state?.toDoubleOrNull()?.toInt()

/** Admin > Devices > Personal devices: one plain row for each device an administrator marked as a computer. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersonalDevicesCard(entities: Map<String, EntityState>, registry: Registry) {
    val ids = computerIds(entities).sorted()
    val tone = toneColors(Tone.Teal)
    val admin = LocalIsAdmin.current
    var menu by remember { mutableStateOf<String?>(null) }
    EntityCard(tone.container, tone.onContainer) {
        if (ids.isEmpty()) Text("None yet. Press and hold a device under TVs and speakers to add it here.", style = MaterialTheme.typography.bodyMedium)
        ids.forEach { id ->
            val p = entities[id]
            Row(
                Modifier.fillMaxWidth().combinedClickable(onClick = { if (admin) menu = id }, onLongClick = { if (admin) menu = id }),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ToneIconName("cd:laptop", CdVectors.Laptop, tone, 38)
                Column(Modifier.weight(1f)) {
                    Text(p?.friendlyName ?: id, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    Text(computerLine(p, batteryOf(id, entities, registry)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
    menu?.let { id -> CategoryMenu(id, entities[id]?.friendlyName ?: id, true) { menu = null } }
}
