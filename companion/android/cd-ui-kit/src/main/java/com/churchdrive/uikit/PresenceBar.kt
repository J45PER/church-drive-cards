package com.churchdrive.uikit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The countdown bar: a thick track that is always there (so a card never changes size), filled by [fraction], with [text] inside it, all in [colour].
 * Give it a height with [modifier]; see [presenceLine] and [presenceFraction] for what to show.
 */
@Composable
fun PresenceBar(fraction: Float, text: String, colour: Color, modifier: Modifier = Modifier) {
    val theme = LocalCdTheme.current
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(theme.cornerRadius)).background(colour.copy(alpha = TRACK_ALPHA)), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(colour.copy(alpha = FILL_ALPHA)))
        BasicText(text, Modifier.padding(horizontal = 16.dp), style = theme.pill.copy(color = colour), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal const val TRACK_ALPHA = 0.12f
internal const val FILL_ALPHA = 0.32f
