package com.churchdrive.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.churchdrive.app.Compat
import org.json.JSONObject
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.churchdrive.app.UpdateCheck
import com.churchdrive.app.house.PlayUpdate
import com.google.android.play.core.appupdate.AppUpdateInfo

/**
 * Clive Tasks, Clive Satellites and Clive Admin may run an older version (decided 2026-12-12): when [appKey] is given the pop-up has a Later
 * button, and Later puts an "Update available" card at the top of the app (tap it to update) and holds the pop-up back until the next day.
 * The pop-up has no Later (and stays until the app is updated) only when the house names a minimum for this app in `min_by_app` of
 * `church_drive/compat` and this version is below it ([Compat.updateRequired]). Without [appKey] (the phone app) it is as before.
 *
 * The update pop-up, the same in every Church Drive app: when a newer version is out, an acrylic card opens over everything and stays until the
 * app is updated (no Later, and neither Back nor a tap outside closes it), so nobody carries on with an old version. A Play install asks Google
 * Play (the update runs in Play's own screen; if it is cut short the pop-up is still there); a test build from GitHub is told by
 * [githubAvailable] and downloads the APK from [apkUrl]. Nothing at all when the app is up to date. [message] says why it matters.
 */
@Composable
fun UpdateNotice(
    play: Boolean, githubAvailable: Boolean, apkUrl: String, appName: String,
    message: String = "Keeps $appName working. Takes a minute.",
    appKey: String? = null, api: HaApi? = null, appVersion: String = "",
    below: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    var required by remember { mutableStateOf(appKey == null) }
    var laterDay by remember(appKey) { mutableStateOf(if (appKey == null) -1L else readLaterDay(context, appKey)) }
    if (appKey != null) {
        LaunchedEffect(api) {
            if (api == null) return@LaunchedEffect
            // The line may not be up yet when the app opens: try again a few times, then leave it (the update can wait).
            repeat(8) {
                val reply = api.ask(Compat.COMMAND, JSONObject()) as? JSONObject
                if (reply != null) {
                    required = Compat.updateRequired(reply, appKey, appVersion)
                    return@LaunchedEffect
                }
                kotlinx.coroutines.delay(15_000)
            }
        }
    }
    val player = remember(play) { if (play) PlayUpdate(context) else null }
    var playInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    // A background update: false = not started, then downloading, then downloaded (only the Relaunch button is left).
    var downloading by remember { mutableStateOf(false) }
    var downloaded by remember { mutableStateOf(false) }
    val playScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        // Declined on Play's own consent screen: nothing is downloading.
        if (result.resultCode != android.app.Activity.RESULT_OK) downloading = false
    }

    // Play is asked each time the app comes to the front (it also resumes an update that was cut short).
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) player?.check { info ->
                playInfo = info
                if (info != null && player.downloaded(info)) downloaded = true else if (info != null && player.downloading(info)) downloading = true
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); player?.stopListening() }
    }

    val available = if (player != null) playInfo != null else githubAvailable
    if (!available) return

    // The update has downloaded: only Relaunch is offered, with no way to put it off.
    if (downloaded && player != null) {
        AppAlert(
            onDismissRequest = {},
            dismissible = false,
            title = { Text("Update complete") },
            text = { Text("Update complete, press to relaunch app") },
            confirmButton = { TextButton(onClick = { player.relaunch() }) { Text("Relaunch") } },
        )
        return
    }

    val update: () -> Unit = {
        val info = playInfo
        if (player != null) {
            // A normal update downloads in the background; a required one (or when Play won't do that) takes the full screen.
            val background = !required && info != null && player.startBackground(info, playScreen) { ok -> if (ok) downloaded = true else downloading = false }
            if (background) downloading = true
            else if (info == null || !player.start(info, playScreen)) UpdateCheck.openPlayPage(context, context.packageName)
        } else {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    val today = java.time.LocalDate.now().toEpochDay()
    if (downloading) { DownloadingCard(appName); return }
    if (required) {
        AppAlert(
            onDismissRequest = {},
            dismissible = false,
            title = { Text("Update needed") },
            text = { Text(if (appKey == null) "A new version of $appName is ready. $message" else "$appName has to be updated to work with Home Assistant. Takes a minute.") },
            confirmButton = { TextButton(onClick = update) { Text("Update") } },
            below = below,
        )
        return
    }
    if (laterDay != today) {
        AppAlert(
            onDismissRequest = {},
            dismissible = false,
            title = { Text("Update available") },
            text = { Text("A new version of $appName is ready. $message") },
            dismissButton = { TextButton(onClick = { laterDay = today; saveLaterDay(context, appKey!!, today) }) { Text("Later") } },
            confirmButton = { TextButton(onClick = update) { Text("Update") } },
        )
    }
    UpdateCard(appName, update)
}

private fun readLaterDay(context: android.content.Context, appKey: String): Long =
    runCatching { context.getSharedPreferences("update_later", android.content.Context.MODE_PRIVATE).getLong(appKey, -1L) }.getOrDefault(-1L)

private fun saveLaterDay(context: android.content.Context, appKey: String, day: Long) {
    runCatching { context.getSharedPreferences("update_later", android.content.Context.MODE_PRIVATE).edit().putLong(appKey, day).apply() }
}

/** The blue card shown while a background update downloads. */
@Composable
private fun DownloadingCard(appName: String) {
    val tone = toneColors(Tone.Blue)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(tone.container).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
            Icon(com.churchdrive.app.ui.CdVectors.SystemUpdate, contentDescription = null, tint = tone.accent)
        }
        Column(Modifier.weight(1f)) {
            Text("Downloading update...", style = MaterialTheme.typography.titleSmall, color = tone.accent)
            Text("$appName updates while you carry on", style = MaterialTheme.typography.bodySmall, color = tone.accent.copy(alpha = 0.85f))
        }
    }
}

/** The card at the top of the app once Later was tapped: blue (as the update pill), the system-update icon, tap anywhere on it to update. */
@Composable
private fun UpdateCard(appName: String, onUpdate: () -> Unit) {
    val tone = toneColors(Tone.Blue)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(tone.container).clickable(onClickLabel = "Update", onClick = onUpdate).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(tone.accent.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
            Icon(com.churchdrive.app.ui.CdVectors.SystemUpdate, contentDescription = null, tint = tone.accent)
        }
        Column(Modifier.weight(1f)) {
            Text("Update available", style = MaterialTheme.typography.titleSmall, color = tone.accent)
            Text("$appName is ready to update", style = MaterialTheme.typography.bodySmall, color = tone.accent.copy(alpha = 0.85f))
        }
        Text("Update", style = MaterialTheme.typography.labelLarge, color = tone.accent)
    }
}
