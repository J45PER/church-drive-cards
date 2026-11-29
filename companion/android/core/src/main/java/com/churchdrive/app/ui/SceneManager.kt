package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** The line under a scene's name in the Scene Manager: its default brightness, and "animated" for one that moves. */
fun sceneSummary(scene: LibraryScene): String = listOfNotNull(
    scene.brightnessPct?.let { "$it%" },
    if (scene.dynamic) "Animated" else null,
    if (scene.custom) null else "Built in",
).joinToString(" · ").ifBlank { "Built in" }

/**
 * The Scene Manager: every scene in the house's library in one place, for every light. Yours (made here) can be made, changed (name, colours,
 * default brightness, whether Hue lights animate it) and deleted; the built-in ones are listed but cannot be changed. Lights only choose which
 * scenes to play. Hybrid scenes stay in the room or zone they are made for.
 */
@Composable
fun SceneManagerPage() {
    val view = rememberWs("church_drive/library")
    Waiting(view, "scenes") { d ->
        val library = SceneLooks.parse(d, null).library.values.toList()
        val mine = library.filter { it.custom }.sortedBy { it.name.lowercase() }
        val builtIn = library.filter { !it.custom }
        var editing by remember { mutableStateOf<SceneDraft?>(null) }
        val tone = toneColors(Tone.Lights)
        val ink = MaterialTheme.colorScheme.onSurface
        CompositionLocalProvider(LocalRefreshLibrary provides { view.send("church_drive/library", JSONObject()) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Scenes are made and changed here, once, for every light. A light only chooses which to play, and its own brightness bar overrides a scene's.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TileRow(listOf(TileItem("cd:plus", "New scene", true) { editing = newSceneDraft() }), tone, tone.onContainer, perRow = 1)
                Text("Yours", style = MaterialTheme.typography.titleSmall)
                if (mine.isEmpty()) Text("None yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                mine.forEach { scene -> SceneRow(scene, onClick = { editing = draftOf(scene) }) }
                Text("Built in", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                builtIn.forEach { scene -> SceneRow(scene, onClick = null) }
            }
        }
        editing?.let { SceneEditorPage(it) { editing = null } }
    }
}

/** A scene's pill: its colours (one, or a blend of them) with its icon on it, in a colour that reads on them. */
@Composable
private fun ScenePill(scene: LibraryScene) {
    val colours = scene.hex.take(5).ifEmpty { listOf(0xFF9AA0A6.toInt()) }.map { Color(it) }
    val brush = if (colours.size == 1) Brush.horizontalGradient(listOf(colours[0], colours[0])) else Brush.horizontalGradient(colours)
    val ink = if (colours.map { it.luminance() }.average() > 0.45) Color(0xFF1B1E24) else Color.White
    Box(Modifier.width(72.dp).height(40.dp).clip(RoundedCornerShape(50)).background(brush), contentAlignment = Alignment.Center) {
        HaIcon(scene.icon ?: "cd:palette", CdVectors.Info, ink, 22.dp)
    }
}

@Composable
private fun SceneRow(scene: LibraryScene, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .let { if (onClick != null) it.clickable(onClickLabel = "Change ${scene.name}", onClick = onClick) else it }
            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(scene.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(sceneSummary(scene), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ScenePill(scene)
    }
}
