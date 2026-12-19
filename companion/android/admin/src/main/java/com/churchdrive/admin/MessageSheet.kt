package com.churchdrive.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ui.AssistPalette
import com.churchdrive.app.ui.AssistantRound
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.Choices
import com.churchdrive.app.ui.HaApi
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.TileItem
import com.churchdrive.app.ui.TitledField
import com.churchdrive.app.ui.Ui
import com.churchdrive.app.ui.ask
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.toneColors
import org.json.JSONArray
import org.json.JSONObject

/** Clive's own round button, in Admin's purples (as Snap to shop's is in the shopping coral), with a white message icon: it opens [MessageSheet]. */
@Composable
fun MessageButton(onClick: () -> Unit) {
    AssistantRound("Send a message", onClick, AssistPalette(Color(0xFF6A5BC2), Color(0xFFA861EF), Color(0xFFBCBAF7))) {
        CdIcon("cd:message-plus", Color.White, 28.dp)
    }
}

/**
 * Write a message and send it to chosen people as a notice "from Home Manager" (so it is not mistaken for Clive's). Nobody chosen means
 * everyone. The house sends it whatever the person's notification ticks are.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MessageSheet(api: HaApi, onClose: () -> Unit) {
    val tone = toneColors(Tone.Purple)
    val people = remember { mutableStateListOf<Pair<String, String>>() }
    val chosen = remember { mutableStateListOf<String>() }
    var title by remember { mutableStateOf("Home Manager") }
    var message by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // The line may not be up yet when the sheet opens, so the people are asked for a few times before giving up.
        repeat(4) { attempt ->
            val list: JSONArray? = (api.ask("church_drive/people", JSONObject()) as? JSONObject)?.optJSONArray("people")
            if (list != null) {
                people.clear()
                for (i in 0 until list.length()) {
                    val p = list.optJSONObject(i) ?: continue
                    people.add(p.optString("entity_id") to p.optString("first").ifBlank { p.optString("name") })
                }
                loaded = true
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(1_500L * (attempt + 1))
        }
        failed = true
    }
    BarSheet(onDismissRequest = onClose) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Send a message", style = MaterialTheme.typography.titleLarge)
            Text("To", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            if (!loaded && !failed) Text("Loading people…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            if (failed) Text("The people could not be loaded, so this goes to everyone. Close this and open it again to choose.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 4.dp))
            Choices(
                listOf(TileItem("mdi:account-group", "Everyone", chosen.isEmpty()) { chosen.clear() }) +
                    people.map { (id, name) -> TileItem("mdi:account", name, id in chosen) { if (id in chosen) chosen.remove(id) else chosen.add(id) } },
                tone,
            )
            TitledField(title, { title = it }, "Title", tone, placeholder = "Home Manager")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Message", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                WashField(message, { message = it }, "", tone, singleLine = false, minLines = 3, placeholder = "What should they know or do?")
            }
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(
                onClick = {
                    sending = true; problem = null
                    val params = JSONObject().put("title", title).put("message", message.trim())
                    if (chosen.isNotEmpty()) params.put("people", JSONArray(chosen.toList()))
                    api.request("church_drive/message", params) { r ->
                        sending = false
                        val sent = (r as? JSONObject)?.optJSONArray("people")?.length() ?: -1
                        when {
                            r == null -> problem = "It could not be sent. Check the connection and try again."
                            sent == 0 -> problem = "Nobody was reached: none of them has a phone set up for notices."
                            else -> onClose()
                        }
                    }
                },
                enabled = message.isNotBlank() && !sending,
                modifier = Modifier.fillMaxWidth().height(Ui.TileHeight),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tone.accent, contentColor = tone.onAccent),
            ) {
                CdIcon("cd:send", tone.onAccent, 20.dp)
                Text(if (sending) "Sending…" else "Send", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
