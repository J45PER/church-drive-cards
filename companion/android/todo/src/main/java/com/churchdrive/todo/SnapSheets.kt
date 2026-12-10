package com.churchdrive.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.AssistPalette
import com.churchdrive.app.ui.AssistantRound
import com.churchdrive.app.ui.BarSheet
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.CliveColours
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.toneColors
import kotlinx.coroutines.delay

/**
 * The camera button above Clive's: his own round button (the same ring, shadow and drifting cloud), but with the cloud in the shopping coral
 * and a white camera over it. It opens [SnapScreen] from any tab.
 */
@Composable
fun SnapButton(onClick: () -> Unit) {
    val shop = CliveColours.Shopping
    AssistantRound("Snap an item to the shopping list", onClick, AssistPalette(shop.colour, shop.accent, shop.light)) {
        CdIcon("cd:snapshot", Color.White, 28.dp)
    }
}

@Composable
private fun Header(icon: String, title: String, sub: String, kind: Tone = Tone.Shopping) {
    val tone = toneColors(kind)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tone.accent), contentAlignment = Alignment.Center) { CdIcon(icon, tone.onAccent, 24.dp) }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A 72 dp tile: the icon above its name, in the strong colour (with the dark ink) when selected, as every choice tile in the apps. */
@Composable
private fun ChoiceTile(icon: String, label: String, selected: Boolean, modifier: Modifier, kind: Tone = Tone.Shopping, onClick: () -> Unit) {
    val tone = toneColors(kind)
    val ink = if (selected) tone.onAccent else MaterialTheme.colorScheme.onSurface
    Column(
        modifier.height(72.dp).clip(RoundedCornerShape(18.dp))
            .background(if (selected) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .clickable(onClickLabel = label, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CdIcon(icon, ink, 24.dp)
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun WideButton(label: String, primary: Boolean, kind: Tone = Tone.Shopping, onClick: () -> Unit) {
    val tone = toneColors(kind)
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(18.dp))
            .background(if (primary) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (primary) tone.onAccent else MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

/** How a list looks: its icon and its colours (docs/SNAP-TO-SHOP.md). Lists with no look of their own keep the cart and the Shopping coral. */
private data class ListLook(val icon: String, val tone: Tone)

private fun lookFor(name: String): ListLook = when (name.trim().lowercase()) {
    "gifts", "gift", "presents" -> ListLook("cd:gift", Tone.ListGifts)
    "clothes", "clothing" -> ListLook("cd:person-outline", Tone.ListClothes)
    "wish list", "wishlist", "wishes" -> ListLook("cd:star", Tone.ListWish)
    "home and diy", "diy", "home", "hardware" -> ListLook("cd:home-repair", Tone.ListDiy)
    "garden", "plants" -> ListLook("cd:room-garden", Tone.ListGarden)
    "pets", "pet", "pet food" -> ListLook("cd:paw", Tone.ListPets)
    else -> ListLook("cd:cart", Tone.Shopping)
}

private fun iconFor(name: String): String = lookFor(name).icon

/** Everything Snap says back: the "added" toast with Undo, the which-list and make-a-list questions, naming a barcode and the tick-list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapResults(vm: TodoModel) {
    val outcome = vm.snapOutcome
    val tone = toneColors(Tone.Shopping)
    var changing by remember { mutableStateOf<SnapOutcome.Added?>(null) }
    Box(Modifier.fillMaxSize()) {
        if (vm.snapBusy) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 104.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = tone.accent)
                Text("Clive is looking…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        when (outcome) {
            is SnapOutcome.Added -> {
                LaunchedEffect(outcome) { delay(7000); if (vm.snapOutcome == outcome) vm.snapDismiss() }
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 100.dp).shadow(6.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CdIcon("cd:cart-check", tone.accent, 26.dp)
                    Column(Modifier.weight(1f).clickable(enabled = outcome.lists.isNotEmpty(), onClickLabel = "Change the list") { changing = outcome }) {
                        Text(outcome.item, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
                        Text(
                            if (outcome.already) "already on ${outcome.listName}" else (if (outcome.pack > 1) "pack of ${outcome.pack}, " else "") + (if (outcome.lists.isNotEmpty()) "on ${outcome.listName}, tap to change" else "on ${outcome.listName}"),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                    if (outcome.itemIds.isNotEmpty()) {
                        Row(
                            Modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                                .clickable(onClickLabel = "Undo") { vm.snapUndo(outcome) }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CdIcon("cd:restore", MaterialTheme.colorScheme.onSurface, 20.dp)
                            Text("Undo", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            is SnapOutcome.Failed -> {
                LaunchedEffect(outcome) { delay(5000); if (vm.snapOutcome == outcome) vm.snapDismiss() }
                Text(
                    outcome.message,
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 100.dp).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.errorContainer).padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 14.sp,
                )
            }
            is SnapOutcome.Choose -> ChooseSheet(outcome.item, outcome.suggested, outcome.lists, onClose = { vm.snapDismiss() }) { id, new ->
                vm.snapAdd(id, new, listOf(outcome.item to outcome.ean))
            }
            is SnapOutcome.Make -> {
                BarSheet(onDismissRequest = { vm.snapDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Header(iconFor(outcome.newName), "Make a ${outcome.newName} list?", "Clive thinks ${outcome.item} belongs on it", lookFor(outcome.newName).tone)
                        WideButton("Yes, make a ${outcome.newName} list", true, lookFor(outcome.newName).tone) { vm.snapAdd(null, outcome.newName, listOf(outcome.item to outcome.ean)) }
                        WideButton("Put it on Shopping", false) { vm.snapAdd(outcome.lists.firstOrNull()?.id, null, listOf(outcome.item to outcome.ean)) }
                        Text("Next time it goes straight on without asking.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
            is SnapOutcome.Unknown -> NameSheet(outcome.ean, onClose = { vm.snapDismiss() }, onPhoto = { vm.snapTakePhotoFor(outcome.ean) }) { name -> vm.snapName(outcome.ean, name) }
            is SnapOutcome.Found -> FoundSheet(outcome, onClose = { vm.snapDismiss() }) { picked -> vm.snapAddMany(outcome, picked) }
            null -> {}
        }
        changing?.let { a ->
            ChooseSheet(a.item, a.listName, a.lists, onClose = { changing = null }) { id, new ->
                changing = null
                vm.snapUndo(a)
                vm.snapAdd(id, new, listOf(a.item to a.ean))
            }
        }
    }
}

/** "Which list for this?": a tile for each list (Clive's guess already selected), and a way to make a new one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseSheet(item: String, suggested: String, lists: List<SnapList>, onClose: () -> Unit, onPick: (String?, String?) -> Unit) {
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val tone = toneColors(Tone.Shopping)
    BarSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Header("cd:snapshot", "Which list for this?", item)
            lists.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { l -> ChoiceTile(iconFor(l.name), l.name, l.name.equals(suggested, ignoreCase = true), Modifier.weight(1f), lookFor(l.name).tone) { onPick(l.id, null) } }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            if (naming) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WashField(
                        name, { name = it }, "", tone, modifier = Modifier.weight(1f), placeholder = "Name the new list",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onPick(null, name.trim()) }),
                    )
                    Box(Modifier.width(96.dp)) { WideButton("Make it", name.isNotBlank()) { if (name.isNotBlank()) onPick(null, name.trim()) } }
                }
            } else {
                ChoiceTile("cd:plus", "Make a new list", false, Modifier.fillMaxWidth()) { naming = true }
            }
        }
    }
}

/** A barcode nobody online knows: photograph the product (the first choice), or say what it is; the house remembers it for good. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(ean: String, onClose: () -> Unit, onPhoto: () -> Unit, onName: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    val tone = toneColors(Tone.Shopping)
    BarSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Header("cd:qr-code", "Clive doesn't know this one", "Show him the product and he'll remember it ($ean)")
            if (!typing) {
                WideButton("Take a photo of it", true, onClick = onPhoto)
                WideButton("Type the name instead", false) { typing = true }
            } else {
                WashField(
                    name, { name = it }, "", tone, placeholder = "For example Heinz baked beans",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onName(name.trim()) }),
                )
                WideButton("Add it to the list", name.isNotBlank()) { if (name.isNotBlank()) onName(name.trim()) }
                WideButton("Take a photo instead", false, onClick = onPhoto)
            }
        }
    }
}

/** A photo of a list or receipt: the items found, to tick. Each goes on the list Clive chose for it; one he wasn't sure about goes on Shopping. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoundSheet(found: SnapOutcome.Found, onClose: () -> Unit, onAdd: (List<SnapFound>) -> Unit) {
    var picked by remember(found) { mutableStateOf(found.items.filter { !it.onList }.map { it.name }.toSet()) }
    val tone = toneColors(Tone.Shopping)
    BarSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Header("cd:checklist", "Found ${found.items.size} items", "Tap the ones to buy again")
            found.items.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { f ->
                        val on = f.name in picked
                        Row(
                            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (on) tone.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                                .clickable(onClickLabel = f.name) { picked = if (on) picked - f.name else picked + f.name }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CdIcon(if (on) "cd:check" else "cd:plus", if (on) tone.onAccent else MaterialTheme.colorScheme.onSurface, 20.dp)
                            Text(
                                if (f.onList) "${f.name} (on the list)" else f.name, color = if (on) tone.onAccent else MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal, maxLines = 2,
                            )
                        }
                    }
                    repeat(2 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            WideButton("Add ${picked.size} item${if (picked.size == 1) "" else "s"}", picked.isNotEmpty()) { if (picked.isNotEmpty()) onAdd(found.items.filter { it.name in picked }) }
        }
    }
}
