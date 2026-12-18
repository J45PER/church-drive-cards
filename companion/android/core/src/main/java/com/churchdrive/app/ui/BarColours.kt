package com.churchdrive.app.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable

/** The top bar of every app: the same slim bar and colour whether the page is scrolled or not (it used to start tall and black and only take this colour after a scroll). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun cliveBarColors(): TopAppBarColors {
    val bar = MaterialTheme.colorScheme.surfaceContainer
    return TopAppBarDefaults.topAppBarColors(containerColor = bar, scrolledContainerColor = bar)
}
