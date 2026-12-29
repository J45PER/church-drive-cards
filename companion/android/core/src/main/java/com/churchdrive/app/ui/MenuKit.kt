package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * A pop-up menu of actions (more than there is room for), in the pickers' grey card: 28 dp corners, [AppMenuItem] rows. Not for choosing a
 * value: that is a picker dialog ([PickDialog]) or a row of tiles.
 */
@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, width: androidx.compose.ui.unit.Dp = 250.dp, content: @Composable () -> Unit) {
    val tone = toneColors(Tone.Grey)
    DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.width(width),
        shape = RoundedCornerShape(28.dp), containerColor = lerp(tone.container, tone.accent, 0.07f).copy(alpha = acrylicTint), tonalElevation = 0.dp,
    ) {
        AcrylicWindow(dim = 0f)
        androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 6.dp)) { content() }
    }
}

/** One row of an [AppMenu]: a 24 dp icon, then the words; [selected] washes it, [destructive] makes it red. */
@Composable
fun AppMenuItem(icon: String, label: String, onClick: () -> Unit, selected: Boolean = false, destructive: Boolean = false) {
    val tone = toneColors(Tone.Grey)
    val ink = if (destructive) Color(0xFFF28B82) else tone.onContainer
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
            .background(if (selected) tone.onContainer.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HaIcon(icon, CdVectors.Info, if (destructive) ink else tone.accent, 24.dp)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ink)
    }
}

/**
 * A drop-down for choosing one value out of a list that can grow (decided 2026-12-11, the shopping aisle): a 52 dp box on the wash with the value and a
 * chevron, and a tap opens the list starting over the box, so the current value is where the thumb already is. The list scrolls when long. [extra]
 * is a row pinned under it ("Other…": a plus and the words) for adding a value. The title goes above the box, set by the caller ([TitledField]'s style).
 */
@Composable
fun AppDropdown(value: String, options: List<String>, onPick: (String) -> Unit, tone: ToneColors, extra: String? = null, onExtra: () -> Unit = {}, label: String = "Choose") {
    var open by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(0) }
    val ink = MaterialTheme.colorScheme.onSurface
    val grey = toneColors(Tone.Grey)
    Box {
        Row(
            Modifier.fillMaxWidth().height(52.dp).onSizeChanged { widthPx = it.width }.clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f))
                .clickable(onClickLabel = label) { open = true }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(value, style = MaterialTheme.typography.bodyLarge, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
            CdIcon("cd:chevron", MaterialTheme.colorScheme.onSurfaceVariant, 20.dp, Modifier.then(if (open) Modifier.rotate(180f) else Modifier))
        }
        DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            modifier = Modifier.width(with(LocalDensity.current) { widthPx.toDp() }), offset = DpOffset(0.dp, (-52).dp),
            shape = RoundedCornerShape(18.dp), containerColor = lerp(grey.container, grey.accent, 0.07f).copy(alpha = acrylicTint), tonalElevation = 0.dp,
        ) {
            AcrylicWindow(dim = 0f)
            Column(Modifier.padding(horizontal = 6.dp)) {
                Column(Modifier.heightIn(max = 250.dp).verticalScroll(rememberScrollState())) {
                    options.forEach { o ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (o == value) grey.onContainer.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable { open = false; onPick(o) }.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) { Text(o, style = MaterialTheme.typography.bodyLarge, color = if (o == value) tone.accent else grey.onContainer) }
                    }
                }
                if (extra != null) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).clickable { open = false; onExtra() }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CdIcon("cd:plus", tone.accent, 22.dp)
                        Text(extra, style = MaterialTheme.typography.bodyLarge, color = tone.accent)
                    }
                }
            }
        }
    }
}


/**
 * A drop-down for choosing several people out of a list (decided 2026-12-12, who a shared task is for): the same 52 dp box as [AppDropdown], and the list
 * has a tick box on each row and stays open while you tick. The first row, [everyone], clears the ticks (it is ticked when none are).
 */
@Composable
fun AppMultiDropdown(summary: String, everyone: String?, options: List<String>, selected: Set<String>, onToggle: (String) -> Unit, onEveryone: () -> Unit, tone: ToneColors, label: String = "Choose") {
    var open by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(0) }
    val ink = MaterialTheme.colorScheme.onSurface
    val grey = toneColors(Tone.Grey)
    Box {
        Row(
            Modifier.fillMaxWidth().height(52.dp).onSizeChanged { widthPx = it.width }.clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.10f))
                .clickable(onClickLabel = label) { open = true }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(summary, style = MaterialTheme.typography.bodyLarge, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
            CdIcon("cd:chevron", MaterialTheme.colorScheme.onSurfaceVariant, 20.dp, Modifier.then(if (open) Modifier.rotate(180f) else Modifier))
        }
        DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            modifier = Modifier.width(with(LocalDensity.current) { widthPx.toDp() }), offset = DpOffset(0.dp, (-52).dp),
            shape = RoundedCornerShape(18.dp), containerColor = lerp(grey.container, grey.accent, 0.07f).copy(alpha = acrylicTint), tonalElevation = 0.dp,
        ) {
            AcrylicWindow(dim = 0f)
            Column(Modifier.padding(horizontal = 6.dp).heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                @Composable fun tick(text: String, on: Boolean, click: () -> Unit) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = click).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (on) tone.accent else grey.onContainer.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) { if (on) CdIcon("cd:check", tone.onAccent, 16.dp) }
                        Text(text, style = MaterialTheme.typography.bodyLarge, color = grey.onContainer)
                    }
                }
                if (everyone != null) tick(everyone, selected.isEmpty(), onEveryone)
                options.forEach { o -> tick(o, o in selected) { onToggle(o) } }
            }
        }
    }
}
