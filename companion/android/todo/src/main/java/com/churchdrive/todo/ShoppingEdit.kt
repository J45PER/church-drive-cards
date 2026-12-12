package com.churchdrive.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.focus.onFocusChanged
import com.churchdrive.app.ui.WashField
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
import com.churchdrive.app.ui.AppDialog
import com.churchdrive.app.ui.AppDropdown
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.DialogButtons
import com.churchdrive.app.ui.TitledField
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.ShoppingItem
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.toneColors

/**
 * Edit one item on the Shopping list: its words, its aisle (a drop-down; Other… adds an aisle), the pack size, how many to buy (of the pack, or
 * of the single item), notes, and Delete. The pencil on the row opens it; tapping the item itself opens Bought / Not available.
 * The pack size is a box to type in. It shows while the house does not know it (or Clive is not sure of it); once it is known the sheet says it
 * and offers Update pack size. A changed aisle is remembered for the product (by barcode, or by name ignoring size and case).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemSheet(
    item: ShoppingItem, aisles: List<String>, onNewAisle: (String) -> Unit, onClose: () -> Unit,
    onSave: (text: String, qty: Int, pack: Int, note: String, cat: String, packAsked: Boolean) -> Unit, onDelete: () -> Unit,
    onScan: (() -> Unit)? = null,
) {
    val tone = toneColors(Tone.Shopping)
    var text by remember { mutableStateOf(item.text) }
    var qty by remember { mutableStateOf(item.qty) }
    var qtyText by remember { mutableStateOf(item.qty.toString()) }
    var packText by remember { mutableStateOf(if (item.pack > 1) item.pack.toString() else "") }
    var updating by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(item.note) }
    var cat by remember { mutableStateOf(item.cat.ifBlank { "Unsorted" }) }
    var newAisle by remember { mutableStateOf(false) }
    val known = item.psize == "known" && !updating
    val pack = (packText.toIntOrNull() ?: 1).coerceIn(1, 99)
    val options = aisles.ifEmpty { listOf("Unsorted") }.let { if (cat in it) it else it + cat }
    if (newAisle) NewAisleDialog(options.filter { it != "Unsorted" }, onDismiss = { newAisle = false }) { name ->
        onNewAisle(name); cat = name; newAisle = false
    }
    BarSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit item", style = MaterialTheme.typography.titleMedium)
            TitledField(text, { text = it }, "Item", tone, placeholder = "Enter item")
            // Scan its barcode: a typed item gets the product's name and details, a photo item is linked to the barcode (see ItemScan).
            if (onScan != null) Row(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = "Scan its barcode to update this item") { onScan() },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                CdIcon("cd:qr-code", tone.accent, 22.dp)
                Text("  Scan barcode to update", color = tone.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldTitle("Aisle")
                AppDropdown(cat, options, { cat = it }, tone, extra = "Other…", onExtra = { newAisle = true }, label = "Choose aisle")
            }
            if (known) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldTitle("Pack size")
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Text(if (item.pack > 1) "Pack of ${item.pack}" else "Single", style = MaterialTheme.typography.bodyLarge) }
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                            .clickable(onClickLabel = "Update pack size") { updating = true },
                        contentAlignment = Alignment.Center,
                    ) { Text("Update pack size", color = tone.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
            } else {
                TitledField(
                    packText, { v -> packText = v.filter { it.isDigit() }.take(2) }, "Pack size", tone,
                    placeholder = if (item.psize == "unsure") "Check pack size. Leave blank for singles." else "Enter pack size. Leave blank for singles.",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Quantity", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Round("cd:minus", "One fewer", qty > 1) { qty = (qty - 1).coerceAtLeast(1); qtyText = qty.toString() }
                    WashField(
                        qtyText, { v -> qtyText = v.filter { it.isDigit() }.take(2); qtyText.toIntOrNull()?.let { qty = it.coerceIn(1, 99) } }, "", tone,
                        modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) qtyText = qty.toString() },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                    )
                    Round("cd:plus", "One more", qty < 99) { qty = (qty + 1).coerceAtMost(99); qtyText = qty.toString() }
                }
                if (qty > 10) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CdIcon("cd:alert", MaterialTheme.colorScheme.error, 18.dp)
                    Text("That's a lot. Is $qty right?", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
            TitledField(note, { note = it }, "Notes", tone, placeholder = "Enter shopping notes")
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent)
                    .clickable(onClickLabel = "Save") { onSave(text, qty, if (known) item.pack else pack, note, cat, !known) },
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
private fun FieldTitle(title: String) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
}

/** Other… in the aisle drop-down: asks for the new aisle's name. An aisle that already exists (any case) is not added twice. */
@Composable
fun NewAisleDialog(existing: List<String>, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AppDialog(onDismiss) { tone ->
        Text("New aisle", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        Spacer(Modifier.height(14.dp))
        TitledField(name, { name = it.take(30) }, "Aisle name", tone, placeholder = "Enter aisle name")
        DialogButtons(tone, onDismiss, okLabel = "Add", onOk = {
            val clean = name.trim()
            if (clean.isNotEmpty()) onAdd(existing.firstOrNull { it.equals(clean, true) } ?: clean)
        })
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
        Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.10f else 0.04f)).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { CdIcon(icon, if (enabled) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), 24.dp) }
}
