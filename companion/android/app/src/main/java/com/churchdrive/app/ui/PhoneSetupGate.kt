package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.churchdrive.app.house.PhoneSetup
import com.churchdrive.app.house.PhoneSetupStore
import com.churchdrive.app.house.SetupStep

/**
 * The page the app stops at while this phone is missing something the house needs to know where the person is: location, precise, "all the time",
 * battery use and notifications (see [PhoneSetup]). It lists each, with a button that opens the right Android screen and the words to tap there
 * (Android does not let an app highlight another app's settings). It can be put off for an hour or for 8 hours, three times in all; after that it
 * stays until everything is allowed. Putting it off is forgotten once nothing is missing.
 */
@Composable
fun PhoneSetupGate(settings: AccountSettings) {
    val context = LocalContext.current
    val store = remember { PhoneSetupStore(context) }
    val control = rememberPhoneSetup(settings)
    val missing = control.missing
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var skips by remember { mutableIntStateOf(store.skips) }
    var snoozedUntil by remember { mutableLongStateOf(store.snoozedUntil) }
    // Looked at again each half minute, so a put-off hour that ends brings the page back.
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000L); now = System.currentTimeMillis() } }
    LaunchedEffect(missing.isEmpty()) {
        if (missing.isEmpty()) { store.skips = 0; store.snoozedUntil = 0L; skips = 0; snoozedUntil = 0L }
    }
    if (!PhoneSetup.gateDue(missing, snoozedUntil, now)) return

    fun putOff(ms: Long) {
        val at = System.currentTimeMillis()
        skips += 1; snoozedUntil = at + ms; now = at
        store.skips = skips; store.snoozedUntil = snoozedUntil
    }

    val step = missing.first()
    val settingsNeeded = PhoneSetup.needsSettings(control.asked[step] ?: 0)
    val tone = toneColors(Tone.Grey)
    val teal = toneColors(Tone.Teal)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) { detectTapGestures { } }
            .safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Set up this phone", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "The house can only tell when you are home, at work or out if this phone keeps reporting where it is. Each of these has to be allowed, not just location on.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EntityCard(tone.container, tone.onContainer) {
            SetupStep.values().filter { it != SetupStep.SamsungSleep || control.state.samsung }.forEach { s ->
                val done = s !in missing
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HaIcon(if (done) "mdi:check-circle" else "mdi:circle-outline", CdVectors.Info, if (done) teal.accent else tone.onContainer, 24.dp)
                    Text(PhoneSetup.title(s), style = MaterialTheme.typography.bodyLarge, color = tone.onContainer)
                }
            }
        }
        EntityCard(tone.container, tone.onContainer) {
            Text(PhoneSetup.title(step), style = MaterialTheme.typography.titleMedium)
            Text(PhoneSetup.why(step), style = MaterialTheme.typography.bodyMedium)
            Text(PhoneSetup.how(step), style = MaterialTheme.typography.bodyMedium, color = teal.accent)
            if (settingsNeeded && step != SetupStep.SamsungSleep) Text("Android won't ask again here, so it is set in the app's settings.", style = MaterialTheme.typography.bodySmall)
            Choices(listOf(TileItem("mdi:cog-outline", PhoneSetup.button(step, settingsNeeded), true) { control.ask(step) }), teal, perRow = 1)
        }
        val left = PhoneSetup.skipsLeft(skips)
        if (left > 0) {
            Text(
                if (left == 1) "You can put this off 1 more time." else "You can put this off $left more times.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Choices(listOf(
                TileItem("mdi:clock-outline", "Remind me in 1 hour", false) { putOff(PhoneSetup.SNOOZE_SHORT_MS) },
                TileItem("mdi:clock-time-eight-outline", "Allow for 8 hours", false) { putOff(PhoneSetup.SNOOZE_LONG_MS) },
            ), tone, perRow = 2)
        } else {
            Text("It can't be put off any more: allow each of these to carry on.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
