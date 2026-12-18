package com.churchdrive.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild

/**
 * The top bar of every app, the same acrylic as the bottom bar ([AcrylicNavigationBar]): the page blurs behind it through a 70% tint of the bar's colour, with a faint line
 * along its foot. It is the slim bar on every screen. The page behind is marked with [acrylicBehind] and scrolls under it (its top padding is inside the scroll).
 * The title can have words in bold ([bold]: "Clive" or the person's name, the app's own name stays as it is), and the app's icon sits to the right of it ([logo]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CliveTopBar(
    acrylic: HazeState, title: String, scrollBehavior: TopAppBarScrollBehavior, bold: Set<String> = emptySet(), logo: Int? = null,
    /** The whole title in bold (the main app). */ boldAll: Boolean = false,
    /** The page icon, to the left of the title; the app icon [logo] is shown when there is none (Home). */ leading: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {}, actions: @Composable RowScope.() -> Unit = {},
) {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The icon is on the left of the title, drawn in the title colour (the app icon is black artwork, so untinted it vanished in dark mode).
                if (leading != null) leading()
                else if (logo != null) Image(painterResource(logo), contentDescription = null, modifier = Modifier.size(28.dp), colorFilter = ColorFilter.tint(LocalContentColor.current))
                if (boldAll) Text(title, maxLines = 1, fontWeight = FontWeight.Bold) else Text(boldWords(title, bold), maxLines = 1)
            }
        },
        navigationIcon = navigationIcon,
        actions = actions,
        modifier = Modifier.hazeChild(acrylic, rememberAcrylicStyle()).drawBehind { drawLine(line, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx()) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
        scrollBehavior = scrollBehavior,
    )
}

/** [text] with each of the words in [bold] in bold (whole words, the rest as it is). */
fun boldWords(text: String, bold: Set<String>): AnnotatedString = buildAnnotatedString {
    text.split(' ').forEachIndexed { i, word ->
        if (i > 0) append(' ')
        if (word.isNotEmpty() && bold.any { it.equals(word, ignoreCase = true) }) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(word) } else append(word)
    }
}

/** Padding with only the sides kept: the page's top and bottom padding go inside its scroll, so it scrolls under the acrylic bars. */
@Composable
fun androidx.compose.foundation.layout.PaddingValues.sidesOnly(): androidx.compose.foundation.layout.PaddingValues {
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    return androidx.compose.foundation.layout.PaddingValues(start = calculateStartPadding(direction), end = calculateEndPadding(direction))
}
