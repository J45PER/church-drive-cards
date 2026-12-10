package com.churchdrive.app.ui

import com.churchdrive.uikit.BarSlider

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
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
        SceneLookControls(draft.name, draft.colours.mapNotNull { hexToArgb(it) }, draft.icon, draft.ink, tone, { draft = draft.copy(icon = it) }, { draft = draft.copy(ink = it) })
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

/** A scene's tile as it will look: its colours, the chosen icon and its name in the chosen ink. */
@Composable
private fun SceneLookPreview(name: String, colours: List<Int>, icon: String?, dark: Boolean) {
    val cs = colours.ifEmpty { listOf(0xFF9AA0A6.toInt()) }.map { Color(it) }
    val ink = if (dark) Color(0xFF202124) else Color.White
    Box(
        Modifier.fillMaxWidth(), contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.width(120.dp).height(Ui.TallTileHeight).clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(if (cs.size == 1) listOf(cs[0], cs[0]) else cs)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HaIcon(icon ?: "cd:palette", CdVectors.Info, ink, 20.dp)
                Text(name.ifBlank { "Scene" }, color = ink, fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

/**
 * The look of a scene: a preview tile, its icon (twelve to pick from, and more under "More icons") and the icon's colour: automatic, white or
 * black. Used when making or changing a scene and, alone, for a built-in scene.
 */
@Composable
fun SceneLookControls(name: String, colours: List<Int>, icon: String?, ink: String, tone: ToneColors, onIcon: (String) -> Unit, onInk: (String) -> Unit) {
    val onTone = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var more by remember { mutableStateOf(false) }
    val dark = when (ink) { "black" -> true; "white" -> false; else -> SceneLooks.darkInkOn(colours.ifEmpty { listOf(0xFF9AA0A6.toInt()) }) }
    SceneLookPreview(name, colours, icon, dark)
    Text("Icon", style = MaterialTheme.typography.titleSmall)
    TileRow(SCENE_ICONS.take(12).map { n -> TileItem(n, n.removePrefix("cd:"), icon == n, false) { onIcon(n) } }, tone, onTone, perRow = 6)
    TileRow(listOf(TileItem("cd:chevron", "More icons", false) { more = true }), tone, onTone, perRow = 1)
    Text("Icon colour", style = MaterialTheme.typography.titleSmall)
    TileRow(
        SCENE_INKS.zip(listOf("cd:sun-half", "cd:sun", "cd:moon")).map { (k, i) -> TileItem(i, k.second, ink == k.first) { onInk(k.first) } },
        tone, onTone, perRow = 3,
    )
    Text("Automatic picks white or black to suit the colours. Choose one yourself if the icon is hard to see.", style = MaterialTheme.typography.bodySmall, color = muted)
    if (more) AppDialog(onDismiss = { more = false }, maxWidth = 420.dp) { t ->
        Text("Icons", style = MaterialTheme.typography.titleLarge)
        Column(Modifier.padding(top = 12.dp, bottom = 12.dp)) {
            TileRow(SCENE_ICONS.map { n -> TileItem(n, n.removePrefix("cd:"), icon == n, false) { onIcon(n); more = false } }, t, t.onContainer, perRow = 6)
        }
        TileRow(listOf(TileItem("cd:close", "Close", false) { more = false }), t, t.onContainer, perRow = 1)
    }
}

/** A built-in scene's look: only its icon and the icon's colour can change (its colours and brightness stay), and Back to default undoes it. */
@Composable
fun SceneLookPage(scene: LibraryScene, onClose: () -> Unit) {
    val api = LocalHaApi.current
    val refresh = LocalRefreshLibrary.current
    val scope = rememberCoroutineScope()
    var icon by remember { mutableStateOf(scene.lookIcon ?: scene.icon) }
    var ink by remember { mutableStateOf(scene.ink ?: "auto") }
    var message by remember { mutableStateOf<String?>(null) }
    val tone = toneColors(Tone.Lights)
    val onTone = MaterialTheme.colorScheme.onSurface
    FullPage("Scene look", onClose) {
        Text("${scene.name} is a built-in scene: its colours and brightness stay as they are. You can change its icon and the icon's colour.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SceneLookControls(scene.name, scene.hex, icon, ink, tone, { icon = it }, { ink = it })
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        fun send(body: JSONObject) = scope.launch {
            if (api == null) message = "Not connected to the house." else if (api.ask("church_drive/scene/look", body) != null) { refresh(); onClose() } else message = "The house didn't save it${api.lastErrorCode?.let { " ($it)" }.orEmpty()}."
        }
        TileRow(
            listOf(
                TileItem("cd:close", "Cancel", false) { onClose() },
                TileItem("cd:animation-play", "Back to default", false) { send(JSONObject().put("key", scene.key)) },
                TileItem("cd:check", "Save", true) {
                    send(JSONObject().put("key", scene.key).also { o -> icon?.let { o.put("icon", it) }; if (ink != "auto") o.put("ink", ink) })
                },
            ),
            tone, onTone, perRow = 3,
        )
    }
}
