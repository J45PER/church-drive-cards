package com.churchdrive.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.churchdrive.uikit.CdTheme
import com.churchdrive.uikit.ProvideCdTheme

/**
 * Material 3 with the house's own colours (Clive's palette, CliveColours.kt), not the phone's wallpaper (no Material You) and not
 * Google's. Backgrounds, surfaces, text and lines are the neutral set, the app's accent is Clive's indigo, and the second and third
 * accents are the palette's To-do and Air sets; errors are the palette's "wrong" red. Entities take their own colours through [Tone].
 */
@Composable
fun ChurchDriveTheme(content: @Composable () -> Unit) {
    // The palettes Home Assistant last sent, ready before the first screen is drawn.
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.remember { LiveColours.load(context); LiveRules.load(context); LiveBackgrounds.load(context) }
    // Each time the app comes to the front the house is asked again for the Personalisation, so a change made in another app shows at once.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event -> if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) com.churchdrive.app.ha.BackgroundHook.refresh?.invoke() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) cliveDarkScheme else cliveLightScheme, typography = BrandTypography) {
        // The shared kit (cd-ui-kit: BarSlider, PresenceBar) draws with these tokens, never with Material itself.
        ProvideCdTheme(materialCdTheme()) {
            // The person's Background (docs/BACKGROUNDS.md) sits behind every page; a root surface that fills with pageColour() lets it show.
            androidx.compose.foundation.layout.Box {
                BackgroundLayer()
                content()
            }
        }
    }
}

/** The kit's design tokens taken from the current Material theme, so the kit's bars look exactly like the phone app's own. */
@Composable
fun materialCdTheme(): CdTheme {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    // Remembered: the tokens are provided as a static composition local, so a new instance on every recomposition would redraw everything under the theme.
    return androidx.compose.runtime.remember(colours, type) {
        CdTheme(track = colours.surfaceContainerHigh, label = colours.onSurfaceVariant, value = colours.onSurface, body = type.bodyMedium, pill = type.labelLarge)
    }
}

/** Material's own type scale (sizes, line heights, weights) set in Instrument Sans ([BrandFont]), the Clive typeface, so every text in the apps uses it. */
val BrandTypography: Typography = Typography().let { t ->
    fun TextStyle.brand() = copy(fontFamily = BrandFont)
    Typography(
        displayLarge = t.displayLarge.brand(), displayMedium = t.displayMedium.brand(), displaySmall = t.displaySmall.brand(),
        headlineLarge = t.headlineLarge.brand(), headlineMedium = t.headlineMedium.brand(), headlineSmall = t.headlineSmall.brand(),
        titleLarge = t.titleLarge.brand(), titleMedium = t.titleMedium.brand(), titleSmall = t.titleSmall.brand(),
        bodyLarge = t.bodyLarge.brand(), bodyMedium = t.bodyMedium.brand(), bodySmall = t.bodySmall.brand(),
        labelLarge = t.labelLarge.brand(), labelMedium = t.labelMedium.brand(), labelSmall = t.labelSmall.brand(),
    )
}

private fun tint(c: Color, over: Color, by: Float) = lerp(over, c, by)

val cliveLightScheme: ColorScheme = CliveColours.NeutralLight.let { n ->
    val tasks = CliveColours.Tasks
    val bad = CliveColours.Bad
    lightColorScheme(
        primary = n.primary, onPrimary = n.onPrimary,
        primaryContainer = tint(n.primary, Color.White, 0.16f), onPrimaryContainer = n.primary,
        secondary = n.soft, onSecondary = n.surface,
        secondaryContainer = n.surface2, onSecondaryContainer = n.text,
        tertiary = tasks.accent, onTertiary = tasks.dark,
        tertiaryContainer = lerp(Color.White, tasks.light, 0.5f), onTertiaryContainer = tasks.deep,
        error = bad.colour, onError = bad.dark,
        errorContainer = lerp(Color.White, bad.light, 0.5f), onErrorContainer = bad.deep,
        background = n.background, onBackground = n.text,
        surface = n.background, onSurface = n.text,
        surfaceVariant = n.surface2, onSurfaceVariant = n.soft,
        outline = n.soft, outlineVariant = n.line,
        surfaceTint = n.primary,
        inverseSurface = n.text, inverseOnSurface = n.background, inversePrimary = CliveColours.NeutralDark.primary,
        surfaceContainerLowest = n.surface, surfaceContainerLow = n.surface,
        surfaceContainer = n.surface, surfaceContainerHigh = n.surface2, surfaceContainerHighest = n.line,
        surfaceDim = n.line, surfaceBright = n.surface,
    )
}

val cliveDarkScheme: ColorScheme = CliveColours.NeutralDark.let { n ->
    val tasks = CliveColours.Tasks
    val bad = CliveColours.Bad
    darkColorScheme(
        primary = n.primary, onPrimary = n.onPrimary,
        primaryContainer = tint(n.primary, n.background, 0.22f), onPrimaryContainer = n.primary,
        secondary = n.soft, onSecondary = n.background,
        secondaryContainer = n.surface2, onSecondaryContainer = n.text,
        tertiary = tasks.colour, onTertiary = tasks.dark,
        tertiaryContainer = tasks.dark, onTertiaryContainer = tasks.colour,
        error = bad.colour, onError = bad.dark,
        errorContainer = bad.dark, onErrorContainer = bad.colour,
        background = n.background, onBackground = n.text,
        surface = n.background, onSurface = n.text,
        surfaceVariant = n.surface2, onSurfaceVariant = n.soft,
        outline = n.soft, outlineVariant = n.line,
        surfaceTint = n.primary,
        inverseSurface = n.text, inverseOnSurface = n.background, inversePrimary = CliveColours.NeutralLight.primary,
        surfaceContainerLowest = n.background, surfaceContainerLow = n.surface,
        surfaceContainer = n.surface, surfaceContainerHigh = n.surface2, surfaceContainerHighest = n.line,
        surfaceDim = n.background, surfaceBright = n.surface2,
    )
}
