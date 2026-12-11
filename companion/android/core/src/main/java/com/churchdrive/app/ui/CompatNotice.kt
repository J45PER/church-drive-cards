package com.churchdrive.app.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.churchdrive.app.Compat
import kotlinx.coroutines.delay
import org.json.JSONObject

/**
 * Asks the house whether this app and Home Assistant's Church Drive still suit each other (see [Compat]). If one is older than the other
 * supports, a notice says which, and it can be closed: the app keeps working, it is only a warning. Nothing at all when they suit each other,
 * when the house doesn't answer, or when it is an older house that doesn't know the question.
 */
@Composable
fun CompatNotice(api: HaApi?, appVersion: String, appName: String) {
    var verdict by remember { mutableStateOf(Compat.NONE) }
    var closed by remember { mutableStateOf(false) }
    LaunchedEffect(api) {
        if (api == null) return@LaunchedEffect
        // The line may not be up yet when the app opens: try again a few times, then leave it.
        repeat(8) {
            val reply = api.ask(Compat.COMMAND, JSONObject()) as? JSONObject
            if (reply != null) {
                verdict = Compat.verdict(reply, appVersion)
                return@LaunchedEffect
            }
            delay(15_000)
        }
    }
    if (closed || !verdict.anyProblem) return
    AppAlert(
        onDismissRequest = { closed = true },
        title = { Text("Versions don't match") },
        text = {
            Text(
                buildString {
                    if (verdict.appTooOld) append("This version of $appName ($appVersion) is older than the house supports (${verdict.minApps} or newer). It keeps working, but some things may not. Update it when you can.")
                    if (verdict.appTooOld && verdict.integrationTooOld) append("\n\n")
                    if (verdict.integrationTooOld) append("Church Drive in Home Assistant (${verdict.integration}) is older than this app expects (${Compat.MIN_INTEGRATION} or newer). Some things may not work until it is updated.")
                },
            )
        },
        confirmButton = { TextButton(onClick = { closed = true }) { Text("OK") } },
    )
}
