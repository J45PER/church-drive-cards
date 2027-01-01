package com.churchdrive.satellites

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.AppDialog
import com.churchdrive.app.ui.CdVectors
import com.churchdrive.app.ui.HaIcon
import com.churchdrive.app.ui.RoomCard
import com.churchdrive.app.ui.RoomPanelEditor
import com.churchdrive.app.ui.RoomPanelsData
import com.churchdrive.app.ui.ask
import org.json.JSONObject

/** A room panel's Customise page, with Preview at the top and Done at the foot. */
@Composable
fun RoomPanelCustomise(vm: SatelliteModel, panelId: String, onClose: () -> Unit) {
    var preview by remember { mutableStateOf<String?>(null) }
    RoomPanelEditor(
        vm.api, panelId, onClose,
        head = { panel, tone ->
            PageButton("Preview", Modifier.fillMaxWidth(), ink = tone.onContainer) { preview = panel.name }
        },
        done = { close -> PageButton("Done", Modifier.fillMaxWidth(), accentOf(DeviceKind.Room), onClick = close) },
    )
    preview?.let { PanelPreview(vm, panelId, it) { preview = null } }
}

/** What the panel is showing, drawn at its own size from what Home Assistant would send it. Nothing in the house changes. */
@Composable
private fun PanelPreview(vm: SatelliteModel, panelId: String, name: String, onDismiss: () -> Unit) {
    var sent by remember { mutableStateOf<JSONObject?>(null) }
    var failed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(0) }
    LaunchedEffect(panelId) {
        sent = vm.api.ask("church_drive/room_panels/preview", JSONObject().put("panel", panelId)) as? JSONObject
        failed = sent == null
    }
    AppDialog(onDismiss) { tone ->
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxHead(DeviceKind.Room, "$name preview", tone.onContainer)
            val data = sent
            val note = MaterialTheme.typography.bodyMedium
            if (data == null) Text(if (failed) "Update Clive in Home Assistant to see the preview." else "Reading the panel…", style = note, color = tone.onContainer)
            else {
                val screen = PanelScreen.parse(data)
                val pages = RoomPanelsData.pages(screen.cards.map { it.card }).size
                PanelDrawing(screen, page.coerceIn(0, pages - 1)) { by -> page = (page + by).coerceIn(0, pages - 1) }
                Text(
                    (if (pages > 1) "Swipe up or down, or tap the arrows, for more pages. " else "") + "Nothing in the house changes.",
                    style = note, color = tone.onContainer.copy(alpha = 0.7f), textAlign = TextAlign.Center,
                )
            }
            PageButton("Done", Modifier.fillMaxWidth(), accentOf(DeviceKind.Room), onClick = onDismiss)
        }
    }
}

private class PanelCard(val card: RoomCard, val level: Int, val extra: JSONObject)

private class PanelScreen(val colour: Color, val cards: List<PanelCard>, val state: JSONObject) {
    companion object {
        fun parse(sent: JSONObject): PanelScreen {
            val config = sent.optJSONObject("config") ?: JSONObject()
            val state = sent.optJSONObject("state") ?: JSONObject()
            val list = config.optJSONArray("cards")
            val cards = (0 until (list?.length() ?: 0)).mapNotNull { i ->
                val c = list?.optJSONObject(i) ?: return@mapNotNull null
                val type = when (c.optString("k")) { "s" -> "slider"; "a" -> "airer"; "h" -> "climate"; "d" -> "device"; else -> return@mapNotNull null }
                PanelCard(
                    RoomCard(type, c.optString("n"), icon = c.optString("i")), state.optJSONArray("l")?.optInt(i) ?: 0,
                    state.optJSONArray("x")?.optJSONObject(i) ?: JSONObject(),
                )
            }
            val colour = runCatching { Color(android.graphics.Color.parseColor(config.optString("colour"))) }.getOrDefault(Color(0xFF00674F))
            return PanelScreen(colour, cards, state)
        }
    }
}

// The panel's own colours.
private val Ink = Color(0xFFF2F0EB)
private val Soft = Color(0xFFA8A49B)
private val Brass = Color(0xFFB8975A)
private val Dark = Color(0xFF0E0F0F)
private val Wash = Color(0x24FFFFFE)

/** The background's wave shapes on the 454 x 320 screen, each with its strength (as the panel's software draws them). */
private val Tide = listOf(
    0.032f to floatArrayOf(-57f, 0f, 511f, 0f, 511f, 92f, 477f, 87f, 443f, 85f, 409f, 85f, 375f, 86f, 342f, 89f, 308f, 92f, 275f, 95f, 242f, 98f, 209f, 99f, 177f, 99f, 145f, 98f, 113f, 93f, 94f, 90f, 75f, 88f, 58f, 86f, 41f, 85f, 26f, 85f, 11f, 86f, -3f, 87f, -16f, 88f, -28f, 90f, -38f, 93f, -48f, 96f, -57f, 99f),
    0.067f to floatArrayOf(-57f, 130f, -14f, 126f, 29f, 124f, 71f, 124f, 113f, 126f, 156f, 128f, 199f, 131f, 245f, 133f, 292f, 134f, 342f, 134f, 395f, 132f, 451f, 127f, 511f, 118f, 511f, 233f, 471f, 238f, 430f, 241f, 391f, 241f, 352f, 240f, 313f, 238f, 275f, 235f, 238f, 232f, 201f, 230f, 164f, 228f, 128f, 228f, 92f, 230f, 56f, 235f, 43f, 237f, 30f, 240f, 18f, 242f, 7f, 245f, -4f, 248f, -13f, 251f, -22f, 254f, -30f, 257f, -38f, 259f, -45f, 262f, -52f, 265f, -57f, 267f),
    0.048f to floatArrayOf(-57f, 256f, -28f, 253f, -0f, 252f, 27f, 253f, 54f, 255f, 81f, 258f, 108f, 261f, 135f, 265f, 163f, 268f, 192f, 271f, 223f, 273f, 255f, 273f, 290f, 272f, 317f, 271f, 343f, 270f, 367f, 271f, 389f, 273f, 409f, 276f, 428f, 278f, 446f, 282f, 462f, 285f, 476f, 288f, 489f, 292f, 501f, 294f, 511f, 297f, 511f, 320f, -57f, 320f),
    0.056f to floatArrayOf(284f, 0f, 306f, 7f, 328f, 13f, 351f, 18f, 374f, 23f, 397f, 27f, 419f, 30f, 440f, 33f, 459f, 37f, 476f, 40f, 491f, 44f, 503f, 49f, 511f, 54f, 511f, 0f),
)

/** The screen, 454 x 320 of the panel's own pixels scaled to the width there is. */
@Composable
private fun PanelDrawing(screen: PanelScreen, page: Int, onTurn: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val unit = constraints.maxWidth / 454f
        CompositionLocalProvider(LocalDensity provides Density(unit, 1f)) {
            var moved = 0f
            Box(
                Modifier.size(454.dp, 320.dp).clip(RoundedCornerShape(10.dp)).background(Dark).pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { moved = 0f },
                        onDragEnd = { if (moved < -40 * unit) onTurn(1) else if (moved > 40 * unit) onTurn(-1) },
                    ) { change, amount -> change.consume(); moved += amount }
                },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    scale(unit, unit, Offset.Zero) {
                        drawRect(Brush.radialGradient(listOf(Brass.copy(alpha = 0.55f), Color.Transparent), Offset(431f, 0f), 196f), size = androidx.compose.ui.geometry.Size(454f, 320f))
                        drawRect(Brush.radialGradient(listOf(screen.colour.copy(alpha = 0.95f), Color.Transparent), Offset(23f, 0f), 306f), size = androidx.compose.ui.geometry.Size(454f, 320f))
                        Tide.forEach { (strength, points) ->
                            val path = Path().apply {
                                moveTo(points[0], points[1])
                                for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
                                close()
                            }
                            drawPath(path, Color.White.copy(alpha = strength))
                        }
                    }
                }
                Header(screen.state)
                val pages = RoomPanelsData.pages(screen.cards.map { it.card })
                var first = 0
                repeat(page) { first += pages[it].size }
                var row = 0
                pages[page].indices.forEach { i ->
                    val c = screen.cards[first + i]
                    PanelCardDrawing(c, screen.state, 62 + 56 * row)
                    row += RoomPanelsData.rows(c.card)
                }
                if (pages.size > 1) {
                    // The page buttons, level with the top and bottom rows and greyed where there is no page that way, with the counter between.
                    listOf(Triple(62, -1, "cd:chevron"), Triple(230, 1, "cd:chevron")).forEach { (top, by, icon) ->
                        val open = page + by in pages.indices
                        Box(Modifier.offset(402.dp, top.dp).size(44.dp, 50.dp).alpha(if (open) 1f else 0.35f).clickable(enabled = open) { onTurn(by) }) {
                            Panel(0, 0, 44, 50)
                            if (by < 0) HaIcon("cd:chevron", CdVectors.Info, Ink, 20.dp, Modifier.offset(12.dp, 15.dp).rotate(180f)) else Icon(icon, 12, 15, 20)
                        }
                    }
                    val shown = minOf(pages.size, 5)
                    val from = (page - 2).coerceIn(0, pages.size - shown)
                    var top = 171 - (shown * 8 + 16 + (shown - 1) * 8) / 2
                    repeat(shown) { n ->
                        val here = from + n == page
                        val long = if (here) 24 else 8
                        Box(Modifier.offset(420.dp, top.dp).size(8.dp, long.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = if (here) 0.95f else 0.35f)))
                        top += long + 8
                    }
                }
                Footer(screen.state.optBoolean("on"))
            }
        }
    }
}

@Composable
private fun At(x: Int, y: Int, text: String, size: Int, colour: Color = Ink, weight: FontWeight = FontWeight.SemiBold, width: Int? = null) {
    Text(
        text, Modifier.offset(x.dp, y.dp).then(if (width != null) Modifier.width(width.dp) else Modifier), color = colour, fontSize = size.sp,
        lineHeight = (size * 1.25f).sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis,
        textAlign = if (width != null) TextAlign.Center else TextAlign.Start,
    )
}

/** Text ending at [end], centred down a row starting at [y]. */
@Composable
private fun Ending(end: Int, y: Int, height: Int, text: String, size: Int, colour: Color = Ink, weight: FontWeight = FontWeight.Normal) {
    Box(Modifier.offset(0.dp, y.dp).size(end.dp, height.dp), contentAlignment = Alignment.CenterEnd) {
        Text(text, color = colour, fontSize = size.sp, fontWeight = weight, maxLines = 1)
    }
}

@Composable
private fun Icon(name: String, x: Int, y: Int, size: Int, tint: Color = Ink) {
    HaIcon(name, CdVectors.Info, tint, size.dp, Modifier.offset(x.dp, y.dp))
}

@Composable
private fun Panel(x: Int, y: Int, w: Int, h: Int, radius: Int = 16, fill: Color = Wash) {
    Box(Modifier.offset(x.dp, y.dp).size(w.dp, h.dp).clip(RoundedCornerShape(radius.dp)).background(fill))
}

private fun degrees(value: String) = if (value.isEmpty()) "--" else "$value°"

@Composable
private fun Header(state: JSONObject) {
    val now = java.util.Date()
    At(10, 6, java.text.SimpleDateFormat("HH:mm", java.util.Locale.UK).format(now), 28)
    At(10, 38, java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.UK).format(now), 12, Soft, FontWeight.Normal)
    Panel(98, 8, 72, 36, 18)
    Icon("cd:weather-partly-cloudy", 106, 15, 22)
    Ending(162, 8, 36, degrees(state.optString("out")), 16, weight = FontWeight.SemiBold)
    Panel(176, 8, 94, 36, 18)
    Icon("cd:thermometer", 182, 16, 20)
    Ending(262, 8, 36, degrees(state.optString("in")), 16, weight = FontWeight.SemiBold)
    Panel(276, 8, 120, 36, 18)
    Icon("cd:thermostat", 284, 16, 20)
    At(310, 16, degrees(state.optString("set")), 16)
    Panel(366, 14, 24, 24, 12, Color(0xFFDADAD8))
    Icon(when (state.optString("heat")) { "heating" -> "cd:fire"; "eco" -> "cd:leaf"; else -> "cd:pause" }, 371, 19, 14, Dark)
    Panel(402, 4, 44, 44, 14)
    Icon("cd:sliders", 413, 15, 22)
    Panel(8, 54, 438, 1, 0, Brass.copy(alpha = 0.35f))
}

@Composable
private fun PanelCardDrawing(c: PanelCard, state: JSONObject, y: Int) {
    val card = c.card
    when (card.type) {
        "slider" -> {
            val on = c.level > 0
            val fill = 328 * c.level.coerceIn(0, 100) / 100
            Panel(8, y, 328, 50)
            Panel(8, y, fill, 50, 16, Brass)
            At(26, y + 15, card.name, 16)
            Ending(318, y, 50, if (on) "${c.level}%" else "Off", 16)
            // The words are dark where the brass runs under them, part of a letter if need be.
            if (fill > 0) Box(Modifier.offset(8.dp, y.dp).size(328.dp, 50.dp).drawWithContent { clipRect(right = fill.dp.toPx()) { this@drawWithContent.drawContent() } }) {
                At(18, 15, card.name, 16, Dark)
                Ending(310, 0, 50, "${c.level}%", 16, Dark)
            }
            Panel(344, y, 50, 50, 16, if (on) Brass else Wash)
            Icon("cd:power", 358, y + 14, 22, if (on) Dark else Ink)
        }
        "airer" -> {
            val air = state.optJSONObject("air") ?: JSONObject()
            val running = air.optBoolean("on")
            val tonight = air.optBoolean("tonight")
            val minutes = air.optInt("mins", 120)
            Panel(8, y, 386, 108)
            Icon("cd:airer", 24, y + 14, 28, if (running) Brass else Soft)
            At(62, y + 8, "Airer", 16)
            At(62, y + 30, air.optString("line", "Off"), 12, Soft, FontWeight.Normal)
            At(282, y + 21, "Tonight", 12, Soft, FontWeight.Normal)
            Panel(336, y + 14, 46, 28, 14, if (tonight) Brass else Color(0xFF55544F))
            Panel(if (tonight) 358 else 340, y + 18, 20, 20, 10, Ink)
            Panel(18, y + 56, 179, 44, 14)
            At(18, y + 69, if (minutes == 60) "1 hour" else if (minutes == 180) "3 hours" else "2 hours", 14, width = 179)
            Icon("cd:chevron", 135, y + 71, 14, Brass)
            Panel(205, y + 56, 179, 44, 14, if (running) Brass else Wash)
            At(205, y + 69, if (running) "Stop" else if (air.optBoolean("wait")) "Cancel" else "Start", 14, if (running) Dark else Ink, width = 179)
        }
        "climate" -> {
            Panel(8, y, 386, 108)
            Icon("cd:thermostat", 24, y + 14, 26, Soft)
            At(62, y + 8, card.name, 16, width = null)
            At(62, y + 30, c.extra.optString("line"), 12, Soft, FontWeight.Normal)
            Panel(238, y + 8, 44, 40, 12)
            At(238, y + 14, "−", 22, width = 44)
            At(282, y + 18, degrees(c.extra.optString("set")), 16, width = 52)
            Panel(334, y + 8, 44, 40, 12)
            At(334, y + 14, "+", 22, width = 44)
            listOf("Heat" to "heat", "Eco" to "eco", "Off" to "off").forEachIndexed { i, (label, mode) ->
                val on = c.extra.optString("mode") == mode
                Panel(18 + i * 124, y + 56, 116, 44, 14, if (on) Brass else Wash)
                At(18 + i * 124, y + 69, label, 14, if (on) Dark else Ink, width = 116)
            }
        }
        else -> {
            val known = c.extra.has("on")
            val up = c.extra.optBoolean("on")
            val lamp = if (!known) Soft else if (up) Color(0xFF7BC98F) else Color(0xFFE06A5E)
            Panel(8, y, 386, 50)
            Icon(RoomPanelsData.icon(card), 24, y + 13, 24, Soft)
            At(60, y + 15, card.name, 16, width = null)
            Ending(302, y, 50, c.extra.optString("d"), 12, Soft)
            Ending(370, y, 50, if (!known) "--" else if (up) "Online" else "Offline", 14, if (known && !up) lamp else Ink, FontWeight.SemiBold)
            Panel(378, y + 20, 10, 10, 5, lamp)
        }
    }
}

/** The strip saying what the two buttons under the screen do. */
@Composable
private fun Footer(lightsOn: Boolean) {
    Panel(0, 291, 454, 29, 0, Color(0x80000000))
    Panel(0, 291, 454, 1, 0, Color(0x1FFFFFFF))
    Panel(227, 292, 1, 28, 0, Color(0x1FFFFFFF))
    Icon("cd:message-alert", 78, 296, 20)
    Icon("cd:sliders", 127, 296, 20)
    Icon(if (lightsOn) "cd:bulb" else "cd:bulb-off", 303, 296, 20)
    Icon("cd:palette", 352, 296, 20)
}
