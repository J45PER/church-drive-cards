package com.churchdrive.uikit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The design tokens the kit's elements draw with. The host app supplies them once, near the top of its UI, with [ProvideCdTheme]: the Church Drive
 * app maps its Material colours and type in, the black-and-brass Entrance panel maps its own. The kit never reads Material.
 *
 * @property track the bar's empty track (Material's `surfaceContainerHigh` in the phone app).
 * @property label the label's colour (`onSurfaceVariant`).
 * @property value the value's colour (`onSurface`).
 * @property body the label and value text ([TextStyle] without a colour: the colour comes from [label] and [value]).
 * @property pill the text inside a [PresenceBar].
 * @property cornerRadius the corner radius of bars and pills: 18 dp in both apps.
 * @property barHeight a [BarSlider]'s default height.
 */
@Immutable
class CdTheme(
    val track: Color,
    val label: Color,
    val value: Color,
    val body: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    val pill: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp, fontWeight = FontWeight.Medium),
    val cornerRadius: Dp = 18.dp,
    val barHeight: Dp = 60.dp,
) {
    fun copy(
        track: Color = this.track, label: Color = this.label, value: Color = this.value, body: TextStyle = this.body, pill: TextStyle = this.pill,
        cornerRadius: Dp = this.cornerRadius, barHeight: Dp = this.barHeight,
    ) = CdTheme(track, label, value, body, pill, cornerRadius, barHeight)

    companion object {
        /** A neutral dark theme, used when a host has not provided one (previews, tests): never a reason to crash. */
        val Default = CdTheme(track = Color(0xFF2B2D2F), label = Color(0xFFB6B9BC), value = Color(0xFFF1F2F3))
    }
}

val LocalCdTheme = staticCompositionLocalOf { CdTheme.Default }

/** Makes [theme] the kit's design tokens for everything inside [content]. */
@Composable
fun ProvideCdTheme(theme: CdTheme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCdTheme provides theme, content = content)
}
