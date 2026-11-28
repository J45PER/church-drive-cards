package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * The scenes a light shows, as a list to tick: every scene in the library with a tick for the ones that show on this light. [hidden] is the keys
 * not showing now; [onDone] gets the keys to hide after the person presses OK (none shows them all). Show all and Hide all do what they say.
 */
@Composable
fun SceneChooserDialog(scenes: List<LightScene>, hidden: Set<String>, onDone: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    var off by remember { mutableStateOf(hidden.filter { k -> scenes.any { it.key == k } }.toSet()) }
    AppDialog(onDismiss) { tone ->
        Text("Scenes on this light", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        Text("Ticked scenes show on this light.", style = MaterialTheme.typography.bodyMedium, color = tone.onContainer.copy(alpha = 0.75f), modifier = Modifier.padding(top = 4.dp))
        val accent = ButtonDefaults.textButtonColors(contentColor = tone.accent)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton({ off = emptySet() }, colors = accent) { Text("Show all") }
            TextButton({ off = scenes.map { it.key }.toSet() }, colors = accent) { Text("Hide all") }
        }
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            scenes.forEach { scene ->
                val on = scene.key !in off
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (on) tone.onContainer.copy(alpha = 0.14f) else tone.onContainer.copy(alpha = 0.06f))
                        .clickable(onClickLabel = scene.name) { off = if (on) off + scene.key else off - scene.key }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HaIcon(if (on) "mdi:check-circle" else "mdi:circle-outline", CdVectors.Info, if (on) tone.accent else tone.onContainer.copy(alpha = 0.5f), 24.dp)
                    Text(scene.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (on) tone.onContainer else tone.onContainer.copy(alpha = 0.6f))
                }
            }
        }
        Spacer(Modifier.padding(top = 2.dp))
        DialogButtons(tone, onDismiss) { onDone(off); onDismiss() }
    }
}
