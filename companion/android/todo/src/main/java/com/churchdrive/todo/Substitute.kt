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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.TitledField
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.toneColors

/**
 * Substitute purchased (signed off 2026-12-12): asked only after an item is marked Not available in shopping mode. [original] stays in Not available
 * last time; what was bought instead goes in the trolley with [qty] (starting at what the original needed), and Clive remembers the swap.
 */
data class SubstituteAsk(
    val listId: String,
    val original: String,
    val qty: Int,
    val text: String = "",
    val ean: String = "",
    /** The camera is open, reading the barcode of what was bought. */
    val scanning: Boolean = false,
    val message: String = "",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubstituteSheet(vm: TodoModel) {
    val ask = vm.substituteAsk ?: return
    if (ask.scanning) return
    val tone = toneColors(Tone.Shopping)
    BarSheet(onDismissRequest = { vm.substituteDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Bought something else instead?", style = MaterialTheme.typography.titleMedium)
            Text("${ask.original} is not available", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                    .clickable(onClickLabel = "Scan what you bought") { vm.substituteEdit(ask.copy(scanning = true, message = "")) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                CdIcon("cd:qr-code", tone.accent, 22.dp)
                Text("  Scan what you bought", color = tone.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            if (ask.message.isNotEmpty()) Text(ask.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            TitledField(ask.text, { vm.substituteEdit(ask.copy(text = it, ean = "", message = "")) }, "What you bought", tone, placeholder = "Or type it, e.g. Ehrmann Light 4")
            Text("How many", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", "One fewer", ask.qty > 1) { vm.substituteEdit(ask.copy(qty = ask.qty - 1)) }
                Text(ask.qty.toString(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                StepButton("+", "One more", ask.qty < 99) { vm.substituteEdit(ask.copy(qty = ask.qty + 1)) }
            }
            val ready = ask.text.isNotBlank()
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(if (ready) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                    .clickable(enabled = ready, onClickLabel = "Substitute purchased") { vm.substituteConfirm() },
                contentAlignment = Alignment.Center,
            ) { Text("Substitute purchased", color = if (ready) tone.onAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = "No, just not available") { vm.substituteDismiss() },
                contentAlignment = Alignment.Center,
            ) { Text("No, just not available", color = tone.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun StepButton(label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.10f else 0.04f))
            .clickable(enabled = enabled, onClickLabel = description) { onClick() },
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 24.sp, color = toneColors(Tone.Shopping).accent.copy(alpha = if (enabled) 1f else 0.3f)) }
}
