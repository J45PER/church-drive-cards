package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import com.churchdrive.app.ha.data
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

// The dashboard's Car card: one card for each car, folded to start with; press and hold to choose what it shows.

/** A block of a car card: how many grid cells tall it is, and what to draw from row [Float]. */
private class CarBlock(val rows: Float, val draw: @Composable GridScope.(Float) -> Unit)

@Composable
fun CarCard(config: JSONObject, entities: Map<String, EntityState>, registry: Registry, call: CallService) {
    val me = personOf(LocalUserName.current, entities)
    val cars = carRows(config, entities, registry, me)
    // The minute, so "Car last reported 20:41" appears once the figures pass 20 minutes old.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); now = System.currentTimeMillis() } }
    // Cars asked for figures in the last 3 minutes ("Asking the car…").
    var asked by remember { mutableStateOf(mapOf<String, Long>()) }
    // Choices made here, shown at once; the house's copy comes back on the people sensor.
    var chosen by remember { mutableStateOf(mapOf<String, CarViewChoice>()) }
    var choosing by remember { mutableStateOf<String?>(null) }
    val kept = me?.let { entities["sensor.church_drive_people"]?.attributes?.optJSONObject("car_views")?.optJSONObject(it) }
    if (cars.isEmpty()) return
    val tone = toneColors(Tone.Car)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cars.forEach { car ->
            val view = chosen[car.device] ?: carView(car, kept?.optJSONObject(car.device))
            OneCarCard(
                car, view, tone, call, now,
                asking = (asked[car.wake] ?: 0L) > now - 3 * 60_000L,
                onRefresh = {
                    asked = asked + (car.wake to System.currentTimeMillis())
                    now = System.currentTimeMillis()
                    call("button", "press", car.wake, data())
                },
                onHold = { choosing = car.device },
            )
        }
    }
    val car = cars.firstOrNull { it.device == choosing } ?: return
    val view = chosen[car.device] ?: carView(car, kept?.optJSONObject(car.device))
    CarChooser(car, view, tone, onDismiss = { choosing = null }) { next ->
        chosen = chosen + (car.device to next)
        // The battery sensor goes along only because a service call from the app always names an entity.
        call(
            "church_drive", "car_view", car.batteryId,
            data("car" to car.device, "collapsed" to JSONArray(next.collapsed.toList()), "expanded" to JSONArray(next.expanded.toList())),
        )
    }
}

@Composable
private fun OneCarCard(car: CarRow, view: CarViewChoice, tone: ToneColors, call: CallService, now: Long, asking: Boolean, onRefresh: () -> Unit, onHold: () -> Unit) {
    val fold = rememberFold("car|${car.device}", true)
    val items = if (fold.value) view.collapsed else view.expanded
    val ink = tone.onContainer
    val x = car.extras
    // The button last pressed, followed until the car answers.
    var sent by remember(car.device) { mutableStateOf<CarPress?>(null) }
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sent) {
        val from = sent?.at ?: return@LaunchedEffect
        while (tick - from < CAR_ANSWER_MS + CAR_SHOWN_MS) {
            delay(1_000)
            tick = System.currentTimeMillis()
        }
    }
    fun words(act: String) = sent?.takeIf { it.act == act }?.let { carCommandWords(car.command, car.commandAt, it.at, tick) }
    fun press(act: String, id: String) {
        tick = System.currentTimeMillis()
        sent = CarPress(act, tick)
        call("button", "press", id, data())
    }
    val blocks = mutableListOf<CarBlock>()
    fun level(label: String, value: Double?, extra: String, colour: (Float) -> Color) {
        blocks += CarBlock(if (value == null) 1.6f else 1.2f) { y ->
            val f = ((value ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
            Row(Modifier.at(0.5f, y, 7f, 0.75f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, Modifier.weight(1f).padding(bottom = 4.dp), color = ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (value != null) Text(extra, Modifier.padding(bottom = 4.dp), color = ink, style = MaterialTheme.typography.bodyMedium)
                Text(value?.let { "${Math.round(it)}%" } ?: "–", color = if (value == null) ink else colour(f), style = MaterialTheme.typography.headlineMedium)
            }
            LevelBar(if (value == null) 0f else f, colour(f), ink, Modifier.at(0.5f, y + 0.8f, 7f, 0.14f), 6.dp)
            if (value == null) Text("Data not available", Modifier.at(0.5f, y + 1.0f, 7f, 0.5f), color = ink.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
        }
    }
    fun line(icon: String, label: String, value: String?, warn: Boolean) {
        blocks += CarBlock(0.75f) { y ->
            val amber = toneColors(Tone.Amber).accent
            val colour = if (warn) amber else ink
            Row(Modifier.at(0.5f, y, 7f, 0.75f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HaIcon(icon, CdVectors.Info, colour, 20.dp)
                Text(label, Modifier.weight(1f), color = colour, style = MaterialTheme.typography.bodyMedium)
                if (value.isNullOrEmpty()) Text("Data not available", color = ink.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
                else Text(value, color = colour, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    fun heading(text: String) {
        blocks += CarBlock(0.6f) { y ->
            Text(text, Modifier.at(0.5f, y, 7f, 0.6f).wrapContentSize(Alignment.BottomStart), color = ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
        }
    }
    if ("range" in items) level("Battery" + car.end.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(), car.battery, car.range, ::batteryFade)
    if ("fuel" in items) level("Fuel", car.fuel, car.fuelRange, ::levelFade)
    if ("precon" in items) blocks += CarBlock(1.2f) { y ->
        val running = car.precon == true
        val id = if (running) x.preconStop else x.preconStart
        val state = words("precon")
        GridButton(
            TileItem("cd:air-conditioner-heat-sun", state ?: if (running) "Preconditioning · tap to stop" else "Start preconditioning", running || state != null) { if (state != "Sending…") press("precon", id) },
            tone, ink, id.isNotEmpty(), false, Modifier.at(0.5f, y, 7f, 1f),
        )
    }
    if ("remote" in items) blocks += CarBlock(1.7f) { y ->
        listOf(Triple("cd:lock", "Lock", x.lock), Triple("cd:bulb-lit", "Lights", x.lights), Triple("cd:volume-max", "Horn", x.horn)).forEachIndexed { i, (icon, label, id) ->
            val act = label.lowercase()
            val state = words(act)
            GridButton(TileItem(icon, state ?: label, state != null) { if (state != "Sending…") press(act, id) }, tone, ink, id.isNotEmpty(), true, Modifier.at(0.5f + i * 2.4f, y, 2.2f, 1.5f))
        }
    }
    if ("unlock" in items) blocks += CarBlock(1.2f) { y ->
        SlideToUnlock(car.name, words("unlock") ?: "Slide to unlock", tone, ink, Modifier.at(0.5f, y, 7f, 1f)) { press("unlock", x.unlock) }
    }
    if ("target" in items) blocks += CarBlock(1.2f) { y ->
        val target = car.target
        fun set(by: Int) = target?.let { call("number", "set_value", x.target, data("value" to carTargetStep(it, by))) }
        Box(Modifier.at(0.5f, y, 3.5f, 1f), contentAlignment = Alignment.CenterStart) { Text("Charge target", color = ink, style = MaterialTheme.typography.bodyMedium) }
        GridButton(TileItem("mdi:minus", "Lower the charge target", false, showLabel = false) { set(-5) }, tone, ink, target != null, false, Modifier.at(4.1f, y, 1.1f, 1f))
        Box(Modifier.at(5.2f, y, 1.2f, 1f), contentAlignment = Alignment.Center) { Text(target?.let { "${Math.round(it)}%" } ?: "–", color = ink, style = MaterialTheme.typography.titleMedium) }
        GridButton(TileItem("mdi:plus", "Raise the charge target", false, showLabel = false) { set(5) }, tone, ink, target != null, false, Modifier.at(6.4f, y, 1.1f, 1f))
    }
    if ("ready" in items) blocks += CarBlock(1.2f) { y ->
        var picking by remember { mutableStateOf(false) }
        Box(Modifier.at(0.5f, y, 3.5f, 1f), contentAlignment = Alignment.CenterStart) { Text("Ready by", color = ink, style = MaterialTheme.typography.bodyMedium) }
        GridButton(TileItem("cd:clock", car.ready.ifBlank { "–" }, false) { picking = true }, tone, ink, true, false, Modifier.at(4.1f, y, 3.4f, 1f))
        if (picking) TimePickDialog(car.ready, { call("select", "select_option", x.ready, data("option" to carReadyTime(it))) }, { picking = false })
    }
    if ("doors" in items) {
        heading("Security")
        line(if (car.doorsOpen.isNullOrEmpty()) "cd:door" else "cd:door-open", "Doors", car.doorsOpen?.let { if (it.isEmpty()) "All closed" else it.replace(" door open", " open") }, !car.doorsOpen.isNullOrEmpty())
        line("cd:car", "Boot", car.boot?.let { if (it) "Open" else "Closed" }, car.boot == true)
    }
    if ("trip" in items || "v12" in items) {
        heading("Upkeep and trips")
        if ("trip" in items) line("cd:history", "Last trip", car.trip, false)
        if ("v12" in items) line("cd:battery-low", "12 V battery", car.v12?.let { "${Math.round(it)}%" }, car.v12 != null && car.v12 < 50)
    }
    if (carStale(car, now)) blocks += CarBlock(1.2f) { y ->
        val amber = toneColors(Tone.Amber).accent
        Row(Modifier.at(0.5f, y, if (car.wake.isNotEmpty()) 3.75f else 7f, 1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HaIcon("cd:clock-alert", CdVectors.Info, amber, 16.dp)
            Text(carUpdatedText(car.asOf!!, now), color = amber, style = MaterialTheme.typography.bodySmall)
        }
        if (car.wake.isNotEmpty()) GridButton(TileItem("cd:sync", if (asking) "Asking the car…" else "Refresh", false, onClick = onRefresh), tone, ink, !asking, false, Modifier.at(4.4f, y, 3.1f, 1f))
    }
    val top = 1.25f
    val pill = if ("status" !in items) null else when {
        car.charging -> "Charging" to Tone.Cooling
        !car.doorsOpen.isNullOrEmpty() -> car.doorsOpen to Tone.Amber
        car.plugged -> "Plugged in" to Tone.Indigo
        car.where == "Home" -> car.where to Tone.Green
        car.where.isNotBlank() -> car.where to Tone.Grey
        else -> null
    }
    GridCard(tone.container, ink, top + blocks.sumOf { it.rows.toDouble() }.toFloat() + 0.25f, "", fold = fold, onHold = onHold) {
        Box(Modifier.atCentre(0.95f, 0.65f, 0.9f, 0.9f).background(tone.accent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
            BrandOrIcon(carMake(car.make), "cd:car", tone.accent, 22.dp)
        }
        Row(Modifier.at(1.6f, 0.2f, 5.3f, 0.9f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(car.name, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (pill != null) StatusPill(pill.first, toneColors(pill.second))
        }
        var y = top
        blocks.forEach { block ->
            block.draw(this, y)
            y += block.rows
        }
    }
}

/** Only a slide to the far end unlocks, so a stray tap never does. */
@Composable
private fun SlideToUnlock(name: String, label: String, tone: ToneColors, ink: Color, modifier: Modifier, onUnlock: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    var at by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(
        modifier.background(ink.copy(alpha = 0.10f), shape).semantics {
            contentDescription = "Slide to unlock $name"
            customActions = listOf(CustomAccessibilityAction("Unlock $name") { onUnlock(); true })
        },
    ) {
        val knob = 56.dp
        val max = with(LocalDensity.current) { (maxWidth - knob - 8.dp).toPx() }
        Text(label, Modifier.align(Alignment.Center), color = ink, style = MaterialTheme.typography.labelLarge)
        Box(
            Modifier.offset { IntOffset(at.toInt(), 0) }.fillMaxHeight().padding(4.dp).width(knob)
                .background(tone.accent, RoundedCornerShape(14.dp))
                .draggable(
                    rememberDraggableState { at = (at + it).coerceIn(0f, max) }, Orientation.Horizontal,
                    onDragStopped = {
                        if (at > max * 0.9f) onUnlock()
                        at = 0f
                    },
                ),
            contentAlignment = Alignment.Center,
        ) { HaIcon("cd:lock-open", CdVectors.Info, tone.onAccent, 20.dp) }
    }
}

/** What one car's card shows, folded and open. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CarChooser(car: CarRow, view: CarViewChoice, tone: ToneColors, onDismiss: () -> Unit, onChange: (CarViewChoice) -> Unit) {
    fun Set<String>.flip(id: String) = if (id in this) this - id else this + id
    val ink = MaterialTheme.colorScheme.onSurface
    BarSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxSize(0.85f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
            Text("${car.name}: what it shows", color = ink, style = MaterialTheme.typography.titleLarge)
            carItems(car).forEach { id ->
                Text(CAR_ITEMS.getValue(id), Modifier.fillMaxWidth().padding(top = 4.dp), color = ink, style = MaterialTheme.typography.bodyMedium)
                TileRow(
                    listOf(
                        TileItem("mdi:arrow-collapse-vertical", "Collapsed", id in view.collapsed) { onChange(view.copy(collapsed = view.collapsed.flip(id))) },
                        TileItem("mdi:arrow-expand-vertical", "Expanded", id in view.expanded) { onChange(view.copy(expanded = view.expanded.flip(id))) },
                    ),
                    tone, ink,
                )
            }
        }
    }
}
