package com.churchdrive.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.churchdrive.app.ui.AppAlert
import com.churchdrive.app.ui.HaApi
import com.churchdrive.app.ui.PanelCard
import com.churchdrive.app.ui.ask
import kotlinx.coroutines.launch
import org.json.JSONObject

/** What the house says about its shared Church Drive calendar (the `church_drive/calendar/house` command; administrators only). */
data class HouseCalendarStatus(val signedIn: Boolean, val email: String, val broken: Boolean, val name: String, val canLink: Boolean)

fun parseHouseCalendar(raw: Any?): HouseCalendarStatus? = (raw as? JSONObject)?.let {
    HouseCalendarStatus(it.optBoolean("signed_in"), it.optString("email"), it.optBoolean("broken"), it.optString("name", "Church Drive"), it.optBoolean("can_link"))
}

/**
 * The house calendar: one Outlook account (church-drive-63@outlook.com) the house signs in to once, which holds a single shared
 * "Church Drive" calendar everyone sees and can add to. Only an administrator gets here; the sign-in opens Microsoft's page in the
 * browser and comes back to the house, and the page refreshes when the app is opened again.
 */
@Composable
fun HouseCalendarPage(api: HaApi) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<HouseCalendarStatus?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var signingOut by remember { mutableStateOf(false) }
    fun load() { scope.launch { status = parseHouseCalendar(runCatching { api.ask("church_drive/calendar/house", JSONObject()) }.getOrNull()) ?: status } }
    LaunchedEffect(Unit) { load() }
    val owner = context as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) load() }
        owner?.lifecycle?.addObserver(obs)
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }
    val s = status
    PanelCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("House calendar", style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    s == null -> "Asking the house…"
                    s.signedIn && s.broken -> "${s.email.ifEmpty { "The house account" }} was signed out. Sign in again to bring the ${s.name} calendar back."
                    s.signedIn -> "Signed in as ${s.email.ifEmpty { "the house account" }}. Everyone sees the ${s.name} calendar and can add events to it."
                    !s.canLink -> "The house isn't set up for Outlook calendars yet (see docs/CALENDAR.md)."
                    else -> "Not signed in. Sign in with the house's Outlook account (church-drive-63@outlook.com) to give everyone a shared ${s.name} calendar."
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (s != null && s.canLink && (!s.signedIn || s.broken)) Button(onClick = {
                scope.launch {
                    val url = (runCatching { api.ask("church_drive/calendar/house_link", JSONObject()) }.getOrNull() as? JSONObject)?.optString("url").orEmpty()
                    if (url.isEmpty()) note = "Couldn't start the Outlook sign-in. Try again in a moment."
                    else { note = null; runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                }
            }) { Text("Sign in to Outlook") }
            if (s != null && s.signedIn) TextButton({ signingOut = true }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (signingOut) AppAlert(
        onDismissRequest = { signingOut = false },
        title = { Text("Sign the house calendar out?") },
        text = { Text("The Church Drive calendar goes from everyone's agenda here. Its events stay in Outlook, and signing in again brings them back.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        dismissButton = { TextButton({ signingOut = false }) { Text("Cancel") } },
        confirmButton = {
            TextButton({
                signingOut = false
                scope.launch { runCatching { api.ask("church_drive/calendar/house_remove", JSONObject()) }; load() }
            }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
        },
    )
}
