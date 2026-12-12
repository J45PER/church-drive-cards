package com.churchdrive.app.ui

import androidx.compose.runtime.Composable
import com.churchdrive.app.BuildConfig
import com.churchdrive.app.UpdateCheck
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState

/**
 * A newer version is out: the acrylic pop-up over everything that stays until the app is updated (the same one every Church Drive app
 * shows, see [UpdateNotice]). Nothing when the app is up to date. With a house alarm the pop-up has the alarm card under it (in the same
 * grey), so the house can be disarmed before the update rather than after waiting on the phone (decided 2026-12-12).
 */
@Composable
fun UpdatePrompt(githubAvailable: Boolean, alarm: EntityState? = null, actor: EntityState? = null, call: CallService? = null) {
    UpdateNotice(
        BuildConfig.PLAY, githubAvailable, UpdateCheck.APK_URL, "Clive",
        "Keeps location and alerts working. Takes a minute.",
        below = if (alarm != null && call != null) ({ AlarmCard(alarm, call, actor = actor, neutral = true) }) else null,
    )
    // A warning that can be closed when this app and Home Assistant's Church Drive are too far apart (see Compat).
    CompatNotice(LocalHaApi.current, BuildConfig.VERSION_NAME, "Clive")
}
