package com.churchdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Heating permissions for the administrator (Clive Admin, side panel > Heating; the website has the same under Settings > People > Heating): who sees the
// Off button on a thermostat the assistant looks after, and why people changed it by hand when they were asked. The house keeps it (`church_drive/heating_guard`,
// `church_drive/heating_guard/set_off`, heating_guard.py). Administrators always can, so their tiles are shown on and cannot be changed.

/** One person as the page shows them. */
data class HeatingPerson(val id: String, val name: String, val admin: Boolean, val canTurnOff: Boolean)

fun heatingPeople(d: JSONObject): List<HeatingPerson> =
    (0 until (d.optJSONArray("people")?.length() ?: 0)).mapNotNull { d.optJSONArray("people")?.optJSONObject(it) }.map {
        HeatingPerson(it.optString("person"), it.optString("name").ifBlank { it.optString("person") }, it.optBoolean("admin"), it.optBoolean("can_turn_off", true))
    }.sortedWith(compareByDescending<HeatingPerson> { it.admin }.thenBy { it.name.lowercase() })

/** The line under the tiles: who has the Off button hidden, or that nobody has. */
fun heatingSummary(people: List<HeatingPerson>): String {
    val hidden = people.filter { !it.admin && !it.canTurnOff }.map { it.name }
    return when {
        hidden.isEmpty() -> "Everyone can turn the heating off."
        else -> "Off is hidden from ${hidden.joinToString(", ")}."
    }
}

/** One reason somebody gave, as a line: "Ian · Downstairs · too cold" (and what they tried when nothing was changed). */
fun heatingReasonLine(e: JSONObject): String {
    val reason = when (e.optString("reason")) {
        "too_cold" -> "too cold"
        "too_hot" -> "too hot"
        "just_checking" -> "just checking"
        else -> e.optString("reason")
    }
    val zone = e.optString("zone").replaceFirstChar { it.uppercase() }
    return listOf(e.optString("who").ifBlank { "Someone" }, zone, reason).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
fun HeatingAccessPage() {
    val view = rememberWs("church_drive/heating_guard")
    Waiting(view, "heating permissions") { d ->
        val people = heatingPeople(d)
        val tone = toneColors(Tone.Heating)
        val neutral = toneColors(Tone.Grey)
        EntityCard(neutral.container, neutral.onContainer) {
            Text("Who can turn the heating off", style = MaterialTheme.typography.titleMedium)
            Text(
                "A lit name sees the Off button on a thermostat the assistant looks after. A grey name has it hidden, and is asked first before turning it down. Administrators always can.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (people.isEmpty()) {
                Text("No people found yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Choices(people.map { p ->
                    TileItem(if (p.canTurnOff) "mdi:power" else "cd:eye-off", p.name, p.canTurnOff) {
                        if (!p.admin) view.send("church_drive/heating_guard/set_off", JSONObject().put("person", p.id).put("allowed", !p.canTurnOff))
                    }
                }, tone, perRow = 2)
                Text(heatingSummary(people), style = MaterialTheme.typography.bodyMedium)
            }
        }
        val log = d.optJSONArray("log") ?: JSONArray()
        EntityCard(neutral.container, neutral.onContainer) {
            Text("Why it was changed by hand", style = MaterialTheme.typography.titleMedium)
            Text("What people said when they were asked. Just checking means they changed nothing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (log.length() == 0) Text("Nobody has been asked yet.", style = MaterialTheme.typography.bodyMedium)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until minOf(log.length(), 12)).mapNotNull { log.optJSONObject(it) }.forEach { e ->
                    Text(heatingReasonLine(e), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        SimpleDateFormat("EEE HH:mm", Locale.UK).format(Date((e.optDouble("ts") * 1000).toLong())),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
