package com.churchdrive.uikit

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The Church Drive slider: a wide bar you drag across (or tap) to set a level; [onSet] is called when you let go. The slider is part of the bar: the
 * fill is the level and a white handle sits at its end. The label is on the left, the value on the right. [snap] moves a level to its nearest step
 * and [valueOf] words it while you drag. Colours are passed in so every app keeps its own look: [track] is the empty bar, [ink] the text.
 */
@Composable
fun BarSlider(
    label: String,
    value: String,
    fraction: Float,
    fill: Brush,
    onSet: (Float) -> Unit,
    modifier: Modifier = Modifier,
    track: Color = Color(0x1FFFFFFF),
    ink: Color = Color.White,
    snap: ((Float) -> Float)? = null,
    valueOf: ((Float) -> String)? = null,
    height: Dp = 60.dp,
    enabled: Boolean = true,
    /** Drawn on the track, under the fill (a soft bar for something the level is compared with). */
    behind: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null,
) {
    var drag by remember(fraction) { mutableStateOf<Float?>(null) }
    var width by remember { mutableStateOf(1) }
    val shown = drag ?: fraction
    fun at(x: Float): Float = (x / width).coerceIn(0f, 1f).let { snap?.invoke(it) ?: it }
    Box(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp)).alpha(if (enabled) 1f else 0.5f).background(track)
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .pointerInput(enabled) { if (enabled) detectTapGestures { onSet(at(it.x)) } }
            .pointerInput(enabled) {
                if (enabled) detectHorizontalDragGestures(
                    onDragStart = { drag = at(it.x) },
                    onDragEnd = { drag?.let(onSet); drag = null },
                    onDragCancel = { drag = null },
                ) { change, _ -> drag = at(change.position.x) }
            },
    ) {
        behind?.invoke(this)
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown.coerceIn(0f, 1f)).background(fill))
        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(shown.coerceIn(0.04f, 1f)), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.padding(end = 8.dp).size(width = 4.dp, height = (height - 24.dp).coerceAtLeast(16.dp)).clip(RoundedCornerShape(2.dp)).background(Color.White))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(label, style = TextStyle(color = ink, fontSize = 18.sp), maxLines = 1)
            BasicText(if (drag != null && valueOf != null) valueOf(shown) else value, style = TextStyle(color = ink, fontSize = 18.sp), maxLines = 1)
        }
    }
}
