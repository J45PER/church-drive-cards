package com.churchdrive.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.toneColors

/**
 * A picture of the Snap to shop screen for the walk-through: the four modes, a tin with its barcode in the frame, and what Clive says once
 * he has read it. Nothing here is live (no camera, nothing is added), it only shows what the real page looks like.
 */
@Composable
fun SnapDemo() {
    val tone = toneColors(Tone.Shopping)
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0F)).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 220.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("Auto", "cd:eye", true), Triple("Barcode", "cd:qr-code", false), Triple("Product", "cd:snapshot", false), Triple("List", "cd:checklist", false)).forEach { (name, icon, on) ->
                Column(
                    Modifier.weight(1f).background(if (on) tone.accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CdIcon(icon, if (on) tone.onAccent else Color.White, 22.dp)
                    Text(name, fontSize = 12.sp, color = if (on) tone.onAccent else Color.White)
                }
            }
        }
        // The frame, with a tin and its barcode in it.
        Box(Modifier.fillMaxWidth().height(200.dp).border(2.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Column(Modifier.background(Color(0xFFB3261E), RoundedCornerShape(14.dp)).padding(horizontal = 28.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Baked beans", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Row(Modifier.background(Color.White, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(2, 1, 3, 1, 1, 2, 3, 1, 2, 1, 1, 3, 2).forEachIndexed { i, w ->
                        Box(Modifier.width(w.dp).height(34.dp).background(if (i % 2 == 0) Color.Black else Color.Transparent))
                    }
                }
            }
        }
        Text("Point at a barcode, or tap to snap a product or list", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        // What Clive says once he has read it.
        Row(Modifier.fillMaxWidth().background(tone.container, RoundedCornerShape(22.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Added Baked beans", style = MaterialTheme.typography.titleMedium, color = tone.onContainer)
                Text("On your Shopping list", style = MaterialTheme.typography.bodySmall, color = tone.onContainer.copy(alpha = 0.75f))
            }
            Text("Undo", style = MaterialTheme.typography.labelLarge, color = tone.onAccent, modifier = Modifier.background(tone.accent, RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }
}
