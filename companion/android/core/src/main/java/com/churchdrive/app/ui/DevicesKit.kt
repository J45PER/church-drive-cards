package com.churchdrive.app.ui

import com.churchdrive.uikit.BarSlider

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Spacer
import kotlin.math.roundToInt
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import com.churchdrive.app.ha.data
import kotlinx.coroutines.delay
import org.json.JSONObject

/** One of a row of mutually exclusive choices; the current one is filled in the tone's strong colour. */
@Composable
fun ChoiceButton(
    label: String,
    selected: Boolean,
    tone: ToneColors,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    // The selected one is filled in the strong colour; the others are a faint wash of the text colour, like the tiles, not an outline.
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp),
        colors = if (selected) ButtonDefaults.buttonColors(containerColor = tone.accent, contentColor = tone.onAccent)
        else ButtonDefaults.buttonColors(containerColor = content.copy(alpha = 0.10f), contentColor = content, disabledContainerColor = content.copy(alpha = 0.05f), disabledContentColor = content.copy(alpha = 0.4f)),
        elevation = if (selected) ButtonDefaults.buttonElevation() else null,
    ) { Text(label, maxLines = 1) }
}

// ---- Alarm ----

object Feature { const val SEEK = 2; const val VOLUME_MUTE = 8; const val VOLUME_STEP = 1024; const val PAUSE = 1; const val VOLUME_SET = 4; const val PREVIOUS = 16; const val NEXT = 32; const val TURN_ON = 128; const val TURN_OFF = 256; const val SELECT_SOURCE = 2048; const val PLAY = 16384 }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCard(config: JSONObject, entities: Map<String, EntityState>, registry: Registry, call: CallService, manage: Boolean = false) {
    // Music Assistant copies of a TV or the Xbox are folded into that device, and a player in no room is left out (MediaMerge.kt).
    val named = config.optJSONArray("entities")?.let { a -> (0 until a.length()).map { i -> a.opt(i).let { (it as? JSONObject)?.optString("entity") ?: it.toString() } } }.orEmpty().toSet()
    val tidy = tidyPlayers(mediaPlayers(config, entities), named, registry)
    val all = tidy.shown
    // Each TV has its own card (TvKit.kt); the card here is the speakers and the rest.
    val setups = rememberTvSetups()
    val tvs = tvUnits(all, registry, entities, setups, tidy.copies)
    val consoles = all.filter { registry.platformOf(it.entityId) == "xbox" }
    val players = all - tvPlayers(all, registry).toSet() - consoles.toSet()
    val tone = toneColors(toneFromColour(config.optString("color")) ?: Tone.Media)
    var open by remember { mutableStateOf<String?>(null) }
    var category by remember { mutableStateOf<String?>(null) }
    var foldGone by remember { mutableStateOf(true) }
    val admin = LocalIsAdmin.current
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // The Admin app only sets the TVs up (name and icon for inputs, apps, joined devices); controlling them is the Media page's.
    if (tvs.isNotEmpty()) { if (manage) TvManageRows(tvs, entities, registry) else TvCards(tvs, entities, registry, call) }
    consoles.forEach { c -> XboxCard(c, registry.siblings(c.entityId).firstOrNull { it.startsWith("remote.") } ?: xboxRemote(entities), assistantLine(tidy.copies[c.entityId]), call) { open = c.entityId } }
    if (players.isNotEmpty() || (tvs.isEmpty() && consoles.isEmpty())) EntityCard(tone.container, tone.onContainer) {
        // Beside the TV and Xbox cards this card is the speakers (decided 2027-01-02); unavailable ones fold into one row.
        (config.optString("title").takeIf { it.isNotBlank() } ?: "Speakers".takeIf { tvs.isNotEmpty() || consoles.isNotEmpty() })?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        if (players.isEmpty()) Text("No TVs or speakers found.", style = MaterialTheme.typography.bodyMedium)
        val gone = players.filter { it.state == "unavailable" }
        val listed = if (foldGone && gone.size > 1) players - gone.toSet() else players
        listed.forEach { p ->
            val on = p.state !in setOf("off", "unavailable", "unknown")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.weight(1f).combinedClickable(onClick = { open = p.entityId }, onLongClick = { if (admin) category = p.entityId }), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToneIconName(mediaIcon(p), CdVectors.Info, tone, 38)
                    Column(Modifier.weight(1f)) {
                        Text(p.friendlyName, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        Text(mediaLine(p), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                if (p.state != "unavailable") {
                    val playing = p.state in PLAYING
                    IconButton(onClick = {
                        if (playing) call("media_player", "media_play_pause", p.entityId, data())
                        else call("media_player", if (on) "turn_off" else "turn_on", p.entityId, data())
                    }) {
                        HaIcon(if (playing) (if (p.state == "playing") "mdi:pause" else "mdi:play") else "mdi:power", CdVectors.Info, if (on) tone.accent else tone.onContainer, 24.dp)
                    }
                }
            }
        }
        if (gone.size > 1) Row(Modifier.fillMaxWidth().clickable { foldGone = !foldGone }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (foldGone) "${gone.size} unavailable" else "Hide unavailable", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                if (foldGone) Text(gone.joinToString(", ") { it.friendlyName }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            HaIcon(if (foldGone) "mdi:chevron-down" else "mdi:chevron-up", CdVectors.Info, tone.onContainer, 24.dp)
        }
    }
    }
    entities[open]?.let { player -> MediaRemote(player, registry, tone, call) { open = null } }
    category?.let { id -> CategoryMenu(id, entities[id]?.friendlyName ?: id, false) { category = null } }
}

/** The Xbox's own colours: its green for the logo and the power button while it is on, the app's grey while it is off (decided 2026-12-30). */
private val XBOX_GREEN = Color(0xFF6FCF4F)
private val XBOX_ON_GREEN = Color(0xFF0A2A0C)

/** An Xbox console: a grey card with the Xbox logo, green when it is on, and a power button (tap the rest to open it). */
@Composable
private fun XboxCard(player: EntityState, remote: String?, assistant: String?, call: CallService, onOpen: () -> Unit) {
    val grey = toneColors(Tone.Grey)
    val on = player.state !in setOf("off", "unavailable", "unknown")
    // After a tap that turns the console on it takes a while to report: say so, and glow the button, until it does (or twenty seconds pass).
    var waiting by remember(player.entityId) { mutableStateOf(false) }
    LaunchedEffect(on) { if (on) waiting = false }
    LaunchedEffect(waiting) { if (waiting) { delay(20_000); waiting = false } }
    val turningOn = waiting && !on
    val tone = if (on) ToneColors(grey.container, grey.onContainer, XBOX_GREEN, XBOX_ON_GREEN) else grey
    EntityCard(grey.container, grey.onContainer) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f).clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToneIconName("si:xbox", CdVectors.Info, tone, 48)
                Column(Modifier.weight(1f)) {
                    Text(player.friendlyName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(if (turningOn) "Turning on\u2026" else if (on) assistant ?: mediaLine(player) else mediaLine(player), style = MaterialTheme.typography.bodySmall, color = grey.onContainer.copy(alpha = 0.7f), maxLines = 1)
                }
            }
            if (player.state != "unavailable") {
                Box(
                    Modifier.size(Ui.TileHeight).waitingGlow(turningOn, XboxGlow, Ui.TileHeight / 2).clip(CircleShape).background(if (on || turningOn) XBOX_GREEN.copy(alpha = if (on) 1f else 0.35f) else grey.onContainer.copy(alpha = 0.12f))
                        .clickable(onClickLabel = if (on) "Turn off" else "Turn on") {
                            if (!on) waiting = true
                            // The console's own remote is what wakes it (the TV's Sources tiles use it too); the media player is the fallback.
                            if (remote != null) call("remote", if (on) "turn_off" else "turn_on", remote, data())
                            else call("media_player", if (on) "turn_off" else "turn_on", player.entityId, data())
                        },
                    contentAlignment = Alignment.Center,
                ) { HaIcon("cd:power", CdVectors.Info, if (on) XBOX_ON_GREEN else if (turningOn) XBOX_GREEN else grey.onContainer, 24.dp) }
            }
        }
    }
}

/** Draws a picture the house gives (a poster, an album cover) filling its modifier; the phone app provides it (it has the image loader), Admin leaves it out. */
val LocalArtwork = compositionLocalOf<(@Composable (String, Modifier) -> Unit)?> { null }

@Composable
fun MediaRemote(player: EntityState, registry: Registry, tone: ToneColors, call: CallService, onClose: () -> Unit) {
    val id = player.entityId
    val on = player.state !in setOf("off", "unavailable", "unknown")
    val pad = padFor(player, registry)
    var remoteOpen by remember { mutableStateOf(true) }
    // Top-aligned (decided 2026-12-20): the panel starts just under the top bar and grows downwards, so the remote stays on screen; a long one scrolls inside.
    val maxHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp - 120.dp
    PopupWindow(onDismissRequest = onClose, shape = PopupShape.Top) { close ->
        Card(Modifier.statusBarsPadding().padding(top = 64.dp, start = 24.dp, end = 24.dp).heightIn(max = maxHeight)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToneIconName(mediaIcon(player), CdVectors.Info, tone, 44)
                    Column(Modifier.weight(1f)) {
                        Text(player.friendlyName, style = MaterialTheme.typography.titleMedium)
                        Text(presetLabel(if (player.state == "unavailable") "unavailable" else player.state), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = close) { HaIcon("mdi:close", CdVectors.Info, MaterialTheme.colorScheme.onSurface, 22.dp) }
                }
                if (!on) {
                    NowPlaying(player, tone, playing = false)
                    if (player.supports(Feature.TURN_ON)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        IconButton(onClick = { call("media_player", "turn_on", id, data()) }) { HaIcon("mdi:power", CdVectors.Info, MaterialTheme.colorScheme.onSurface, 30.dp) }
                    }
                    return@Column
                }
                NowPlaying(player, tone, playing = player.state in PLAYING)
                SeekBar(player, tone, call)
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    if (player.supports(Feature.TURN_ON) || player.supports(Feature.TURN_OFF)) IconButton(onClick = { call("media_player", "turn_off", id, data()) }) { HaIcon("mdi:power", CdVectors.Info, tone.accent, 26.dp) } else Box(Modifier.size(48.dp))
                    if (player.supports(Feature.PREVIOUS)) IconButton(onClick = { call("media_player", "media_previous_track", id, data()) }) { HaIcon("mdi:skip-previous", CdVectors.Info, MaterialTheme.colorScheme.onSurface, 30.dp) } else Box(Modifier.size(48.dp))
                    if (player.supports(Feature.PAUSE) || player.supports(Feature.PLAY)) Box(
                        Modifier.size(64.dp).clip(CircleShape).background(tone.accent).clickable { call("media_player", "media_play_pause", id, data()) },
                        contentAlignment = Alignment.Center,
                    ) { HaIcon(if (player.state == "playing") "mdi:pause" else "mdi:play", CdVectors.Info, tone.onAccent, 34.dp) } else Box(Modifier.size(64.dp))
                    if (player.supports(Feature.NEXT)) IconButton(onClick = { call("media_player", "media_next_track", id, data()) }) { HaIcon("mdi:skip-next", CdVectors.Info, MaterialTheme.colorScheme.onSurface, 30.dp) } else Box(Modifier.size(48.dp))
                }
                VolumeRow(player, tone, call)
                val sources = player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
                if (sources.isNotEmpty() && player.supports(Feature.SELECT_SOURCE)) {
                    Text("Source", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SourcePicker(id, sources, player.str("source"), tone) { call("media_player", "select_source", id, data("source" to it)) }
                }
                if (pad != null) {
                    Row(Modifier.fillMaxWidth().clickable { remoteOpen = !remoteOpen }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("REMOTE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        FoldArrow(remoteOpen, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (remoteOpen) RemotePad(pad, id, tone, call)
                }
            }
        }
    }
}

/** Artwork (or the app or device as a tile), the title and what it is from. */
@Composable
private fun NowPlaying(player: EntityState, tone: ToneColors, playing: Boolean) {
    val art = LocalArtwork.current
    val picture = player.str("entity_picture")?.takeIf { it.isNotBlank() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            if (picture != null && art != null && playing) art(picture, Modifier.fillMaxSize())
            else HaIcon(if (player.str("device_class") == "tv" && playing) "mdi:television-play" else mediaIcon(player), CdVectors.Info, tone.accent, 46.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(if (player.state in setOf("off", "unavailable", "unknown")) presetLabel(player.state) else nowTitle(player), style = MaterialTheme.typography.titleMedium, maxLines = 3)
            val sub = if (player.state in setOf("off", "unavailable", "unknown")) "" else nowSubtitle(player)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

/** The position bar with the times under it, where the player gives a length and can be moved along; nothing otherwise. */
@Composable
private fun SeekBar(player: EntityState, tone: ToneColors, call: CallService) {
    val duration = player.num("media_duration")?.takeIf { it > 0 } ?: return
    if (player.num("media_position") == null) return
    val now by produceState(System.currentTimeMillis(), player.state) { while (true) { value = System.currentTimeMillis(); delay(1000) } }
    val position = mediaPositionSeconds(player, now) ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BarSlider(
            "", "", (position / duration).toFloat(), androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(tone.accent.copy(alpha = 0.35f), tone.accent.copy(alpha = 0.8f))),
            thumbOnly = false, height = 48.dp, header = false, enabled = player.supports(Feature.SEEK),
            onSet = { call("media_player", "media_seek", player.entityId, data("seek_position" to it.toDouble() * duration)) },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(clockText(position), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(clockText(duration), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Mute, then a slider where the player can be set to a level, else minus and plus (a Google TV only steps). */
@Composable
private fun VolumeRow(player: EntityState, tone: ToneColors, call: CallService) {
    val id = player.entityId
    val canMute = player.supports(Feature.VOLUME_MUTE)
    val setLevel = player.supports(Feature.VOLUME_SET)
    val step = player.supports(Feature.VOLUME_STEP)
    if (!canMute && !setLevel && !step) return
    val muted = player.attributes.optBoolean("is_volume_muted", false)
    val level = player.num("volume_level")
    val ink = MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canMute) Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (muted) tone.accent.copy(alpha = 0.18f) else ink.copy(alpha = 0.10f))
                .clickable(onClickLabel = if (muted) "Unmute" else "Mute") { call("media_player", "volume_mute", id, data("is_volume_muted" to !muted)) },
            contentAlignment = Alignment.Center,
        ) {
            // The icons are drawn with the speaker cone on the left of their square, so the icon is moved right until the cone is what sits in the middle of the button.
            HaIcon(volumeIcon(level, muted), CdVectors.Info, if (muted) tone.accent else ink, 24.dp, Modifier.offset(x = 5.dp))
        }
        if (setLevel) {
            var volume by remember(id, level) { mutableStateOf((level ?: 0.0).toFloat()) }
            Box(Modifier.weight(1f)) {
                BarSlider(
                    "", "", if (muted) 0f else volume, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(tone.accent.copy(alpha = 0.35f), tone.accent.copy(alpha = 0.8f))),
                    thumbOnly = false, height = 48.dp, header = false,
                    onSet = { volume = it; call("media_player", "volume_set", id, data("volume_level" to it.toDouble())) },
                )
                Text(
                    volumeText(volume, muted), style = MaterialTheme.typography.labelLarge, color = ink,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                )
            }
        } else if (step) {
            ChoiceButton("Quieter", false, tone, ink, Modifier.weight(1f)) { call("media_player", "volume_down", id, data()) }
            ChoiceButton("Louder", false, tone, ink, Modifier.weight(1f)) { call("media_player", "volume_up", id, data()) }
        }
    }
}

/** The speaker icon for a volume: crossed out when muted, a cross at nothing, then one more wave for each third. */
fun volumeIcon(level: Double?, muted: Boolean): String = when {
    muted -> "mdi:volume-off"
    level == null -> "mdi:volume-high"
    level <= 0.0 -> "mdi:volume-mute"
    level < 0.34 -> "mdi:volume-low"
    level < 0.67 -> "mdi:volume-medium"
    level < 1.0 -> "mdi:volume-high"
    else -> "mdi:volume-max"
}

fun volumeText(level: Float, muted: Boolean): String = if (muted) "Muted" else "${(level * 100).roundToInt()}%"

/**
 * The sources a TV or speaker offers: a box showing the current one with its icon; a tap opens a pop-up window listing every one with its icon,
 * the inputs (HDMI 1, Live TV) first, a line, then the apps. Press and hold a source to move it between the two (kept in the house, so every phone agrees).
 */
@Composable
private fun SourcePicker(entityId: String, sources: List<String>, current: String?, tone: ToneColors, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val ink = MaterialTheme.colorScheme.onSurface
    val api = LocalHaApi.current
    var moves by remember(entityId) { mutableStateOf(SourceMoves()) }
    LaunchedEffect(entityId, open) { if (open) (api?.ask("church_drive/media_sources", JSONObject()) as? JSONObject)?.let { moves = sourceMovesOf(it, entityId) } }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f)).clickable(onClickLabel = "Choose a source") { open = true }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ToneIconName(sourceIcon(current.orEmpty()), CdVectors.Info, tone, 32)
        Text(current?.takeIf { it.isNotBlank() } ?: "Choose a source", style = MaterialTheme.typography.bodyLarge, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
        CdIcon("cd:chevron", MaterialTheme.colorScheme.onSurfaceVariant, 20.dp)
    }
    if (open) {
        val (inputs, apps) = splitSources(sources, moves)
        AppDialog({ open = false }) { t ->
            Text("Source", style = MaterialTheme.typography.headlineSmall, color = t.onContainer)
            Spacer(Modifier.padding(top = 14.dp))
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                fun move(name: String, toInputs: Boolean) {
                    moves = moves.with(name, toInputs)
                    scope.launch { api?.ask("church_drive/media_sources/move", JSONObject().put("entity_id", entityId).put("source", name).put("kind", if (toInputs) "input" else "app")) }
                }
                inputs.forEach { name -> SourceRow(name, name == current, t, "Move to apps", { open = false; onPick(name) }) { move(name, false) } }
                if (inputs.isNotEmpty() && apps.isNotEmpty()) Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).height(1.dp).background(t.onContainer.copy(alpha = 0.18f)))
                apps.forEach { name -> SourceRow(name, name == current, t, "Move to inputs", { open = false; onPick(name) }) { move(name, true) } }
            }
            DialogButtons(t, { open = false }, onOk = null)
        }
    }
}

/** One source in the pop-up: its icon and name (the current one washed); a press and hold offers [moveLabel]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SourceRow(name: String, selected: Boolean, t: ToneColors, moveLabel: String, onPick: () -> Unit, onMove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
                .background(if (selected) t.onContainer.copy(alpha = 0.10f) else Color.Transparent)
                .combinedClickable(onClickLabel = name, onLongClickLabel = moveLabel, onClick = onPick, onLongClick = { menu = true }).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToneIconName(sourceIcon(name), CdVectors.Info, t, 32)
            Text(name, style = MaterialTheme.typography.bodyLarge, color = t.onContainer, modifier = Modifier.weight(1f))
            if (selected) CdIcon("cd:check", t.accent, 22.dp)
        }
        AppMenu(expanded = menu, onDismiss = { menu = false }, width = 220.dp) {
            AppMenuItem(if (moveLabel.endsWith("inputs")) "mdi:television" else "mdi:television-play", moveLabel, { menu = false; onMove() })
        }
    }
}

/** An icon for a source, from its name: speakers and music have their own, the rest are a television. */
fun sourceIcon(name: String): String {
    val n = name.lowercase()
    return when {
        "alexa" in n || "speaker" in n || "bluetooth" in n -> "mdi:speaker"
        "spotify" in n || "music" in n || "radio" in n -> "mdi:music-note"
        "hdmi" in n || n == "tv" || "antenna" in n || "tuner" in n -> "mdi:television"
        else -> "mdi:television-play"
    }
}

/** A round direction pad with OK in the middle; Back and Home are icon buttons at its top left and top right. */
@Composable
private fun RemotePad(pad: Pad, player: String, tone: ToneColors, call: CallService) {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.size(192.dp).clip(CircleShape).background(ink.copy(alpha = 0.10f))) {
            Box(Modifier.align(Alignment.TopCenter)) { PadKey("up", "mdi:chevron-up", pad, player, call) }
            Box(Modifier.align(Alignment.BottomCenter)) { PadKey("down", "mdi:chevron-down", pad, player, call) }
            Box(Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) { PadKey("left", "mdi:chevron-left", pad, player, call) }
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) { PadKey("right", "mdi:chevron-right", pad, player, call) }
            Box(
                Modifier.align(Alignment.Center).size(66.dp).clip(CircleShape).background(tone.accent).clickable { padPress(pad, player, "ok", call) },
                contentAlignment = Alignment.Center,
            ) { Text("OK", color = tone.onAccent, style = MaterialTheme.typography.titleSmall) }
        }
        PadIcon("mdi:arrow-left", "Back", Modifier.align(Alignment.TopStart)) { padPress(pad, player, "back", call) }
        PadIcon("mdi:home-outline", "Home", Modifier.align(Alignment.TopEnd)) { padPress(pad, player, "home", call) }
    }
}

@Composable
private fun PadIcon(icon: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier.size(48.dp).clip(CircleShape).background(ink.copy(alpha = 0.10f)).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { HaIcon(icon, CdVectors.Info, ink, 22.dp) }
}

val PLAYING = setOf("playing", "paused", "buffering")

/** How a direction pad is driven: a `remote.` on the same device, or an LG webOS TV's own buttons. */
sealed class Pad { data class Remote(val entity: String) : Pad(); object Webos : Pad() }

@Composable
fun PadKey(key: String, icon: String, pad: Pad, player: String, call: CallService) {
    IconButton(onClick = { padPress(pad, player, key, call) }) { HaIcon(icon, CdVectors.Info, MaterialTheme.colorScheme.onSurface, 28.dp) }
}

fun mediaIcon(player: EntityState): String = when (player.str("device_class")) {
    "tv" -> "mdi:television"
    "speaker" -> "mdi:speaker"
    "receiver" -> "mdi:audio-video"
    else -> "mdi:cast"
}

/** What a row says under the name: what's playing, else the state in words. */
fun mediaLine(player: EntityState): String = when {
    player.state in PLAYING -> listOfNotNull(player.str("media_title")?.takeIf { it.isNotBlank() }, player.str("app_name")?.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { presetLabel(player.state) }
    player.state == "unavailable" -> "Unavailable"
    player.state == "off" -> "Off"
    else -> presetLabel(player.state)
}

/** The players to show: those the card names, else every one, leaving out those the signed-in person may not see; whatever is playing first, then by name. */
fun mediaPlayers(config: JSONObject, entities: Map<String, EntityState>): List<EntityState> {
    val named = config.optJSONArray("entities")?.let { a -> (0 until a.length()).map { i -> a.opt(i).let { (it as? JSONObject)?.optString("entity") ?: it.toString() } } }.orEmpty()
    val all = if (named.isNotEmpty()) named.mapNotNull { entities[it] } else entities.values.filter { it.entityId.startsWith("media_player.") }
    val me = DeviceAccess.person(entities)
    val computers = computerIds(entities)  // laptops and PCs an administrator marked: not TVs or speakers
    return all.filter { it.entityId !in computers && DeviceAccess.canSee(entities, it.entityId, me) }.sortedWith(compareBy({ it.state !in PLAYING }, { it.friendlyName.lowercase() }))
}

fun padFor(player: EntityState, registry: Registry): Pad? {
    if (registry.platformOf(player.entityId) == "webostv") return Pad.Webos
    return registry.siblings(player.entityId).firstOrNull { it.startsWith("remote.") }?.let { Pad.Remote(it) }
}

fun padPress(pad: Pad, player: String, key: String, call: CallService) {
    when (pad) {
        Pad.Webos -> call("webostv", "button", player, data("button" to mapOf("up" to "UP", "down" to "DOWN", "left" to "LEFT", "right" to "RIGHT", "ok" to "ENTER", "back" to "BACK", "home" to "HOME").getValue(key)))
        is Pad.Remote -> call("remote", "send_command", pad.entity, data("command" to mapOf("up" to "DPAD_UP", "down" to "DPAD_DOWN", "left" to "DPAD_LEFT", "right" to "DPAD_RIGHT", "ok" to "DPAD_CENTER", "back" to "BACK", "home" to "HOME").getValue(key)))
    }
}

/** A row of choices that scrolls sideways when there are many. */
@Composable
fun OptionRow(options: List<String>, selected: String?, tone: ToneColors, enabled: Boolean = true, onPick: (String) -> Unit) {
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> ChoiceButton(presetLabel(o), selected == o, tone, tone.onContainer, Modifier, enabled) { onPick(o) } }
    }
}

/** The timings every pop-up uses, so they all open and close the same way. */
object PopupMotion {
    const val EnterMs = 280
    const val ExitMs = 240
    const val ScrimMs = 240

    /** How dark the page behind a card or sheet goes. */
    const val ScrimAlpha = 0.34f
}

/** Where a pop-up sits: the whole screen, a sheet from the bottom, or a card in the middle. */
enum class PopupShape { Full, Sheet, Card, Top }

/**
 * The one way every pop-up opens and closes. The page behind fades dark by itself, in place; the pop-up rises from below and fades in,
 * and leaves the same way backwards. The window has no animation of its own (it would drag the dimmed page along with the card).
 *
 * Close it with the `close` passed to [content] (or Back, or a tap outside a card or sheet): it plays the exit and then calls
 * [onDismissRequest]. [handleBack] can take a Back press first (leaving a sub-screen, say) by returning true.
 */
@Composable
fun PopupWindow(
    onDismissRequest: () -> Unit,
    shape: PopupShape = PopupShape.Full,
    handleBack: () -> Boolean = { false },
    content: @Composable (close: () -> Unit) -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val close: () -> Unit = { if (!leaving) { leaving = true; shown = false } }
    LaunchedEffect(leaving) { if (leaving) { delay(PopupMotion.ExitMs + 30L); onDismissRequest() } }
    Dialog(
        onDismissRequest = { if (!handleBack()) close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                it.setWindowAnimations(-1)
                it.setDimAmount(0f)
            }
        }
        val dim by animateFloatAsState(if (shown && shape != PopupShape.Full) PopupMotion.ScrimAlpha else 0f, tween(PopupMotion.ScrimMs), label = "scrim")
        Box(Modifier.fillMaxSize()) {
            if (shape != PopupShape.Full) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim))
                        .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { close() },
                )
            }
            AnimatedVisibility(
                visible = shown,
                modifier = when (shape) {
                    PopupShape.Full -> Modifier.fillMaxSize()
                    PopupShape.Sheet -> Modifier.align(Alignment.BottomCenter)
                    PopupShape.Card -> Modifier.align(Alignment.Center)
                    PopupShape.Top -> Modifier.align(Alignment.TopCenter)
                },
                enter = slideInVertically(tween(PopupMotion.EnterMs)) { if (shape == PopupShape.Card) it / 6 else if (shape == PopupShape.Top) -it / 6 else it } + fadeIn(tween(PopupMotion.EnterMs - 80)),
                exit = slideOutVertically(tween(PopupMotion.ExitMs)) { if (shape == PopupShape.Card) it / 6 else if (shape == PopupShape.Top) -it / 6 else it } + fadeOut(tween(PopupMotion.ExitMs - 40)),
            ) {
                content(close)
            }
        }
    }
}

fun EntityState.supports(flag: Int) = (attributes.optInt("supported_features", 0) and flag) != 0
