package com.churchdrive.app.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.churchdrive.app.ha.EntityState
import com.churchdrive.uikit.Presence
import com.churchdrive.uikit.parsePresence
import com.churchdrive.uikit.withLive
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the presence sensors say about a room's card or page: the sensors' action looks after a light, which may be the room's own light, its device light
 * or a zone or light inside the room (the landings' Main zone, say), so a presence light that is one of the room's lights, or a group made only of them, counts.
 */
fun presenceFor(light: EntityState?, device: EntityState?, entities: Map<String, EntityState>, all: Map<String, Presence>): Presence? {
    if (all.isEmpty()) return null
    all[light?.entityId]?.let { return it }
    all[device?.entityId]?.let { return it }
    // A card for a room's single light (the Front Garden's front light) takes the presence of the group made only of that light (the Hue room "Front").
    val own = light?.entityId
    if (own != null) {
        all.entries.firstOrNull { (id, _) -> entities[id]?.lightMembers()?.let { m -> m.isNotEmpty() && m.all { it == own } } == true }?.let { return it.value }
    }
    val members = light?.lightMembers()?.toSet().orEmpty()
    if (members.isEmpty()) return null
    return all.entries.firstOrNull { (id, _) ->
        id in members || entities[id]?.lightMembers()?.let { inner -> inner.isNotEmpty() && members.containsAll(inner) } == true
    }?.value
}

/** The lights a presence sensor looks after, kept up to date while the app is open. */
val LocalPresence = compositionLocalOf<Map<String, Presence>> { emptyMap() }

/** Asks the house for the presence of its lights every few seconds (every second while somebody is in or a countdown runs) while the app is on screen. */
@Composable
fun rememberPresence(api: HaApi?): Map<String, Presence> {
    var state by remember { mutableStateOf<Map<String, Presence>>(emptyMap()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                parsePresence((api?.ask("church_drive/presence", JSONObject()) as? JSONObject)?.toPlainMap(), SystemClock.elapsedRealtime())?.let { state = it }
                // Once somebody is in a room or a countdown is running, ask every second so a countdown is seen from its start (a 5 s one would be half gone by the next 3 s look).
                kotlinx.coroutines.delay(if (state.values.any { it.present || it.offIn != null }) 1000 else 3000)
            }
        }
    }
    return state
}

/** [p] followed live through its sensors' states (see [withLive]). */
@Composable
fun rememberLivePresence(p: Presence?, entities: Map<String, EntityState>): Presence? {
    val on = p?.sensors?.takeIf { it.isNotEmpty() }?.let { ids -> ids.any { entities[it]?.state == "on" } }
    var was by remember { mutableStateOf<Boolean?>(null) }
    var clearedAt by remember { mutableStateOf<Long?>(null) }
    if (on != was) {
        if (was == true && on == false) clearedAt = SystemClock.elapsedRealtime() else if (on == true) clearedAt = null
        was = on
    }
    return withLive(p, on, clearedAt, SystemClock.elapsedRealtime())
}

/** Counts [p] down on screen, once a second, and gives the seconds left (null when nobody has left). */
@Composable
fun rememberRemaining(p: Presence?): Int? {
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(p) {
        while (p?.offIn != null) {
            now = SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(1000)
        }
    }
    return p?.remaining(maxOf(now, p.receivedAt))
}

/**
 * The answer as plain Kotlin (objects as [Map], arrays as [List], JSON null as null), which is what the shared kit's [parsePresence] reads: the kit has no
 * JSON library, so each host does its own conversion.
 */
fun JSONObject.toPlainMap(): Map<String, Any?> = keys().asSequence().associateWith { opt(it).plain() }

private fun Any?.plain(): Any? = when (this) {
    null, JSONObject.NULL -> null
    is JSONObject -> toPlainMap()
    is JSONArray -> (0 until length()).map { opt(it).plain() }
    else -> this
}
