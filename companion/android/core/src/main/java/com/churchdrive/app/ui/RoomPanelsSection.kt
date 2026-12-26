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
 * The room panels (the small wall panels that control one room): add one, and set what it shows, its colour, its room's scenes, its screen
 * and its alerts. Home Assistant keeps it all; each change is saved as it is made. Shown under the voice wall panels, for administrators.
 */
@Composable
fun RoomPanelsSection(api: HaApi) {
    var list by remember { mutableStateOf<RoomPanelList?>(null) }
    var rooms by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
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

    val found = list ?: return // A house without room panel support yet shows nothing here.
    val grey = toneColors(Tone.Grey)

    ToneSectionHeader("Room panels", CdVectors.Info, Tone.Indigo, found.panels.size.takeIf { it > 0 }?.let { if (it == 1) "1 panel" else "$it panels" })
    found.panels.forEach { p ->
        ToneCard(null, onClick = { open = p.id }) { ink, soft ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(colourOfHex(found.colours.firstOrNull { it.name == p.colour }?.hex ?: "")))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1)
                    Text(rooms.firstOrNull { it.first == p.area }?.second ?: "No room", style = MaterialTheme.typography.bodySmall, color = soft)
                }
            }
        }
    }
    TileRow(listOf(TileItem("mdi:plus", "Add a room panel", false) { adding = true }), grey, grey.onContainer)
    problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }

    if (adding) AddRoomPanel(rooms, found.colours.map { it.name }, onDismiss = { adding = false }) { code, name, area, colour ->
        adding = false
        scope.launch {
            val result = api.ask("church_drive/room_panels/pair", RoomPanelsData.pairFields(code, name, area, colour))
            if (result == null) problem = RoomPanelsData.pairError(api.lastErrorCode)
            else {
                problem = null
                list = RoomPanelsData.parse(result) ?: list
                open = (result as? JSONObject)?.optString("panel")
            }
        }
    }

    found.panels.firstOrNull { it.id == open }?.let { panel ->
        RoomPanelPage(api, panel, found.colours, rooms, problem, ::send, onBack = { open = null })
    }
}

@Composable
private fun AddRoomPanel(rooms: List<Pair<String, String>>, colours: List<String>, onDismiss: () -> Unit, onAdd: (String, String, String, String) -> Unit) {
    var colour by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var area by remember { mutableStateOf<Pair<String, String>?>(null) }
    AppDialog(onDismiss) { tone ->
        Text("Add a room panel", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        Text("Type the code on its screen, or scan it from the Add tab.", style = MaterialTheme.typography.bodyMedium, color = tone.onContainer)
        WashField(code, { code = it.filter(Char::isDigit).take(6) }, "Code", tone, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        AppDropdown(area?.second ?: "Choose a room", rooms.map { it.second }, { picked -> area = rooms.firstOrNull { it.second == picked } }, tone, label = "Room")
        AppDropdown(colour.ifEmpty { "Choose a colour" }, colours, { colour = it }, tone, label = "Colour")
        WashField(name, { name = it.take(40) }, "Name (optional)", tone, placeholder = area?.let { "${it.second} panel" } ?: "Office panel")
        val ready = code.length == 6 && area != null && colour.isNotEmpty()
        DialogButtons(tone, onCancel = onDismiss, okLabel = "Add", onOk = if (ready) ({ onAdd(code, name, area!!.first, colour) }) else null)
    }
}

@Composable
private fun RoomPanelPage(
    api: HaApi, p: RoomPanel, colours: List<RoomColour>, rooms: List<Pair<String, String>>, problem: String?,
    send: (String, JSONObject, () -> Unit) -> Unit, onBack: () -> Unit,
) {
    var offer by remember(p.area) { mutableStateOf<RoomOffer?>(null) }
    var looks by remember { mutableStateOf(SceneLooks.Empty) }
    var lightsFor by remember { mutableStateOf<Int?>(null) }
    var newColour by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    LaunchedEffect(p.area) { offer = RoomPanelsData.parseRoom(api.ask("church_drive/room_panels/room", JSONObject().put("area", p.area))) }
    LaunchedEffect(Unit) { looks = SceneLooks.parse(api.ask("church_drive/library", JSONObject()), null) }

    fun set(settings: JSONObject) = send("church_drive/room_panels/set", JSONObject().put("panel", p.id).put("settings", settings)) {}
    fun setItems(items: List<RoomCard>) = set(JSONObject().put("items", RoomPanelsData.itemsJson(items)))
    fun setScreen(key: String, value: Any) = set(JSONObject().put("screen", JSONObject().put(key, value)))

    FullPage(p.name, onBack) {
        val grey = toneColors(Tone.Grey)
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }

        Group("Room") { tone ->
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
                    Text(RoomPanelsData.title(card), style = MaterialTheme.typography.titleMedium, color = tone.onContainer)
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
            val room = offer
            if (room != null) {
                val missing = room.cards.filter { c -> p.items.none { it.type == c.type && it.entity == c.entity } }
                TileRow(
                    listOfNotNull(
                        if (room.lights.isNotEmpty()) TileItem("mdi:lightbulb-outline", "Add lights", false) { setItems(p.items + RoomCard("slider", "Lights")) } else null,
                    ) + missing.map { c -> TileItem("mdi:plus", "Add ${RoomPanelsData.title(c)}", false) { setItems(p.items + c.copy(name = "")) } },
                    tone, tone.onContainer, perRow = 2,
                )
            }
        }

        Group("Scenes (${p.scenes.size} of ${RoomPanelsData.MaxScenes})") { tone ->
            TileRow(
                looks.library.values.map { s ->
                    TileItem(looks.icon(s.key, s.name) ?: "mdi:palette", s.name, s.key in p.scenes) {
                        send("church_drive/room_panels/scenes", JSONObject().put("area", p.area).put("scenes", JSONArray(RoomPanelsData.toggleScene(p.scenes, s.key)))) {}
                    }
                },
                tone, tone.onContainer, perRow = 3,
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

        TileRow(listOf(TileItem("mdi:delete-outline", "Remove panel", false) { removing = true }), grey, grey.onContainer)
    }

    lightsFor?.let { i ->
        val card = p.items.getOrNull(i)
        if (card != null) SliderLights(card, offer?.lights.orEmpty(), onDismiss = { lightsFor = null }) { edited ->
            setItems(p.items.mapIndexed { k, c -> if (k == i) edited else c })
            lightsFor = null
        }
    }
    if (newColour) NewRoomColour(onDismiss = { newColour = false }) { name, hex ->
        send("church_drive/room_panels/colour", JSONObject().put("name", name).put("hex", hex)) {
            set(JSONObject().put("colour", name.trim()))
            newColour = false
        }
    }
    if (removing) AppDialog({ removing = false }) { tone ->
        Text("Remove ${p.name}?", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        DialogButtons(tone, onCancel = { removing = false }, okLabel = "Remove") {
            removing = false
            send("church_drive/room_panels/remove", JSONObject().put("panel", p.id)) { onBack() }
        }
    }
}

@Composable
private fun Group(title: String, body: @Composable ColumnScope.(ToneColors) -> Unit) {
    val grey = toneColors(Tone.Grey)
    ToneCard(null) { ink, _ ->
        Text(title, style = MaterialTheme.typography.titleMedium, color = ink)
        body(grey.copy(onContainer = ink, accent = toneColors(Tone.Indigo).accent, onAccent = toneColors(Tone.Indigo).onAccent))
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

/** A slider's name and the lights it works. */
@Composable
private fun SliderLights(card: RoomCard, lights: List<Pair<String, String>>, onDismiss: () -> Unit, onSave: (RoomCard) -> Unit) {
    var name by remember { mutableStateOf(card.name) }
    var picked by remember { mutableStateOf(card.lights.toSet()) }
    AppDialog(onDismiss) { tone ->
        Text("Slider", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        WashField(name, { name = it.take(24) }, "Name", tone)
        TileRow(
            lights.map { (id, label) -> TileItem("mdi:lightbulb-outline", label, id in picked) { picked = if (id in picked) picked - id else picked + id } },
            tone, tone.onContainer, perRow = 2,
        )
        DialogButtons(tone, onCancel = onDismiss, okLabel = "Save") { onSave(card.copy(name = name, lights = lights.map { it.first }.filter { it in picked })) }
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
