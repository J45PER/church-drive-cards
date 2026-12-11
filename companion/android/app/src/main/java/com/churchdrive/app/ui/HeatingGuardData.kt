package com.churchdrive.app.ui

import org.json.JSONObject

// Heating guard (phone app): when somebody turns a thermostat down or off while the assistant is looking after it, a pop-up asks first and explains
// (idle is not off, the walls keep their heat, what a hand change costs, when the house goes on Eco by itself); Change it anyway then asks why (Too cold,
// Too hot, Just checking) so what he learns can tell a slip from a wish. People an administrator has switched off in Manager don't see the Off button.
// The house keeps all that (`church_drive/heating_guard`, heating_guard.py); this is the wording and the rules, with the dialogs in HeatingGuardDialog.kt.
// The dashboard's card does the same (src/heating-guard.js, which has the same wording).

/** What somebody tried to do to a thermostat. */
enum class GuardAction(val key: String) { Down("down"), Off("off"), Mode("mode") }

/** Why somebody changed it by hand: the key the house keeps, what the tile says and its icon. */
enum class GuardReason(val key: String, val label: String, val icon: String) {
    TooCold("too_cold", "Too cold", "mdi:snowflake"),
    TooHot("too_hot", "Too hot", "mdi:weather-sunny"),
    JustChecking("just_checking", "Just checking", "cd:eye"),
    ;

    /** Just checking changes nothing. */
    val applies: Boolean get() = this != JustChecking
}

/** What the house says about this person: whether they see Off. Null (no guard at all) when the house is older and has none. */
class GuardStatus(val canTurnOff: Boolean)

fun parseGuardStatus(result: Any?): GuardStatus? {
    val o = result as? JSONObject ?: return null
    return if (o.has("can_turn_off")) GuardStatus(o.optBoolean("can_turn_off", true)) else null
}

/**
 * The shortcut buttons this person gets: Off only once the house has said they may have it. Until it answers (or if the answer was lost, as after the
 * house restarts) Off stays hidden, so a person an administrator has hidden it from never sees it by accident.
 */
fun visibleQuick(quick: List<QuickSetting>, guard: GuardStatus?): List<QuickSetting> =
    if (guard?.canTurnOff == true) quick else quick.filter { it.hvacMode != "off" }

/**
 * Whether a change is asked about first: only for a thermostat he is looking after right now, that is on, and that nobody has changed by hand
 * within the pause (he has stepped back then, so there is nothing left to disturb).
 */
fun guardApplies(zone: ZoneControl?, climateState: String?, nowMs: Long): Boolean =
    zone != null && zone.controlled && climateState != null && climateState != "off" && climateState != "unavailable" && zone.pausedUntilMs(nowMs) == null

/** Which kind of change a shortcut button is: Off, a lower preset (Eco), or null when it can only warm things up. */
fun guardActionFor(q: QuickSetting, alreadyEco: Boolean): GuardAction? = when {
    q.hvacMode == "off" -> GuardAction.Off
    q.presetMode == "eco" && !alreadyEco -> GuardAction.Mode
    else -> null
}

/** The line about the night, or null when the house leaves the heating to the assistant all night (Smart). */
fun guardNightLine(mode: String, start: String?, end: String?, nowHm: String): String? {
    val s = hmOf(start) ?: "00:00"
    val e = hmOf(end) ?: "06:00"
    val inside = inOvernightWindow(s, e, nowHm)
    return when (mode) {
        "Eco" -> if (inside) "Eco is already on until $e." else "Eco starts at $s tonight. No need to turn it down."
        "Off" -> if (inside) "Heating is already off until $e." else "Off starts at $s tonight. No need to turn it off."
        else -> null
    }
}

/** What the pop-up says about this thermostat and about the change: the question's title, why it is as it is, and what the change would cost. */
class GuardWords(val title: String, val why: String, val cost: String)

fun guardWords(name: String, idle: Boolean, action: GuardAction): GuardWords {
    val why = if (idle) {
        "Idle: the room is warm and keeps its heat for hours."
    } else {
        "On: the room is below its comfortable range. $name stops when it's warm."
    }
    return GuardWords(
        "$name is looking after this", why,
        "This only switches off ${name}'s smart features.",
    )
}

/** The pop-up that asks why, under its title. */
const val GUARD_WHY_TITLE = "What's wrong?"

fun guardWhyLead(name: String): String = "$name uses your answer to learn. Pick one so he knows what to do next."

fun guardWhyNote(name: String): String =
    "Too cold or too hot: $name pauses for 2 hours. Just checking: nothing changes."

/** The body of the `church_drive/heating_guard/reason` message. */
fun guardReasonBody(zone: String, reason: GuardReason, action: GuardAction, mode: String?, target: Double?): JSONObject =
    JSONObject().put("zone", zone).put("reason", reason.key).put("action", action.key).also {
        if (!mode.isNullOrBlank()) it.put("mode", mode)
        if (target != null) it.put("target", target)
    }
