package com.churchdrive.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The one arrow that opens and closes a card (decided 2026-12-27, mock-up "Card arrows"): the shape of the `cd:chevron` icon (arms at about 49°,
// round ends and tip), drawn as two strokes that move, so a V flattens into a line and comes out as a ^. No circle or ripple behind it.
// The card draws it in its own top-right corner (EntityCard's `fold`), so it is in the same place whatever is in the header, and only the arrow
// opens the card. A fold inside a card (a "Done" row, a "Remote" row) uses the same arrow at the end of its own row.

/** Room to leave (FoldRoom) at the end of a card's top row for the arrow in the corner. */
val FoldRoom = 40.dp

/** The open/close state of a card and what the arrow does: [open] turns the arrow to a ^, [onToggle] is what tapping it does. */
class CardFoldState(val open: Boolean, val label: String, val onToggle: () -> Unit)

/** Where each card's arrow last was, by the card's fold state, so a card that draws itself differently open and folded still moves its arrow instead of jumping. */
private object FoldMemory { val last = java.util.WeakHashMap<Any, Float>() }

/** The arrow itself: a V when [open] is false, a ^ when true, moving between them. [memory] is the card's own fold state, when it has one. */
@Composable
fun FoldArrow(open: Boolean, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, memory: Any? = null) {
    val target = if (open) 1f else 0f
    val anim = remember(memory) { Animatable(memory?.let { FoldMemory.last[it] } ?: target) }
    LaunchedEffect(target) { anim.animateTo(target, tween(260, easing = FastOutSlowInEasing)) }
    val p = anim.value
    if (memory != null) SideEffect { FoldMemory.last[memory] = p }
    Canvas(modifier.size(size)) {
        val k = this.size.width / 200f
        val y1 = (63.5f + 73f * p) * k
        val y2 = (136.5f - 73f * p) * k
        val path = Path().apply { moveTo(37f * k, y1); lineTo(100f * k, y2); lineTo(163f * k, y1) }
        drawPath(path, tint, style = Stroke(width = 24f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The arrow with its 44 dp touch area and no ripple: the only thing on a card that opens it. */
@Composable
fun FoldButton(open: Boolean, label: String, tint: Color, modifier: Modifier = Modifier, memory: Any? = null, onToggle: () -> Unit) {
    Box(
        modifier.size(44.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = label, onClick = onToggle)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { FoldArrow(open, tint, memory = memory) }
}

/** How tall each folding card was and how far it had faded in, by its fold state, so a card drawn as two layouts still slides between them. */
private object FoldHeights { val last = java.util.WeakHashMap<Any, Float>() }

/** What a card's frame does when it opens or closes: [height] slides from where it was to [targetPx], and [alpha] fades the content in when it was just swapped for the other layout. */
class FoldMotion(val height: Float, val alpha: Float)

@Composable
fun rememberFoldMotion(memory: Any?, targetPx: Float): FoldMotion {
    val before = memory?.let { FoldHeights.last[it] }
    val height = remember(memory) { Animatable(before ?: targetPx) }
    // A different layout came in on a card that was already showing: fade it in while the frame slides.
    val alpha = remember(memory) { Animatable(if (before != null && before != targetPx) 0f else 1f) }
    LaunchedEffect(targetPx) { height.animateTo(targetPx, tween(320, easing = FastOutSlowInEasing)) }
    LaunchedEffect(Unit) { if (alpha.value < 1f) alpha.animateTo(1f, tween(260, delayMillis = 60)) }
    if (memory != null) SideEffect { FoldHeights.last[memory] = height.value }
    return FoldMotion(height.value, alpha.value)
}
