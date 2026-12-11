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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The countdown bar: a thick track that is always there (so the card never changes size), filled by [fraction], with [text] inside it.
 * [colour] is the ink; the track and fill are it at 12 % and 32 %.
 */
@Composable
fun PresencePill(fraction: Float, text: String, colour: Color, modifier: Modifier = Modifier, textSize: TextUnit = 16.sp) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colour.copy(alpha = 0.12f)), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(colour.copy(alpha = 0.32f)))
        BasicText(text, Modifier.padding(horizontal = 16.dp), TextStyle(color = colour, fontSize = textSize), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
