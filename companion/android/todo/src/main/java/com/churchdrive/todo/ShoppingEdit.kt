package com.churchdrive.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.ShoppingItem
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.toneColors

/** The pack sizes offered as tiles; the item's own size is added when it is none of these, and "Other" takes any number. */
private val PACKS = listOf(1, 4, 6, 8, 12, 24)

/**
 * Edit one item on the Shopping list: its words, whether it is a multipack and of how many, how many to buy (of the pack, or of the single item),
 * a note, and Delete. The pencil on the row opens it; tapping the item itself opens Bought / Not available.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemSheet(item: ShoppingItem, onClose: () -> Unit, onSave: (text: String, qty: Int, pack: Int, note: String) -> Unit, onDelete: () -> Unit) {
    val tone = toneColors(Tone.Shopping)
    var text by remember { mutableStateOf(item.text) }
    var qty by remember { mutableStateOf(item.qty) }
    var pack by remember { mutableStateOf(item.pack) }
    var other by remember { mutableStateOf(if (item.pack !in PACKS) item.pack.toString() else "") }
    var note by remember { mutableStateOf(item.note) }
    BarSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit item", style = MaterialTheme.typography.titleMedium)
            WashField(text, { text = it }, "What it is", tone)
            Text("Pack size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PACKS.forEach { n -> Chip(if (n == 1) "Single" else "$n", pack == n && other.isEmpty(), Modifier.weight(1f)) { pack = n; other = "" } }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Other pack of", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(110.dp))
                WashField(
                    other, { v -> other = v.filter { it.isDigit() }.take(2); other.toIntOrNull()?.let { pack = it.coerceIn(1, 99) } }, "", tone,
                    modifier = Modifier.weight(1f), placeholder = "For example 10", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Text(if (pack > 1) "How many packs to buy" else "How many to buy", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Round("cd:minus", "One fewer", qty > 1) { qty = (qty - 1).coerceAtLeast(1) }
                Text(qty.toString(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Round("cd:plus", "One more", qty < 99) { qty = (qty + 1).coerceAtMost(99) }
            }
            WashField(note, { note = it }, "Note", tone, placeholder = "For example semi-skimmed")
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent).clickable(onClickLabel = "Save") { onSave(text, qty, pack, note) },
                contentAlignment = Alignment.Center,
            ) { Text("Save", color = tone.onAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = "Delete this item") { onDelete() },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                CdIcon("cd:bin", MaterialTheme.colorScheme.error, 22.dp)
                Text("  Delete", color = MaterialTheme.colorScheme.error, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Chip(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tone = toneColors(Tone.Shopping)
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(18.dp)).background(if (on) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) tone.onAccent else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}

@Composable
private fun Round(icon: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val tone = toneColors(Tone.Shopping)
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.10f else 0.04f)).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { CdIcon(icon, if (enabled) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), 24.dp) }
}
