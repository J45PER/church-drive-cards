package com.churchdrive.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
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
 * The update pop-up, the same in every Church Drive app: when a newer version is out, an acrylic card opens over everything and stays until the
 * app is updated (no Later, and neither Back nor a tap outside closes it), so nobody carries on with an old version. A Play install asks Google
 * Play (the update runs in Play's own screen; if it is cut short the pop-up is still there); a test build from GitHub is told by
 * [githubAvailable] and downloads the APK from [apkUrl]. Nothing at all when the app is up to date. [message] says why it matters.
 */
@Composable
fun UpdateNotice(
    play: Boolean, githubAvailable: Boolean, apkUrl: String, appName: String,
    message: String = "Updating keeps $appName working properly with the house. It takes a minute.",
) {
    val context = LocalContext.current
    val player = remember(play) { if (play) PlayUpdate(context) else null }
    var playInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val playScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }

    // Play is asked each time the app comes to the front (it also resumes an update that was cut short).
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) player?.check { playInfo = it }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val available = if (player != null) playInfo != null else githubAvailable
    if (!available) return

    val update: () -> Unit = {
        val info = playInfo
        if (player != null) {
            if (info == null || !player.start(info, playScreen)) UpdateCheck.openPlayPage(context, context.packageName)
        } else {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    AppAlert(
        onDismissRequest = {},
        dismissible = false,
        title = { Text("Update needed") },
        text = { Text("A new version of $appName is ready. $message") },
        confirmButton = { TextButton(onClick = update) { Text("Update") } },
    )
}
