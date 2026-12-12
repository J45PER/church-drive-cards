package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The look of the main app's cards, for the smaller apps (To-Do, Satellites) to share instead of each keeping its own copy: a tone icon in a
// tinted circle for a section's heading, a 28dp card tinted by a tone, a pill, a 48dp choice tile, and the round button with the person's
// initial. (The phone app has its own richer versions in ui/Cards.kt and ui/UiKit.kt; these are named Tone... so they never clash with them.)

val ToneCardShape = RoundedCornerShape(28.dp)
val ToneTileShape = RoundedCornerShape(12.dp)
val ToneTallTileShape = RoundedCornerShape(18.dp)

/** A tinted capsule of words in a colour (a section's summary, a count): 18% of the colour behind the words in the colour. */
@Composable
fun AccentPill(text: String, accent: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Text(
        text, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier.clip(CircleShape).background(accent.copy(alpha = 0.18f)).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/**
 * A section's heading, the one every app uses: the section's icon in a 36 dp circle tinted 18% in its colour, the title, and the summary
 * (a short status or a count) as a pill at the right. [icon] draws the icon in the circle.
 */
@Composable
fun SectionHeaderRow(title: String, summary: String?, accent: Color, icon: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).background(accent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) { icon() }
        // The title keeps its width; the pill takes what is left (up to two lines), so a long summary cannot squeeze the title into a column.
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.weight(1f))
        if (!summary.isNullOrBlank()) AccentPill(summary, accent, Modifier.widthIn(max = 220.dp))
    }
}

/**
 * The heading of one of Clive's own cards: his mark in a circle of his three colours, the title, and a pill of the three colours (see [CliveThree]).
 */
@Composable
fun CliveSectionHeaderRow(title: String, summary: String?, icon: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(CliveThree.grounds)), contentAlignment = Alignment.Center) { icon() }
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.weight(1f))
        if (!summary.isNullOrBlank()) Text(
            summary, color = CliveThree.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            modifier = Modifier.clip(CircleShape).background(CliveThree.across(0.5f)).padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

/** One of Clive's own cards: the shared card shape washed with his three colours, corner to corner. The pills on it each wear their own colour. */
@Composable
fun CliveCard(modifier: Modifier = Modifier, body: @Composable ColumnScope.(ink: Color) -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(ToneCardShape).cliveWash().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { body(CliveThree.ink) }
}

/** A section's heading with one of the built-in icons (see [SectionHeaderRow]). */
@Composable
fun ToneSectionHeader(title: String, icon: ImageVector, tone: Tone, summary: String? = null) {
    val colors = toneColors(tone)
    SectionHeaderRow(title, summary, colors.accent) { Icon(icon, null, tint = colors.accent, modifier = Modifier.size(20.dp)) }
}

/** The same heading with a drawn icon (the satellite, a logo, a Material Design icon) in place of a built-in one. */
@Composable
fun ToneSectionHeader(title: String, icon: Painter, tone: Tone, summary: String? = null) {
    val colors = toneColors(tone)
    SectionHeaderRow(title, summary, colors.accent) { Icon(icon, null, tint = colors.accent, modifier = Modifier.size(20.dp)) }
}

/** An icon from the shared Church Drive set (core's drawables), for a row's leading slot. */
@Composable
fun CdIcon(id: Int, modifier: Modifier = Modifier) = Icon(painterResource(id), contentDescription = null, modifier = modifier)

/** The shared card: rounded 28dp, tinted in a tone (or the neutral surface), 20dp inside, 16dp between things. */
@Composable
fun ToneCard(tone: Tone?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, body: @Composable ColumnScope.(ink: Color, soft: Color) -> Unit) {
    val colors = tone?.let { toneColors(it) }
    val container = colors?.container ?: MaterialTheme.colorScheme.surfaceContainer
    val ink = colors?.onContainer ?: MaterialTheme.colorScheme.onSurface
    val soft = ink.copy(alpha = 0.75f)
    Column(
        modifier.fillMaxWidth().clip(ToneCardShape).background(container).let { m -> if (tone != null) m.glowBehind(container) else m }.let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { body(ink, soft) }
}

@Composable
fun TonePill(text: String, tone: Tone, onClick: (() -> Unit)? = null) {
    val accent = toneColors(tone).accent
    Text(
        text, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(accent.copy(alpha = 0.18f)).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** A choice tile: 48dp high, the chosen one filled in the tone's strong colour (as the main app's tile rows). */
@Composable
fun ToneTile(label: String, selected: Boolean, tone: Tone, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = toneColors(tone)
    Box(
        modifier.height(48.dp).clip(ToneTileShape).background(if (selected) colors.accent else ink.copy(alpha = 0.10f)).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) colors.onAccent else ink, fontSize = 13.sp, maxLines = 1) }
}

@Composable
fun PersonButton(name: String?, onClick: () -> Unit) {
    Box(
        Modifier.padding(horizontal = 6.dp).size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClickLabel = "Account and settings", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(name?.trim()?.firstOrNull()?.uppercase() ?: "?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
