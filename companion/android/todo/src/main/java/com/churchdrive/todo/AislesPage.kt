package com.churchdrive.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.AppAlert
import com.churchdrive.app.ui.AppDialog
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.CdVectors
import com.churchdrive.app.ui.DialogButtons
import com.churchdrive.app.ui.PanelCard
import com.churchdrive.app.ui.PanelRow
import com.churchdrive.app.ui.SidebarSubPage
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.TitledField
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.toneColors

/**
 * The Shopping aisles page in the sidebar: the aisles in shop order (arrows move them, the pencil renames, the bin removes), a box to add one,
 * and the products the house always puts in an aisle (Forget). "Unsorted" is where an item goes when no aisle fits: it is always last and stays.
 * The same list is on the Manager website, so a shop that is not a supermarket can have aisles of its own.
 */
@Composable
fun AislesPage(vm: TodoModel, onBack: () -> Unit) {
    val state = vm.shopping
    val tone = toneColors(Tone.Shopping)
    val aisles = state?.aisles.orEmpty()
    var renaming by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<String?>(null) }
    var added by remember { mutableStateOf("") }
    renaming?.let { old ->
        RenameAisleDialog(old, aisles, onDismiss = { renaming = null }) { new ->
            vm.setAisles(aisles.map { if (it == old) new else it }, mapOf(old to new)); renaming = null
        }
    }
    removing?.let { gone ->
        AppAlert(
            onDismissRequest = { removing = null },
            title = { Text("Remove $gone?") },
            text = { Text("Its items move to Unsorted.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.setAisles(aisles - gone); removing = null }) { Text("Remove") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
    SidebarSubPage("Shopping aisles", onBack) {
        PanelCard {
            aisles.forEachIndexed { i, a ->
                PanelRow(
                    CdVectors.Cart, a, leading = {},
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Mini("cd:arrow-up", "Move $a up", i > 0) { vm.setAisles(aisles.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) }
                            Mini("cd:arrow-down", "Move $a down", i < aisles.lastIndex) { vm.setAisles(aisles.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) }
                            Mini("cd:pencil", "Rename $a", true) { renaming = a }
                            Mini("cd:bin", "Remove $a", true) { removing = a }
                        }
                    },
                )
            }
            PanelRow(CdVectors.Cart, "Unsorted", "Always last", leading = {})
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            WashField(added, { added = it.take(30) }, "", tone, modifier = Modifier.weight(1f), placeholder = "Enter new aisle name")
            Box(
                Modifier.height(56.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent).clickable(onClickLabel = "Add aisle") {
                    val clean = added.trim()
                    if (clean.isNotEmpty() && aisles.none { it.equals(clean, true) }) { vm.setAisles(aisles + clean); added = "" }
                }.padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Add", color = tone.onAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
        Text("Remembered aisles", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        PanelCard {
            val kept = state?.remembered.orEmpty()
            if (kept.isEmpty()) PanelRow(CdVectors.Cart, "Nothing remembered yet", "Change an item's aisle and it is remembered here.", leading = {})
            kept.forEach { r ->
                PanelRow(
                    CdVectors.Cart, r.text, r.cat, leading = {},
                    trailing = { Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)).clickable(onClickLabel = "Forget ${r.text}") { vm.forgetAisle(r.key) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Text("Forget", color = tone.accent, fontSize = 14.sp) } },
                )
            }
        }
    }
}

@Composable
private fun Mini(icon: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val tone = toneColors(Tone.Shopping)
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.width(40.dp)) {
        CdIcon(icon, if (enabled) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), 22.dp)
    }
}

@Composable
private fun RenameAisleDialog(old: String, aisles: List<String>, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(old) }
    AppDialog(onDismiss) { tone ->
        Text("Rename aisle", style = MaterialTheme.typography.headlineSmall, color = tone.onContainer)
        androidx.compose.foundation.layout.Spacer(Modifier.height(14.dp))
        TitledField(name, { name = it.take(30) }, "Aisle name", tone, placeholder = "Enter aisle name")
        DialogButtons(tone, onDismiss, okLabel = "Rename", onOk = {
            val clean = name.trim()
            if (clean.isNotEmpty() && (clean == old || aisles.none { it.equals(clean, true) })) onRename(clean)
        })
    }
}
