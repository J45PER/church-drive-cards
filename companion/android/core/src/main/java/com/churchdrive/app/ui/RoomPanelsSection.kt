package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.churchdrive.uikit.BarSlider
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun colourOfHex(hex: String): Color = hexToArgb(hex)?.let { Color(it) } ?: Color(0xFF00674F.toInt())

/** The house's rooms as (id, name), from Home Assistant's area list. */
suspend fun HaApi.rooms(): List<Pair<String, String>> {
    val list = ask("config/area_registry/list", JSONObject()) as? JSONArray ?: return emptyList()
    return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.map { it.optString("area_id") to it.optString("name") }.sortedBy { it.second.lowercase() }
}

/**
 * One room panel's page: its name, room, colour, cards, scenes, screen and alerts. Home Assistant keeps it all; each change is saved
 * as it is made. Opened from Customise on the panel's card in the Satellites app, for administrators. [head] is the top of the card (which panel,
 * and Preview) and [done] its closing button, both drawn by the app.
 */
@Composable
fun RoomPanelEditor(
    api: HaApi, panelId: String, onClose: () -> Unit,
    head: @Composable (RoomPanel, ToneColors) -> Unit, done: @Composable (close: () -> Unit) -> Unit,
) {
    var list by remember { mutableStateOf<RoomPanelList?>(null) }
    var rooms by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    /** Runs one command; a result that is the whole list replaces the one shown. */
    fun send(type: String, params: JSONObject, done: () -> Unit = {}) {
        scope.launch {
            val result = api.ask(type, params)
            if (result == null) problem = "The house didn't save that${api.lastErrorCode?.let { " ($it)" }.orEmpty()}."
            else {
                problem = null
                list = RoomPanelsData.parse(result) ?: RoomPanelsData.parse(api.ask("church_drive/room_panels", JSONObject())) ?: list
                done()
            }
        }
    }

    LaunchedEffect(Unit) {
        list = RoomPanelsData.parse(api.ask("church_drive/room_panels", JSONObject()))
        rooms = api.rooms()
    }

    val found = list ?: return
    found.panels.firstOrNull { it.id == panelId }?.let { panel ->
        RoomPanelPage(api, panel, found.colours, rooms, problem, ::send, onClose, head, done)
    }
}

@Composable
private fun RoomPanelPage(
    api: HaApi, p: RoomPanel, colours: List<RoomColour>, rooms: List<Pair<String, String>>, problem: String?,
    send: (String, JSONObject, () -> Unit) -> Unit, onBack: () -> Unit,
    head: @Composable (RoomPanel, ToneColors) -> Unit, done: @Composable (close: () -> Unit) -> Unit,
) {
    var offer by remember(p.area) { mutableStateOf<RoomOffer?>(null) }
    var looks by remember { mutableStateOf(SceneLooks.Empty) }
    var lightsFor by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Int?>(null) }
    var newColour by remember { mutableStateOf(false) }
    var name by remember(p.name) { mutableStateOf(p.name) }
    LaunchedEffect(p.area) { offer = RoomPanelsData.parseRoom(api.ask("church_drive/room_panels/room", JSONObject().put("area", p.area))) }
    LaunchedEffect(Unit) { looks = SceneLooks.parse(api.ask("church_drive/library", JSONObject()), null) }

    fun set(settings: JSONObject) = send("church_drive/room_panels/set", JSONObject().put("panel", p.id).put("settings", settings)) {}
    fun setItems(items: List<RoomCard>) = set(JSONObject().put("items", RoomPanelsData.itemsJson(items)))
    fun setScreen(key: String, value: Any) = set(JSONObject().put("screen", JSONObject().put(key, value)))

    fun keepName() {
        val typed = name.trim()
        // Asked for directly, not through [send]: the card may be closing, which would stop a waiting command before it left.
        if (typed.isEmpty()) name = p.name
        else if (typed != p.name) api.request("church_drive/room_panels/set", JSONObject().put("panel", p.id).put("settings", JSONObject().put("name", typed))) {}
    }
    val close = { keepName(); onBack() }

    // A page, not a floating card: its cards need the screen's width, and a card this long couldn't be scrolled to its end.
    FullPage(p.name, close) {
        head(p, toneColors(Tone.Grey))
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }

        Group("Name and room") { tone ->
            WashField(
                name, { name = it.take(40) }, "Name", tone, imeAction = ImeAction.Done, onImeAction = ::keepName,
                trailing = if (name.trim() != p.name) ({ HaIcon("mdi:check", Icons.Filled.Check, tone.onContainer, 22.dp, Modifier.clickable(onClickLabel = "Keep the name", onClick = ::keepName)) }) else null,
            )
            AppDropdown(rooms.firstOrNull { it.first == p.area }?.second ?: "Choose a room", rooms.map { it.second },
                { picked -> rooms.firstOrNull { it.second == picked }?.let { set(JSONObject().put("area", it.first)) } }, tone, label = "Room")
        }

        Group("Colour") { tone ->
            Swatches(colours, p.colour, tone) { set(JSONObject().put("colour", it)) }
            val own = colours.firstOrNull { it.name == p.colour && !it.builtin }
            TileRow(
                listOfNotNull(
                    TileItem("mdi:plus", "New colour", false) { newColour = true },
                    own?.let { TileItem("mdi:delete-outline", "Delete ${it.name}", false) { send("church_drive/room_panels/colour_delete", JSONObject().put("name", it.name)) {} } },
                ),
                tone, tone.onContainer,
            )
            Box(Modifier.fillMaxWidth().height(Ui.TileHeight).clip(Ui.TileShape).background(colourOfHex(colours.firstOrNull { it.name == p.colour }?.hex ?: "")))
        }

        val pages = RoomPanelsData.pages(p.items)
        Group(if (pages.size == 1) "Home page" else "Home page (${pages.size} pages)") { tone ->
            var at = 0
            pages.forEachIndexed { n, page ->
                if (pages.size > 1) Text("Page ${n + 1}", style = MaterialTheme.typography.labelLarge, color = tone.onContainer)
                page.forEach { card ->
                    val i = at++
                    if (renaming == i && card.type == "slider") RenameSlider(card.name, tone) { name ->
                        renaming = null
                        if (name != card.name) setItems(p.items.mapIndexed { k, c -> if (k == i) c.copy(name = name) else c })
                    } else CardName(card, offer?.lights.orEmpty(), tone, onRename = if (card.type == "slider") ({ renaming = i }) else null)
                    TileRow(
                        listOfNotNull(
                            TileItem("mdi:arrow-up", "Move up", false, showLabel = false) { setItems(RoomPanelsData.move(p.items, i, -1)) },
                            TileItem("mdi:arrow-down", "Move down", false, showLabel = false) { setItems(RoomPanelsData.move(p.items, i, 1)) },
                            if (card.type == "slider") TileItem("mdi:lightbulb-outline", "Choose lights", false, showLabel = false) { lightsFor = i } else null,
                            TileItem("mdi:delete-outline", "Remove", false, showLabel = false) { setItems(p.items.filterIndexed { k, _ -> k != i }) },
                        ),
                        tone, tone.onContainer,
                    )
                }
            }
            if (offer != null) TileRow(listOf(TileItem("mdi:plus", "Add entities", false) { adding = true }), tone, tone.onContainer)
        }

        Group("Scenes (${p.scenes.size} of ${RoomPanelsData.MaxScenes})") { tone ->
            val all = looks.library.values.toList()
            val chosen = p.scenes.mapNotNull { key -> all.firstOrNull { it.key == key }?.name }
            AppMultiDropdown(
                chosen.joinToString().ifEmpty { "Choose scenes" }, null, all.map { it.name }, chosen.toSet(),
                onToggle = { picked ->
                    all.firstOrNull { it.name == picked }?.let { s ->
                        send("church_drive/room_panels/scenes", JSONObject().put("area", p.area).put("scenes", JSONArray(RoomPanelsData.toggleScene(p.scenes, s.key)))) {}
                    }
                },
                onEveryone = {}, tone = tone, label = "Scenes",
            )
        }

        Group("Screen") { tone ->
            BarSlider(
                "Brightness", "${p.brightness}%", p.brightness / 100f,
                Brush.horizontalGradient(listOf(tone.accent.copy(alpha = 0.35f), tone.accent.copy(alpha = 0.9f))), thumbOnly = false,
                snap = { f -> Math.round(f * 100).coerceIn(10, 100) / 100f }, valueOf = { f -> "${Math.round(f * 100).coerceIn(10, 100)}%" },
                onSet = { f -> setScreen("brightness", Math.round(f * 100).coerceIn(10, 100)) },
            )
            Text("Idle screen after", style = MaterialTheme.typography.bodyLarge, color = tone.onContainer)
            TileRow(listOf(30 to "30 s", 60 to "1 min", 300 to "5 min").map { (s, label) -> TileItem("mdi:timer-outline", label, p.idleSeconds == s) { setScreen("idle_s", s) } }, tone, tone.onContainer)
            Setting("Night dim", tone, p.nightDim) { setScreen("night_dim", it) }
            if (p.nightDim) {
                TimeTile("From", p.nightFrom, tone) { setScreen("night_from", it) }
                TimeTile("To", p.nightTo, tone) { setScreen("night_to", it) }
            }
        }

        Group("Alerts") { tone ->
            listOf("airer" to "Airer left on", "lights" to "Lights left on", "cold" to "Room getting cold").forEach { (key, label) ->
                Setting(label, tone, p.alerts[key] == true) { on -> set(JSONObject().put("alerts", JSONObject().put(key, on))) }
            }
        }

        done(close)
    }

    lightsFor?.let { i ->
        val card = p.items.getOrNull(i)
        if (card != null) SliderLights(card, offer?.lights.orEmpty(), onDismiss = { lightsFor = null }) { edited ->
            setItems(p.items.mapIndexed { k, c -> if (k == i) edited else c })
            lightsFor = null
        }
    }
    val room = offer
    if (adding && room != null) AddEntities(room, p.items, onDismiss = { adding = false }) { added ->
        adding = false
        setItems(p.items + added)
    }
    if (newColour) NewRoomColour(onDismiss = { newColour = false }) { name, hex ->
        send("church_drive/room_panels/colour", JSONObject().put("name", name).put("hex", hex)) {
            set(JSONObject().put("colour", name.trim()))
            newColour = false
        }
    }
}

@Composable
private fun Group(title: String, body: @Composable ColumnScope.(ToneColors) -> Unit) {
    val grey = toneColors(Tone.Grey)
    ToneCard(null) { ink, _ ->
        Text(title, style = MaterialTheme.typography.titleMedium, color = ink)
        body(grey.copy(onContainer = ink, accent = Color(0xFF5C6BC0), onAccent = Color.White))  // the panels' indigo
    }
}

@Composable
private fun Setting(label: String, tone: ToneColors, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = tone.onContainer)
        AppSwitch(on, onChange, tone = tone)
    }
}

/** The saved colours, three to a row, each with its colour beside its name; the chosen one is filled. */
@Composable
private fun Swatches(colours: List<RoomColour>, chosen: String, tone: ToneColors, onPick: (String) -> Unit) {
    var next = 0
    Column(verticalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
        tileRowSizes(colours.size, 3).forEach { size ->
            val row = colours.subList(next, next + size)
            next += size
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
                row.forEach { c ->
                    val on = c.name == chosen
                    Row(
                        Modifier.weight(1f).height(Ui.TileHeight).clip(Ui.TileShape).background(if (on) tone.accent else tone.onContainer.copy(alpha = 0.10f))
                            .clickable(onClickLabel = "${c.name} background") { onPick(c.name) },
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(colourOfHex(c.hex)))
                        CentredText(c.name, if (on) tone.onAccent else tone.onContainer, Ui.TileText)
                    }
                }
            }
        }
    }
}

/** A card's name, with a pencil when it can be renamed, and what it is. */
@Composable
private fun CardName(card: RoomCard, lights: List<Pair<String, String>>, tone: ToneColors, onRename: (() -> Unit)?) {
    Column {
        Row(
            if (onRename != null) Modifier.clip(Ui.TileShape).clickable(onClickLabel = "Rename ${card.name}", onClick = onRename) else Modifier,
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(RoomPanelsData.title(card), style = MaterialTheme.typography.titleMedium, color = tone.onContainer)
            if (onRename != null) HaIcon("mdi:pencil-outline", Icons.Filled.Edit, tone.onContainer, 20.dp)
        }
        Text(RoomPanelsData.describe(card, lights), style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.7f))
    }
}

/** A slider's name being typed in place; the keyboard's Done keeps it. */
@Composable
private fun RenameSlider(current: String, tone: ToneColors, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    val done = { onDone(name.trim().ifEmpty { current }) }
    WashField(
        name, { name = it.take(24) }, "Name", tone, imeAction = ImeAction.Done, onImeAction = done,
        trailing = { HaIcon("mdi:check", Icons.Filled.Check, tone.onContainer, 22.dp, Modifier.clickable(onClickLabel = "Keep the name", onClick = done)) },
    )
}

/**
 * What can go on the panel, one kind at a time from the drop-down: lights ticked together make one slider; the airer, a thermostat or a
 * device's health line is a card of its own.
 */
@Composable
private fun AddEntities(room: RoomOffer, items: List<RoomCard>, onDismiss: () -> Unit, onAdd: (List<RoomCard>) -> Unit) {
    var picked by remember { mutableStateOf(emptySet<String>()) }
    var others by remember { mutableStateOf(emptyList<RoomCard>()) }
    var name by remember { mutableStateOf("") }
    val groups = RoomPanelsData.groups(room)
    var group by remember { mutableStateOf(groups.firstOrNull() ?: "Lights") }
    AppDialog(onDismiss) { tone ->
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Add entities", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        AppDropdown(group, groups, { group = it }, tone, label = "Type")
        TileRow(
            if (group == "Lights") room.lights.map { (id, label) ->
                TileItem("cd:bulb-off", label, id in picked) { picked = if (id in picked) picked - id else picked + id }
            } else room.cards.filter { it.group == group }.map { card ->
                val there = RoomPanelsData.has(items, card)
                TileItem(RoomPanelsData.icon(card), if (there) "${RoomPanelsData.title(card)} · on the panel" else RoomPanelsData.title(card), there || card in others) {
                    if (!there) others = if (card in others) others - card else others + card
                }
            },
            tone, tone.onContainer, perRow = 1,
        )
        if (picked.isNotEmpty()) {
            Text(
                "Name of the new slider (${picked.size} ${if (picked.size == 1) "light" else "lights together"})",
                style = MaterialTheme.typography.bodySmall, color = tone.onContainer,
            )
            WashField(name, { name = it.take(24) }, "Name", tone, placeholder = "Lights")
        }
        DialogButtons(tone, onCancel = onDismiss, okLabel = "Add", onOk = if (picked.isNotEmpty() || others.isNotEmpty()) ({
            onAdd(RoomPanelsData.added(room.lights.map { it.first }.filter { it in picked }, name, false, others))
        }) else null)
      }
    }
}

/** The lights a slider works. */
@Composable
private fun SliderLights(card: RoomCard, lights: List<Pair<String, String>>, onDismiss: () -> Unit, onSave: (RoomCard) -> Unit) {
    var picked by remember { mutableStateOf(card.lights.toSet()) }
    AppDialog(onDismiss) { tone ->
        Text("Choose lights", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        TileRow(
            lights.map { (id, label) -> TileItem("mdi:lightbulb-outline", label, id in picked) { picked = if (id in picked) picked - id else picked + id } },
            tone, tone.onContainer, perRow = 1,
        )
        DialogButtons(tone, onCancel = onDismiss, okLabel = "Save") { onSave(card.copy(lights = lights.map { it.first }.filter { it in picked })) }
    }
}

/** Pick a new room colour, see it, name it and save it to the house's list. */
@Composable
private fun NewRoomColour(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var hs by remember { mutableStateOf(165.0 to 100.0) }
    var depth by remember { mutableStateOf(0.6f) }
    var name by remember { mutableStateOf("") }
    val rgb = hsToRgb(hs.first, hs.second)
    val full = Color(rgb[0], rgb[1], rgb[2])
    val shade = Color(full.red * depth, full.green * depth, full.blue * depth)
    val hex = "#%02X%02X%02X".format((shade.red * 255).toInt(), (shade.green * 255).toInt(), (shade.blue * 255).toInt())
    AppDialog(onDismiss) { tone ->
        Text("New colour", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        HsWheel(hs) { hs = it }
        BarSlider(
            "Depth", "${Math.round(depth * 100)}%", depth, Brush.horizontalGradient(listOf(full.copy(alpha = 0.35f), full)), thumbOnly = false,
            snap = { f -> f.coerceIn(0.2f, 1f) }, valueOf = { f -> "${Math.round(f * 100)}%" }, onSet = { depth = it.coerceIn(0.2f, 1f) },
        )
        Box(Modifier.fillMaxWidth().height(Ui.TileHeight).clip(Ui.TileShape).background(shade))
        WashField(name, { name = it.take(16) }, "Name", tone, placeholder = "Name this colour")
        DialogButtons(tone, onCancel = onDismiss, okLabel = "Save to list", onOk = if (name.isNotBlank()) ({ onSave(name, hex) }) else null)
    }
}
