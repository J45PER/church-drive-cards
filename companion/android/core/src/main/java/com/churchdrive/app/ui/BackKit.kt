package com.churchdrive.app.ui

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf

/**
 * Back on an app's first page used to close the app (or go to the Android home screen) at once. The guard sits underneath every other Back handler, so it only hears Back
 * when nothing in the app wanted it, and asks first ([ExitGuardDialog]); "Leave" lets Back through.
 */
class ExitGuard internal constructor() {
    var asking by mutableStateOf(false)
    internal lateinit var callback: OnBackPressedCallback
    internal var onLeave: () -> Unit = {}

    fun leave() {
        asking = false
        callback.isEnabled = false
    }
}

/** Installs the exit question on this activity (call in onCreate, before setContent, so every screen's own Back handler wins over it). */
fun ComponentActivity.installExitGuard(): ExitGuard {
    val guard = ExitGuard()
    val activity = this
    guard.callback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() { guard.asking = true }
    }
    onBackPressedDispatcher.addCallback(this, guard.callback)
    guard.onLeave = { activity.onBackPressedDispatcher.onBackPressed() }
    return guard
}

/** The question: "Leave Clive?" with Stay and Leave, the app's own alert. */
@Composable
fun ExitGuardDialog(guard: ExitGuard, appName: String = "Clive") {
    if (!guard.asking) return
    AppAlert(
        onDismissRequest = { guard.asking = false },
        title = { Text("Leave $appName?") },
        text = { Text("Back on the first page leaves the app.") },
        confirmButton = { TextButton(onClick = { guard.leave(); guard.onLeave() }) { Text("Leave") } },
        dismissButton = { TextButton(onClick = { guard.asking = false }) { Text("Stay") } },
    )
}

/**
 * Remembers the pages [current] has been through so Back returns to the one before, not straight to the first page. [enabled] is false while something else (an open
 * sidebar, a sub page) has its own Back. A page reached by Back is not added again.
 */
@Composable
fun <T> PageHistory(current: T, enabled: Boolean = true, onBack: (T) -> Unit) {
    val stack: SnapshotStateList<T> = remember { mutableStateListOf() }
    var last by remember { mutableStateOf(current) }
    var popping by remember { mutableStateOf(false) }
    LaunchedEffect(current) {
        if (current != last) {
            if (!popping) { stack.add(last); while (stack.size > 20) stack.removeAt(0) }
            popping = false
            last = current
        }
    }
    BackHandler(enabled = enabled && stack.isNotEmpty()) {
        popping = true
        val to = stack.removeAt(stack.size - 1)
        onBack(to)
    }
}
