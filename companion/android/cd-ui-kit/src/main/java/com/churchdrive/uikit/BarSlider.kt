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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
 * A wide bar you drag across (or tap) to set a level; it calls [onSet] when you let go. The slider is part of the bar: the fill is the level, with no handle;
 * while you drag, the end of the fill is lighter. [snap] moves the level to its nearest step and [valueOf] words the level while you drag.
 *
 * By default the [label] (left) and [value] (right) sit in a header above the bar ([header]); with [labelInside] they sit on the bar instead (the wall
 * panel's look). [active] false (a light that is off) greys the text until you drag. [thumbOnly] draws [fill] across the whole bar and
 * shades what is past the level (a colour-temperature gradient); [behind] draws under the fill. The level you set stays shown for a few seconds while the host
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
    // The drag and the level you asked for are not keyed by the host's level: a report from the device in the middle of a drag (or of a fade to the level you set)
    // must not cancel the drag or bounce the bar back. The pointer handlers also run for as long as the bar is on screen, so they read the latest callbacks.
    var drag by remember { mutableStateOf<Float?>(null) }
    var asked by remember { mutableStateOf<Float?>(null) }
    val setNow by rememberUpdatedState(onSet)
    val snapNow by rememberUpdatedState(snap)
    LaunchedEffect(asked) { if (asked != null) { delay(ASK_HOLD_MS); asked = null } }
    LaunchedEffect(asked, fraction) { asked?.let { if (askedReached(it, fraction)) asked = null } }
    var width by remember { mutableStateOf(1) }
    val shown = drag ?: asked ?: fraction
    val live = active || drag != null
    val valueText = if (drag != null && valueOf != null) valueOf(shown) else value
    fun at(x: Float): Float = barLevelAt(x, width, snapNow)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (header && !labelInside) Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(label, style = theme.body.copy(color = theme.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(valueText, style = theme.body.copy(color = theme.value), maxLines = 1)
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(theme.cornerRadius)).alpha(if (enabled) 1f else 0.5f)
                .background(if (thumbOnly) Color.Transparent else theme.track)
                .onSizeChanged { width = it.width.coerceAtLeast(1) }
                .pointerInput(enabled) { if (enabled) detectTapGestures { asked = at(it.x); setNow(at(it.x)) } }
                .pointerInput(enabled) {
                    if (enabled) detectHorizontalDragGestures(
                        onDragStart = { drag = at(it.x) },
                        onDragEnd = { drag?.let { asked = it; setNow(it) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ -> drag = at(change.position.x) }
                },
        ) {
            behind?.invoke(this)
            if (thumbOnly) {
                // The whole gradient stays; what is past the level is shaded, so the position shows without a handle.
                Box(Modifier.fillMaxSize().background(fill))
                Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(1f - shown.coerceIn(0f, 1f)).background(Color.Black.copy(alpha = PAST_LEVEL_SHADE)))
            } else Box(Modifier.fillMaxHeight().fillMaxWidth(shown.coerceIn(0f, 1f)).background(fill))
            // While you drag, the end of the fill is lighter; nothing marks it otherwise.
            if (drag != null) Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(shown.coerceIn(DRAG_BAND_MIN_FRACTION, 1f)), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.fillMaxHeight().width(DRAG_BAND_WIDTH).background(Color.White.copy(alpha = DRAG_BAND_ALPHA)))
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

/** The lighter band at the end of the fill while you drag: its width, how much white it has, and the least of the bar it sits in, so it shows at 0. */
internal val DRAG_BAND_WIDTH = 16.dp
internal const val DRAG_BAND_ALPHA = 0.24f
internal const val DRAG_BAND_MIN_FRACTION = 0.05f

/** How dark a [BarSlider] with `thumbOnly` shades the part past its level. */
internal const val PAST_LEVEL_SHADE = 0.55f

/** True when the device has reported (nearly) the level that was asked for, so the bar can show the device's own level again. A fade passes through other levels first. */
internal fun askedReached(asked: Float, actual: Float): Boolean = kotlin.math.abs(asked - actual) <= ASK_REACHED_TOLERANCE

internal const val ASK_REACHED_TOLERANCE = 0.03f

/** The level (0..1) at pixel [x] of a bar [width] px wide, moved to its nearest step by [snap]. */
internal fun barLevelAt(x: Float, width: Int, snap: ((Float) -> Float)?): Float = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f).let { snap?.invoke(it) ?: it }
