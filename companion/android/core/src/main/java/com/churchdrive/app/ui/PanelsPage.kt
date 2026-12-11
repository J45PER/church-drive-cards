package com.churchdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The wall panels (the entrance panel): add one, confirm the 6 digits it shows, reset it or remove it. Administrators only (Home Assistant
 * refuses everything here for anyone else, and the Satellites app only offers it to an administrator). The list refreshes every few seconds.
 * A panel shows a QR code like any other Clive device; `onScan` opens the scanner and `scanned` is what it read (panel id and the 6 digits):
 * the panel is added if it isn't there yet and then paired with that code.
 */
@Composable
fun PanelsPage(api: HaApi, scanned: Pair<String, String>? = null, onScanned: () -> Unit = {}, onScan: (() -> Unit)? = null) {
    var panels by remember { mutableStateOf<List<PanelInfo>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refresh) {
        while (true) {
            val parsed = PanelsData.parse(api.ask("church_drive/panel/list", JSONObject()))
            failed = parsed == null
            if (parsed != null) panels = parsed
            delay(5000)
        }
    }

    LaunchedEffect(scanned) {
        val (panel, code) = scanned ?: return@LaunchedEffect
        if (panels.orEmpty().none { it.id == panel }) api.ask("church_drive/panel/add", JSONObject().put("panel", panel).put("name", PanelsData.nameFor(panel)))
        val result = api.ask("church_drive/panel/pair", JSONObject().put("panel", panel).put("code", code))
        message = if (result != null) "Paired." else PanelsData.errorText(api.lastErrorCode)
        onScanned()
        refresh++
    }

    /** Runs one command, then says how it went and reads the list again. */
    fun run(type: String, params: JSONObject, ok: String) {
        scope.launch {
            val result = api.ask(type, params)
            message = if (result != null) ok else PanelsData.errorText(api.lastErrorCode)
            refresh++
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (failed && panels == null) {
            PanelCard { Text("The house can't list panels yet. It needs the 0.222.0 update first.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
        }
        if (panels?.isEmpty() == true) {
            PanelCard { Text("No panels yet. Scan its QR code above, or add it below.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
        }
        if (onScan != null) PanelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Scan a panel's QR code", style = MaterialTheme.typography.titleMedium)
                Text("A new panel shows a QR code, like a satellite does. Scan it to add and pair the panel in one go.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onScan) { Text("Scan") }
            }
        }
        panels.orEmpty().forEach { p -> PanelCardFor(p, ::run) }
        PanelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Add a panel", style = MaterialTheme.typography.titleMedium)
                WashField(name, { name = it.take(40) }, "Name, e.g. Entrance panel", toneColors(Tone.Grey))
                val id = PanelsData.idFor(name)
                Button(enabled = id != null, onClick = { run("church_drive/panel/add", JSONObject().put("panel", id).put("name", name.trim()), "Added. Now type the code the panel shows."); name = "" }) { Text("Add") }
            }
        }
        message?.let { Text(it, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun PanelCardFor(p: PanelInfo, run: (String, JSONObject, String) -> Unit) {
    var code by remember(p.id) { mutableStateOf("") }
    var sure by remember(p.id) { mutableStateOf(false) }
    val id = JSONObject().put("panel", p.id)
    PanelCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium)
            Text(PanelsData.statusLine(p), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!p.paired) {
                WashField(
                    code, { code = it.filter { c -> c in '0'..'9' }.take(6) }, "Code on the panel", toneColors(Tone.Grey),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                Button(enabled = PanelsData.isCode(code), onClick = { run("church_drive/panel/pair", JSONObject().put("panel", p.id).put("code", code), "Paired."); code = "" }) { Text("Pair") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.paired) OutlinedButton(onClick = { run("church_drive/panel/reset", id, "Reset. The panel shows a new code.") }) { Text("Reset") }
                OutlinedButton(onClick = { if (sure) run("church_drive/panel/remove", id, "Removed.") else sure = true }) { Text(if (sure) "Tap again to remove" else "Remove") }
            }
        }
    }
}
