package com.churchdrive.app.ui

import androidx.compose.runtime.Composable
import com.churchdrive.app.BuildConfig
import com.churchdrive.app.UpdateCheck

/**
 * A newer version is out: the acrylic pop-up over everything that stays until the app is updated (the same one every Church Drive app
 * shows, see [UpdateNotice]). Nothing when the app is up to date.
 */
@Composable
fun UpdatePrompt(githubAvailable: Boolean) {
    UpdateNotice(
        BuildConfig.PLAY, githubAvailable, UpdateCheck.APK_URL, "Clive",
        "Keeps location and alerts working. Takes a minute.",
    )
    // A warning that can be closed when this app and Home Assistant's Church Drive are too far apart (see Compat).
    CompatNotice(LocalHaApi.current, BuildConfig.VERSION_NAME, "Clive")
}
