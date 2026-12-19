package com.churchdrive.app.ui

import com.churchdrive.uikit.BarSlider

import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.data
import org.json.JSONObject
import kotlin.math.roundToInt

/** A thermostat from the dashboard's `custom:climate-card`: temperature, target, humidity, outside and its shortcuts. */
@Composable
fun ClimateRoomCard(cardConfig: JSONObject, entities: Map<String, EntityState>, call: CallService) {
    val id = cardConfig.optString("entity")
    // The graph's band follows the live comfortable range (the assistant's numbers for this thermostat), not just the room type.
    val config = withLiveRange(cardConfig, entities, zoneControl(entities, id))
    ClimateCard(
        entities[id],
        call,
        id,
        humidity = config.optString("humidity_entity").takeIf { it.isNotBlank() }?.let { entities[it] },
        outdoor = config.optString("outdoor_entity").takeIf { it.isNotBlank() }?.let { entities[it]?.num("temperature") },
        quick = quickSettings(config),
        zone = zoneControl(entities, id),
        below = {
            // Temperature and humidity over the last day (each is a switch on the dashboard card), sharing one graph.
            if (config.optBoolean("show_temperature_history") || config.optBoolean("show_humidity_history")) {
                val tone = toneColors(climateTone(entities[id]))
                ClimateGraph(
                    entities[id], id,
                    config.optString("humidity_entity").takeIf { it.isNotBlank() }?.let { entities[it] },
                    config, tone.onContainer, tone.accent,
                )
            }
        },
    )
}

/** The dashboard's `custom:climate-zone-card`: a floor's rooms, each with its temperature (coloured by comfort) and humidity. */
@Composable
fun ClimateZoneCard(config: JSONObject, entities: Map<String, EntityState>, call: CallService) {
    val neutral = toneColors(Tone.Grey)
    // A room that has its own range numbers (`low_entity` and `high_entity`) opens a sheet to change them.
    var editing by remember { mutableStateOf<String?>(null) }
    val rooms = config.optJSONArray("rooms")
    // The arrow in column 8 opens the floor out: each room's temperature (and humidity) over the last day under it. Folded by default.
    val title = config.optString("title").ifBlank { "Rooms" }
    val fold = rememberFold("rooms|$title", true)
    val open = !fold.value
    val count = rooms?.length() ?: 0
    val pitch = if (open) 4f else 1.5f
    val ink = neutral.onContainer
    GridCard(neutral.container, ink, 1f + pitch * count, title, fold = fold) {
        for (i in 0 until count) {
            val r = rooms?.optJSONObject(i) ?: continue
            val y = 1f + pitch * i
            val t = entities[r.optString("temperature")]?.state?.toDoubleOrNull()
            val h = r.optString("humidity").takeIf { it.isNotBlank() }?.let { entities[it]?.state?.toDoubleOrNull() }
            val lowHelper = r.optString("low_entity").takeIf { it.isNotBlank() }?.let { entities[it] }?.takeIf { it.available }
            val highHelper = r.optString("high_entity").takeIf { it.isNotBlank() }?.let { entities[it] }?.takeIf { it.available }
            val low = lowHelper?.state?.toDoubleOrNull() ?: r.optDouble("low").takeIf { !it.isNaN() }
            val high = highHelper?.state?.toDoubleOrNull() ?: r.optDouble("high").takeIf { !it.isNaN() }
            val tone = toneColors(comfortTone(t, r.optString("type"), low, high))
            val editable = lowHelper != null && highHelper != null
            Row(
                modifier = Modifier.at(0.5f, y, 7f, 1f).then(if (editable) Modifier.clickable(onClickLabel = "Change the comfortable range") { editing = r.optString("name") } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(cell * 0.35f),
            ) {
                ToneIconName(r.optString("icon"), CdVectors.Info, tone, 40)
                Column(modifier = Modifier.weight(1f)) {
                    Text(r.optString("name"), style = MaterialTheme.typography.bodyLarge, color = ink, maxLines = 1)
                    r.optString("note").takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f), maxLines = 1)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (t == null) "–" else "${temp(t)}°", style = MaterialTheme.typography.headlineMedium, color = tone.accent)
                    if (h != null) Text("${h.roundToInt()}% humidity", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f))
                }
            }
            if (editing == r.optString("name") && lowHelper != null && highHelper != null) {
                RoomRangeSheet(r.optString("name"), lowHelper, highHelper, tone, call) { editing = null }
            }
            if (open) {
                // The same graph as the thermostat cards: the comfort band for the room, the humidity limits, smoothed.
                Box(Modifier.at(0.5f, y + 1.5f, 7f, 2f)) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalGraphFill provides true) {
                        RoomGraph(r.optString("temperature"), r.optString("humidity").takeIf { it.isNotBlank() }, r.optString("type"), ink, tone.accent, low, high)
                    }
                }
            }
        }
    }
}

/** The dashboard's `custom:fan-card`: on and off, and the fan's speeds or modes. */
@Composable
fun FanCard(config: JSONObject, entities: Map<String, EntityState>, call: CallService) {
    val id = config.optString("entity")
    val fan = entities[id]
    val on = fan?.state == "on"
    val tone = toneColors(if (on) Tone.Teal else Tone.Grey)
    val name = config.optString("name").ifBlank { fan?.friendlyName ?: id }
    val room = config.optString("temperature_entity").takeIf { it.isNotBlank() }?.let { entities[it]?.state?.toDoubleOrNull() }
    val presets = fan?.list("preset_modes").orEmpty()
    val preset = fan?.str("preset_mode")
    val enabled = fan?.available == true
    val speeds = fanSpeeds(fan)
    val percentage = fan?.num("percentage") ?: 0.0
    var lastChoice by remember(id) { mutableStateOf<Pair<String, Long>?>(null) }
    val now = System.currentTimeMillis()
    fanChoiceKey(fan, speeds)?.let { lastChoice = it to now }
    val choice = heldFanChoice(fan, speeds, lastChoice, now)
    val current = choice?.takeIf { it.startsWith("speed:") }?.let { k -> speeds.firstOrNull { it.n.toString() == k.removePrefix("speed:") } }
    val heldMode = choice?.takeIf { it.startsWith("mode:") }?.removePrefix("mode:")
    // A fan that is on but reports neither a mode nor a speed is asked to report again, every 30 seconds, until it does.
    val silent = on && enabled && fan?.str("preset_mode") == null && fan?.num("percentage") == null
    LaunchedEffect(id, silent) {
        while (silent) {
            call("homeassistant", "update_entity", id, data())
            kotlinx.coroutines.delay(30_000)
        }
    }
    val others = presets.filter { speedNumber(it) == null }
    val canOscillate = fan?.str("oscillating") != null || ((fan?.num("supported_features")?.toInt() ?: 0) and 2) == 2
    // Icons first: the fan with its speed number, and the fan crossed out for Off, no words.
    val speedItems = buildList {
        add(TileItem(IconMap.of("fan", "off", "mdi:power"), "Off", !on, false) { call("fan", "turn_off", id, data()) })
        speeds.forEachIndexed { i, sp ->
            add(TileItem(if (speeds.size <= 3) "mdi:fan-speed-${sp.n}" else fanSpeedIcon(i, speeds.size), "Speed ${sp.n}", current === sp, false) {
                if (sp.preset != null) call("fan", "set_preset_mode", id, data("preset_mode" to sp.preset))
                else call("fan", "set_percentage", id, data("percentage" to (sp.percentage ?: 0)))
            })
        }
    }
    val second = buildList {
        if (config.optBoolean("show_presets", true)) {
            others.forEach { p -> add(TileItem(fanPresetIcon(p), presetLabel(p), on && (preset ?: heldMode) == p) { call("fan", "set_preset_mode", id, data("preset_mode" to p)) }) }
        }
        if (config.optBoolean("show_oscillate", true) && canOscillate) {
            val oscillating = fan?.attributes?.optBoolean("oscillating", false) == true
            add(TileItem(IconMap.of("fan", "oscillate", "mdi:arrow-oscillating"), "Oscillate", on && oscillating) { call("fan", "oscillate", id, data("oscillating" to !oscillating)) })
        }
    }
    val showSpeeds = config.optBoolean("show_speeds", true)
    val status = if (!on) "Off" else preset?.let { presetLabel(it) } ?: "On"
    val fold = rememberFold("grid-fold|$id")
    val ink = tone.onContainer
    // When it next turns on or off by itself (its schedule is on its device page: press and hold the card).
    val schedule = rememberBlindSchedule(id).value?.takeIf { it.enabled && it.schedules.isNotEmpty() }
    val hint = schedule?.next?.let { "Next: $it" }
    if (fold.value) {
        GridCard(tone.container, ink, 2.5f, name, deviceEntity = id, fold = fold) {
            val first = 8f - speedItems.size
            FoldBand(0.5f, first, ink, listOfNotNull(status, room?.let { "${temp(it)}°" }).joinToString(" · "), null, if (showSpeeds) speedItems else emptyList(), tone, enabled)
        }
        return
    }
    var y = 3f
    val speedsY = if (showSpeeds) { val v = y; y += 2f; v } else 0f
    val secondY = if (second.isNotEmpty()) { val v = y; y += 2f; v } else 0f
    val hintY = if (hint != null) { val v = y - 0.45f; y += 0.5f; v } else 0f
    GridCard(tone.container, ink, y, name, deviceEntity = id, fold = fold) {
        if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.7f), modifier = Modifier.at(0.5f, hintY, 7f, 0.5f))
        RingHead(config.optString("icon").ifBlank { "mdi:fan" }, if (on && speeds.isNotEmpty() && current != null) (speeds.indexOf(current) + 1f) / speeds.size else if (on) 1f else 0f, tone.accent, ink, status, "", room?.let { "${temp(it)}°" })
        if (showSpeeds) GridTiles(speedItems, speedsY, 1.5f, tone, ink, enabled, stacked = true)
        if (second.isNotEmpty()) GridTiles(second, secondY, 1.5f, tone, ink, enabled, stacked = true)
    }
}

/** The dashboard's `custom:air-purifier-card`: the air quality (coloured Good to Very poor), modes and filter life. */
@Composable
fun AirPurifierCard(config: JSONObject, entities: Map<String, EntityState>, call: CallService) {
    val id = config.optString("entity")
    val fan = entities[id]
    val on = fan?.state == "on"
    val pm = config.optString("pm25_entity").takeIf { it.isNotBlank() }?.let { entities[it]?.state?.toDoubleOrNull() }
    val allergen = config.optString("allergen_entity").takeIf { it.isNotBlank() }?.let { entities[it]?.state?.toDoubleOrNull() }
    val tone = toneColors(pmTone(pm))
    val name = config.optString("name").ifBlank { fan?.friendlyName ?: id }
    val presets = fan?.list("preset_modes").orEmpty()
    val preset = fan?.str("preset_mode")
    val enabled = fan?.available == true
    val filters = config.optJSONArray("filters")
    // What was just pressed is shown at once and kept until the purifier says it has changed (a slow cloud device can take half a minute), so the highlighted button does not jump back.
    var wanted by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(wanted) { if (wanted != null) { kotlinx.coroutines.delay(30_000); wanted = null } }
    androidx.compose.runtime.LaunchedEffect(on, preset) { if (wanted != null && ((wanted == "__off" && !on) || (on && preset == wanted))) wanted = null }
    val shownOn = when (wanted) { null -> on; "__off" -> false; else -> true }
    // The mode it reports; when it reports none (the Philips purifier does for a while after something changes it), the last one it reported for
    // ten minutes, and it is asked to report again every thirty seconds, as the fan card does.
    var lastPreset by remember(id) { mutableStateOf<Pair<String, Long>?>(null) }
    val nowMs = System.currentTimeMillis()
    if (on && preset != null) lastPreset = preset to nowMs
    val silent = on && enabled && preset == null
    LaunchedEffect(id, silent) {
        while (silent) {
            call("homeassistant", "update_entity", id, data())
            kotlinx.coroutines.delay(30_000)
        }
    }
    // After the ten minutes, or when the app has not seen it report yet, the house's own record of the last mode it reported or was given.
    val houseState = rememberPurifierSchedule().value
    val heldPreset = preset ?: lastPreset?.takeIf { silent && nowMs - it.second <= FAN_SPEED_HOLD_MS }?.first
        ?: houseState?.takeIf { silent && (it.entity.isBlank() || it.entity == id) }?.knownMode?.takeIf { it in presets }
    val shownPreset = if (wanted != null && wanted != "__off") wanted else heldPreset
    // The display (its backlight light): Off and a button for each step the display has (see PurifierDisplayData.kt; the dashboard card has the same row).
    val displayId = if (config.optBoolean("show_display", true)) displayEntityFor(config, id, entities) else null
    val displayLight = displayId?.let { entities[it] }
    val levels = displayLevels(config)
    val displayIdx = displayLevelIndex(displayLight?.state, displayLight?.attributes?.optDouble("brightness", Double.NaN)?.takeIf { !it.isNaN() }, levels)
    // What was just chosen is shown at once (-1 is off) and kept until the display says it has changed, as for the modes.
    var wantedDisplay by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(wantedDisplay) { if (wantedDisplay != null) { kotlinx.coroutines.delay(30_000); wantedDisplay = null } }
    androidx.compose.runtime.LaunchedEffect(displayIdx) { if (wantedDisplay != null && ((wantedDisplay == -1 && displayIdx == null) || displayIdx == wantedDisplay)) wantedDisplay = null }
    val shownDisplay: Int? = when (wantedDisplay) { null -> displayIdx; -1 -> null; else -> wantedDisplay }
    fun setDisplay(notch: Int?) {
        val light = displayId ?: return
        if (notch == null) {
            wantedDisplay = -1
            call("light", "turn_off", light, data())
        } else {
            wantedDisplay = notch
            call("light", "turn_on", light, data("brightness" to displayLevelBrightness(notch, levels)))
        }
    }
    val modeItems = buildList {
        add(TileItem(IconMap.of("purifier", "off", "mdi:power"), "Off", !shownOn) { wanted = "__off"; call("fan", "turn_off", id, data()) })
        if (presets.isEmpty()) add(TileItem("mdi:air-purifier", "On", shownOn) { wanted = null; call("fan", "turn_on", id, data()) })
        presets.forEach { p -> add(TileItem(purifierModeIcon(p), presetLabel(p), shownOn && shownPreset == p) { wanted = p; call("fan", "set_preset_mode", id, data("preset_mode" to p)) }) }
    }
    val filterRows = (0 until (filters?.length() ?: 0)).mapNotNull { i ->
        val f = filters?.optJSONObject(i) ?: return@mapNotNull null
        val left = entities[f.optString("entity")]?.state?.toDoubleOrNull() ?: return@mapNotNull null
        Triple(f.optString("name").ifBlank { "Filter" }, left, if (left < 10) toneColors(Tone.Red).accent else tone.accent)
    }
    val status = if (!shownOn) "Off" else shownPreset?.let { presetLabel(it) } ?: "On"
    val ink = tone.onContainer
    val fold = rememberFold("grid-fold|$id")
    // The purifier's schedule, on its card ("Every day Auto: 07:00-22:30 · Next: Sleep Tue 22:30"); it's changed on the device page.
    val schedule = houseState?.takeIf { (it.entity.isBlank() || it.entity == id) && it.schedules.isNotEmpty() }
    val scheduleLine = schedule?.let { s ->
        if (!s.enabled) "Schedule off" else listOfNotNull(s.schedules.joinToString(" · ") { purifierSummary(it) }, s.next?.let { "Next: $it" }).joinToString(" · ")
    }
    if (fold.value) {
        GridCard(tone.container, ink, 2.5f, name, deviceEntity = id, fold = fold) {
            val buttons = modeItems.take(4)
            FoldBand(0.5f, 8f - buttons.size, ink, listOfNotNull(status, pm?.let { "PM2.5 ${it.roundToInt()}" }).joinToString(" · "),
                listOfNotNull(pm?.let { pmWord(it) }, filterRows.firstOrNull()?.let { "filters ${it.second.roundToInt()}%" }).joinToString(" · "), buttons, tone, enabled)
        }
        return
    }
    val showGraph = config.optBoolean("show_graph", true) && config.optString("pm25_entity").isNotBlank()
    var y = 3f
    val graphY = if (showGraph) { val v = y; y += 2.5f; v } else 0f
    val modesY = y; y += 2f
    val displayY = y; if (displayId != null) y += 2.25f
    val filtersY = y
    val afterFilters = if (filterRows.isEmpty()) filtersY else filtersY + filterRows.size * 0.75f + 0.25f
    val scheduleY = afterFilters
    val total = Math.ceil(((afterFilters + (if (scheduleLine != null) 0.75f else 0f) + (if (filterRows.isEmpty() && scheduleLine == null) 0f else 0.25f)) * 2f).toDouble()).toFloat() / 2f
    GridCard(tone.container, ink, total, name, deviceEntity = id, fold = fold) {
        if (scheduleLine != null) Text(scheduleLine, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.75f), maxLines = 2, modifier = Modifier.at(0.5f, scheduleY, 7f, 0.75f))
        RingHead("mdi:air-purifier", if (pm == null) 1f else (1f - (pm.toFloat() / 135f)).coerceIn(0.1f, 1f), tone.accent, ink, status, listOfNotNull(pm?.let { "PM2.5 · ${pmWord(it)}" }, allergen?.let { "Allergen ${it.roundToInt()}" }).joinToString(" · "), pm?.let { "${it.roundToInt()}" })
        if (showGraph) Box(Modifier.at(0.5f, graphY, 7f, 2f)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalGraphFill provides true) { SensorGraph(
                config.optString("pm25_entity"), 24, " µg/m³", tone.accent, tone.onContainer, config.optBoolean("smooth_graphs", true),
                // Coloured by value, as on the dashboard: each band's colour in the middle of its band, blending into the next.
                scale = listOf(
                    21.0 to toneColors(Tone.QualityGood).accent,
                    55.0 to toneColors(Tone.QualityFair).accent,
                    95.0 to toneColors(Tone.QualityPoor).accent,
                    135.0 to toneColors(Tone.Red).accent,
                ),
            ) }
        }
        GridTiles(modeItems, modesY, 1.5f, tone, ink, enabled, stacked = true)
        if (displayId != null) {
            val usable = enabled && displayLight?.available == true
            Text(
                "Display · ${if (displayLight?.available == true) displayLevelWord(shownDisplay, levels) else "Unavailable"}", style = MaterialTheme.typography.labelSmall,
                color = ink.copy(alpha = 0.75f), modifier = Modifier.at(0.5f, displayY, 7f, 0.5f).wrapContentHeight(Alignment.CenterVertically),
            )
            val displayItems = buildList {
                add(TileItem(IconMap.of("purifier", "display_off", "cd:sun-off"), "Off", shownDisplay == null && displayLight?.available == true) { setDisplay(null) })
                levels.indices.forEach { i ->
                    val dim = levels.size > 1 && i < levels.size - 1
                    add(TileItem(if (dim) IconMap.of("purifier", "display_dim", "cd:sun-half") else IconMap.of("purifier", "display_bright", "cd:sun"), displayLevelWord(i, levels), shownDisplay == i) { setDisplay(i) })
                }
            }
            GridTiles(displayItems, displayY + 0.5f, 1.5f, tone, ink, usable, stacked = true)
        }
        filterRows.forEachIndexed { k, (fname, left, _) ->
            Row(Modifier.at(0.5f, filtersY + 0.75f * k, 7f, 0.75f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(fname, style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, modifier = Modifier.weight(1f))
                LevelBar((left / 100.0).toFloat(), batteryFade((left / 100.0).toFloat()), ink, Modifier.width(cell * 1.75f), 5.dp)
                Text("${left.roundToInt()}% left", style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, modifier = Modifier.width(cell * 1.5f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

/** The dashboard's `custom:co-alarm-card`: the carbon monoxide reading, the alarm, battery and the Test and Mute buttons. */
@Composable
fun CoAlarmCard(config: JSONObject, entities: Map<String, EntityState>, call: CallService) {
    fun entity(key: String) = config.optString(key).takeIf { it.isNotBlank() }?.let { entities[it] }
    val reading = entity("entity")?.state?.toDoubleOrNull()
    val alarm = entity("alarm_entity")?.state == "on"
    val tone = toneColors(if (alarm) Tone.Red else Tone.Green)
    val battery = entity("battery_entity")?.state?.toDoubleOrNull()
    val status = entity("status_entity")?.state?.takeIf { it != "unknown" && it != "unavailable" }
    val report = entity("report_entity")?.state
    val test = config.optString("test_entity").takeIf { it.isNotBlank() }
    val mute = config.optString("mute_entity").takeIf { it.isNotBlank() }
    val facts = listOfNotNull(
        status?.let { presetLabel(it) },
        battery?.let { "battery ${it.roundToInt()}%" },
        shortDayOf(report)?.let { "checked in $it" },
    ).joinToString(" · ")
    val ink = tone.onContainer
    val fold = rememberFold("grid-fold|co|${config.optString("entity")}")
    val buttons = buildList {
        if (test != null) add(TileItem(IconMap.of("co", "test", "cd:co-alert"), "Test", false) { call("button", "press", test, data()) })
        if (mute != null) add(TileItem(IconMap.of("co", "mute", "mdi:volume-off"), "Mute", alarm) { call("button", "press", mute, data()) })
    }
    if (fold.value) {
        GridCard(tone.container, ink, 2.5f, "Carbon Monoxide", deviceEntity = config.optString("entity"), fold = fold) {
            FoldBand(0.5f, 8f - buttons.size, ink, (if (alarm) "ALARM" else "All clear") + (reading?.let { " · ${it.roundToInt()} ppm" } ?: ""), battery?.let { "Battery ${it.roundToInt()}%" }, buttons, tone, true)
        }
        return
    }
    GridCard(tone.container, ink, if (buttons.isEmpty()) 3.5f else 4.5f, "Carbon Monoxide", deviceEntity = config.optString("entity"), fold = fold) {
        Column(Modifier.at(0.5f, 1f, 5f, 2f)) {
            StatusPill(if (alarm) "ALARM" else "All clear", tone)
            if (facts.isNotEmpty()) Text(facts, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f), modifier = Modifier.padding(top = 6.dp))
        }
        Text(if (reading == null) "–" else "${reading.roundToInt()} ppm", style = MaterialTheme.typography.headlineMedium, color = ink, modifier = Modifier.at(5f, 1.5f, 2.5f, 1f).wrapContentSize(Alignment.CenterEnd))
        if (buttons.isNotEmpty()) GridTiles(buttons, 3f, 1f, tone, ink, true, stacked = false)
    }
}

/** The dashboard's `custom:cover-card`: a blind or shutter with its position and Open, Stop and Close. */
@Composable
fun CoverCard(config: JSONObject, entities: Map<String, EntityState>, call: CallService) {
    val id = config.optString("entity")
    val cover = entities[id]
    val position = cover?.num("current_position")
    val state = cover?.state
    // A blind that only assumes its state (an RF one) reports "unknown", but still takes Open, Stop and Close: only a missing or unavailable one doesn't.
    val enabled = cover != null && state != "unavailable"
    val tone = toneColors(Tone.Blinds) // a blind does not report its state, so it keeps its colour rather than going grey
    var slider0 by remember(position) { mutableStateOf((position ?: 0.0).toFloat()) }
    var last by remember { mutableStateOf<String?>(null) }
    val name = config.optString("name").ifBlank { cover?.friendlyName ?: id }
    val word = when (state) {
        null -> "Loading…"
        "unknown" -> last?.let { "Last: ${presetLabel(it)}" } ?: "Position unknown"
        "open", "closed" -> presetLabel(state) + (position?.let { " · ${it.roundToInt()}%" } ?: "")
        else -> presetLabel(state)
    }
    val ink = tone.onContainer
    val fold = rememberFold("grid-fold|$id")
    // Holding the card opens the blind's device page, as every card; an administrator finds its Schedule there. The card says what happens next: Clive's
    // action first, then what is scheduled in the next 24 hours.
    val upcoming by rememberUpcomingItems(2)
    val plan = blindPlan(upcoming.orEmpty(), id, java.time.LocalDateTime.now(), LocalIsAdmin.current)
    val openDevice = LocalOpenDevice.current
    val info = listOf(config.optString("subtitle"), word).filter { it.isNotBlank() }.joinToString(" · ")
    val items = listOf(
        TileItem(IconMap.of("cover", "open", "mdi:arrow-up"), "Open", cover?.state == "open") { last = "open"; call("cover", "open_cover", id, data()) },
        TileItem(IconMap.of("cover", "stop", "mdi:stop"), "Stop", false) { last = "stopped"; call("cover", "stop_cover", id, data()) },
        TileItem(IconMap.of("cover", "close", "mdi:arrow-down"), "Close", cover?.state == "closed") { last = "closed"; call("cover", "close_cover", id, data()) },
    )
    if (fold.value) {
        // Folded: the title, what it is doing, the small Open, Stop and Close buttons, and the next action under them.
        GridCard(tone.container, ink, if (plan.next != null) 3.9f else 2.5f, name, deviceEntity = id, fold = fold) {
            FoldBand(0.5f, 5f, ink, word, config.optString("subtitle").ifBlank { null }, items, tone, enabled)
            plan.next?.let { BlindPill(2.4f, it, tone) }
        }
        return
    }
    val slider = position != null
    val tilesY = if (slider) 3.5f else 2.5f
    var y = tilesY + 1.5f + 0.3f
    val nextY = if (plan.next != null) y.also { y += 0.6f + 1.15f } else 0f
    val schedY = if (plan.shown.isNotEmpty()) y.also { y += 0.6f + plan.shown.size * 1.15f + (if (plan.more) 1.15f else 0f) } else 0f
    GridCard(tone.container, ink, y + 0.35f, name, deviceEntity = id, fold = fold) {
        Text(info, style = MaterialTheme.typography.bodyMedium, color = ink, modifier = Modifier.at(0.5f, 1f, 7f, 1f).wrapContentHeight(Alignment.CenterVertically))
        if (position != null) {
            Box(Modifier.at(0.5f, 2.25f, 7f, 1f)) {
                BarSlider(
                    "", "", slider0 / 100f, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(tone.accent.copy(alpha = 0.35f), tone.accent.copy(alpha = 0.8f))),
                    thumbOnly = false, height = 48.dp, header = false, enabled = enabled,
                    onSet = { f -> slider0 = f * 100f; call("cover", "set_cover_position", id, data("position" to slider0.roundToInt())) },
                )
            }
        }
        GridTiles(items, tilesY, 1.5f, tone, ink, enabled, stacked = true)
        plan.next?.let {
            Text("Next action", style = MaterialTheme.typography.titleSmall, color = ink, modifier = Modifier.at(0.5f, nextY, 7f, 0.6f).wrapContentHeight(Alignment.CenterVertically))
            BlindPill(nextY + 0.6f, it, tone)
        }
        if (plan.shown.isNotEmpty()) {
            Text("Scheduled, next 24 hours", style = MaterialTheme.typography.titleSmall, color = ink, modifier = Modifier.at(0.5f, schedY, 7f, 0.6f).wrapContentHeight(Alignment.CenterVertically))
            plan.shown.forEachIndexed { i, item -> BlindPill(schedY + 0.6f + i * 1.15f, item, tone, solid = i == 0 && plan.next == null) }
            if (plan.more) BlindMorePill(schedY + 0.6f + plan.shown.size * 1.15f, tone) { openDevice(id) }
        }
    }
}

/** What a blind's card lists under its buttons: [next] is the next action (Clive's first, else the next scheduled one), [shown] the scheduled ones (the next 24 hours, at most three, or two and a More pill when there are more), [more] whether to show More. */
data class BlindPlan(val next: UpcomingItem?, val shown: List<UpcomingItem>, val more: Boolean)

fun blindPlan(items: List<UpcomingItem>, entity: String, now: java.time.LocalDateTime, admin: Boolean): BlindPlan {
    val end = now.plusHours(24)
    val mine = items.filter { it.entity == entity && it.kind == "blind" }.mapNotNull { i ->
        runCatching { java.time.LocalDateTime.parse(i.at) }.getOrNull()?.takeIf { it.isAfter(now.minusMinutes(1)) && !it.isAfter(end) }?.let { i to it }
    }.sortedBy { it.second }.map { it.first }
    val clive = mine.firstOrNull { it.src == "clive" }
    val scheduled = mine.filter { it.src != "clive" }
    // The next action is Clive's; with none of his, it is the next scheduled one (and is then not listed again below).
    val next = clive ?: scheduled.firstOrNull()
    val rest = if (clive == null) scheduled.drop(1) else scheduled
    // More than three: the last pill becomes More (only for an administrator, who has the schedule on the blind's page).
    return if (rest.size > 3 && admin) BlindPlan(next, rest.take(2), true) else BlindPlan(next, rest.take(3), false)
}

private fun blindWhen(item: UpcomingItem): String {
    val day = when (item.date) {
        java.time.LocalDate.now().toString() -> "Today"
        java.time.LocalDate.now().plusDays(1).toString() -> "Tomorrow"
        else -> item.date
    }
    return "$day ${item.time}"
}

/** A pill the width of the card: the blind icon and "Open" or "Close" on the left, the day and time on the right, and Clive's mark at the end when he set it. */
@Composable
private fun GridScope.BlindPill(y: Float, item: UpcomingItem, tone: ToneColors, solid: Boolean = true) {
    val ground = if (solid) tone.accent else tone.accent.copy(alpha = 0.22f)
    val ink = if (solid) tone.onAccent else tone.onContainer
    val word = item.title.substringBefore(' ')
    androidx.compose.foundation.layout.Row(
        Modifier.at(0.5f, y, 7f, 1f).clip(androidx.compose.foundation.shape.CircleShape).background(ground).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HaIcon(if (word.equals("Close", true)) "cd:blind-closed" else "cd:blind-open", CdVectors.Info, ink, 22.dp)
        Text(word, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = ink, modifier = Modifier.weight(1f))
        Text(blindWhen(item), style = MaterialTheme.typography.bodyMedium, color = ink)
        if (item.src == "clive") AssistantLogo(ink, 22.dp)
    }
}

/** The last pill when there is more than fits: it opens the blind's page, where the whole schedule is. */
@Composable
private fun GridScope.BlindMorePill(y: Float, tone: ToneColors, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.at(0.5f, y, 7f, 1f).clip(androidx.compose.foundation.shape.CircleShape).background(tone.accent.copy(alpha = 0.22f)).clickable(onClickLabel = "Open the blind's page", onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HaIcon("cd:more", CdVectors.Info, tone.onContainer, 22.dp)
        Text("More", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = tone.onContainer, modifier = Modifier.weight(1f))
        Text("All times", style = MaterialTheme.typography.bodyMedium, color = tone.onContainer.copy(alpha = 0.8f))
    }
}

/** The Climate page's weather header: now, and the next hours of the forecast. */
@Composable
fun ForecastHeader(config: JSONObject, entities: Map<String, EntityState>) {
    val api = LocalHaApi.current
    val entityId = config.optString("forecast_entity")
    val type = config.optString("forecast_type").ifBlank { "hourly" }
    var points by remember(entityId) { mutableStateOf<List<ForecastPoint>>(emptyList()) }
    DisposableEffect(entityId, type) {
        var subscription = -1
        if (api != null && entityId.isNotBlank()) {
            subscription = api.subscribe("weather/subscribe_forecast", data("entity_id" to entityId, "forecast_type" to type)) { event ->
                points = parseForecast(event)
            }
        }
        onDispose { if (subscription >= 0) api?.close(subscription) }
    }
    val weather = entities[entityId] ?: return
    val ground = toneColors(Tone.Grey)
    val tone = toneColors(weatherTone(weather.state))
    val upcoming = points.filter { it.timeMs >= System.currentTimeMillis() - 30 * 60_000L }.take(12)
    // Press and hold for the week's forecast, on a page of its own.
    var week by remember { mutableStateOf(false) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    if (week) WeekForecastPage(entityId, weather) { week = false }
    EntityCard(
        ground.container, ground.onContainer,
        Modifier.pointerInput(entityId) {
            detectTapGestures(onLongPress = {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                week = true
            })
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneIconName(weatherIcon(weather.state), CdVectors.Info, tone, 48)
            Column(modifier = Modifier.weight(1f)) {
                Text(weather.num("temperature")?.let { "${it.roundToInt()}°" } ?: "–", style = MaterialTheme.typography.headlineMedium)
                Text(presetLabel(weather.state.replace('-', ' ')), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (upcoming.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                upcoming.forEach { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
                        Text(eventClock(p.timeMs).take(2), fontSize = 12.sp)
                        HaIcon(weatherIcon(p.condition), CdVectors.Info, toneColors(weatherTone(p.condition)).accent, 24.dp, Modifier.padding(vertical = 4.dp))
                        Text(p.temperature?.let { "${it.roundToInt()}°" } ?: "–", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** The week's forecast (press and hold the weather on the Climate page): a row per day with its weather, high and low, rain and wind. */
@Composable
private fun WeekForecastPage(entityId: String, weather: EntityState, onClose: () -> Unit) {
    val api = LocalHaApi.current
    var days by remember(entityId) { mutableStateOf<List<ForecastDay>?>(null) }
    var hours by remember(entityId) { mutableStateOf<List<ForecastHour>>(emptyList()) }
    DisposableEffect(entityId) {
        val subs = if (api == null) emptyList() else listOf(
            api.subscribe("weather/subscribe_forecast", data("entity_id" to entityId, "forecast_type" to "daily")) { event -> days = parseDailyForecast(event) },
            // The hours, for an opened day's Morning, Afternoon, Evening and Night (only about the next two days have them).
            api.subscribe("weather/subscribe_forecast", data("entity_id" to entityId, "forecast_type" to "hourly")) { event -> hours = parseHourlyForecast(event) },
        )
        onDispose { subs.filter { it >= 0 }.forEach { api?.close(it) } }
    }
    val windUnit = weather.str("wind_speed_unit") ?: ""
    // Which days are open (tap a day to open or close its breakdown).
    var open by remember { mutableStateOf(setOf<Long>()) }
    FullPage("This week", onBack = onClose) {
        val list = days
        when {
            list == null -> Text("Loading the forecast…", style = MaterialTheme.typography.bodyMedium)
            list.isEmpty() -> Text("Data not available", style = MaterialTheme.typography.bodyMedium)
            else -> list.take(7).forEach { d ->
                val tone = toneColors(weatherTone(d.condition))
                val ink = tone.onContainer
                // Today and Tomorrow are always open, with their parts of the day; the later days open when tapped.
                val always = forecastDayName(d.timeMs).let { it == "Today" || it == "Tomorrow" }
                val isOpen = always || d.timeMs in open
                EntityCard(
                    tone.container, ink,
                    if (always) Modifier else Modifier.clickable(onClickLabel = if (isOpen) "Close the day" else "Open the day") { open = if (isOpen) open - d.timeMs else open + d.timeMs },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToneIconName(weatherIcon(d.condition), CdVectors.Info, tone, 44)
                        Column(Modifier.weight(1f)) {
                            Text(forecastDayName(d.timeMs), style = MaterialTheme.typography.titleMedium, color = ink)
                            Text(
                                listOfNotNull(
                                    presetLabel(d.condition.replace('-', ' ')),
                                    d.rainChance?.let { "$it% rain" } ?: d.rain?.let { if (it >= 0.05) "${"%.1f".format(it)} mm rain" else "Dry" },
                                    d.wind?.let { "Wind ${it.roundToInt()} $windUnit".trim() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.85f),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(d.high?.let { "${it.roundToInt()}°" } ?: "–", style = MaterialTheme.typography.headlineSmall, color = tone.accent)
                            d.low?.let { Text("${it.roundToInt()}°", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.75f)) }
                        }
                    }
                    if (isOpen) DayBreakdown(d, dayParts(hours, d.timeMs), windUnit, ink, whole = always)
                }
            }
        }
    }
}

/**
 * An opened day: Morning, Afternoon, Evening and Night, each with its weather, temperatures and a line of rain, wind, humidity, cloud and UV, from
 * the hourly forecast. A day the hours don't reach (about two days ahead) shows what it is like in a sentence and every figure the daily forecast
 * has, labelled; a day the hours half reach shows its parts and then the whole day's figures. [whole] (Today and Tomorrow, always open) adds the
 * whole day's figures under the parts too.
 */
@Composable
private fun DayBreakdown(day: ForecastDay, parts: List<DayPart>, windUnit: String, ink: androidx.compose.ui.graphics.Color, whole: Boolean = false) {
    fun t(v: Double?) = v?.let { "${it.roundToInt()}°" }
    fun wind(speed: Double?, bearing: Double?) = speed?.let { "Wind ${it.roundToInt()} $windUnit".trim() + (bearing?.let { b -> " ${compassPoint(b)}" } ?: "") }
    fun uv(v: Double?) = v?.let { "${"%.1f".format(it).removeSuffix(".0")} · ${uvWord(it)}" }
    val facts = listOfNotNull(
        day.high?.let { "High" to t(it)!! },
        day.low?.let { "Low" to t(it)!! },
        day.rain?.let { "Rain" to if (it >= 0.05) "${"%.1f".format(it)} mm" else "Dry" },
        wind(day.wind, day.bearing)?.let { "Wind" to it.removePrefix("Wind ") },
        day.humidity?.let { "Humidity" to "${it.roundToInt()}%" },
        day.uv?.let { "UV" to uv(it)!! },
    )
    if (parts.isEmpty()) {
        Text(dayDescription(day, windUnit), style = MaterialTheme.typography.bodyMedium, color = ink)
        FactGrid(facts, ink)
        Text("Hour by hour isn't out for this day yet.", style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        parts.forEach { p ->
            val partTone = toneColors(weatherTone(p.condition))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToneIconName(weatherIcon(p.condition), CdVectors.Info, partTone, 32)
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.bodyLarge, color = ink)
                    Text(
                        listOfNotNull(presetLabel(p.condition.replace('-', ' ')), wind(p.wind, p.bearing)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.85f),
                    )
                    val more = listOfNotNull(
                        "Rain ${if (p.rain >= 0.05) "${"%.1f".format(p.rain)} mm" else "none"}",
                        p.humidity?.let { "Humidity ${it.roundToInt()}%" },
                        p.cloud?.let { "Cloud ${it.roundToInt()}%" },
                        p.uv?.takeIf { it >= 0.1 }?.let { "UV ${uv(it)}" },
                    )
                    Text(more.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
                }
                val range = if (p.low != null && p.high != null && p.low.roundToInt() != p.high.roundToInt()) "${t(p.low)}–${t(p.high)}" else t(p.high ?: p.low) ?: "–"
                Text(range, style = MaterialTheme.typography.titleMedium, color = ink)
            }
        }
        // The whole day's figures: always under Today and Tomorrow, and for a day the hours only partly reach.
        if (whole || parts.size < 4) {
            Text(if (parts.size < 4 && !whole) "The whole day" else "Over the day", style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.7f))
            FactGrid(facts, ink)
        }
    }
}

/** Labelled figures in two columns: High, Low, Rain, Wind, Humidity, UV. */
@Composable
private fun FactGrid(facts: List<Pair<String, String>>, ink: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        facts.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.7f))
                        Text(value, style = MaterialTheme.typography.bodyMedium, color = ink)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
