package com.churchdrive.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ui.AppAlert
import com.churchdrive.app.ui.BIN_KINDS
import com.churchdrive.app.ui.BinDay
import com.churchdrive.app.ui.BinKind
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.DatePickDialog
import com.churchdrive.app.ui.FullPage
import com.churchdrive.app.ui.PickDialog
import com.churchdrive.app.ui.TileItem
import com.churchdrive.app.ui.TileRow
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneCard
import com.churchdrive.app.ui.SectionHeaderRow
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.addBinDay
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.changeBinDay
import com.churchdrive.app.ui.binLabels
import com.churchdrive.app.ui.binDayLabel
import com.churchdrive.app.ui.binDaysFrom
import com.churchdrive.app.ui.binKind
import com.churchdrive.app.ui.hourLabel
import com.churchdrive.app.ui.toneColors
import java.time.LocalDate

private fun binIconName(kind: BinKind) = if (kind.key == "food") "cd:food-caddy" else "cd:wheelie-bin"

/** A bin as a small round chip in its colour (dimmed when it is not going out). */
@Composable
private fun BinChip(kind: BinKind, on: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier.size(40.dp).clip(CircleShape).background(if (on) kind.tint else kind.tint.copy(alpha = 0.18f))
            .let { if (onClick != null) it.clickable(onClickLabel = kind.label) { onClick() } else it },
        contentAlignment = Alignment.Center,
    ) { CdIcon(binIconName(kind), if (on) Color.White else Color.White.copy(alpha = 0.55f), 24.dp) }
}

/** The Cleaning card: which bins go out next, with the next few days beneath. Opens the Bins page. */
@Composable
fun BinsCard(vm: TodoModel) {
    val tone = toneColors(Tone.Blinds)
    val schedule = vm.bins
    val today = LocalDate.now()
    val next = schedule?.let { binDaysFrom(it.days, today) }.orEmpty()
    SectionHeaderRow("Bins", next.firstOrNull()?.let { binDayLabel(it.date, today) }, tone.accent) { CdIcon("cd:wheelie-bin", tone.accent, 20.dp) }
    ToneCard(Tone.Blinds, onClick = { vm.binsOpen = true }) { ink, soft ->
        val first = next.firstOrNull()
        if (first == null) {
            Text(if (schedule == null) "Loading the bin days…" else "Add your bin days from a photo.", color = ink, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("Next collection", color = ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(binDayLabel(first.date, today), color = soft, style = MaterialTheme.typography.bodyMedium)
            first.bins.mapNotNull { binKind(it) }.forEach { k ->
                Row(
                    Modifier.fillMaxWidth().background(k.tint, CircleShape).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CdIcon(binIconName(k), Color.White, 26.dp)
                    Text(k.label, color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(k.colour, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (next.size > 1) Text("After that", color = ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            next.drop(1).take(2).forEach { d ->
                Row(Modifier.fillMaxWidth().background(tone.accent.copy(alpha = 0.12f), CircleShape).padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(binDayLabel(d.date, today), color = ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { d.bins.mapNotNull { binKind(it) }.forEach { k -> Box(Modifier.size(32.dp).clip(CircleShape).background(k.tint), contentAlignment = Alignment.Center) { CdIcon(binIconName(k), Color.White, 18.dp) } } }
                }
            }
        }
    }
}

/** The Bins page: the coming days, ways to fill the schedule (photo, the council, by hand), the reminder, and the check-it-first editor. */
@Composable
fun BinsPage(vm: TodoModel) {
    val tone = toneColors(Tone.Blinds)
    val schedule = vm.bins
    val draft = vm.binsDraft
    val today = LocalDate.now()
    var camera by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var hourPick by remember { mutableStateOf(false) }
    var datePick by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BinDay?>(null) }
    var uprn by remember(schedule?.uprn) { mutableStateOf(schedule?.uprn.orEmpty()) }
    if (camera) PhotoCaptureScreen("Bin calendar", "Fit the calendar in view, then take the photo", { vm.readBinPhoto(it) }) { camera = false }
    if (asking) {
        AppAlert(
            onDismissRequest = { asking = false }, title = { Text("Your address number") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("The council looks your bin days up by the number it gives your address (a UPRN). You can find it on whatsmyuprn.com.")
                    WashField(uprn, { uprn = it.filter(Char::isDigit).take(12) }, "UPRN", tone, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { asking = false; vm.lookupBins(uprn) }, enabled = uprn.isNotBlank()) { Text("Look up") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { asking = false }) { Text("Cancel") } },
        )
    }
    if (hourPick) PickDialog("Remind everyone at", (17..22).toList(), schedule?.hour, { hourLabel(it) + " the evening before" }, { hourPick = false }) { vm.saveBins(schedule?.days.orEmpty(), hour = it) }
    if (datePick) DatePickDialog(today, { d -> vm.binsDraft = addBinDay(draft.orEmpty(), d.toString(), listOf("general")) }) { datePick = false }
    editing?.let { day -> BinDaySheet(day, today, tone, onDismiss = { editing = null }) { newDate, bins -> vm.binsDraft = changeBinDay(draft.orEmpty(), day.date, newDate, bins); editing = null } }
    FullPage("Bins", onBack = { vm.binsOpen = false; vm.binsDraft = null }, handleBack = { if (draft != null) { vm.binsDraft = null; true } else false }, tone = tone) {
        vm.binsNote?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (vm.binsBusy) ToneCard(Tone.Blinds) { ink, _ -> Text("Working it out…", color = ink, style = MaterialTheme.typography.titleMedium) }
        if (draft != null) {
            ToneCard(Tone.Blinds) { ink, soft ->
                Text("Check these days", color = ink, style = MaterialTheme.typography.titleMedium)
                Text("Tap the pencil to change a day. Nothing is kept until you save.", color = soft, style = MaterialTheme.typography.bodySmall)
                binDaysFrom(draft, today.minusDays(14)).forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(binDayLabel(d.date, today), color = ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        d.bins.mapNotNull { binKind(it) }.forEach { BinChip(it, true) }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(tone.accent.copy(alpha = 0.18f)).clickable(onClickLabel = "Change ${binDayLabel(d.date, today)}") { editing = d },
                            contentAlignment = Alignment.Center,
                        ) { CdIcon("cd:pencil", tone.accent, 20.dp) }
                    }
                }
                TileRow(
                    listOf(
                        TileItem("mdi:plus", "Add a day", false) { datePick = true },
                        TileItem("mdi:close", "Cancel", false) { vm.binsDraft = null },
                        TileItem("mdi:check", "Save", true) { vm.saveBins(draft, uprn = uprn.ifBlank { null }) },
                    ),
                    tone, ink,
                )
            }
        } else {
            ToneCard(Tone.Blinds) { ink, soft ->
                Text("Coming up", color = ink, style = MaterialTheme.typography.titleMedium)
                val days = schedule?.let { binDaysFrom(it.days, today) }.orEmpty()
                if (days.isEmpty()) Text(if (schedule == null) "Loading…" else "No bin days yet.", color = soft, style = MaterialTheme.typography.bodyMedium)
                days.take(10).forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(binDayLabel(d.date, today), color = ink, style = MaterialTheme.typography.bodyLarge)
                            Text(binLabels(d.bins), color = soft, style = MaterialTheme.typography.bodySmall)
                        }
                        d.bins.mapNotNull { binKind(it) }.forEach { BinChip(it, true) }
                    }
                }
            }
            ToneCard(Tone.Blinds) { ink, soft ->
                Text("Fill in or change the days", color = ink, style = MaterialTheme.typography.titleMedium)
                TileRow(
                    listOf(
                        TileItem("mdi:camera", "From a photo", false) { vm.binsNote = null; camera = true },
                        TileItem("mdi:home-city-outline", "From the council", false) { asking = true },
                        TileItem("mdi:pencil", "Edit the days", false) { vm.binsDraft = schedule?.days.orEmpty() },
                    ),
                    tone, ink, perRow = 1,
                )
            }
            ToneCard(Tone.Blinds) { ink, soft ->
                Text("Reminder", color = ink, style = MaterialTheme.typography.titleMedium)
                Text("Everyone is told which bins go out, ${hourLabel(schedule?.hour ?: 19)} the evening before.", color = soft, style = MaterialTheme.typography.bodyMedium)
                TileRow(listOf(TileItem("mdi:clock-outline", "Change the time", false) { hourPick = true }), tone, ink, perRow = 1)
            }
        }
    }
}

/** The card for changing one bin day (decided 2026-12-12, Jamie): a bottom sheet with the date to move it to and the bins going out. Nothing is kept until the page is saved. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun BinDaySheet(day: BinDay, today: LocalDate, tone: com.churchdrive.app.ui.ToneColors, onDismiss: () -> Unit, onDone: (String, List<String>) -> Unit) {
    var date by remember(day.date) { mutableStateOf(day.date) }
    var bins by remember(day.date) { mutableStateOf(day.bins) }
    var picking by remember { mutableStateOf(false) }
    if (picking) DatePickDialog(runCatching { LocalDate.parse(date) }.getOrNull() ?: today, { date = it.toString(); picking = false }, { picking = false })
    BarSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Change this day", style = MaterialTheme.typography.titleMedium)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                    .clickable(onClickLabel = "Change the date") { picking = true }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Collected on", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(binDayLabel(date, today), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Text("Bins going out", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TileRow(
                BIN_KINDS.map { k -> TileItem(if (k.key == "food") "cd:food-caddy" else "cd:wheelie-bin", k.label, k.key in bins) { bins = if (k.key in bins) bins - k.key else bins + k.key } },
                tone, tone.onContainer, perRow = 4,
            )
            TileRow(
                listOf(
                    TileItem("mdi:delete-outline", "Remove day", false) { onDone(day.date, emptyList()) },
                    TileItem("mdi:close", "Cancel", false) { onDismiss() },
                    TileItem("mdi:check", "Done", true) { onDone(date, BIN_KINDS.map { it.key }.filter { it in bins }) },
                ),
                tone, tone.onContainer, perRow = 3,
            )
        }
    }
}
