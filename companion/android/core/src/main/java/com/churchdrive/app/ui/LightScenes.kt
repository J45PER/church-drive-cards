package com.churchdrive.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Which scenes each individual light shows. Every light offers the whole library; people hide the ones they don't want on a light. The house
 * keeps what is hidden per light (so a scene added later shows until someone hides it), the same for everyone.
 */
class LightScenesState(val hidden: Map<String, Set<String>>, val set: (light: String, hidden: Set<String>) -> Unit) {
    /** The scene keys hidden on [light] (none when nothing was ever chosen: it shows them all). */
    fun hiddenOn(light: String): Set<String> = hidden[light].orEmpty()
}

val LocalLightScenes = compositionLocalOf { LightScenesState(emptyMap()) { _, _ -> } }

/** The house's answer to `church_drive/light_scenes` (light -> hidden scene keys), or null if it didn't answer. */
fun parseLightScenes(result: Any?): Map<String, Set<String>>? {
    val o = (result as? JSONObject)?.optJSONObject("hidden") ?: return null
    return o.keys().asSequence().associateWith { k -> o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() }.orEmpty() }
}

/** The body of `church_drive/light_scenes/set`: [light] and the scene keys hidden on it (none shows them all again). */
fun lightScenesBody(light: String, hidden: Set<String>): JSONObject = JSONObject().put("light", light).put("hidden", JSONArray(hidden.toList()))

/** [all] without the scenes hidden on a light ([hidden] is their keys), keeping the order. */
fun <T> withoutHidden(all: List<T>, hidden: Set<String>, keyOf: (T) -> String): List<T> = if (hidden.isEmpty()) all else all.filter { keyOf(it) !in hidden }

/** The choices, asked for once and again whenever they change in the house. */
@Composable
fun rememberLightScenesState(api: HaApi?): LightScenesState {
    val state = remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var changed by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(api, changed) { parseLightScenes(api?.ask("church_drive/light_scenes", JSONObject()))?.let { state.value = it } }
    DisposableEffect(api) {
        val sub = api?.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_light_scenes_changed")) { changed++ } ?: -1
        onDispose { if (sub >= 0) api?.close(sub) }
    }
    return LightScenesState(state.value) { light, hidden ->
        state.value = if (hidden.isEmpty()) state.value - light else state.value + (light to hidden)
        scope.launch { api?.ask("church_drive/light_scenes/set", lightScenesBody(light, hidden)) }
    }
}
