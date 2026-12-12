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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.ShoppingItem
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.toneColors

/**
 * Scan to update (signed off 2026-12-12): the Scan barcode button in an item's edit sheet reads its barcode and the house says what the product is.
 * A typed item can take the product's name, pack and size; an item that came from a photo is linked to the barcode (name unchanged), so the next
 * scan of it adds the product at once. Nothing changes until the person says yes.
 */
sealed interface ItemScan {
    val listId: String
    val item: ShoppingItem

    /** The camera is open, waiting for a barcode. */
    data class Scanning(override val listId: String, override val item: ShoppingItem) : ItemScan

    /** A barcode was read and the house is looking it up. */
    data class Looking(override val listId: String, override val item: ShoppingItem) : ItemScan

    /** The product the barcode is. [pack] is above 1 for a multipack. */
    data class Found(override val listId: String, override val item: ShoppingItem, val ean: String, val name: String, val size: String, val pack: Int) : ItemScan

    data class Failed(override val listId: String, override val item: ShoppingItem, val message: String) : ItemScan
}

/** What a scan would add to the product line: "Pack of 5, 90 g". */
internal fun productDetail(found: ItemScan.Found): String = listOfNotNull(
    if (found.pack > 1) "Pack of ${found.pack}" else null,
    found.size.takeIf { it.isNotBlank() },
).joinToString(", ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemScanSheet(vm: TodoModel) {
    val tone = toneColors(Tone.Shopping)
    val scan = vm.itemScan
    if (scan is ItemScan.Looking) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Row(
                Modifier.padding(bottom = 104.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = tone.accent)
                Text("Clive is looking…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }
    if (scan !is ItemScan.Found && scan !is ItemScan.Failed) return
    BarSheet(onDismissRequest = { vm.itemScanDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (scan) {
                is ItemScan.Failed -> {
                    Text("Couldn't use that barcode", style = MaterialTheme.typography.titleMedium)
                    Text(scan.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SheetButton("Scan again", true, tone) { vm.itemScanAgain() }
                    SheetButton("Close", false, tone) { vm.itemScanDismiss() }
                }
                is ItemScan.Found -> {
                    val photo = scan.item.photo.isNotEmpty()
                    Text(if (photo) "Link photo to barcode" else "Barcode found", style = MaterialTheme.typography.titleMedium)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(tone.accent.copy(alpha = 0.10f)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                            CdIcon(if (photo) "cd:snapshot" else "cd:qr-code", tone.accent, 28.dp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(scan.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(productDetail(scan).ifEmpty { "Barcode ${scan.ean}" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (photo) {
                        Text("Next time this barcode is scanned, Clive uses this photo and adds the product straight away.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SheetButton("Link photo", true, tone) { vm.applyItemScan(scan) }
                        SheetButton("Not this one", false, tone) { vm.itemScanDismiss() }
                    } else {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(scan.item.text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough)
                            Text(scan.name, fontSize = 14.sp, color = tone.accent, fontWeight = FontWeight.SemiBold)
                            productDetail(scan).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 14.sp, color = tone.accent, fontWeight = FontWeight.SemiBold) }
                        }
                        SheetButton("Update item", true, tone) { vm.applyItemScan(scan) }
                        SheetButton("Keep my name", false, tone) { vm.itemScanDismiss() }
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
private fun SheetButton(label: String, primary: Boolean, tone: com.churchdrive.app.ui.ToneColors, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp))
            .background(if (primary) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = label) { onClick() },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (primary) tone.onAccent else tone.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}
