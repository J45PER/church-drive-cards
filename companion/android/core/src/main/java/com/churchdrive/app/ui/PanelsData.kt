package com.churchdrive.app.ui

import org.json.JSONObject

/** One wall panel as `church_drive/panel/list` sends it. */
data class PanelInfo(val id: String, val name: String, val paired: Boolean, val connected: Boolean, val state: String)

/** The rules behind the Panels page (kept apart from the screen so they can be tested). */
object PanelsData {
    /** The panels in a `church_drive/panel/list` result, or null if it isn't one (the command failed or the house is too old to have it). */
    fun parse(result: Any?): List<PanelInfo>? {
        val list = (result as? JSONObject)?.optJSONArray("panels") ?: return null
        return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.map {
            PanelInfo(it.optString("panel"), it.optString("name").ifBlank { it.optString("panel") }, it.optBoolean("paired"), it.optBoolean("connected"), it.optString("state", "idle"))
        }
    }

    /** A panel's id from the name typed ("Entrance panel" gives "entrance", "Front door" gives "front_door"), or null if nothing usable is left. */
    fun idFor(name: String): String? {
        val id = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').removeSuffix("_panel").trim('_')
        return if (Regex("^[a-z][a-z0-9_]{0,31}$").matches(id)) id else null
    }

    /** A name for a panel added from its QR code ("entrance" gives "Entrance panel"). */
    fun nameFor(id: String) = id.replace('_', ' ').replaceFirstChar { it.uppercase() } + " panel"

    fun isCode(text: String) = text.length == 6 && text.all { it in '0'..'9' }

    fun stateWord(state: String) = when (state) {
        "listening" -> "Listening"
        "processing" -> "Thinking"
        "responding" -> "Speaking"
        else -> "Waiting"
    }

    fun statusLine(p: PanelInfo): String = when {
        !p.paired -> "Not paired: type the 6 digits the panel shows"
        !p.connected -> "Paired, but the panel is not connected"
        else -> "Paired and connected · ${stateWord(p.state)}"
    }

    /** What to tell the person for the error code Home Assistant gave (its `lastErrorCode`). The last line names the code so a fault can be reported. */
    fun errorText(code: String?): String = when (code) {
        "wrong" -> "That is not the code on the panel."
        "expired" -> "That code ran out. The panel now shows a new one."
        "locked" -> "Too many wrong codes. Wait five minutes."
        "exists" -> "There is already a panel with that name."
        "bad_id" -> "Use letters and digits for the name."
        "unknown_panel" -> "That panel is no longer there."
        "unknown_command" -> "This house doesn't have wall panel support yet. Update Church Drive in Home Assistant (0.223.0 or later) and restart it."
        "unauthorized" -> "Only an administrator can manage panels. Sign in to Home Assistant as one."
        "not_ready" -> "The wall panels aren't running in Home Assistant. Restart it, and check its log for Church Drive errors."
        "no_line", "no_answer" -> "Can't reach the house right now. Check the connection and try again."
        null, "" -> "That didn't work. Try again."
        else -> "That didn't work. Home Assistant said: $code."
    }
}
