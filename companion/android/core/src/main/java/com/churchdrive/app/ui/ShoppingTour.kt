package com.churchdrive.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// The Shopping walk-through: a spotlight tour on the real Shopping page. The page dims, one real control stays lit and tappable, and a small
// card says what it is for. The steps are plain data (testable); the overlay only draws them.

/** The parts of the Shopping page the tour can point at. */
enum class TourTarget { ShoppingTab, AddItem, FirstItem, Suggestions, Camera, CameraDemo, NewTrip }

/** One step: what it points at, its words, and whether the person can move on by doing the thing (rather than pressing Next). */
data class TourStep(val target: TourTarget, val title: String, val text: String, val doIt: Boolean = false) {
    /** A pretend full-screen page (the camera) shown in place of the real one, nothing lit. */
    val demo: Boolean get() = target == TourTarget.CameraDemo
}

/** What the page has on it right now, which decides the steps that make sense. */
data class TourFacts(val hasItems: Boolean, val hasSuggestions: Boolean)

/** The steps for what is on the page: no "tick it off" with nothing to tick, no "Clive suggests" with nothing suggested. */
fun shoppingTourSteps(facts: TourFacts): List<TourStep> = buildList {
    add(TourStep(TourTarget.ShoppingTab, "Your shopping list", "Everything for the shops lives here. Tap Shopping to open it.", doIt = true))
    add(TourStep(TourTarget.AddItem, "Add what you need", "Type an item and press +. Put a number after it, like \"milk 2\", to add two. Try one now.", doIt = true))
    if (facts.hasItems) add(TourStep(TourTarget.FirstItem, "Tick it off in Shopping mode", "Items are ticked off in Shopping mode: the button at the top of this tab, or the row on Home when you're at a shop. The pencil edits it."))
    if (facts.hasSuggestions) add(TourStep(TourTarget.Suggestions, "Clive suggests", "Things you usually buy. Tap one to add it; press and hold to turn it down."))
    add(TourStep(TourTarget.Camera, "Snap to shop", "The camera button adds things without typing. Point it at a barcode, a product or a written list."))
    add(TourStep(TourTarget.CameraDemo, "Here's how it looks", "Clive reads what the camera sees and adds it for you, with an Undo. Next time he knows that item by himself. This is just a picture; nothing is added."))
    add(TourStep(TourTarget.NewTrip, "Plan a trip", "Make a trip for a particular shop, with a day and a place, and add items to it so the list is ready when you go."))
}

/** True when the step's own action has happened: Shopping is open, or an item has been added since the step began. */
fun tourStepDone(step: TourStep, onShoppingTab: Boolean, itemsNow: Int, itemsAtStart: Int): Boolean = when (step.target) {
    TourTarget.ShoppingTab -> onShoppingTab
    TourTarget.AddItem -> itemsNow > itemsAtStart
    else -> false
}

/** The label of the main button: Done on the last step. */
fun tourNextLabel(index: Int, count: Int): String = if (index >= count - 1) "Done" else "Next"

/** Where the tour's targets are on screen, and how to scroll one into view. */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class TourTargets {
    val rects = mutableStateMapOf<TourTarget, Rect>()
    val requesters = HashMap<TourTarget, BringIntoViewRequester>()
}

val LocalTourTargets = compositionLocalOf<TourTargets?> { null }

/** Marks this part of the page as something the tour can point at. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tourTarget(target: TourTarget): Modifier = composed {
    val targets = LocalTourTargets.current
    if (targets == null) Modifier else {
        val requester = remember { BringIntoViewRequester() }
        DisposableEffect(targets) {
            targets.requesters[target] = requester
            onDispose { targets.requesters.remove(target); targets.rects.remove(target) }
        }
        Modifier.bringIntoViewRequester(requester).onGloballyPositioned { targets.rects[target] = it.boundsInRoot() }
    }
}

/** Provides the target registry to the page and the tour overlay. */
@Composable
fun TourHost(targets: TourTargets, content: @Composable () -> Unit) = CompositionLocalProvider(LocalTourTargets provides targets, content = content)

/**
 * The spotlight. Four dim panels surround the lit control, so a tap on the control itself goes straight through to it. [index] is the step
 * shown; [onNext] moves on (or finishes), [onSkip] ends the tour.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShoppingTourOverlay(targets: TourTargets, steps: List<TourStep>, index: Int, onNext: () -> Unit, onSkip: () -> Unit, demo: @Composable () -> Unit = {}) {
    val step = steps.getOrNull(index) ?: return
    val tone = toneColors(Tone.Shopping)
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    LaunchedEffect(step.target) { targets.requesters[step.target]?.bringIntoView() }
    val raw = targets.rects[step.target]
    val pad = with(density) { 6.dp.toPx() }
    val hole = raw?.let { Rect(it.left - origin.x - pad, it.top - origin.y - pad, it.right - origin.x + pad, it.bottom - origin.y + pad) }
        ?.takeIf { it.width > 0f && it.top < size.height && it.bottom > 0f }
    val dim = Color.Black.copy(alpha = 0.62f)
    val swallow = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot(); size = it.size },
    ) {
        if (step.demo) {
            Box(Modifier.fillMaxSize().then(swallow)) { demo() }
        } else if (hole == null) {
            Box(Modifier.fillMaxSize().background(dim).then(swallow))
        } else {
            fun px(v: Float) = with(density) { v.coerceAtLeast(0f).toDp() }
            Box(Modifier.fillMaxWidth().height(px(hole.top)).background(dim).then(swallow))
            Box(Modifier.fillMaxWidth().offset { IntOffset(0, hole.bottom.roundToInt()) }.height(px(size.height - hole.bottom)).background(dim).then(swallow))
            Box(Modifier.offset { IntOffset(0, hole.top.roundToInt()) }.width(px(hole.left)).height(px(hole.height)).background(dim).then(swallow))
            Box(Modifier.offset { IntOffset(hole.right.roundToInt(), hole.top.roundToInt()) }.width(px(size.width - hole.right)).height(px(hole.height)).background(dim).then(swallow))
            // A ring round the lit control; it takes no taps.
            Box(
                Modifier.offset { IntOffset(hole.left.roundToInt(), hole.top.roundToInt()) }.size(px(hole.width), px(hole.height))
                    .border(2.dp, tone.accent, RoundedCornerShape(18.dp)),
            )
        }
        // The card is always in the same place: the top, clear of the status bar, so it never covers the lit control.
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxWidth().background(tone.container, RoundedCornerShape(28.dp)).then(swallow).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("${index + 1} of ${steps.size}", style = MaterialTheme.typography.labelMedium, color = tone.onContainer.copy(alpha = 0.7f))
                Text(step.title, style = MaterialTheme.typography.titleLarge, color = tone.onContainer)
                Text(step.text, style = MaterialTheme.typography.bodyMedium, color = tone.onContainer)
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (index < steps.size - 1) Text(
                        "Skip", style = MaterialTheme.typography.labelLarge, color = tone.onContainer, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).background(tone.onContainer.copy(alpha = 0.10f), RoundedCornerShape(18.dp)).clickable { onSkip() }.padding(vertical = 13.dp),
                    )
                    Text(
                        tourNextLabel(index, steps.size), style = MaterialTheme.typography.labelLarge, color = tone.onAccent, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).background(tone.accent, RoundedCornerShape(18.dp)).clickable { onNext() }.padding(vertical = 13.dp),
                    )
                }
            }
        }
    }
}
