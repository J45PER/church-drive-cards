package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.DisposableEffect
import com.churchdrive.app.ha.EntityState
import org.json.JSONObject
import java.util.Calendar

// The heating guard's two pop-ups (see HeatingGuardData.kt): first the question with the explanation, then, after Change it anyway, why.

/** What the house says about this person (`church_drive/heating_guard`); null until it answers, and for good from an older house. */
@Composable
fun rememberGuardStatus(): MutableState<GuardStatus?> {
    val api = LocalHaApi.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // What the house said last time is used until it answers now, so Off is there from the first frame for the person who may have it.
    val state = remember { mutableStateOf(KeptCards.guard(context)) }
    var changed by remember { mutableIntStateOf(0) }
    LaunchedEffect(api, changed) {
        // Ask until the house answers: a lost answer (the house restarting, the line dropping) must not leave this person without a verdict.
        var tries = 0
        while (api != null) {
            val answer = parseGuardStatus(api.ask("church_drive/heating_guard", JSONObject()))
            if (answer != null) { state.value = answer; KeptCards.keepGuard(context, answer); break }
            kotlinx.coroutines.delay(minOf(30_000L, 2_000L * (++tries)))
        }
    }
    DisposableEffect(api) {
        // An administrator changing who may turn the heating off reaches the phone at once.
        val sub = api?.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_heating_guard_changed")) { changed++ } ?: -1
        onDispose { if (sub >= 0) api?.close(sub) }
    }
    return state
}

private fun nowHm(): String = Calendar.getInstance().let { "%02d:%02d".format(it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE)) }

/**
 * The question, then the reason. [onLeave] closes it with nothing changed; [onChoose] gets the reason, and the caller makes the change (unless it was
 * Just checking) and tells the house why.
 */
@Composable
fun HeatingGuardDialog(
    title: String,
    zone: ZoneControl,
    climate: EntityState?,
    action: GuardAction,
    tone: ToneColors,
    onLeave: () -> Unit,
    onChoose: (GuardReason) -> Unit,
) {
    val name = AssistantBrand.shown
    var asking by remember { mutableStateOf(false) }
    val idle = climateAction(climate) == null
    val words = guardWords(name, idle, action)
    val night = guardNightLine(zone.overnightMode, zone.overnightStart, zone.overnightEnd, nowHm())
    AppDialog(onDismiss = onLeave, maxWidth = 420.dp, inset = 20.dp) { grey ->
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!asking) {
                Text("$title · ${climateStatusWord(climate)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(words.title, style = MaterialTheme.typography.headlineSmall)
                Text(words.why, style = MaterialTheme.typography.bodyMedium)
                Text(words.cost, style = MaterialTheme.typography.bodyMedium)
                if (night != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(grey.onContainer.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HaIcon("mdi:weather-night", CdVectors.Info, grey.onContainer, 20.dp)
                        Text(night, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                TileRow(
                    listOf(
                        TileItem("mdi:check-circle-outline", "Leave it to $name", true, true, onLeave),
                        TileItem("cd:person", "Change it anyway", false, true) { asking = true },
                    ),
                    tone, grey.onContainer, perRow = 1,
                )
            } else {
                Text(GUARD_WHY_TITLE, style = MaterialTheme.typography.headlineSmall)
                Text(guardWhyLead(name), style = MaterialTheme.typography.bodyMedium)
                TileRow(
                    GuardReason.values().map { r -> TileItem(r.icon, r.label, false, true) { onChoose(r) } },
                    tone, grey.onContainer, column = true,
                )
                Text(guardWhyNote(name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
