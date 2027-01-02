package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import com.churchdrive.app.ha.data
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

// A card for each TV, and the remote it opens (decided 2026-12-26, mock-ups "Media: a card for each TV" and "Media: TV remote").
// The shape of both follows what the TV can do: see TvLogic.kt. Colours are the TV violet; a muted TV is coral.

private val KeyShape = RoundedCornerShape(16.dp)

/** What the buttons of one TV need to send. */
private class TvCtx(val player: EntityState, val pad: TvPad?, val mode: TvMode, val xbox: String?, val call: CallService, val tv: EntityState = player, val media: EntityState = player, val setup: TvSetup? = null, val streamerId: String? = null) {
    /** The device on screen (apps, keys, playback); the TV's own id is [tvId] (power, volume, inputs): the same device unless a streamer is joined to it. */
    val id get() = player.entityId
    val tvId get() = tv.entityId
    val mediaId get() = media.entityId

    /** A key by its Android TV name; translated for an LG and an Xbox. */
    fun key(k: String) {
        if (mode == TvMode.Xbox && xbox != null) {
            val name = when (k) {
                "DPAD_UP" -> "Up"; "DPAD_DOWN" -> "Down"; "DPAD_LEFT" -> "Left"; "DPAD_RIGHT" -> "Right"; "DPAD_CENTER", "BUTTON_A" -> "A"
                "BACK", "BUTTON_B" -> "B"; "BUTTON_X" -> "X"; "BUTTON_Y" -> "Y"; "HOME" -> "Nexus"; "MENU" -> "Menu"; "VIEW" -> "View"
                else -> return
            }
            call("remote", "send_command", xbox, data("command" to name))
            return
        }
        when (pad) {
            TvPad.Webos -> webosButton(k)?.let { call("webostv", "button", id, data("button" to it)) }
            is TvPad.Remote -> call("remote", "send_command", pad.entity, data("command" to k))
            null -> {}
        }
    }

    fun key(k: TvKey) {
        if (mode == TvMode.Xbox && k == TvKey.View) key("VIEW")
        else if (k == TvKey.Settings && pad == TvPad.Webos) call("webostv", "command", id, data("command" to "system.launcher/launch", "payload" to JSONObject().put("id", "com.palm.app.settings")))
        else key(androidKey(k))
    }

    fun type(text: String) { if (pad is TvPad.Remote && text.isNotEmpty()) call("remote", "send_command", pad.entity, data("command" to "text:$text")) }
    fun delete(count: Int) { if (pad is TvPad.Remote && count > 0) call("remote", "send_command", pad.entity, data("command" to JSONArray(List(count) { "DEL" }))) }

    fun launch(app: TvApp) {
        if (mode == TvMode.Lg) call("media_player", "select_source", id, data("source" to (player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().firstOrNull { it.replace(" ", "").equals(app.name.replace(" ", ""), true) } ?: app.name)))
        else call("media_player", "play_media", id, data("media_content_type" to "app", "media_content_id" to app.pkg))
    }

    fun rewind() = if (pad == TvPad.Webos) call("webostv", "command", id, data("command" to "media.controls/rewind")) else key("MEDIA_REWIND")
    fun fastForward() = if (pad == TvPad.Webos) call("webostv", "command", id, data("command" to "media.controls/fastForward")) else key("MEDIA_FAST_FORWARD")
}

private fun on(p: EntityState) = p.state !in setOf("off", "unavailable", "unknown")

/** The TV cards: one card for each TV. */
@Composable
fun TvCards(tvs: List<TvUnit>, entities: Map<String, EntityState>, registry: Registry, call: CallService) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tvs.forEach { TvCard(it, entities, registry, call) }
    }
}

@Composable
private fun TvCard(unit: TvUnit, entities: Map<String, EntityState>, registry: Registry, call: CallService) {
    val tone = toneColors(Tone.Tv)
    val player = faceOf(unit)
    val lit = tvLit(unit)
    val palette = if (lit) tone else toneColors(Tone.Grey)
    val ink = palette.onContainer
    val pad = tvPadFor(player, registry)
    val mode = unitMode(unit, registry)
    val ctx = TvCtx(player, pad, mode, xboxRemote(entities), call, unit.tv, mediaOf(unit), unit.setup, unit.streamer?.entityId)
    var open by remember { mutableStateOf(false) }
    var remote by remember { mutableStateOf(false) }
    // The input tapped on an off TV, until the TV is on (the name under the TV's name and the glow on its tile).
    var starting by remember(unit.tv.entityId) { mutableStateOf<String?>(null) }
    val lift = tvLiftFor(unit.tv, entities)
    val offTiles = tvOffTiles(ctx.setup, ctx.streamerId, ctx.xbox)
    LaunchedEffect(lit) { if (lit) starting = null }
    val coral = toneColors(Tone.Coral)
    EntityCard(palette.container, ink, fold = CardFoldState(open, if (open) "Close" else "Open") { open = !open }) {
        Row(Modifier.fillMaxWidth().padding(end = FoldRoom), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneIconName(if (lit) "cd:television-play" else "cd:television", CdVectors.Info, tone, 44)
            Column(Modifier.weight(1f)) {
                Text(unit.tv.friendlyName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(if (lit) assistantLine(unit.assistant) ?: tvLine(ctx.media, mode, unit.setup) else starting?.let { "Turning on $it\u2026" } ?: tvLine(unit.tv, mode, unit.setup), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f), maxLines = 1)
            }
            if (lit) Box(Modifier.clip(CircleShape).background(tone.accent.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 5.dp)) { Text("On", style = MaterialTheme.typography.labelMedium, color = tone.accent) }
        }
        TvButtons(ctx, palette, tone, coral, lit, open, onRemote = { remote = true })
        // A TV that is off lists the inputs that have a device linked right on the card: one tap starts the device and the TV follows.
        if (!lit && offTiles.isNotEmpty()) OffInputs(ctx, offTiles, palette, ink, starting) { starting = it }
        if (lift != null) Text("On also raises / Off also lowers the TV", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
        if (open) TvExpanded(ctx, palette, tone, coral, lit, lift, entities)
        if (!lit && offTiles.isNotEmpty()) Text("Tap an input to start it, or turn the TV on for volume and apps.", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
        else if (!lit && open) Text("Turn the TV on to see volume, sources and apps.", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
    }
    if (remote) TvRemote(unit, entities, registry, tone, call) { remote = false }
}

/** The buttons under the name: power, volume down and up, the level (a tap mutes) and Remote. */
@Composable
private fun TvButtons(ctx: TvCtx, palette: ToneColors, tone: ToneColors, coral: ToneColors, lit: Boolean, open: Boolean, onRemote: () -> Unit) {
    val p = ctx.tv
    val ink = palette.onContainer
    val wash = ink.copy(alpha = 0.10f)
    val muted = p.attributes.optBoolean("is_volume_muted", false)
    val level = p.num("volume_level")
    val canVolume = lit && (p.supports(Feature.VOLUME_STEP) || p.supports(Feature.VOLUME_SET))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundKey(if (lit) "cd:power-unavailable" else "cd:power", if (lit) "Turn off" else "Turn on", wash, ink, enabled = p.state != "unavailable" && (p.supports(Feature.TURN_ON) || p.supports(Feature.TURN_OFF))) {
            ctx.call("media_player", if (lit) "turn_off" else "turn_on", ctx.tvId, data())
        }
        RoundKey("cd:speaker-minus", "Quieter", wash, ink, enabled = canVolume) { ctx.call("media_player", "volume_down", ctx.tvId, data()) }
        RoundKey("cd:speaker-plus", "Louder", wash, ink, enabled = canVolume) { ctx.call("media_player", "volume_up", ctx.tvId, data()) }
        // The level: a speaker that changes with the level, and the number; a tap mutes (the box then fills with coral).
        Box(
            Modifier.weight(1f).size(Ui.TileHeight).clip(KeyShape).background(if (muted && lit) coral.accent else wash)
                .clickable(enabled = lit && p.supports(Feature.VOLUME_MUTE), onClickLabel = if (muted) "Unmute" else "Mute") { ctx.call("media_player", "volume_mute", ctx.tvId, data("is_volume_muted" to !muted)) },
            contentAlignment = Alignment.Center,
        ) {
            val shown = if (muted && lit) coral.onAccent else ink
            if (!lit || level == null) CentredText("–", shown, 16.sp)
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HaIcon(volumeIcon(level, muted), CdVectors.Info, shown, 22.dp, Modifier.offset(x = 3.dp))
                CentredText("${(level * 100).roundToInt()}%", shown, 18.sp)
            }
        }
        RoundKey("cd:remote", "Remote", wash, ink, enabled = lit && ctx.pad != null, onClick = onRemote)
    }
}

/** What the open card adds: the volume slider, the apps, the sources and the TV lift. */
@Composable
private fun TvExpanded(ctx: TvCtx, palette: ToneColors, tone: ToneColors, coral: ToneColors, lit: Boolean, lift: EntityState?, entities: Map<String, EntityState>) {
    val p = ctx.tv
    val ink = palette.onContainer
    if (lit) {
        if (p.supports(Feature.VOLUME_SET) || p.supports(Feature.VOLUME_STEP) || p.supports(Feature.VOLUME_MUTE)) {
            TvVolume(ctx, palette, tone, coral, showMute = false)
        }
        val apps = tvApps(ctx.player, ctx.mode, ctx.setup)
        if (apps.isNotEmpty()) {
            Label("Apps", ink)
            TileGrid(apps.map { a -> TvTileData(a.icon, a.name, tvAppIsCurrent(a, ctx.player), false) { ctx.launch(a) } }, tone, ink, 72.dp)
        }
        val sources = p.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val inputs = splitSources(sources).first
        if (inputs.isNotEmpty() && p.supports(Feature.SELECT_SOURCE)) {
            Label("Sources", ink)
            val current = p.str("source")
            TileGrid(tvSourceTiles(p, inputs, ctx.setup).map { t -> TvTileData(t.icon.ifBlank { tvSourceIcon(t.label) }, t.label, t.isCurrent(current, inputs), true) { ctx.call("media_player", "select_source", ctx.tvId, data("source" to t.source)) } }, tone, ink, 72.dp)
        }
    }
    if (lift != null) {
        Label("TV lift", ink)
        TvLift(lift, tone, ink, ctx.call)
    }
}

/** A TV that is off lists the inputs that have a device linked: a tap powers that device on (the TV follows by CEC), and if the TV has not woken a few seconds later it is turned on and the input picked. The tapped tile glows and the card says "Turning on…" until the TV is on. */
@Composable
private fun OffInputs(ctx: TvCtx, tiles: List<TvOffTile>, palette: ToneColors, ink: Color, starting: String?, setStarting: (String?) -> Unit) {
    val scope = rememberCoroutineScope()
    val tvNow by rememberUpdatedState(ctx.tv)
    val litNow by rememberUpdatedState(ctx.tv.state !in setOf("off", "unavailable", "unknown"))
    Label("Sources", ink)
    TileGrid(tiles.map { t ->
        TvTileData(t.icon.ifBlank { tvSourceIcon(t.label) }, t.label, starting == t.label, true, busy = starting == t.label) {
            setStarting(t.label)
            scope.launch {
                // A device linked to the input is started first and the TV follows by CEC; an input with nothing linked just turns the TV on and picks it.
                if (t.entityId.isNotBlank()) {
                    ctx.call(t.domain, "turn_on", t.entityId, data())
                    delay(TV_WAKE_WAIT_MS)
                }
                if (!litNow && tvNow.state in setOf("off", "unavailable", "unknown")) {
                    ctx.call("media_player", "turn_on", ctx.tvId, data())
                    delay(1500)
                    ctx.call("media_player", "select_source", ctx.tvId, data("source" to t.input))
                }
                delay(2000)
                setStarting(null)
            }
        }
    }, palette, ink, 72.dp)
}

/** How long the TV gets to wake by itself (HDMI-CEC) after its device is powered on before it is turned on and the input picked. */
private const val TV_WAKE_WAIT_MS = 6000L

@Composable
private fun Label(text: String, ink: Color) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.7f))
}

/** Mute, then a slider; a TV that can only step volume has its slider walk the keys towards the level you set. On the card the open section has only the slider (the level box above it mutes). */
@Composable
private fun TvVolume(ctx: TvCtx, palette: ToneColors, tone: ToneColors, coral: ToneColors, showMute: Boolean = true) {
    val p = ctx.tv
    val latest by rememberUpdatedState(p)
    val scope = rememberCoroutineScope()
    val ink = palette.onContainer
    val muted = p.attributes.optBoolean("is_volume_muted", false)
    val level = p.num("volume_level")
    val canSet = p.supports(Feature.VOLUME_SET)
    val canStep = p.supports(Feature.VOLUME_STEP)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showMute) RoundKey(volumeIcon(level, muted), if (muted) "Unmute" else "Mute", if (muted) coral.accent else ink.copy(alpha = 0.10f), if (muted) coral.onAccent else ink, enabled = p.supports(Feature.VOLUME_MUTE), iconShift = 4.dp) {
            ctx.call("media_player", "volume_mute", ctx.tvId, data("is_volume_muted" to !muted))
        }
        if ((canSet || canStep) && level != null) {
            var volume by remember(ctx.tvId, level) { mutableStateOf(level.toFloat()) }
            Box(Modifier.weight(1f)) {
                com.churchdrive.uikit.BarSlider(
                    "", "", if (muted) 0f else volume,
                    if (muted) androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(coral.accent, coral.accent))
                    else androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(tone.accent.copy(alpha = 0.35f), tone.accent.copy(alpha = 0.8f))),
                    thumbOnly = false, height = Ui.TileHeight, header = false,
                    onSet = { target ->
                        volume = target
                        if (canSet) ctx.call("media_player", "volume_set", ctx.tvId, data("volume_level" to target.toDouble()))
                        else scope.launch {
                            // Step to the level: press, look at what the TV says, and press again until it is there.
                            var tries = 0
                            while (tries++ < 40) {
                                val now = latest.num("volume_level") ?: break
                                val (up, n) = volumeSteps(now, target.toDouble())
                                if (n == 0) break
                                ctx.call("media_player", if (up) "volume_up" else "volume_down", ctx.tvId, data())
                                delay(160)
                            }
                        }
                    },
                )
                Text(
                    if (muted) "Muted · ${(volume * 100).roundToInt()}%" else "${(volume * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge,
                    color = if (muted) coral.accent else ink, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                )
            }
        }
    }
}

private class TvTileData(val icon: String, val label: String, val selected: Boolean, val showLabel: Boolean, val busy: Boolean = false, val onClick: () -> Unit)

/** Tiles in rows of up to four that share the width (like TileRow, but taller, 72 dp, with the icon above its name). */
@Composable
private fun TileGrid(items: List<TvTileData>, tone: ToneColors, ink: Color, height: Dp, perRow: Int = Ui.TilesPerRow) {
    var index = 0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tileRowSizes(items.size, perRow).forEach { n ->
            val row = items.subList(index, index + n); index += n
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    val fg = if (t.selected) tone.onAccent else ink
                    Box(
                        Modifier.weight(1f).size(height).waitingGlow(t.busy, TileGlow, 18.dp).clip(RoundedCornerShape(18.dp)).background(if (t.selected) tone.accent else ink.copy(alpha = 0.10f)).clickable(onClickLabel = t.label, onClick = t.onClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HaIcon(t.icon, CdVectors.Info, fg, if (t.showLabel) 26.dp else 34.dp)
                            if (t.showLabel) CentredText(t.label, fg, Ui.TileTextStacked)
                        }
                    }
                }
            }
        }
    }
}

/** Raise, Stop and Lower for the bed's TV lift (a cover). */
@Composable
private fun TvLift(lift: EntityState, tone: ToneColors, ink: Color, call: CallService) {
    TileGrid(
        listOf(
            TvTileData("cd:arrow-up", "Raise", lift.state == "opening", true) { call("cover", "open_cover", lift.entityId, data()) },
            TvTileData("cd:stop", "Stop", false, true) { call("cover", "stop_cover", lift.entityId, data()) },
            TvTileData("cd:arrow-down", "Lower", lift.state == "closing", true) { call("cover", "close_cover", lift.entityId, data()) },
        ),
        tone, ink, 64.dp,
    )
}

/** A round or rounded-square key: an icon in a wash (or a strong colour), 48 dp unless [size] says otherwise. */
@Composable
private fun RoundKey(icon: String, label: String, bg: Color, tint: Color, size: Dp = Ui.TileHeight, circle: Boolean = false, enabled: Boolean = true, iconShift: Dp = 0.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(if (circle) CircleShape else KeyShape).background(if (enabled) bg else bg.copy(alpha = bg.alpha * 0.5f))
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { HaIcon(icon, CdVectors.Info, if (enabled) tint else tint.copy(alpha = 0.4f), size * 0.5f, Modifier.offset(x = iconShift)) }
}

// ---- The remote ----

@Composable
fun TvRemote(unit: TvUnit, entities: Map<String, EntityState>, registry: Registry, tone: ToneColors, call: CallService, onClose: () -> Unit) {
    val player = faceOf(unit)
    val pad = tvPadFor(player, registry)
    val mode = unitMode(unit, registry)
    val ctx = TvCtx(player, pad, mode, xboxRemote(entities), call, unit.tv, mediaOf(unit), unit.setup, unit.streamer?.entityId)
    val ink = MaterialTheme.colorScheme.onSurface
    val wash = ink.copy(alpha = 0.10f)
    val coral = toneColors(Tone.Coral)
    var typing by remember { mutableStateOf<String?>(null) }  // null closed; "keyboard" or "mic"
    val maxHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp - 120.dp
    val lit = tvLit(unit)
    PopupWindow(onDismissRequest = onClose, shape = PopupShape.Top) { close ->
        Card(Modifier.statusBarsPadding().padding(top = 64.dp, start = 24.dp, end = 24.dp).heightIn(max = maxHeight)) {
            Box {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    // 1 Header
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToneIconName(if (lit) "cd:television-play" else "cd:television", CdVectors.Info, tone, 44)
                        Column(Modifier.weight(1f)) {
                            Text(unit.tv.friendlyName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(if (lit) tvLine(ctx.media, mode, unit.setup) else tvLine(unit.tv, mode, unit.setup), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        RoundKey(if (lit) "cd:power-unavailable" else "cd:power", if (lit) "Turn off" else "Turn on", wash, ink, enabled = player.state != "unavailable") { call("media_player", if (lit) "turn_off" else "turn_on", ctx.tvId, data()) }
                        RoundKey("cd:close", "Close", Color.Transparent, ink, circle = true, onClick = close)
                    }
                    if (!lit) return@Column
                    // 2 Volume and source
                    RemoteVolume(ctx, tone, coral)
                    RemoteSources(ctx, tone, ink)
                    // 3 Navigation
                    RemoteNavigation(ctx, tone)
                    // 4 Device navigation
                    RemoteDevice(ctx, tone, ink, wash)
                    // 5 Playback
                    RemotePlayback(ctx, tone)
                    // 6 Colours, numbers, keyboard and microphone
                    RemoteNumbers(ctx, tone, ink, onType = { typing = it })
                    // 7 Bed lift
                    tvLiftFor(unit.tv, entities)?.let { lift -> Label("TV lift", ink); TvLift(lift, tone, ink, call) }
                }
                typing?.let { how -> TypeSheet(ctx, how == "mic", tone, Modifier.align(Alignment.BottomCenter)) { typing = null } }
            }
        }
    }
}

@Composable
private fun RemoteVolume(ctx: TvCtx, tone: ToneColors, coral: ToneColors) {
    val p = ctx.tv
    if (!(p.supports(Feature.VOLUME_SET) || p.supports(Feature.VOLUME_STEP) || p.supports(Feature.VOLUME_MUTE))) return
    TvVolume(ctx, TvPalette(tone), tone, coral)
}

/** The remote sits on the app's own surface (not the tone): the ink is the theme's. */
@Composable
private fun TvPalette(tone: ToneColors): ToneColors = tone.copy(onContainer = MaterialTheme.colorScheme.onSurface)

@Composable
private fun RemoteSources(ctx: TvCtx, tone: ToneColors, ink: Color) {
    val p = ctx.tv
    val sources = p.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    val inputs = splitSources(sources).first
    if (inputs.isEmpty() || !p.supports(Feature.SELECT_SOURCE)) return
    val current = p.str("source")
    TileGrid(tvSourceTiles(p, inputs, ctx.setup).map { t -> TvTileData(t.icon.ifBlank { tvSourceIcon(t.label) }, t.label, t.isCurrent(current, inputs), true) { ctx.call("media_player", "select_source", ctx.tvId, data("source" to t.source)) } }, tone, ink, 72.dp)
}

/** The direction pad with OK, and the six numbered round keys beside it: 1 Back, 4 Home, and 2, 3, 5, 6 by device. */
@Composable
private fun RemoteNavigation(ctx: TvCtx, tone: ToneColors) {
    val ink = MaterialTheme.colorScheme.onSurface
    val wash = ink.copy(alpha = 0.10f)
    val side = sideKeys(ctx.mode)
    val xboxless = ctx.mode == TvMode.Xbox && ctx.xbox == null
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pad = minOf(192.dp, maxWidth - 112.dp - 32.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundKey("cd:back", "Back", wash, ink, circle = true) { ctx.key("BACK") }
                SideSlot(side[0], ctx, wash, ink)
                SideSlot(side[1], ctx, wash, ink)
            }
            Box(Modifier.size(pad).clip(CircleShape).background(wash)) {
                Box(Modifier.align(Alignment.TopCenter)) { PadChevron("cd:chevron-up", "Up", 0f) { ctx.key("DPAD_UP") } }
                Box(Modifier.align(Alignment.BottomCenter)) { PadChevron("cd:chevron-up", "Down", 180f) { ctx.key("DPAD_DOWN") } }
                Box(Modifier.align(Alignment.CenterStart)) { PadChevron("cd:chevron-up", "Left", 270f) { ctx.key("DPAD_LEFT") } }
                Box(Modifier.align(Alignment.CenterEnd)) { PadChevron("cd:chevron-up", "Right", 90f) { ctx.key("DPAD_RIGHT") } }
                Box(Modifier.align(Alignment.Center).size(pad * 0.34f).clip(CircleShape).background(tone.accent).clickable(onClickLabel = "OK") { ctx.key("DPAD_CENTER") }, contentAlignment = Alignment.Center) {
                    CentredText("OK", tone.onAccent, 16.sp)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundKey("cd:home", "Home", wash, ink, circle = true) { ctx.key("HOME") }
                SideSlot(side[2], ctx, wash, ink)
                SideSlot(side[3], ctx, wash, ink)
            }
        }
    }
    if (xboxless) Text("Xbox keys need the Xbox in Home Assistant; the TV's own keys are sent instead.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PadChevron(icon: String, label: String, degrees: Float, onClick: () -> Unit) {
    Box(Modifier.size(Ui.TileHeight).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        HaIcon(icon, CdVectors.Info, MaterialTheme.colorScheme.onSurface, 28.dp, Modifier.rotate(degrees))
    }
}

/** A numbered slot: its key, or an empty dashed circle where this device has nothing for it. */
@Composable
private fun SideSlot(key: TvKey?, ctx: TvCtx, wash: Color, ink: Color) {
    if (key != null) RoundKey(key.icon, key.label, wash, ink, circle = true) { ctx.key(key) }
    else Box(Modifier.size(Ui.TileHeight).clip(CircleShape).background(ink.copy(alpha = 0.04f)))
}

/** Device navigation: Google TV and TV have subtitles and the apps; an Xbox has its button and A B X Y; an LG has its apps. */
@Composable
private fun RemoteDevice(ctx: TvCtx, tone: ToneColors, ink: Color, wash: Color) {
    val p = ctx.player
    when (ctx.mode) {
        TvMode.Xbox -> {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).size(Ui.TileHeight).clip(KeyShape).background(tone.accent).clickable(onClickLabel = "Xbox") { ctx.key("HOME") }, contentAlignment = Alignment.Center) { HaIcon("si:xbox", CdVectors.Info, tone.onAccent, 24.dp) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("A" to "BUTTON_A", "B" to "BUTTON_B", "X" to "BUTTON_X", "Y" to "BUTTON_Y").forEach { (l, k) ->
                    Box(Modifier.size(Ui.TileHeight).clip(CircleShape).background(wash).clickable(onClickLabel = l) { ctx.key(k) }, contentAlignment = Alignment.Center) { CentredText(l, ink, 18.sp) }
                }
            }
        }
        else -> {
            val apps = tvApps(p, ctx.mode, ctx.setup)
            val items = mutableListOf<TvTileData>()
            if (ctx.mode == TvMode.Tv && ctx.pad is TvPad.Remote) items += TvTileData("cd:subtitles", "Subtitles", false, true) { ctx.key("CAPTIONS") }
            if (ctx.mode == TvMode.Tv && ctx.pad is TvPad.Remote) items += TvTileData("cd:television-play", "Guide", false, true) { ctx.key("GUIDE") }
            apps.forEach { a -> items += TvTileData(a.icon, a.name, tvAppIsCurrent(a, p), false) { ctx.launch(a) } }
            if (items.isNotEmpty()) TileGrid(items, tone, ink, 72.dp)
        }
    }
}

/** The timeline, then Previous, back, Play/Pause, forward and Next as round keys; the keys the TV cannot do are left out. */
@Composable
private fun RemotePlayback(ctx: TvCtx, tone: ToneColors) {
    val p = ctx.media
    val ink = MaterialTheme.colorScheme.onSurface
    val wash = ink.copy(alpha = 0.10f)
    NowPlaying(p)
    val line = timelineOf(p, ctx.mode)
    val style = skipStyle(ctx.mode, tvApp(p))
    if (line == Timeline.Position) PositionLine(p, tone, ctx.call)
    if (line == Timeline.Live) Text("Live", style = MaterialTheme.typography.labelLarge, color = tone.accent, modifier = Modifier.fillMaxWidth())
    if (ctx.mode == TvMode.Xbox) return
    val canPlay = p.supports(Feature.PAUSE) || p.supports(Feature.PLAY)
    if (!canPlay && !p.supports(Feature.PREVIOUS) && !p.supports(Feature.NEXT)) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        if (p.supports(Feature.PREVIOUS)) RoundKey("cd:skip-previous", "Previous", wash, ink, circle = true) { ctx.call("media_player", "media_previous_track", ctx.mediaId, data()) }
        when (style) {
            SkipStyle.Seconds -> RoundKey("cd:replay-10", "Back 10 seconds", wash, ink, circle = true) { skipBy(ctx, -10.0) }
            SkipStyle.Rewind -> RoundKey("cd:rewind", "Rewind", wash, ink, circle = true) { ctx.rewind() }
            SkipStyle.None -> {}
        }
        if (canPlay) RoundKey(if (p.state == "playing") "cd:pause" else "cd:play", if (p.state == "playing") "Pause" else "Play", tone.accent, tone.onAccent, size = 64.dp, circle = true) { ctx.call("media_player", "media_play_pause", ctx.mediaId, data()) }
        when (style) {
            SkipStyle.Seconds -> RoundKey("cd:forward-10", "Forward 10 seconds", wash, ink, circle = true) { skipBy(ctx, 10.0) }
            SkipStyle.Rewind -> RoundKey("cd:fast-forward", "Fast-forward", wash, ink, circle = true) { ctx.fastForward() }
            SkipStyle.None -> {}
        }
        if (p.supports(Feature.NEXT)) RoundKey("cd:skip-next", "Next", wash, ink, circle = true) { ctx.call("media_player", "media_next_track", ctx.mediaId, data()) }
    }
}

/** 10 seconds on: move the position when the player can be moved, else the arrow key (the streaming apps jump 10 seconds on it). */
private fun skipBy(ctx: TvCtx, seconds: Double) {
    val p = ctx.media
    val pos = p.num("media_position")
    if (pos != null && p.supports(Feature.SEEK)) ctx.call("media_player", "media_seek", ctx.mediaId, data("seek_position" to (pos + seconds).coerceAtLeast(0.0)))
    else ctx.key(if (seconds < 0) "DPAD_LEFT" else "DPAD_RIGHT")
}

/** What is playing: the title, and the channel or artist under it. */
@Composable
private fun NowPlaying(p: EntityState) {
    val title = p.str("media_title")?.takeIf { it.isNotBlank() } ?: return
    val by = listOfNotNull(p.str("media_artist"), p.str("app_name")).filter { it.isNotBlank() }.distinct().joinToString(" · ")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
        if (by.isNotBlank()) Text(by, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** The timeline: a thin pill track with a round handle, the time gone on the left under it and the time left on the right. */
@Composable
private fun PositionLine(player: EntityState, tone: ToneColors, call: CallService) {
    val duration = player.num("media_duration")?.takeIf { it > 0 } ?: return
    val now by produceState(System.currentTimeMillis(), player.state) { while (true) { value = System.currentTimeMillis(); delay(1000) } }
    val position = mediaPositionSeconds(player, now) ?: return
    val ink = MaterialTheme.colorScheme.onSurface
    var drag by remember { mutableStateOf<Float?>(null) }
    var width by remember { mutableStateOf(1) }
    val fraction = drag ?: (position / duration).toFloat().coerceIn(0f, 1f)
    val density = LocalDensity.current
    val enabled = player.supports(Feature.SEEK)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.fillMaxWidth().height(28.dp).onSizeChanged { width = it.width.coerceAtLeast(1) }
                .pointerInput(enabled, duration) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { o -> call("media_player", "media_seek", player.entityId, data("seek_position" to (o.x / size.width).coerceIn(0f, 1f).toDouble() * duration)) }
                }
                .pointerInput(enabled, duration) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onDrag = { c, _ -> drag = (c.position.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { drag?.let { call("media_player", "media_seek", player.entityId, data("seek_position" to it.toDouble() * duration)) }; drag = null },
                        onDragCancel = { drag = null },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(ink.copy(alpha = 0.14f)))
            Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(CircleShape).background(tone.accent))
            val handle = 22.dp
            val x = with(density) { (width * fraction).toDp() } - handle / 2
            Box(Modifier.offset(x = x.coerceAtLeast(0.dp)).size(handle).clip(CircleShape).background(tone.accent))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(clockText(position), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("-" + clockText((duration - position).coerceAtLeast(0.0)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Four colour keys over a number pad (a TV channel only); then the keyboard and the microphone, beside the 0 or on their own. */
@Composable
private fun RemoteNumbers(ctx: TvCtx, tone: ToneColors, ink: Color, onType: (String) -> Unit) {
    val wash = ink.copy(alpha = 0.10f)
    val numbers = showNumbers(ctx.mode, ctx.player)
    val keyboard = canType(ctx.pad, ctx.mode)
    val mic = canDictate(ctx.pad, ctx.mode)
    if (!numbers && !keyboard && !mic) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (numbers) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Color(0xFFEF6B6B) to "PROG_RED", Color(0xFF5FC98A) to "PROG_GREEN", Color(0xFFF2D45C) to "PROG_YELLOW", Color(0xFF5B9BF0) to "PROG_BLUE").forEach { (c, k) ->
                    Box(Modifier.weight(1f).size(Ui.TileHeight).clip(KeyShape).background(c).clickable(onClickLabel = k.removePrefix("PROG_").lowercase()) { ctx.key(k) })
                }
            }
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d -> NumberKey(d, wash, ink, Modifier.weight(1f)) { ctx.key(d) } }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (keyboard) RoundKey("cd:keyboard", "Keyboard", wash, ink, Ui.TileHeight) { onType("keyboard") } else Spacer(Modifier.weight(1f))
                NumberKey("0", wash, ink, Modifier.weight(1f)) { ctx.key("0") }
                if (mic) RoundKey("cd:mic", "Microphone", wash, ink, Ui.TileHeight) { onType("mic") } else Spacer(Modifier.weight(1f))
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (keyboard) Box(Modifier.weight(1f).size(Ui.TileHeight).clip(KeyShape).background(wash).clickable(onClickLabel = "Keyboard") { onType("keyboard") }, contentAlignment = Alignment.Center) { HaIcon("cd:keyboard", CdVectors.Info, ink, 24.dp) }
                if (mic) Box(Modifier.weight(1f).size(Ui.TileHeight).clip(KeyShape).background(wash).clickable(onClickLabel = "Microphone") { onType("mic") }, contentAlignment = Alignment.Center) { HaIcon("cd:mic", CdVectors.Info, ink, 24.dp) }
            }
        }
    }
}

@Composable
private fun NumberKey(digit: String, wash: Color, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.size(Ui.TileHeight).clip(KeyShape).background(wash).clickable(onClickLabel = digit, onClick = onClick), contentAlignment = Alignment.Center) { CentredText(digit, ink, 20.sp) }
}

/** The keyboard (or the microphone) sheet over the bottom of the remote: what is typed goes to the TV as you type. */
@Composable
private fun TypeSheet(ctx: TvCtx, listen: Boolean, tone: ToneColors, modifier: Modifier, onDone: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    var listening by remember { mutableStateOf(listen) }
    fun change(new: String) { val (del, add) = typedChange(text, new); ctx.delete(del); ctx.type(add); text = new }
    Dictation(listening, onText = { change(it) }, onEnd = { listening = false })
    LaunchedEffect(Unit) { if (!listen) focus.requestFocus() }
    Column(
        modifier.fillMaxWidth().imePadding().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (listening) "Listening…" else "Type on the TV", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Box(Modifier.clip(CircleShape).background(tone.accent).clickable(onClickLabel = "Done", onClick = onDone).padding(horizontal = 20.dp, vertical = 10.dp)) { CentredText("Done", tone.onAccent, 14.sp) }
        }
        Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f)).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                text, { change(it) }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                textStyle = TextStyle(color = ink, fontSize = 16.sp), cursorBrush = SolidColor(tone.accent),
            )
        }
    }
}

/** Phone speech to text: while [active] the recogniser listens and hands over what it hears (a partial result at a time); [onEnd] when it stops. */
@Composable
private fun Dictation(active: Boolean, onText: (String) -> Unit, onEnd: () -> Unit) {
    val context = LocalContext.current
    val say by rememberUpdatedState(onText)
    val end by rememberUpdatedState(onEnd)
    var allowed by remember { mutableStateOf(androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { allowed = it; if (!it) end() }
    LaunchedEffect(active) { if (active && !allowed) ask.launch(android.Manifest.permission.RECORD_AUDIO) }
    DisposableEffect(active, allowed) {
        if (!active || !allowed || !android.speech.SpeechRecognizer.isRecognitionAvailable(context)) { if (active && allowed) end(); return@DisposableEffect onDispose { } }
        val recogniser = android.speech.SpeechRecognizer.createSpeechRecognizer(context)
        recogniser.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { end() }
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
            override fun onPartialResults(partialResults: android.os.Bundle?) { partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { say(it) } }
            override fun onResults(results: android.os.Bundle?) { results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { say(it) }; end() }
        })
        recogniser.startListening(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
        onDispose { recogniser.destroy() }
    }
}
