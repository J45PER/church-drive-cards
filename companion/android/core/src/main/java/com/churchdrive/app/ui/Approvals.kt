package com.churchdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.CallService
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Approval requests. A person who is not an administrator and is away needs an administrator's approval to change some controls (heating, fans
 * and air purifiers to begin with) while an administrator is home. The app asks the house first ([ApprovalsController.guard]); the request is an
 * acrylic pop-up for the person and for the administrator, coloured by what state it is in. The rules are in the house (approvals_logic.py).
 */
data class ApprovalRequest(val id: Int, val person: String, val personName: String, val text: String, val status: String, val expires: Double)

object ApprovalStatus {
    const val PENDING = "pending"
    const val APPROVED = "approved"
    const val DENIED = "denied"
    const val EXPIRED = "expired"
    const val FAILED = "failed"
}

/** The house's answer to `church_drive/approvals`: the requests this login can see, or null if it did not answer. */
fun parseApprovals(result: Any?): List<ApprovalRequest>? {
    val a = (result as? JSONObject)?.optJSONArray("requests") ?: return null
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
        ApprovalRequest(it.optInt("id"), it.optString("person"), it.optString("person_name"), it.optString("text"), it.optString("status"), it.optDouble("expires"))
    }
}

/** The controls the app checks with the house before it changes them (the house still decides whether approval is needed). */
val APPROVAL_DOMAINS = setOf("climate", "fan", "light", "lock", "alarm_control_panel", "cover")

/** The plain words of each pop-up, so they are tested and the apps agree. */
object ApprovalWords {
    fun ask(what: String) = "You are currently away and require Admin approval to change $what."
    fun waiting(what: String) = "Admin approval requested: $what."
    fun approved(what: String) = "$what is done."
    fun denied(what: String) = "Admin denied: $what. No change made."
    fun expired(what: String) = "No Admin answered. $what is unchanged."
    fun failed(what: String) = "Approved, but $what did not go through."
    fun admin(person: String, what: String) = "$person is away and requests to change $what."
}

/** What the person was about to do, held while the pop-up asks. */
class PendingChange(val domain: String, val service: String, val entityId: String, val data: JSONObject, val text: String)

/** Words for a change, as the house words them ("Upstairs heating to 23°"). */
fun describeChange(name: String, service: String, data: JSONObject): String = when {
    service == "set_temperature" && data.has("temperature") -> "$name to ${data.optDouble("temperature").let { if (it == Math.floor(it)) it.toInt().toString() else it.toString() }}°"
    service == "set_preset_mode" && data.has("preset_mode") -> "$name to ${data.optString("preset_mode").replace('_', ' ').replaceFirstChar { it.uppercase() }}"
    service == "set_hvac_mode" && data.has("hvac_mode") -> "$name to ${data.optString("hvac_mode").replaceFirstChar { it.uppercase() }}"
    service == "set_percentage" && data.has("percentage") -> "$name to ${data.optInt("percentage")}%"
    service == "turn_on" -> "$name on"
    service == "turn_off" -> "$name off"
    else -> "$name: ${service.replace('_', ' ')}"
}

class ApprovalsController(
    val requests: List<ApprovalRequest>,
    val asking: PendingChange?,
    val guard: CallService,
    val sendRequest: () -> Unit,
    val cancelAsk: () -> Unit,
    val answer: (id: Int, approve: Boolean) -> Unit,
    val cancelRequest: (id: Int) -> Unit,
)

/**
 * The state of the approvals for this login, and a [CallService] to use in place of the plain one: an administrator's calls go straight through;
 * anyone else's for a gated control are checked with the house first, and held for the "Approval needed" pop-up when it says approval is needed.
 */
@Composable
fun rememberApprovals(api: HaApi?, isAdmin: Boolean, nameOf: (String) -> String, call: CallService): ApprovalsController {
    val requests = remember { mutableStateOf<List<ApprovalRequest>>(emptyList()) }
    var asking by remember { mutableStateOf<PendingChange?>(null) }
    var changed by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(api, changed) { parseApprovals(api?.ask("church_drive/approvals", JSONObject()))?.let { requests.value = it } }
    DisposableEffect(api) {
        val sub = api?.subscribe("subscribe_events", JSONObject().put("event_type", "church_drive_approvals_changed")) { changed++ } ?: -1
        onDispose { if (sub >= 0) api?.close(sub) }
    }
    val guard: CallService = { domain, service, entityId, data ->
        if (isAdmin || api == null || domain !in APPROVAL_DOMAINS) {
            call(domain, service, entityId, data)
        } else {
            scope.launch {
                val needed = (api.ask("church_drive/approvals/gate", JSONObject().put("entities", JSONArray().put(entityId))) as? JSONObject)?.optBoolean("needed") ?: false
                if (needed) asking = PendingChange(domain, service, entityId, data, describeChange(nameOf(entityId), service, data)) else call(domain, service, entityId, data)
            }
        }
    }
    return ApprovalsController(
        requests = requests.value,
        asking = asking,
        guard = guard,
        sendRequest = {
            val p = asking
            asking = null
            if (p != null) scope.launch {
                val body = JSONObject().put("domain", p.domain).put("service", p.service).put("data", JSONObject(p.data.toString()).put("entity_id", p.entityId))
                api?.ask("church_drive/approvals/request", body)
                changed++
            }
        },
        cancelAsk = { asking = null },
        answer = { id, approve -> scope.launch { api?.ask("church_drive/approvals/answer", JSONObject().put("id", id).put("approve", approve)); changed++ } },
        cancelRequest = { id -> scope.launch { api?.ask("church_drive/approvals/cancel", JSONObject().put("id", id)); changed++ } },
    )
}

/** One approval pop-up: an acrylic card, with the state's colour on the icon, title and buttons only. */
@Composable
private fun ApprovalDialog(tone: Tone, icon: String, title: String, text: String, pill: String? = null, onDismiss: () -> Unit, buttons: @Composable (ToneColors) -> Unit) {
    val t = toneColors(tone)
    AppDialog(onDismiss = onDismiss) { _ ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ToneIconName(icon, CdVectors.Info, t)
            Text(title, style = MaterialTheme.typography.titleLarge, color = t.accent, modifier = Modifier.weight(1f))
            pill?.let { AccentPill(it, t.accent) }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp, bottom = 16.dp))
        buttons(t)
    }
}

/**
 * The pop-ups: the question to a person whose change needs approval, the waiting and answered pop-ups for the person who asked, and, for an
 * administrator, the oldest request waiting. Every one has a button to close it. Closing a waiting request leaves it waiting.
 */
@Composable
fun ApprovalHost(ctl: ApprovalsController, isAdmin: Boolean) {
    val seen = remember { mutableStateOf(setOf<String>()) }
    fun key(r: ApprovalRequest) = if (r.status == ApprovalStatus.PENDING) "w${r.id}" else "${r.id}:${r.status}"
    ctl.asking?.let { p ->
        ApprovalDialog(Tone.Blue, "cd:shield-check", "Approval needed", ApprovalWords.ask(p.text), onDismiss = ctl.cancelAsk) { t ->
            TileRow(
                listOf(
                    TileItem("cd:close", "Cancel", false) { ctl.cancelAsk() },
                    TileItem("cd:send", "Request approval", true) { ctl.sendRequest() },
                ),
                t, t.onContainer, perRow = 2,
            )
        }
        return
    }
    if (isAdmin) {
        val next = ctl.requests.firstOrNull { it.status == ApprovalStatus.PENDING && "a${it.id}" !in seen.value } ?: return
        val count = ctl.requests.count { it.status == ApprovalStatus.PENDING }
        ApprovalDialog(
            Tone.Blue, "cd:person", "Approval request", ApprovalWords.admin(next.personName, next.text),
            pill = if (count > 1) "1 of $count" else null, onDismiss = { seen.value += "a${next.id}" },
        ) { t ->
            TileRow(
                listOf(
                    TileItem("cd:close", "Close", false) { seen.value += "a${next.id}" },
                    TileItem("cd:close-circle", "Deny", false) { ctl.answer(next.id, false) },
                    TileItem("cd:check", "Approve", true) { ctl.answer(next.id, true) },
                ),
                t, t.onContainer, perRow = 3,
            )
        }
        return
    }
    // The house only sends a person their own requests.
    val r = ctl.requests.firstOrNull { key(it) !in seen.value } ?: return
    val close = { seen.value += key(r) }
    when (r.status) {
        ApprovalStatus.PENDING -> ApprovalDialog(Tone.Amber, "cd:clock", "Waiting for approval", ApprovalWords.waiting(r.text), onDismiss = close) { t ->
            TileRow(listOf(TileItem("cd:close", "Cancel request", false) { ctl.cancelRequest(r.id) }, TileItem("cd:check", "Close", true) { close() }), t, t.onContainer, perRow = 2)
        }
        ApprovalStatus.APPROVED -> ApprovalDialog(Tone.Green, "cd:check-circle", "Approved", ApprovalWords.approved(r.text), onDismiss = close) { t ->
            TileRow(listOf(TileItem("cd:check", "OK", true) { close() }), t, t.onContainer, perRow = 1)
        }
        ApprovalStatus.DENIED -> ApprovalDialog(Tone.Coral, "cd:close-circle", "Denied", ApprovalWords.denied(r.text), onDismiss = close) { t ->
            TileRow(listOf(TileItem("cd:check", "OK", true) { close() }), t, t.onContainer, perRow = 1)
        }
        ApprovalStatus.EXPIRED -> ApprovalDialog(Tone.Grey, "cd:clock", "Request expired", ApprovalWords.expired(r.text), onDismiss = close) { t ->
            TileRow(listOf(TileItem("cd:check", "OK", true) { close() }), t, t.onContainer, perRow = 1)
        }
        ApprovalStatus.FAILED -> ApprovalDialog(Tone.Red, "cd:close-circle", "Not done", ApprovalWords.failed(r.text), onDismiss = close) { t ->
            TileRow(listOf(TileItem("cd:check", "OK", true) { close() }), t, t.onContainer, perRow = 1)
        }
    }
}
