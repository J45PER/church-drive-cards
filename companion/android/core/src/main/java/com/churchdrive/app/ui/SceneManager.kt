package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
 * default brightness, whether Hue lights animate it) and deleted; the built-in ones can have their icon and its colour changed. Lights only choose which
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
        var looking by remember { mutableStateOf<LibraryScene?>(null) }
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
                builtIn.forEach { scene -> SceneRow(scene, onClick = { looking = scene }) }
            }
        }
        editing?.let { SceneEditorPage(it) { editing = null } }
        looking?.let { SceneLookPage(it) { looking = null } }
    }
}

/** A scene's button: its colours (one, or a blend) with its icon on them, as the scene tiles on a light, a rounded rectangle the height of the row. */
@Composable
private fun ScenePill(scene: LibraryScene) {
    val colours = scene.hex.take(5).ifEmpty { listOf(0xFF9AA0A6.toInt()) }.map { Color(it) }
    val brush = Brush.linearGradient(if (colours.size == 1) listOf(colours[0], colours[0]) else colours)
    val dark = when (scene.ink) { "black" -> true; "white" -> false; else -> SceneLooks.darkInkOn(scene.hex.ifEmpty { listOf(0xFF9AA0A6.toInt()) }) }
    val ink = if (dark) Color(0xFF202124) else Color.White
    Box(Modifier.width(84.dp).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(brush), contentAlignment = Alignment.Center) {
        HaIcon(scene.lookIcon ?: scene.icon ?: "cd:palette", CdVectors.Info, ink, 22.dp)
    }
}

@Composable
private fun SceneRow(scene: LibraryScene, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 64.dp).clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .let { if (onClick != null) it.clickable(onClickLabel = if (scene.custom) "Change ${scene.name}" else "Change the look of ${scene.name}", onClick = onClick) else it }
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(scene.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(sceneSummary(scene), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ScenePill(scene)
    }
}
