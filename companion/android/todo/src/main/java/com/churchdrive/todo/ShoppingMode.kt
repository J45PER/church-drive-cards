package com.churchdrive.todo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.CentredText
import com.churchdrive.app.ui.ShoppingItem
import com.churchdrive.app.ui.ShoppingList
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneColors
import com.churchdrive.app.ui.toneColors

/**
 * Shopping mode: the main list for use in the shop. Items are grouped by aisle in walking order; a tick puts an item in the trolley, and
 * "Not available" sends it to what is kept for next time. Something needed more than once has a stepper in place of the tick.
 * Finish asks about anything left over (was it wanted next week?). Design: docs/SHOPPING-DAYS.md.
 */
@Composable
fun ShoppingModeScreen(vm: TodoModel) {
    val tone = toneColors(Tone.Shopping)
    val state = vm.shopping
    val main = state?.main
    var confirming by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<String?>(null) }
    val decisions = remember { mutableStateMapOf<String, String>() }
    BackHandler { if (confirming) confirming = false else vm.shopMode = false }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            when {
                main == null || state == null -> {
                    ModeHeader("Shopping mode", vm.problem ?: "Loading…", tone, onBack = { vm.shopMode = false })
                }
                summary != null -> DoneView(summary.orEmpty(), tone) { vm.shopMode = false }
                confirming -> ConfirmView(vm, main, tone, decisions, onBack = { confirming = false }) { drops ->
                    summary = summaryOf(main, state.missed, decisions)
                    vm.finishShopping(main, drops)
                }
                else -> ModeView(vm, main, state.categories, state.missed, state.missedQty, tone, onFinish = {
                    val rest = main.items.filter { it.status == "open" && it.got == 0 }
                    if (rest.isEmpty()) {
                        summary = summaryOf(main, state.missed, decisions)
                        vm.finishShopping(main, emptyList())
                    } else confirming = true
                })
            }
        }
    }
}

private fun summaryOf(main: ShoppingList, missed: List<String>, decisions: Map<String, String>): String {
    val inTrolley = main.items.sumOf { if (it.status == "bought") it.qty else if (it.status == "open") it.got else 0 }
    val parts = mutableListOf("$inTrolley in the trolley")
    if (missed.isNotEmpty()) parts += "${missed.size} not available (kept for next time)"
    val kept = decisions.values.count { it == "keep" }
    val dropped = decisions.values.count { it == "drop" }
    if (kept > 0) parts += "$kept kept for next week"
    if (dropped > 0) parts += "$dropped not needed"
    return parts.joinToString(", ") + "."
}

@Composable
private fun ModeHeader(title: String, subtitle: String, tone: ToneColors, onBack: () -> Unit, progress: Float? = null, onFinish: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = "Back") { onBack() },
                contentAlignment = Alignment.Center,
            ) { CdIcon("cd:chevron-left", MaterialTheme.colorScheme.onSurface, 26.dp) }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, fontSize = 13.sp, color = tone.accent)
            }
            if (onFinish != null) Box(
                Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent).clickable(onClickLabel = "Finish shopping") { onFinish() }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { CentredText("Finish", tone.onAccent, 14.sp) }
        }
        if (progress != null) Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(8.dp).background(tone.accent))
        }
    }
}

@Composable
private fun ModeView(
    vm: TodoModel, main: ShoppingList, categories: List<String>, missed: List<String>, missedQty: Map<String, Int>, tone: ToneColors, onFinish: () -> Unit,
) {
    val open = main.items.filter { it.status == "open" }
    val bought = main.items.filter { it.status == "bought" }
    val need = open.sumOf { it.qty } + bought.sumOf { it.qty }
    val got = open.sumOf { it.got } + bought.sumOf { it.qty }
    ModeHeader(
        "Shopping mode", "${main.name.ifBlank { "Shopping" }} · ${open.size} to go", tone, onBack = { vm.shopMode = false },
        progress = if (need == 0) 0f else got.toFloat() / need, onFinish = onFinish,
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val grouped = open.groupBy { it.cat.ifBlank { "Other" } }
        val order = categories.ifEmpty { grouped.keys.toList() }
        (order + grouped.keys.filter { it !in order }).filter { grouped.containsKey(it) }.forEach { cat ->
            AisleLabel(cat, grouped.getValue(cat).size.toString(), tone)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { grouped.getValue(cat).forEach { OpenRow(vm, main, it, tone) } }
        }
        if (open.isEmpty()) Text("Everything is in the trolley. Tap Finish when you're done.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 8.dp))
        if (bought.isNotEmpty()) {
            AisleLabel("In trolley", bought.size.toString(), tone)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { bought.forEach { TrolleyRow(vm, main, it, tone) } }
        }
        if (missed.isNotEmpty()) {
            AisleLabel("Not available · kept for next time", null, tone)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { missed.forEach { MissedRow(vm, main, it, missedQty[it] ?: 1, tone) } }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AisleLabel(text: String, count: String?, tone: ToneColors) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = tone.onContainer.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
        if (count != null) Text(count, style = MaterialTheme.typography.labelMedium, color = tone.onContainer.copy(alpha = 0.8f))
    }
}

/** The row shape every list item here shares: the tone's tint behind, rounded 18. */
@Composable
private fun RowShell(tone: ToneColors, min: Int = 52, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = min.dp).background(tone.accent.copy(alpha = 0.10f), RoundedCornerShape(18.dp)).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

/** The same-width button at the end of a row (Not available, Confirm, Found it, Remove). */
@Composable
private fun RowButton(icon: String, label: String, strong: Boolean, tone: ToneColors, onClick: () -> Unit) {
    val ink = if (strong) tone.onAccent else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.padding(end = 6.dp).width(116.dp).height(36.dp).clip(RoundedCornerShape(18.dp))
            .background(if (strong) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)).clickable(onClickLabel = label) { onClick() },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        CdIcon(icon, ink, 18.dp)
        CentredText(label, ink, 12.sp, Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Stepper(item: ShoppingItem, tone: ToneColors, onChange: (Int) -> Unit) {
    Row(
        Modifier.padding(start = 4.dp).height(44.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(36.dp).height(44.dp).clickable(enabled = item.got > 0, onClickLabel = "One fewer in the trolley") { onChange(item.got - 1) }, contentAlignment = Alignment.Center) {
            CentredText("−", MaterialTheme.colorScheme.onSurface.copy(alpha = if (item.got > 0) 1f else 0.3f), 20.sp)
        }
        CentredText("${item.got}/${item.qty}", MaterialTheme.colorScheme.onSurface, 14.sp, Modifier.width(36.dp))
        Box(Modifier.width(36.dp).height(44.dp).clickable(onClickLabel = "One more in the trolley") { onChange(item.got + 1) }, contentAlignment = Alignment.Center) {
            CentredText("+", MaterialTheme.colorScheme.onSurface, 20.sp)
        }
    }
}

@Composable
private fun OpenRow(vm: TodoModel, main: ShoppingList, item: ShoppingItem, tone: ToneColors) {
    RowShell(tone, min = 64) {
        if (item.qty > 1) Stepper(item, tone) { vm.setGot(main, item, it) }
        else Checkbox(checked = false, onCheckedChange = { vm.setShoppingItem(main, item, "bought") }, colors = checks(tone))
        Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(item.text, style = MaterialTheme.typography.bodyLarge)
            if (item.pack > 1) Text(item.packLabel, style = MaterialTheme.typography.bodySmall, color = tone.accent)
            if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.72f))
        }
        if (item.qty > 1 && item.got in 1 until item.qty) RowButton("cd:check", "Confirm", true, tone) { vm.confirmPartial(main, item) }
        else RowButton("cd:close", "Not available", false, tone) { if (item.got > 0) vm.confirmPartial(main, item) else vm.markUnavailable(main, item) }
    }
}

@Composable
private fun TrolleyRow(vm: TodoModel, main: ShoppingList, item: ShoppingItem, tone: ToneColors) {
    RowShell(tone) {
        Checkbox(checked = true, onCheckedChange = { vm.setShoppingItem(main, item, "open") }, colors = checks(tone))
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                item.text, style = MaterialTheme.typography.bodyLarge, color = tone.onContainer.copy(alpha = 0.7f),
                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
            )
            if (item.instead.isNotBlank()) Text("Instead of ${item.instead}", style = MaterialTheme.typography.bodySmall, color = tone.accent)
        }
        if (item.qty > 1) Text("${item.qty}×", style = MaterialTheme.typography.labelMedium, color = tone.accent, modifier = Modifier.padding(end = 6.dp))
        RowButton("cd:cart-outline", "Remove", false, tone) { vm.setShoppingItem(main, item, "open") }
    }
}

@Composable
private fun MissedRow(vm: TodoModel, main: ShoppingList, text: String, qty: Int, tone: ToneColors) {
    RowShell(tone) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { CdIcon("cd:close-circle", tone.onContainer.copy(alpha = 0.8f), 26.dp) }
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
        if (qty > 1) Text("$qty×", style = MaterialTheme.typography.labelMedium, color = tone.accent, modifier = Modifier.padding(end = 6.dp))
        RowButton("cd:cart", "Found it", true, tone) { vm.foundMissing(main, text) }
    }
}

/** After Finish: the open items nobody put in the trolley or marked not available were probably there but not wanted, so each is checked. */
@Composable
private fun ConfirmView(
    vm: TodoModel, main: ShoppingList, tone: ToneColors, decisions: MutableMap<String, String>, onBack: () -> Unit, onDone: (List<String>) -> Unit,
) {
    val rest = main.items.filter { it.status == "open" && it.got == 0 }
    ModeHeader("Still on the list", "Clive asks", tone, onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "These weren't put in the trolley or marked not available, so they were probably there but not wanted. Do you still want them next week?",
            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        rest.forEach { item ->
            Column(Modifier.fillMaxWidth().background(tone.accent.copy(alpha = 0.10f), RoundedCornerShape(18.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.text + if (item.qty > 1) "  ${item.qty}×" else "", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceButton("Keep for next week", decisions[item.id] == "keep", tone, Modifier.weight(1f)) { decisions[item.id] = "keep" }
                    ChoiceButton("Not needed", decisions[item.id] == "drop", tone, Modifier.weight(1f)) { decisions[item.id] = "drop" }
                }
            }
        }
        val all = rest.all { decisions[it.id] != null }
        Box(
            Modifier.fillMaxWidth().padding(top = 4.dp).height(56.dp).clip(RoundedCornerShape(18.dp))
                .background(if (all) tone.accent else tone.accent.copy(alpha = 0.3f)).clickable(enabled = all, onClickLabel = "Done") { onDone(rest.filter { decisions[it.id] == "drop" }.map { it.id }) },
            contentAlignment = Alignment.Center,
        ) { CentredText("Done", tone.onAccent, 16.sp) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ChoiceButton(label: String, selected: Boolean, tone: ToneColors, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { CentredText(label, if (selected) tone.onAccent else MaterialTheme.colorScheme.onSurface, 14.sp) }
}

@Composable
private fun DoneView(text: String, tone: ToneColors, onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 60.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CdIcon("cd:cart-check", tone.accent, 56.dp)
        Text("Shopping done", fontSize = 26.sp, fontWeight = FontWeight.Medium)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent).clickable(onClickLabel = "Back to Home") { onHome() },
            contentAlignment = Alignment.Center,
        ) { CentredText("Back to Home", tone.onAccent, 16.sp) }
    }
}

/** The row at the foot of the summary card at the top of every page (two pills high): opens Shopping mode. */
@Composable
fun ShoppingModeRow(vm: TodoModel) {
    val tone = toneColors(Tone.Shopping)
    // Only offered while someone is at or near a shop (the house sets this when a phone arrives; it clears when they leave).
    if (vm.shopping?.now == null) return
    val left = vm.shopping?.main?.items?.count { it.status == "open" } ?: return
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(tone.accent.copy(alpha = 0.16f), RoundedCornerShape(18.dp)).clickable(onClickLabel = "Open Shopping mode") { vm.openShoppingMode() }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CdIcon("cd:cart-check", tone.accent, 28.dp)
        Column(Modifier.weight(1f)) {
            Text("Shopping mode", style = MaterialTheme.typography.titleSmall, color = tone.onContainer)
            Text("$left on the list · tick off by aisle", style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f))
        }
        CdIcon("cd:arrow-right", tone.onContainer, 22.dp)
    }
}
