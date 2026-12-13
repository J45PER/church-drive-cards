package com.churchdrive.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry

private fun HealthLevel.tone(): Tone = when (this) {
    HealthLevel.Ok -> Tone.Green
    HealthLevel.Warn -> Tone.Amber
    HealthLevel.Bad -> Tone.Red
}

private fun DeviceHealthItem.icon(): String = when {
    off -> "cd:power"
    offline -> "mdi:wifi-off"
    batteryLevel == HealthLevel.Bad || batteryLevel == HealthLevel.Warn -> "mdi:battery-alert"
    staleReason != null -> "cd:alert-circle-off"
    filterLevel == HealthLevel.Warn -> "mdi:air-filter"
    else -> "mdi:check-circle-outline"
}

/**
 * Device Health: a full-page overlay listing the devices with a battery, a filter, or that stopped answering, those needing
 * attention first. A device opens its own page. [device] is a device id or an entity id to open straight onto (from a
 * notification or a long press); null opens the list.
 */
@Composable
fun DeviceHealthOverlay(
    device: String?,
    entities: Map<String, EntityState>,
    registry: Registry,
    areaNames: Map<String, String>,
    onClose: () -> Unit,
) {
    val startId = device?.let { deviceIdFor(it, registry) }
    // Opened onto a device: back closes. Opened onto the list (or onto a device that isn't known): back from a device returns to the list.
    var selected by remember(device) { mutableStateOf(startId) }
    BackHandler { if (selected != null && startId == null) selected = null else onClose() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val item = selected?.let { healthOfDevice(it, entities, registry, areaNames) }
        if (item != null) {
            DevicePage(item, onBack = { if (startId == null) selected = null else onClose() }, icon = deviceIcon(item, entities, registry))
        } else {
            HealthList(deviceHealthList(entities, registry, areaNames), onClose, iconFor = { deviceIcon(it, entities, registry) }) { selected = it.deviceId }
        }
    }
}

@Composable
private fun HealthHeader(title: String, subtitle: String?, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(CdVectors.Back, contentDescription = "Back") }
        Column(Modifier.padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun HealthList(items: List<DeviceHealthItem>, onClose: () -> Unit, embedded: Boolean = false, iconFor: (DeviceHealthItem) -> String? = { null }, onOpen: (DeviceHealthItem) -> Unit) {
    Column(
        Modifier.fillMaxSize().let { if (embedded) it else it.safeDrawingPadding() }.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (embedded) Text(deviceHealthSummary(items), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else HealthHeader("Device health", deviceHealthSummary(items), onClose)
        if (items.isEmpty()) Text("No batteries, filters or devices to show yet.", style = MaterialTheme.typography.bodyMedium)
        val (attention, fine) = items.partition { it.needsAttention }
        if (attention.isNotEmpty()) {
            Text("Needs attention", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            attention.forEach { HealthRow(it, iconFor(it)) { onOpen(it) } }
        }
        if (fine.isNotEmpty()) {
            Text("All fine", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            fine.forEach { HealthRow(it, iconFor(it)) { onOpen(it) } }
        }
    }
}

/** A full-width bar showing [percent], in the colour of its level on a faint track of the same colour. */
@Composable
private fun HealthBar(percent: Int, level: HealthLevel, thin: Boolean = false) {
    val tone = toneColors(level.tone())
    Box(Modifier.fillMaxWidth().height(if (thin) 6.dp else 10.dp).clip(RoundedCornerShape(5.dp)).background(tone.accent.copy(alpha = 0.22f))) {
        Box(Modifier.fillMaxWidth(percent.coerceIn(2, 100) / 100f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(tone.accent))
    }
}

/** One reading with its bar: "Battery" and its percent above a coloured bar. */
@Composable
private fun HealthReading(label: String, percent: Int, level: HealthLevel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$percent%", style = MaterialTheme.typography.labelLarge)
        }
        HealthBar(percent, level)
    }
}

/** What to say about a device that isn't simply "fine", or null. */
private fun DeviceHealthItem.problem(): String? = when {
    offline -> "Not responding"
    staleReason != null -> staleReason
    batteryLow && battery == null -> "Battery low"
    else -> null
}

@Composable
private fun HealthRow(item: DeviceHealthItem, icon: String?, onClick: () -> Unit) {
    val tone = toneColors(item.level.tone())
    // One short row: the icon, the name and area, and on the right the percent with a thin bar (the lowest of its battery and filter).
    EntityCard(tone.container, tone.onContainer, Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneIconName(icon ?: item.icon(), CdVectors.Info, tone, 36)
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                listOfNotNull(item.area, item.problem()).joinToString(" · ").takeIf { it.isNotBlank() }
                    ?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
            }
            val readings = listOfNotNull(item.battery?.let { it to (item.batteryLevel ?: HealthLevel.Ok) }, item.filter?.let { it to (item.filterLevel ?: HealthLevel.Ok) })
            readings.minByOrNull { it.first }?.let { (percent, level) ->
                Column(Modifier.width(96.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$percent%", style = MaterialTheme.typography.labelLarge)
                    HealthBar(percent, level, thin = true)
                }
            }
        }
    }
}

/**
 * What an app adds to the foot of a device's page (the phone app: a blind's Schedule row). Nothing by default, so Clive Admin's
 * Device health shows only the device's health.
 */
val LocalDeviceExtras = compositionLocalOf<@Composable (DeviceHealthItem) -> Unit> { {} }

/** A device's page: just what a person needs, its battery and filter with bars, whether it is answering, and when it was last heard. */
@Composable
private fun DevicePage(item: DeviceHealthItem, onBack: () -> Unit, embedded: Boolean = false, icon: String? = null) {
    Column(
        Modifier.fillMaxSize().let { if (embedded) it else it.safeDrawingPadding() }.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HealthHeader(item.name, item.area, onBack)
        val tone = toneColors(item.level.tone())
        EntityCard(tone.container, tone.onContainer) {
            item.battery?.let { HealthReading("Battery", it, item.batteryLevel ?: HealthLevel.Ok) }
            item.filter?.let { HealthReading("Filter", it, item.filterLevel ?: HealthLevel.Ok) }
            if (item.battery == null && item.filter == null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToneIconName(icon ?: item.icon(), CdVectors.Info, tone)
                    Text(item.problem() ?: "No battery or filter to report", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                item.problem()?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            Text("Heard ${heardAgo(item.heard)}", style = MaterialTheme.typography.bodySmall)
        }
        LocalDeviceExtras.current(item)
    }
}

/**
 * Device health as a tab of an app (Clive Admin's bottom bar): the same list, without the header and back arrow (the app's own title bar
 * says what it is). A device opens its own page in place of the list, and back returns to the list. It scrolls itself, so give it room
 * rather than putting it inside a scrolling column.
 */
@Composable
fun DeviceHealthTab(entities: Map<String, EntityState>, registry: Registry, areaNames: Map<String, String>) {
    var selected by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = selected != null) { selected = null }
    val item = selected?.let { healthOfDevice(it, entities, registry, areaNames) }
    if (item != null) DevicePage(item, { selected = null }, embedded = true, icon = deviceIcon(item, entities, registry))
    else HealthList(deviceHealthList(entities, registry, areaNames), {}, embedded = true, iconFor = { deviceIcon(it, entities, registry) }) { selected = it.deviceId }
}
