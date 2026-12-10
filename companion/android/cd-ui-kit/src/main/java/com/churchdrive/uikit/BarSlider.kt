package com.churchdrive.uikit

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A wide bar you drag across (or tap) to set a level; it calls [onSet] when you let go. The slider is part of the bar: the fill is the level and a white
 * handle sits at its end. [snap] moves the level to its nearest step and [valueOf] words the level while you drag.
 *
 * By default the [label] (left) and [value] (right) sit in a header above the bar ([header]); with [labelInside] they sit on the bar instead (the wall
 * panel's look). [active] false (a light that is off) greys the text and hides the handle until you drag. [thumbOnly] draws [fill] across the whole bar and
 * only the handle moves (a colour-temperature gradient); [behind] draws under the fill. The level you set stays shown for a few seconds while the host
 * catches up with the device.
 */
@Composable
fun BarSlider(
    label: String, value: String, fraction: Float, fill: Brush, thumbOnly: Boolean = false, onSet: (Float) -> Unit,
    snap: ((Float) -> Float)? = null, valueOf: ((Float) -> String)? = null, height: Dp = Dp.Unspecified, header: Boolean = true,
    enabled: Boolean = true, behind: (@Composable BoxScope.() -> Unit)? = null,
    labelInside: Boolean = false, active: Boolean = true,
) {
    val theme = LocalCdTheme.current
    val barHeight = if (height == Dp.Unspecified) theme.barHeight else height
    var drag by remember(fraction) { mutableStateOf<Float?>(null) }
    var asked by remember(fraction) { mutableStateOf<Float?>(null) }
    LaunchedEffect(asked) { if (asked != null) { delay(ASK_HOLD_MS); asked = null } }
    var width by remember { mutableStateOf(1) }
    val shown = drag ?: asked ?: fraction
    val live = active || drag != null
    val valueText = if (drag != null && valueOf != null) valueOf(shown) else value
    fun at(x: Float): Float = barLevelAt(x, width, snap)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (header && !labelInside) Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(label, style = theme.body.copy(color = theme.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(valueText, style = theme.body.copy(color = theme.value), maxLines = 1)
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(theme.cornerRadius)).alpha(if (enabled) 1f else 0.5f)
                .background(if (thumbOnly) Color.Transparent else theme.track)
                .onSizeChanged { width = it.width.coerceAtLeast(1) }
                .pointerInput(enabled) { if (enabled) detectTapGestures { asked = at(it.x); onSet(at(it.x)) } }
                .pointerInput(enabled) {
                    if (enabled) detectHorizontalDragGestures(
                        onDragStart = { drag = at(it.x) },
                        onDragEnd = { drag?.let { asked = it; onSet(it) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ -> drag = at(change.position.x) }
                },
        ) {
            behind?.invoke(this)
            if (thumbOnly) Box(Modifier.fillMaxSize().background(fill))
            else Box(Modifier.fillMaxHeight().fillMaxWidth(shown.coerceIn(0f, 1f)).background(fill))
            if (live) Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(shown.coerceIn(HANDLE_MIN_FRACTION, 1f)), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.padding(end = 8.dp).size(width = 4.dp, height = handleHeight(barHeight)).clip(RoundedCornerShape(2.dp)).background(Color.White))
            }
            if (labelInside) Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(label, Modifier.weight(1f), style = theme.body.copy(color = if (live) theme.value else theme.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(valueText, style = theme.body.copy(color = if (live) theme.value else theme.label), maxLines = 1)
            }
        }
    }
}

/** How long the level you just set stays shown while the host catches up with the device. */
internal const val ASK_HOLD_MS = 4000L

/** The handle never sits closer to the start than this share of the bar, so it stays visible at 0. */
internal const val HANDLE_MIN_FRACTION = 0.04f

/** The level (0..1) at pixel [x] of a bar [width] px wide, moved to its nearest step by [snap]. */
internal fun barLevelAt(x: Float, width: Int, snap: ((Float) -> Float)?): Float = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f).let { snap?.invoke(it) ?: it }

/** The white handle's height for a bar [barHeight] tall: 12 dp clear above and below, never under 16 dp. */
internal fun handleHeight(barHeight: Dp): Dp = (barHeight - 24.dp).coerceAtLeast(16.dp)
