package com.churchdrive.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.data
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Edit a task: its name, day, repeat, who is reminded and notes; or delete it. */
@Composable
fun TaskDialog(item: TodoItem, listId: String, first: String?, tone: ToneColors, call: CallService, onClose: () -> Unit) {
    val today = remember { LocalDate.now() }
    val words = remember(item) { parseTaskWords(item.description) }
    val keepDay = remember(item) { item.due?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    var name by remember { mutableStateOf(item.summary) }
    var due by remember { mutableStateOf(dueChoiceOf(item.due, today)) }
    // A day picked from the calendar: it wins over the day choices, and for a repeating task it is its next date.
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    var picking by remember { mutableStateOf(false) }
    var repeat by remember { mutableStateOf(repeatChoiceOf(words.repeat)) }
    var who by remember { mutableStateOf(whoChoiceOf(words.who, first)) }
    var time by remember { mutableStateOf(timeOf(words.repeat) ?: timeOf(item.due?.takeIf { 'T' in it }?.substringAfter('T')) ?: "09:00") }
    var notes by remember { mutableStateOf(words.notes) }
    // Who a shared task is for and the place it reminds at: kept by the house (see TaskExtras).
    val api = LocalHaApi.current
    val extras = rememberTaskExtras(listId, item.uid, first)

    val dueOptions = DUE_CHOICES + if (due == "Keep") listOf("Keep") else emptyList()
    val repeatOptions = REPEAT_CHOICES + if (repeat !in REPEAT_CHOICES) listOf(repeat) else emptyList()
    val whoOptions = WHO_CHOICES + if (who !in WHO_CHOICES) listOf(who) else emptyList()
    val repeating = repeat != "None"
    val cleaned = cleanTime(time)

    val save = {
        val day = picked ?: dueDateOf(due, today) ?: keepDay ?: today
        val timeOrNull = if (repeating || due != "No date" || picked != null) cleaned else null
        val words2 = repeatWords(repeat, cleaned ?: "09:00", day)
        val fields = updateFields(
            item.uid, name, due, if (due == "No date" && picked == null) null else timeOrNull, today,
            buildDescription(words2, whoWords(who, first), notes), picked,
        )
        call("todo", "update_item", listId, data(*fields.map { it.key to (it.value ?: JSONObject.NULL) }.toTypedArray()))
        extras.save(api)
        onClose()
    }
    var sure by remember { mutableStateOf(false) }
    val delete = {
        call("todo", "remove_item", listId, data("item" to item.uid))
        extras.forget(api)
        onClose()
    }

    FullPage("Edit task", onClose, tone = tone) {
        WashField(name, { name = it }, "Task", tone)
        Text(if (repeating) "Next due" else "Day", style = MaterialTheme.typography.labelLarge)
        OptionRow(dueOptions, if (picked != null) "" else due, tone) { due = it; picked = null }
        // Any day, for when a repeating task's next date has to be moved by hand (the repeat carries on from it).
        val shown = picked ?: dueDateOf(due, today) ?: keepDay
        if (shown != null) Text("${dateWords(shown, today)}${if (repeating) ": the ones after it follow from this date" else ""}", style = MaterialTheme.typography.bodySmall)
        TileRow(listOf(TileItem("mdi:calendar-edit", "Pick a date", picked != null) { picking = true }), tone, tone.onContainer, perRow = 1)
        if (picking) DatePickDialog(shown, { picked = it; picking = false }, { picking = false })
        Text("Repeat", style = MaterialTheme.typography.labelLarge)
        OptionRow(repeatOptions, repeat, tone) { repeat = it }
        if (repeating || due != "No date" || picked != null) {
            // The time is chosen on the clock, like every other time in the app.
            TimeTile(if (repeating) "Time" else "Reminder time", cleaned ?: "09:00", tone) { time = it }
        }
        if (repeating) {
            Text("Remind", style = MaterialTheme.typography.labelLarge)
            OptionRow(whoOptions, who, tone) { who = it }
        }
        TaskExtrasFields(extras, tone, first)
        WashField(notes, { notes = it }, "Notes", tone, singleLine = false, minLines = 3)
        TileRow(
            listOf(
                TileItem("mdi:close", "Cancel", false) { onClose() },
                TileItem("mdi:check", "Save", true) { if (name.isNotBlank() && (!repeating || cleaned != null)) save() },
            ),
            tone, tone.onContainer,
        )
        TileRow(
            listOf(TileItem("mdi:delete-outline", if (sure) "Tap again to delete" else "Delete", sure) { if (sure) delete() else sure = true }),
            toneColors(Tone.Red), tone.onContainer,
        )
    }
}
