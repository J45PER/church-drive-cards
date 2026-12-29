package com.churchdrive.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** The shopping lists, kept up to date: asked for when shown, and again whenever the house says they changed. */
class ShoppingModel(val state: ShoppingState?, val failed: Boolean, val reload: () -> Unit)

@Composable
fun rememberShoppingModel(): ShoppingModel {
    val api = LocalHaApi.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ShoppingState?>(null) }
    var failed by remember { mutableStateOf(false) }
    val reload: () -> Unit = {
        scope.launch {
            val parsed = parseShopping(api?.ask("church_drive/shopping", JSONObject()))
            if (parsed != null) {
                state = parsed
                failed = false
            } else if (state == null) failed = true
        }
    }
    LaunchedEffect(api) { reload() }
    // A read that failed (the line to the house was down for a moment) is tried again every few seconds, rather than leaving the page on its error.
    LaunchedEffect(api, failed) { if (failed && state == null) { kotlinx.coroutines.delay(3_000); reload() } }
    DisposableEffect(api) {
        val sub = api?.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_shopping_changed")) { reload() } ?: -1
        onDispose { if (sub >= 0) api?.close(sub) }
    }
    return ShoppingModel(state, failed, reload)
}

private typealias Send = (String, JSONObject, (Any?) -> Unit) -> Unit

/** The list id [ShoppingScreen] is given to start a new steps list (as "new" starts a shopping list). */
const val NEW_STEPS = "new-steps"

private const val NOT_READY = "Couldn't read the shopping lists. The house may need Clive 0.42 or newer."

/**
 * A shopping list as a full page you can scroll and leave with Back: tick each item Bought or Not available, add more,
 * change who it is for, its date and where it will be bought. [listId] is a list's id, or "new" to make one.
 */
@Composable
fun ShoppingScreen(listId: String, onClose: () -> Unit) {
    val api = LocalHaApi.current
    val model = rememberShoppingModel()
    var id by remember(listId) { mutableStateOf(listId) }
    var editing by remember(listId) { mutableStateOf(listId == "new" || listId == NEW_STEPS) }
    var message by remember { mutableStateOf("") }
    val list = model.state?.lists?.firstOrNull { it.id == id }
    // A steps list is orchid and a project amber, as on the To-Do app's Home and Projects pages; a shopping list keeps its coral.
    val checklist = list?.let { it.isSteps || it.isProject } ?: (listId == NEW_STEPS)
    val tone = toneColors(if (list?.isProject == true) Tone.Lights else if (checklist) Tone.Calendar else Tone.Shopping)
    val steps = checklist
    val send: Send = { type, params, then ->
        api?.request(type, params) { r ->
            if (r == null) message = "That didn't work. Try again." else {
                message = ""
                then(r)
            }
            model.reload()
        }
    }
    PopupWindow(onDismissRequest = onClose, handleBack = { if (editing && list != null) { editing = false; true } else false }) { close ->
        val back = { if (editing && list != null) editing = false else close() }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.clickable { back() }.padding(12.dp)) {
                        HaIcon("mdi:arrow-left", CdVectors.Info, MaterialTheme.colorScheme.onBackground, 24.dp)
                    }
                    Text(
                        if (editing) (if (list == null) (if (steps) "New steps list" else "New shopping list") else if (steps) "Edit steps" else "Edit list")
                        else list?.title ?: (if (steps) "Steps" else "Shopping"),
                        style = MaterialTheme.typography.titleLarge, maxLines = 1, modifier = Modifier.weight(1f),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
                    val state = model.state
                    when {
                        state == null -> Text(if (model.failed) (if (api?.connected == false) "Can't reach the house right now. Trying again…" else NOT_READY) else "Loading…")
                        editing -> ShoppingForm(list, steps, state, tone, send, { newId -> if (newId != null) id = newId; editing = false }, back)
                        list == null -> Text("This list has been deleted or finished.")
                        list.isSteps || list.isProject -> ChecklistView(list, tone, send, { editing = true }, close)
                        else -> ShoppingItemsView(list, state, tone, send, { editing = true }, close)
                    }
                    Spacer(Modifier.height(96.dp)) // room to scroll the last buttons clear of the gesture bar (a dialog window doesn't always report that bar's height)
                }
            }
        }
    }
}

/** Start navigation to [p] in Google Maps, or open its directions page if the Maps app isn't there. */
private fun navigateTo(context: Context, p: ShoppingPlace) {
    val nav = Intent(Intent.ACTION_VIEW, Uri.parse(navigationUri(p))).setPackage("com.google.android.apps.maps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(nav)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsWebUrl(p))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun ShoppingItemsView(list: ShoppingList, state: ShoppingState, tone: ToneColors, send: Send, onEdit: () -> Unit, onDeleted: () -> Unit) {
    val neutral = toneColors(Tone.Grey)
    val context = LocalContext.current
    val meta = listOf(whenText(list.date.ifEmpty { null }), list.time.takeIf { list.date.isNotEmpty() && !list.done }.orEmpty(), list.people.joinToString(", "), list.places.joinToString(", ") { it.name })
        .filter { it.isNotBlank() }.joinToString(" · ")
    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (list.places.isNotEmpty() && !list.done) {
        TileRow(list.places.map { p -> TileItem("mdi:navigation-variant", "Navigate to ${p.name}", true) { navigateTo(context, p) } }, tone, neutral.onContainer)
    }
    val steps = list.isSteps
    val total = list.items.size
    Text(
        if (total == 0) (if (steps) "No steps yet." else "Nothing on the list yet.") else "${total - list.open} of $total done" + if (steps) " · ${list.open} to do" else "",
        style = MaterialTheme.typography.titleSmall,
    )
    if (list.done) {
        val missed = if (steps) 0 else list.items.count { it.status == "unavailable" }
        EntityCard(tone.container, tone.onContainer) {
            Text("All done. This list goes tomorrow.", style = MaterialTheme.typography.titleMedium)
            if (missed > 0) Text("$missed ${if (missed == 1) "wasn't" else "weren't"} available; you'll be reminded next time.", style = MaterialTheme.typography.bodyMedium)
        }
    }
    var text by remember(list.id) { mutableStateOf("") }
    WashField(text, { text = it }, if (steps) "Add a step" else "Add an item (or several, with commas)", tone)
    TileRow(
        listOf(
            TileItem("mdi:plus", "Add", text.isNotBlank()) {
                val items = splitItems(text)
                if (items.isNotEmpty()) {
                    send("church_drive/shopping/add", JSONObject().put("list", list.id).put("items", JSONArray(items))) { }
                    text = ""
                }
            },
        ),
        tone, neutral.onContainer, enabled = text.isNotBlank(),
    )
    val setStatus = { item: ShoppingItem, status: String ->
        send("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", status)) { }
    }
    // A shopping list's items are grouped by aisle, in the order a usual shop walks them.
    val openItems = list.items.filter { it.status == "open" }
    val aisles = if (steps) listOf("") else (state.categories + openItems.map { it.cat.ifBlank { "Other" } }).distinct().filter { c -> openItems.any { it.cat.ifBlank { "Other" } == c } }
    (if (steps) listOf("" to openItems) else aisles.map { c -> c to openItems.filter { it.cat.ifBlank { "Other" } == c } }).forEach { (aisle, group) ->
      if (aisle.isNotEmpty()) Text(aisle.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      group.forEach { item ->
        EntityCard(neutral.container, neutral.onContainer) {
            Text(item.text + if (item.qtyLabel.isNotEmpty()) " ${item.qtyLabel}" else "", style = MaterialTheme.typography.bodyLarge)
            if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TileRow(
                if (steps) listOf(TileItem("mdi:check", "Done", true) { setStatus(item, "bought") })
                else listOf(
                    TileItem("mdi:close", "Not available", false) { setStatus(item, "unavailable") },
                    TileItem("mdi:check", "Bought", true) { setStatus(item, "bought") },
                ),
                tone, neutral.onContainer,
            )
        }
      }
    }
    val finished = list.items.filter { it.status != "open" }
    if (finished.isNotEmpty()) {
        Text(if (steps) "Done" else "Bought and not available", style = MaterialTheme.typography.titleSmall)
        finished.forEach { item ->
            Row(modifier = Modifier.fillMaxWidth().clickable { setStatus(item, "open") }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.text + if (item.status == "unavailable") " (not available)" else "",
                    style = MaterialTheme.typography.bodyLarge, textDecoration = TextDecoration.LineThrough,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
                HaIcon("mdi:undo", CdVectors.Info, MaterialTheme.colorScheme.onSurfaceVariant, 22.dp)
            }
        }
    }
    var sure by remember(list.id) { mutableStateOf(false) }
    TileRow(
        listOf(
            TileItem("mdi:pencil-outline", "Edit", false) { onEdit() },
            TileItem("mdi:delete-outline", if (sure) "Tap again" else "Delete", sure) {
                if (sure) send("church_drive/shopping/delete", JSONObject().put("list", list.id)) { onDeleted() } else sure = true
            },
        ),
        toneColors(Tone.Red), neutral.onContainer,
    )
}

/**
 * A steps list or a project as a page: the step to do now leads (the next one for a list in order, a suggestion with an Another button for a list in any
 * order), then every step as a row to tick, an add box, and Edit and Delete. [onEdit] opens the form; [onDeleted] closes the page.
 */
@Composable
private fun ChecklistView(list: ShoppingList, tone: ToneColors, send: Send, onEdit: () -> Unit, onDeleted: () -> Unit) {
    val neutral = toneColors(Tone.Grey)
    val total = list.items.size
    val done = list.items.count { it.status != "open" }
    val pills = listOfNotNull(
        "$done of $total", if (list.people.size > 1) "Shared" else "Mine", if (list.ordered) "In order" else "Any order",
        whenText(list.date.ifEmpty { null }).takeIf { it.isNotBlank() },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { pills.forEach { AccentPill(it, tone.accent) } }
    val setStatus = { item: ShoppingItem, status: String ->
        send("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", status)) { }
    }
    // A later step's time has passed while an earlier one is not done: ask if the reminders need changing (decided 2026-12-12).
    val late = list.items.filter { it.id in list.overdue }
    if (late.isNotEmpty()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(androidx.compose.ui.graphics.Color(0xFFFDD663).copy(alpha = 0.18f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (late.size == 1) "A step is overdue" else "${late.size} steps are overdue", style = MaterialTheme.typography.titleMedium)
            Text(
                late.joinToString("\n") { "${it.text}, was ${stepWhen(it.at)}" } + "\nAn earlier step is not done yet. Do you still need these reminders?",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TileRow(
                listOf(
                    TileItem("mdi:clock-edit-outline", "Change the reminders", true) { onEdit() },
                    TileItem("mdi:check", "Leave as they are", false) { send("church_drive/shopping/overdue_ok", JSONObject().put("list", list.id)) { } },
                ),
                tone, tone.onContainer, perRow = 1,
            )
        }
    }
    val open = list.items.filter { it.status == "open" }
    var skip by remember(list.id) { mutableStateOf(0) }
    val pick = if (list.ordered || open.isEmpty()) open.firstOrNull() else open[skip % open.size]
    if (pick != null) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tone.accent.copy(alpha = 0.22f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text((if (list.ordered) "Next step" else "Suggested").uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(pick.text, style = MaterialTheme.typography.titleLarge)
            TileRow(
                listOfNotNull(
                    TileItem("mdi:check", "Done", true) { setStatus(pick, "bought") },
                    if (!list.ordered && open.size > 1) TileItem("mdi:refresh", "Another", false) { skip += 1 } else null,
                ),
                tone, tone.onContainer,
            )
        }
    } else if (total > 0) {
        Text("All done", style = MaterialTheme.typography.titleLarge)
    }
    var editStep by remember(list.id) { mutableStateOf<String?>(null) }
    var stepText by remember(list.id) { mutableStateOf("") }
    var text by remember(list.id) { mutableStateOf("") }
    val add = {
        val items = splitItems(text)
        if (items.isNotEmpty()) {
            send("church_drive/shopping/add", JSONObject().put("list", list.id).put("items", JSONArray(items))) { }
            text = ""
        }
    }
    EntityCard(tone.container, tone.onContainer) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(tone.onContainer.copy(alpha = 0.25f))) {
            if (total > 0) Box(Modifier.fillMaxWidth(done.toFloat() / total).height(6.dp).clip(RoundedCornerShape(3.dp)).background(tone.accent))
        }
        if (total == 0) Text("No steps yet.", style = MaterialTheme.typography.bodyMedium)
        list.items.forEachIndexed { i, item ->
            val isDone = item.status != "open"
            if (editStep == item.id) {
                // Rename a step or take it out; a tap on the pencil again, or Save, closes it.
                WashField(stepText, { stepText = it }, "Step", tone)
                TileRow(
                    listOf(
                        TileItem("mdi:delete-outline", "Remove", false) {
                            send("church_drive/shopping/item", JSONObject().put("list", list.id).put("item", item.id).put("status", "remove")) { }
                            editStep = null
                        },
                        TileItem("mdi:check", "Save", true) {
                            if (stepText.isNotBlank() && stepText.trim() != item.text) send("church_drive/shopping/rename", JSONObject().put("list", list.id).put("item", item.id).put("text", stepText.trim())) { }
                            editStep = null
                        },
                    ),
                    tone, tone.onContainer,
                )
            } else Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tone.accent.copy(alpha = if (item.id == pick?.id) 0.22f else 0.10f)).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f).clickable { setStatus(item, if (isDone) "open" else "bought") }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(Ui.TileHeight), contentAlignment = Alignment.Center) {
                        HaIcon(if (isDone) "mdi:checkbox-marked" else "mdi:checkbox-blank-outline", CdVectors.Info, if (isDone) tone.accent else tone.onContainer.copy(alpha = 0.7f), 24.dp)
                    }
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Text(
                            (if (list.ordered && !isDone) "${i + 1}  " else "") + item.text, style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (isDone) TextDecoration.LineThrough else null,
                            color = if (isDone) tone.onContainer.copy(alpha = 0.6f) else tone.onContainer,
                        )
                        val remind = listOfNotNull(item.place?.name, item.at.takeIf { it.isNotEmpty() }?.let { stepWhen(it) }).joinToString(" · ")
                        if (remind.isNotEmpty() && !isDone) Text(remind, style = MaterialTheme.typography.bodySmall, color = tone.accent)
                    }
                }
                Box(Modifier.size(Ui.TileHeight).clickable(onClickLabel = "Edit step") { editStep = item.id; stepText = item.text }, contentAlignment = Alignment.Center) {
                    HaIcon("mdi:pencil-outline", CdVectors.Info, tone.onContainer.copy(alpha = 0.6f), 20.dp)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WashField(text, { text = it }, "", tone, Modifier.weight(1f), placeholder = "Add a step", imeAction = androidx.compose.ui.text.input.ImeAction.Done, onImeAction = add)
            Box(Modifier.size(Ui.TileHeight).clip(CircleShape).background(tone.onContainer.copy(alpha = if (text.isBlank()) 0.08f else 0.14f)).clickable(enabled = text.isNotBlank(), onClickLabel = "Add step") { add() }, contentAlignment = Alignment.Center) {
                HaIcon("cd:plus", CdVectors.Plus, tone.onContainer.copy(alpha = if (text.isBlank()) 0.5f else 1f), 24.dp)
            }
        }
    }
    var sure by remember(list.id) { mutableStateOf(false) }
    TileRow(
        listOf(
            TileItem("mdi:pencil-outline", "Edit", false) { onEdit() },
            TileItem("mdi:delete-outline", if (sure) "Tap again" else "Delete", sure) {
                if (sure) send("church_drive/shopping/delete", JSONObject().put("list", list.id)) { onDeleted() } else sure = true
            },
        ),
        toneColors(Tone.Red), neutral.onContainer,
    )
}

@Composable
private fun ShoppingForm(existing: ShoppingList?, steps: Boolean, state: ShoppingState, tone: ToneColors, send: Send, onSaved: (String?) -> Unit, onCancel: () -> Unit) {
    val neutral = toneColors(Tone.Grey)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var who by remember { mutableStateOf(existing?.people ?: listOfNotNull(state.mine.ifEmpty { null })) }
    var date by remember { mutableStateOf(existing?.date.orEmpty()) }
    var time by remember { mutableStateOf(existing?.time.orEmpty()) }
    var places by remember { mutableStateOf(existing?.places ?: emptyList()) }
    var ordered by remember { mutableStateOf(existing?.ordered ?: true) }
    // One box per item: Enter makes the next box and moves to it.
    var itemRows by remember { mutableStateOf(listOf("")) }
    val itemFocus = remember { mutableMapOf<Int, androidx.compose.ui.focus.FocusRequester>() }
    var focusRow by remember { mutableStateOf(-1) }
    LaunchedEffect(focusRow) { if (focusRow >= 0) { runCatching { itemFocus[focusRow]?.requestFocus() }; focusRow = -1 } }
    var withMissed by remember { mutableStateOf(!steps && existing == null && state.missed.isNotEmpty()) }
    // Saved places for a steps list: the house's zones (Home Assistant), without the shops ("Shopping: Tesco ..." zones only detect a supermarket).
    val api = LocalHaApi.current
    var zones by remember { mutableStateOf<List<ShoppingPlace>>(emptyList()) }
    LaunchedEffect(steps, api) {
        if (steps) {
            val all = api?.ask("get_states", JSONObject()) as? JSONArray
            zones = all?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty().mapNotNull { o -> savedPlaceOf(o) }.sortedWith(compareBy({ it.name != "Home" }, { it.name.lowercase() }))
        }
    }
    var perStep by remember { mutableStateOf(existing?.perStep ?: false) }
    // A step's own place and time, by step (a new list: its row number; an existing one: its id).
    val stepPlace = remember { androidx.compose.runtime.mutableStateMapOf<String, ShoppingPlace>() }
    val stepAt = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    LaunchedEffect(existing?.id) {
        existing?.items?.forEach { i -> i.place?.let { stepPlace[i.id] = it }; if (i.at.isNotEmpty()) stepAt[i.id] = i.at }
    }
    var searching by remember { mutableStateOf<String?>(null) }  // "list" while the list's map search is open
    var editKey by remember { mutableStateOf<String?>(null) }  // the step open in its editor: a new list's row number, or an existing step's id
    var error by remember { mutableStateOf("") }
    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    WashField(name, { name = it }, "Name", tone)
    Text("Who is it for?", style = MaterialTheme.typography.labelLarge)
    TileRow(state.people.map { p -> TileItem("mdi:account-outline", p, p in who) { who = if (p in who) who - p else who + p } }, tone, neutral.onContainer)
    if (steps) {
        Text("Order", style = MaterialTheme.typography.labelLarge)
        TileRow(listOf(TileItem("mdi:sort-numeric-ascending", "In order", ordered) { ordered = true }, TileItem("mdi:shuffle-variant", "Any order", !ordered) { ordered = false }), tone, neutral.onContainer)
        Text(
            if (ordered) "One step at a time, in the order you list them." else "Tick them in any order; the app suggests which to do next.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(if (steps) "Day (optional)" else "Day to go shopping", style = MaterialTheme.typography.labelLarge)
    val today = LocalDate.now()
    var pickingDate by remember { mutableStateOf(false) }
    val picked = date.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val dayChoice = if (picked == null) "No date" else DUE_CHOICES.drop(1).firstOrNull { dueDateOf(it, today) == picked }
    OptionRow(DUE_CHOICES, dayChoice, tone) { c -> date = dueDateOf(c, today)?.toString().orEmpty() }
    if (picked != null) Text(dateWords(picked, today), style = MaterialTheme.typography.bodySmall)
    TileRow(listOf(TileItem("mdi:calendar-edit", "Pick a date", picked != null && dayChoice == null) { pickingDate = true }), tone, neutral.onContainer, perRow = 1)
    if (pickingDate) DatePickDialog(picked ?: today, { date = it.toString(); pickingDate = false }, { pickingDate = false })
    if (date.isNotEmpty()) TimeTile("Time", time.ifEmpty { "09:00" }, tone) { time = it }
    if (steps) {
        Text("Remind me (optional)", style = MaterialTheme.typography.labelLarge)
        TileRow(
            listOf(
                TileItem("cd:pin", "One place for the list", !perStep) { perStep = false },
                TileItem("cd:pin-person", "A place or time per step", perStep) { perStep = true },
            ),
            tone, neutral.onContainer, perRow = 2,
        )
        if (!perStep) {
            val here = places.firstOrNull()
            AppDropdown(
                value = here?.name ?: "Choose a place", options = listOf("No place") + zones.map { it.name },
                onPick = { n -> places = zones.filter { it.name == n }.take(1); if (searching == "list") searching = null },
                tone = tone, extra = "Other: search Google Maps", onExtra = { searching = "list" }, label = "Choose a place",
            )
            if (zones.isNotEmpty()) Text("Saved places only. Shops are kept out of this list.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (searching == "list") PlaceSearch(send, tone, neutral.onContainer, places) { p -> places = listOf(p); searching = null }
        }
    } else {
        Text("Where will you buy it?", style = MaterialTheme.typography.labelLarge)
        PlaceSearch(send, tone, neutral.onContainer, places, multiple = true) { p ->
            if (places.none { it.lat == p.lat && it.lon == p.lon } && places.size < 5) places = places + p
        }
        if (places.isNotEmpty()) TileRow(places.map { p -> TileItem("mdi:map-marker-remove-outline", p.name, true) { places = places - p } }, tone, neutral.onContainer)
    }
    if (steps && perStep && existing != null) {
        Text("Steps", style = MaterialTheme.typography.labelLarge)
        existing.items.filter { it.status == "open" }.forEachIndexed { n, it2 ->
            StepRow(n + 1, it2.text, stepSummary(stepPlace[it2.id], stepAt[it2.id].orEmpty()), tone) { editKey = it2.id }
        }
        Text("Tap a step to add a place or time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    editKey?.let { key ->
        val idx = key.toIntOrNull()
        val old = existing?.items?.firstOrNull { it.id == key }
        StepSheet(
            text = if (existing == null && idx != null) itemRows.getOrElse(idx) { "" } else null, shown = old?.text.orEmpty(), place = stepPlace[key], at = stepAt[key].orEmpty(),
            zones = zones, send = send, tone = tone,
            onSave = { t, p, at ->
                if (t != null && idx != null) itemRows = itemRows.toMutableList().also { it[idx] = t }
                if (p != null) stepPlace[key] = p else stepPlace.remove(key)
                if (at.isNotEmpty()) stepAt[key] = at else stepAt.remove(key)
                editKey = null
            },
            onRemove = if (existing == null && idx != null) ({
                itemRows = itemRows.toMutableList().also { it.removeAt(idx) }.ifEmpty { listOf("") }
                // later rows move up one place
                val moved = (idx + 1 until itemRows.size + 1).map { it.toString() }
                val keepP = moved.associateWith { stepPlace[it] }; val keepA = moved.associateWith { stepAt[it] }
                (idx until itemRows.size + 1).forEach { stepPlace.remove(it.toString()); stepAt.remove(it.toString()) }
                moved.forEach { k -> val nk = (k.toInt() - 1).toString(); keepP[k]?.let { stepPlace[nk] = it }; keepA[k]?.let { stepAt[nk] = it } }
                editKey = null
            }) else null,
            onCancel = { editKey = null },
        )
    }
    if (existing == null) {
        itemRows.forEachIndexed { i, row ->
            if (steps && perStep && i < itemRows.lastIndex && row.isNotBlank()) {
                StepRow(i + 1, row, stepSummary(stepPlace[i.toString()], stepAt[i.toString()].orEmpty()), tone) { editKey = i.toString() }
                return@forEachIndexed
            }
            val requester = itemFocus.getOrPut(i) { androidx.compose.ui.focus.FocusRequester() }
            WashField(
                row, { v -> itemRows = itemRows.toMutableList().also { it[i] = v } }, if (steps) (if (perStep) "Add a step" else "Step") else "Item", tone,
                modifier = Modifier.focusRequester(requester), imeAction = androidx.compose.ui.text.input.ImeAction.Next,
                onImeAction = {
                    if (row.isNotBlank()) {
                        if (i == itemRows.lastIndex) itemRows = itemRows + ""
                        focusRow = i + 1
                    }
                },
            )
        }
        if (steps && perStep) Text("Press Next to add the step, then tap it to add a place or time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!steps && state.missed.isNotEmpty()) {
            val n = state.missed.size
            TileRow(
                listOf(TileItem("cd:alert-circle-off", "Add the $n not available last time", withMissed) { withMissed = !withMissed }),
                tone, neutral.onContainer,
            )
            Text(state.missed.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    TileRow(
        listOf(
            TileItem("mdi:close", "Cancel", false) { onCancel() },
            TileItem("mdi:check", if (existing == null) "Make the list" else "Save", true) {
                if (who.isEmpty()) {
                    error = "Choose who the list is for."
                } else if (existing == null) {
                    val body = JSONObject().put("name", name.trim()).put("people", JSONArray(who)).put("date", date).put("time", if (date.isEmpty()) "" else time.ifEmpty { "09:00" }).put("places", JSONArray(places.map { it.toJson() }))
                        .put("items", if (steps && perStep) JSONArray(itemRows.mapIndexedNotNull { i, t -> t.trim().takeIf { it.isNotEmpty() }?.let { text -> stepJson(text, stepPlace[i.toString()], stepAt[i.toString()]) } }) else JSONArray(splitItems(itemRows.joinToString("\n")))).put("include_missed", withMissed)
                    if (steps) body.put("kind", "steps").put("ordered", ordered).put("per_step", perStep)
                    send("church_drive/shopping/create", body) { r -> onSaved(((r as? JSONObject)?.optJSONObject("list"))?.optString("id")) }
                } else {
                    val body = JSONObject().put("list", existing.id).put("name", name.trim()).put("people", JSONArray(who)).put("date", date).put("time", if (date.isEmpty()) "" else time.ifEmpty { "09:00" }).put("places", JSONArray(places.map { it.toJson() }))
                    if (steps) body.put("ordered", ordered).put("per_step", perStep)
                    send("church_drive/shopping/update", body) { onSaved(null) }
                    if (steps && perStep) existing.items.forEach { i ->
                        if (stepPlace[i.id] != i.place || (stepAt[i.id] ?: "") != i.at) {
                            send("church_drive/shopping/step_reminder", JSONObject().put("list", existing.id).put("item", i.id).put("place", stepPlace[i.id]?.toJson() ?: JSONObject.NULL).put("at", stepAt[i.id] ?: "")) { }
                        }
                    }
                }
            },
        ),
        tone, neutral.onContainer,
    )
}

/** The dashboard's `custom:shopping-card`: the open lists, a way to make one, and what wasn't available last time. */
@Composable
fun ShoppingCard(config: JSONObject) {
    val model = rememberShoppingModel()
    val tone = toneColors(Tone.Shopping)
    var open by remember { mutableStateOf<String?>(null) }
    open?.let { ShoppingScreen(it) { open = null } }
    EntityCard(tone.container, tone.onContainer) {
        config.optString("title").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        val state = model.state
        if (state == null) {
            Text(if (model.failed) NOT_READY else "Loading…", style = MaterialTheme.typography.bodyMedium)
        } else {
            val lists = openLists(state, if (config.optBoolean("all")) null else state.mine)
            if (lists.isEmpty()) Text("No shopping lists.", style = MaterialTheme.typography.bodyMedium)
            lists.forEach { l ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { open = l.id }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HaIcon("mdi:cart-outline", CdVectors.Info, tone.accent, 26.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(l.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        val sub = listOf(whenText(l.date.ifEmpty { null }), l.time.takeIf { l.date.isNotEmpty() }.orEmpty(), l.people.joinToString(", "), l.places.joinToString(", ") { it.name })
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f), maxLines = 1)
                    }
                    Text("${l.open} to get", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (state.missed.isNotEmpty()) {
                Text("Not available last time: ${state.missed.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
            }
        }
        TileRow(listOf(TileItem("mdi:plus", "New shopping list", false) { open = "new" }), tone, tone.onContainer)
    }
}

/** "Tomorrow 08:30" / "Sat 12 Dec 08:30" for a step's time ("YYYY-MM-DD HH:MM"), or the text as it came when it can't be read. */
fun stepWhen(at: String): String {
    val day = runCatching { LocalDate.parse(at.take(10)) }.getOrNull() ?: return at
    return dateWords(day, LocalDate.now()) + " " + at.drop(11).take(5)
}

private fun stepJson(text: String, place: ShoppingPlace?, at: String?): JSONObject =
    JSONObject().put("text", text).also { o -> place?.let { o.put("place", it.toJson()) }; if (!at.isNullOrEmpty()) o.put("at", at) }

/** A saved place from a Home Assistant state: a zone that is not a shop ("Shopping: ..." zones only detect a supermarket). The house zone is "Home". */
fun savedPlaceOf(o: JSONObject): ShoppingPlace? {
    val id = o.optString("entity_id")
    if (!id.startsWith("zone.")) return null
    val at = o.optJSONObject("attributes") ?: return null
    val name = if (id == "zone.home") "Home" else at.optString("friendly_name").ifEmpty { return null }
    if (name.trim().startsWith("Shopping:", ignoreCase = true) || !at.has("latitude") || !at.has("longitude")) return null
    return ShoppingPlace(name, "", at.optDouble("latitude"), at.optDouble("longitude"))
}

/** "Shirebrook Post Office · Today 17:00", or "No reminder". */
private fun stepSummary(place: ShoppingPlace?, at: String): String =
    listOfNotNull(place?.name, at.takeIf { it.isNotEmpty() }?.let { stepWhen(it) }).joinToString(" \u00B7 ").ifEmpty { "No reminder" }

/** A step in a steps list (when a place or time per step is on): its number, words and reminder, and a pencil that opens its editor. */
@Composable
private fun StepRow(number: Int, text: String, summary: String, tone: ToneColors, onEdit: () -> Unit) {
    val ink = toneColors(Tone.Grey).onContainer
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f)).clickable(onClickLabel = "Edit step $number") { onEdit() }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("$number", style = MaterialTheme.typography.labelLarge, color = tone.accent)
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = ink)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = if (summary == "No reminder") ink.copy(alpha = 0.6f) else tone.accent)
        }
        HaIcon("mdi:pencil", CdVectors.Info, tone.accent, 24.dp)
    }
}

/**
 * One step's editor, a bottom sheet: its words (a new list only), its place (a saved place, or Other to search Google Maps), its day and its time.
 * Nothing changes until Save.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun StepSheet(
    text: String?, shown: String, place: ShoppingPlace?, at: String, zones: List<ShoppingPlace>, send: Send, tone: ToneColors,
    onSave: (String?, ShoppingPlace?, String) -> Unit, onRemove: (() -> Unit)?, onCancel: () -> Unit,
) {
    val neutral = toneColors(Tone.Grey)
    var words by remember { mutableStateOf(text.orEmpty()) }
    var here by remember { mutableStateOf(place) }
    var date by remember { mutableStateOf(at.take(10)) }
    var time by remember { mutableStateOf(at.drop(11).take(5).ifEmpty { "09:00" }) }
    var searching by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val picked = date.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val dayChoice = if (picked == null) "No date" else DUE_CHOICES.drop(1).firstOrNull { dueDateOf(it, today) == picked }
    BarSheet(onDismissRequest = onCancel, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Edit step", style = MaterialTheme.typography.titleLarge)
            if (text != null) {
                Text("Step", style = MaterialTheme.typography.labelLarge)
                WashField(words, { words = it }, "Step", tone)
            } else {
                Text(shown, style = MaterialTheme.typography.bodyLarge)
            }
            Text("Place (optional)", style = MaterialTheme.typography.labelLarge)
            AppDropdown(
                value = here?.name ?: "No place", options = listOf("No place") + zones.map { it.name },
                onPick = { n -> here = zones.firstOrNull { it.name == n }; searching = false },
                tone = tone, extra = "Other: search Google Maps", onExtra = { searching = true }, label = "Choose a place",
            )
            if (searching) PlaceSearch(send, tone, neutral.onContainer, listOfNotNull(here)) { p -> here = p; searching = false }
            Text("Day and time (optional)", style = MaterialTheme.typography.labelLarge)
            OptionRow(DUE_CHOICES, dayChoice, tone) { c -> date = dueDateOf(c, today)?.toString().orEmpty() }
            if (picked != null) Text(dateWords(picked, today), style = MaterialTheme.typography.bodySmall)
            TileRow(listOf(TileItem("mdi:calendar-edit", "Pick a date", picked != null && dayChoice == null) { pickingDate = true }), tone, neutral.onContainer, perRow = 1)
            if (pickingDate) DatePickDialog(picked ?: today, { date = it.toString(); pickingDate = false }, { pickingDate = false })
            if (date.isNotEmpty()) TimeTile("Time", time, tone) { time = it }
            TileRow(
                listOfNotNull(
                    onRemove?.let { TileItem("mdi:delete-outline", "Remove", false) { it() } },
                    TileItem("mdi:close", "Cancel", false) { onCancel() },
                    TileItem("mdi:check", "Save", true) {
                        onSave(if (text != null) words.trim() else null, here, if (date.isEmpty()) "" else "$date $time")
                    },
                ),
                tone, neutral.onContainer, perRow = 3,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Search Google Maps for a place and choose it: a search box, the results on a map and as rows (tap one to use it). [chosen] are drawn on the map;
 * [multiple] keeps the search open after a pick (a shopping list can have several places).
 */
@Composable
private fun PlaceSearch(send: Send, tone: ToneColors, ink: androidx.compose.ui.graphics.Color, chosen: List<ShoppingPlace>, multiple: Boolean = false, onPick: (ShoppingPlace) -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ShoppingPlace>>(emptyList()) }
    var note by remember { mutableStateOf("") }
    val pick = { p: ShoppingPlace -> onPick(p); results = emptyList() }
    WashField(query, { query = it }, "Search Google Maps", tone)
    TileRow(
        listOf(
            TileItem("mdi:magnify", "Search", query.trim().length >= 2) {
                note = "Searching\u2026"
                results = emptyList()
                send("church_drive/maps/search", JSONObject().put("query", query.trim()).put("anywhere", true)) { r ->
                    val found = ((r as? JSONArray)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::parsePlace) } }).orEmpty()
                    results = found
                    note = if (found.isEmpty()) "Nothing found. Try the shop name and the town." else ""
                }
            },
        ),
        tone, ink, enabled = query.trim().length >= 2,
    )
    if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (results.isNotEmpty() || (multiple && chosen.isNotEmpty())) PlaceMap(results, chosen, pick)
    results.forEach { p ->
        Row(
            modifier = Modifier.fillMaxWidth().clickable { pick(p) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HaIcon("mdi:map-marker-outline", CdVectors.Info, tone.accent, 24.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.bodyLarge)
                Text(p.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
