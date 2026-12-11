package com.churchdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 * The wall panels that are already added (the entrance panel): how each is doing, pair one that isn't paired yet, reset it or remove it.
 * Adding a panel is on the Add tab (scan the QR code it shows, as for a satellite). Administrators only: Home Assistant refuses everything
 * here for anyone else, and the Satellites app only offers the tab to an administrator. The list refreshes every few seconds.
 */
@Composable
fun PanelsPage(api: HaApi) {
    var panels by remember { mutableStateOf<List<PanelInfo>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refresh) {
        while (true) {
            val parsed = PanelsData.parse(api.ask("church_drive/panel/list", JSONObject()))
            problem = if (parsed == null) PanelsData.errorText(api.lastErrorCode) else null
            if (parsed != null) panels = parsed
            delay(5000)
        }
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
        ToneSectionHeader("Panels", CdVectors.Info, Tone.Indigo, panels?.takeIf { it.isNotEmpty() }?.let { list -> "${list.count { it.connected }} of ${list.size} connected" })
        val list = panels
        if (list == null) {
            ToneCard(null) { ink, soft ->
                Text(if (problem == null) "Looking for panels…" else "Can't show the panels", style = MaterialTheme.typography.titleMedium, color = ink)
                problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = soft) }
            }
        } else if (list.isEmpty()) {
            ToneCard(null) { ink, soft ->
                Text("No panels yet", style = MaterialTheme.typography.titleMedium, color = ink)
                Text("Add a wall panel from the Add tab: scan the QR code it shows, as for a satellite.", style = MaterialTheme.typography.bodyMedium, color = soft)
            }
        } else {
            list.forEach { p -> PanelCardFor(p, ::run) }
        }
        message?.let { Text(it, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun PanelCardFor(p: PanelInfo, run: (String, JSONObject, String) -> Unit) {
    var code by remember(p.id) { mutableStateOf("") }
    var confirmRemove by remember(p.id) { mutableStateOf(false) }
    var confirmReset by remember(p.id) { mutableStateOf(false) }
    ToneCard(null) { ink, soft ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1)
                Text(PanelsData.statusLine(p), style = MaterialTheme.typography.bodySmall, color = soft)
            }
            when {
                !p.paired -> TonePill("Not paired", Tone.Amber)
                !p.connected -> TonePill("Offline", Tone.Red)
                else -> TonePill(PanelsData.stateWord(p.state), Tone.Green)
            }
        }
        if (!p.paired) {
            WashField(
                code, { code = it.filter { c -> c in '0'..'9' }.take(6) }, "Code on the panel", toneColors(Tone.Grey),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
            ToneTile("Pair", PanelsData.isCode(code), Tone.Indigo, ink, Modifier.fillMaxWidth()) {
                if (PanelsData.isCode(code)) { run("church_drive/panel/pair", JSONObject().put("panel", p.id).put("code", code), "Paired."); code = "" }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (p.paired) ToneTile("Reset", false, Tone.Indigo, ink, Modifier.weight(1f)) { confirmReset = true }
            ToneTile("Remove", false, Tone.Red, ink, Modifier.weight(1f)) { confirmRemove = true }
        }
    }
    val id = JSONObject().put("panel", p.id)
    if (confirmReset) AppAlert(
        onDismissRequest = { confirmReset = false },
        title = { Text("Reset ${p.name}?") },
        text = { Text("It forgets it was paired and shows a new code. Pair it again with the Add tab or the code on its screen.") },
        confirmButton = { TextButton(onClick = { confirmReset = false; run("church_drive/panel/reset", id, "Reset. The panel shows a new code.") }) { Text("Reset") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
    )
    if (confirmRemove) AppAlert(
        onDismissRequest = { confirmRemove = false },
        title = { Text("Remove ${p.name}?") },
        text = { Text("Home Assistant forgets the panel and its Clive agent. You can add it again by scanning its QR code.") },
        confirmButton = { TextButton(onClick = { confirmRemove = false; run("church_drive/panel/remove", id, "Removed.") }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
    )
}
