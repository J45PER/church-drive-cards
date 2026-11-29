package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Asks the house for the scene library again, after a scene is saved or deleted. */
val LocalRefreshLibrary = compositionLocalOf<() -> Unit> { {} }

private fun colourOf(hex: String): Color = hexToArgb(hex)?.let { Color(it) } ?: Color.Gray

private fun hexOfHs(c: Pair<Double, Double>): String = hsToRgb(c.first, c.second).let { "#%02x%02x%02x".format(it[0], it[1], it[2]) }

/**
 * Makes or changes a scene: a name, up to five colours (one look for the whole room), a brightness and whether Hue lights animate it.
 * Saved in the house's scene library (`church_drive/scene/save`), so it shows in every room's settings. Opened from the Scene Manager.
 */
@Composable
fun SceneEditorPage(initial: SceneDraft, onClose: () -> Unit) {
    val api = LocalHaApi.current
    val refresh = LocalRefreshLibrary.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(initial) }
    var sel by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val tone = toneColors(Tone.Lights)
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val at = sel.coerceIn(0, draft.colours.lastIndex)
    FullPage(if (initial.key == null) "New scene" else "Change scene", onClose) {
        Text("One look for the whole room. For different colours on different lights, make a hybrid scene instead.", style = MaterialTheme.typography.bodySmall, color = muted)
        WashField(draft.name, { draft = draft.copy(name = it.take(32)) }, "Name", tone)
        Text("Colours", style = MaterialTheme.typography.labelMedium, color = muted)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            draft.colours.forEachIndexed { i, hex ->
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(colourOf(hex))
                        .then(if (i == at) Modifier.border(3.dp, ink, CircleShape) else Modifier)
                        .clickable { sel = i },
                )
            }
        }
        TileRow(
            listOf(
                TileItem("cd:minus", "Remove colour", false) { draft = draft.withoutColour(at); sel = 0 },
                TileItem("cd:plus", "Add colour", false) { draft = draft.withAdded("#ffd84a"); sel = draft.colours.lastIndex },
            ),
            tone, ink, perRow = 2,
        )
        HsWheel(hexToHs(draft.colours[at]) ?: (30.0 to 60.0)) { pick -> draft = draft.withColour(at, hexOfHs(pick)) }
        val look = colourOf(draft.colours[at])
        BarSlider(
            "Default brightness", "${draft.brightness}%", draft.brightness / 100f,
            androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(look.copy(alpha = 0.35f), look.copy(alpha = 0.9f))), thumbOnly = false,
            snap = { f -> Math.round(f * 100).coerceIn(1, 100) / 100f }, valueOf = { f -> "${Math.round(f * 100).coerceIn(1, 100)}%" },
            onSet = { f -> draft = draft.copy(brightness = Math.round(f * 100).coerceIn(1, 100)) },
        )
        Text("How bright the scene is when it plays. A light's own brightness bar overrides it.", style = MaterialTheme.typography.bodySmall, color = muted)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Animated on Hue lights", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            AppSwitch(draft.animated, { draft = draft.copy(animated = it) })
        }
        (message ?: sceneProblem(draft))?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted) }
        TileRow(
            listOf(
                TileItem("cd:close", "Cancel", false) { onClose() },
                TileItem("cd:check", "Save", true) {
                    if (sceneProblem(draft) != null) return@TileItem
                    scope.launch {
                        if (api == null) message = "Not connected to the house." else if (api.ask("church_drive/scene/save", sceneSaveBody(draft)) != null) { refresh(); onClose() } else message = "The house didn't save it${api.lastErrorCode?.let { " ($it)" }.orEmpty()}."
                    }
                },
            ) + (if (initial.key != null) listOf(TileItem("cd:bin", "Delete", false) {
                scope.launch {
                    if (api?.ask("church_drive/scene/delete", JSONObject().put("key", initial.key)) != null) { refresh(); onClose() } else message = "The house didn't delete it."
                }
            }) else emptyList()),
            tone, ink, perRow = 3,
        )
    }
}
