package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.data
import java.time.LocalDateTime
import java.time.ZoneId

// The to-do highlights at the top of the Home page, as the dashboard's Home header has them: up to three of what is waiting
// for the signed-in person (their own list, the shared one, the chores for them and the house's jobs for them), overdue first.

val SHARED_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_shared", "todo.priorities_everyone")
val HOUSE_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_house", "todo.priorities_automatic")
val CLEANING_LIST: String get() = com.churchdrive.app.ha.LiveEntities.id("list_cleaning", "todo.cleaning")

/** One row of the highlights. */
data class Highlight(val uid: String, val list: String, val text: String, val overdue: Boolean, val auto: Boolean, val icon: String, val shopping: Boolean = false, val steps: Boolean = false, val house: Boolean = false, val kind: String = "", val at: LocalDateTime? = null)

/**
 * What is waiting, soonest due first (overdue before the rest), then in list order: the person's own, the shared list, the house's.
 * A repeating task is always on its list, so it shows only when it is due in the next two days; the house's jobs only when they are
 * for this person or everyone; the house's own jobs have no tick (the device clears them itself).
 */
fun todoHighlights(lists: Map<String, List<TodoItem>>, first: String?, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()): List<Highlight> {
    fun order(id: String) = when (id) { HOUSE_LIST -> 3; CLEANING_LIST -> 2; SHARED_LIST -> 1; else -> 0 }
    val soon = now.plusDays(2)
    val open = mutableListOf<Triple<TodoItem, String, HouseTask?>>()
    lists.keys.sortedBy { order(it) }.forEach { list ->
        lists[list].orEmpty().forEach { item ->
            if (item.done) return@forEach
            // A chore shows for the person it names, or everyone (one for someone else, or with no reminders, stays on the Cleaning page).
            if (list == CLEANING_LIST && whoChoiceOf(parseTaskWords(item.description).who, first) !in listOf("Everyone", "Just me")) return@forEach
            val repeat = parseTaskWords(item.description).repeat
            if (repeat != null && !repeat.equals("once", ignoreCase = true)) {
                val due = item.due?.let { dueTime(it, zone) }
                if (due != null && due.isAfter(soon)) return@forEach
            }
            val auto = list == HOUSE_LIST || Regex("^Automatic").containsMatchIn(item.description.orEmpty())
            val task = if (auto) houseTask(item) else null
            if (list == HOUSE_LIST && task != null && !houseTaskFor(task, first)) return@forEach
            open += Triple(item, list, task)
        }
    }
    val today = now.toLocalDate().toString()
    return open.withIndex()
        .sortedWith(compareBy({ it.value.first.due?.let { d -> dueTime(d, zone) } ?: LocalDateTime.MAX }, { it.index }))
        .map { (_, v) ->
            val (item, list, task) = v
            Highlight(
                item.uid, list, item.summary,
                overdue = item.due?.take(10)?.let { it < today } == true,
                // No tick for the house's own jobs, nor for a shopping list: it is finished by finishing its items.
                auto = task != null || shoppingIdOf(item.description).isNotEmpty(),
                shopping = shoppingIdOf(item.description).isNotEmpty() && !isStepsTask(item.description),
                steps = shoppingIdOf(item.description).isNotEmpty() && isStepsTask(item.description),
                house = task != null,
                kind = task?.kind.orEmpty(),
                at = item.due?.let { dueTime(it, zone) },
                // The house's own icons, by where the task comes from: the person, the group, the cart, the steps list, the house.
                icon = task?.icon ?: if (shoppingIdOf(item.description).isNotEmpty()) (if (isStepsTask(item.description)) "cd:steps" else "cd:cart") else if (list == CLEANING_LIST) "cd:sparkles" else if (list == SHARED_LIST) "cd:group" else "cd:person",
            )
        }
}

@Composable
fun TodoHighlights(entities: Map<String, EntityState>, call: CallService, onOpen: () -> Unit, onOpenTask: (Highlight) -> Unit = { onOpen() }) {
    val me = LocalUserName.current
    val first = me?.trim()?.substringBefore(' ')
    val mine = myTodoList(me)
    val own = rememberTodoItems(mine.orEmpty(), entities)
    val shared = rememberTodoItems(SHARED_LIST, entities)
    val cleaning = rememberTodoItems(CLEANING_LIST, entities)
    val house = rememberTodoItems(HOUSE_LIST, entities)
    var ticked by remember { mutableStateOf(setOf<String>()) }
    val lists = buildMap {
        if (mine != null) own?.let { put(mine, it) }
        shared?.let { put(SHARED_LIST, it) }
        cleaning?.let { put(CLEANING_LIST, it) }
        house?.let { put(HOUSE_LIST, it) }
    }
    val items = todoHighlights(lists, first).filter { it.uid !in ticked }
    val shown = items.take(HIGHLIGHT_ROWS)
    val extra = items.size - shown.size
    TodoHighlightsView(shown, extra, own != null || shared != null || cleaning != null || house != null, onOpen, onOpenTask) { h ->
        ticked = ticked + h.uid
        call("todo", "update_item", h.list, data("item" to h.uid, "status" to "completed"))
    }
}

/** The card always has room for this many rows, so it is the same height with no task, one, two or three (nothing below it jumps). */
const val HIGHLIGHT_ROWS = 3

/** A row's height and the gap between rows, and so the card's fixed list height: three rows and two gaps. */
private val HIGHLIGHT_ROW_HEIGHT = 26.dp

/** How strongly a pill is tinted in its list's colour (it was 16% over a purple card, which washed the colours into each other). */
const val HIGHLIGHT_TINT = 0.40f
internal val HIGHLIGHT_GAP = 4.dp
internal val HIGHLIGHT_LIST_HEIGHT = HIGHLIGHT_ROW_HEIGHT * HIGHLIGHT_ROWS + HIGHLIGHT_GAP * (HIGHLIGHT_ROWS - 1)

/** The highlights card itself: up to three pills (tick circle on those that can be ticked) and the "+N more" tile that opens the to-do page ([showOpen] false in the To-Do app itself, where that tile would lead nowhere). */
/** The tone a highlight's pill wears, by what it is: overdue red, steps, shopping, a house job, the shared list's own teal-blue, else the person's Tasks colour. */
fun highlightTone(h: Highlight): Tone = when {
    h.overdue -> Tone.Red
    h.kind == "calendar" -> Tone.Agenda
    h.steps -> Tone.Calendar
    h.shopping -> Tone.Shopping
    h.auto -> Tone.TodoHouse
    h.list == SHARED_LIST -> Tone.TodoShared
    else -> Tone.Tasks
}

@Composable
fun TodoHighlightsView(shown: List<Highlight>, extra: Int, loaded: Boolean, onOpen: () -> Unit, onOpenTask: (Highlight) -> Unit, showOpen: Boolean = true, below: (@Composable () -> Unit)? = null, onTick: (Highlight) -> Unit) {
    val purple = toneColors(Tone.Tasks)
    val green = toneColors(Tone.Green)
    // The card is the neutral grey: each pill says which list it is from by its own colour, not a purple wash over all of them.
    val neutral = toneColors(Tone.Grey)
    EntityCard(neutral.container, neutral.onContainer) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().height(HIGHLIGHT_LIST_HEIGHT), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HIGHLIGHT_GAP)) {
                if (shown.isEmpty()) {
                    HighlightPill(if (loaded) "Nothing waiting on you" else "Loading your to-dos…", if (loaded) "mdi:check-circle-outline" else "cd:todo", if (loaded) green else purple, null, onOpen)
                }
                shown.forEach { h ->
                    HighlightPill(h.text, h.icon, toneColors(highlightTone(h)), if (h.auto) null else ({
                        onTick(h)
                    }), { onOpenTask(h) })
                }
            }
            if (showOpen) {
            Column(
                Modifier.width(58.dp).fillMaxHeight().background(purple.accent.copy(alpha = 0.22f), RoundedCornerShape(12.dp)).clickable { onOpen() }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HaIcon("cd:todo", CdVectors.Todo, purple.onContainer, 22.dp)
                Text(if (extra > 0) "+$extra more" else "Tasks", color = purple.onContainer, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            }
        }
        below?.invoke()
      }
    }
}

@Composable
fun HighlightPill(text: String, icon: String, tone: ToneColors, onTick: (() -> Unit)?, onOpen: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().height(HIGHLIGHT_ROW_HEIGHT).background(tone.accent.copy(alpha = HIGHLIGHT_TINT), RoundedCornerShape(13.dp)).then(if (onOpen != null) Modifier.clickable { onOpen() } else Modifier)
            .padding(start = 8.dp, end = if (onTick != null) 4.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HaIcon(icon, CdVectors.Info, tone.onContainer, 16.dp)
        Text(text, Modifier.weight(1f), color = tone.onContainer, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onTick != null) Box(
            Modifier.size(22.dp).border(2.dp, tone.accent.copy(alpha = 0.7f), CircleShape).clickable { onTick() },
            contentAlignment = Alignment.Center,
        ) { HaIcon("mdi:check", CdVectors.Info, MaterialTheme.colorScheme.onSurface, 14.dp) }
    }
}
