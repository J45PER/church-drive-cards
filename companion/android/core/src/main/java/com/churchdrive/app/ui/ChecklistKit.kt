package com.churchdrive.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// The button a steps list or a project has on its card (the To-Do app's Steps card and Projects page): a progress ring, its name, what is next, an arrow.

/** A ring that fills as steps are done, with "2/5" inside. */
@Composable
fun ProgressRing(done: Int, total: Int, tone: ToneColors, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(40.dp)) {
            val w = 4.dp.toPx()
            val topLeft = Offset(w / 2, w / 2)
            val box = Size(size.width - w, size.height - w)
            drawArc(tone.onContainer.copy(alpha = 0.25f), 0f, 360f, false, topLeft = topLeft, size = box, style = Stroke(w))
            if (total > 0 && done > 0) drawArc(tone.accent, -90f, 360f * done / total, false, topLeft = topLeft, size = box, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$done/$total", style = MaterialTheme.typography.labelSmall, color = tone.onContainer, maxLines = 1)
    }
}

/** One list on a card of lists: tap to open its page. */
@Composable
fun ChecklistButton(list: ShoppingList, tone: ToneColors, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(Ui.TallTileHeight).clip(Ui.TileShape).background(tone.onContainer.copy(alpha = 0.10f)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProgressRing(list.items.count { it.status != "open" }, list.items.size, tone)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(list.title, style = MaterialTheme.typography.titleMedium, color = tone.onContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(checklistLine(list), style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        HaIcon("mdi:chevron-right", CdVectors.ChevronRight, tone.onContainer, 22.dp)
    }
}
