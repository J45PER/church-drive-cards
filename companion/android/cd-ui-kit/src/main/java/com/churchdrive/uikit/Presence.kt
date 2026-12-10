package com.churchdrive.uikit

/*
 * The presence logic of the `church_drive/presence` websocket command, shared by the Church Drive app and the Entrance panel. Pure Kotlin: no Android,
 * no JSON library, no Home Assistant types. Times are plain milliseconds from a clock the host chooses (the phone app uses SystemClock.elapsedRealtime,
 * the panel System.currentTimeMillis); the same clock must be used for `receivedAt` and for every `now` handed to [Presence.remaining] and [withLive].
 */

/**
 * What a presence sensor says about a light it looks after: whether someone is there and, once the room has emptied, how long until the light goes off
 * ([offIn] seconds when the house answered, at [receivedAt]).
 */
data class Presence(
    val present: Boolean, val offIn: Int?, val delay: Int, val sensor: String = "", val receivedAt: Long = 0L, val motion: Boolean = false, val then: String = "off",
    val lux: List<String> = emptyList(), val darkLux: Int = 30, val onlyDark: Boolean = false,
    /** The sensors looking after the light: a host follows them live, so a countdown starts the moment the last one clears (see [withLive]). */
    val sensors: List<String> = emptyList(),
) {
    /** Seconds left until the light goes off at [now], or null when nobody has left. */
    fun remaining(now: Long): Int? = offIn?.let { (it - (now - receivedAt) / 1000).toInt().coerceAtLeast(0) }
}

/**
 * The house's answer to `church_drive/presence`, light by light, or null if it didn't answer. [result] is the answer's JSON object as plain Kotlin
 * (objects as [Map], arrays as [List], JSON null as null): each host converts its own JSON type, so the kit needs no JSON library.
 */
fun parsePresence(result: Map<*, *>?, receivedAt: Long): Map<String, Presence>? {
    val lights = result?.get("lights") as? Map<*, *> ?: return null
    val parsed = LinkedHashMap<String, Presence>()
    for ((key, value) in lights) {
        val id = key as? String ?: continue
        val o = value as? Map<*, *> ?: continue
        parsed[id] = Presence(
            present = o["present"].asBool(),
            offIn = o["off_in"].asIntOrNull(),
            delay = o["delay"].asIntOrNull() ?: 0,
            sensor = (o["sensor"] as? String).orEmpty(),
            receivedAt = receivedAt,
            motion = o["motion"].asBool(),
            then = (o["then"] as? String)?.takeIf { it.isNotBlank() } ?: "off",
            lux = o["lux"].asStrings(),
            darkLux = o["dark_lux"].asIntOrNull() ?: 30,
            onlyDark = o["only_dark"].asBool(),
            sensors = o["sensors"].asStrings(),
        )
    }
    return parsed
}

private fun Any?.asBool(): Boolean = when (this) { is Boolean -> this; is String -> equals("true", ignoreCase = true); else -> false }
private fun Any?.asIntOrNull(): Int? = when (this) { is Number -> toInt(); is String -> toIntOrNull(); else -> null }
private fun Any?.asStrings(): List<String> = (this as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }.orEmpty()

/** The line for a light's card: "Someone's in", "Off in 12 s" or "Nobody in", and for a motion detector (which only sees movement) "Motion detected" and "No motion". */
fun presenceLine(p: Presence, remaining: Int?): String = when {
    p.present -> if (p.motion) "Motion detected" else "Someone's in"
    // What the countdown ends in: the light goes off, goes back to how it was, or dims.
    remaining != null -> when (p.then) { "restore" -> "Returning in $remaining s"; "dim" -> "Dimming in $remaining s"; else -> "Off in $remaining s" }
    else -> if (p.motion) "No motion" else "Nobody in"
}

/** How full the countdown bar is: full while someone is in, draining over the delay once they have gone, empty otherwise. */
fun presenceFraction(p: Presence, remaining: Int?): Float = when {
    p.present -> 1f
    remaining != null && p.delay > 0 -> (remaining.toFloat() / p.delay).coerceIn(0f, 1f)
    else -> 0f
}

/**
 * [p] as the sensors say it is now: the house's answer only comes when the host asks, but a sensor's state is pushed at once, so while the sensors say someone
 * is in it reads "in", and when the last one clears (at [clearedAt]) the countdown runs from that moment, whatever the answer says. [sensorOn] is whether any of
 * [Presence.sensors] is on (null when none is known: the answer is used as it is).
 */
fun withLive(p: Presence?, sensorOn: Boolean?, clearedAt: Long?, now: Long): Presence? {
    if (p == null || sensorOn == null) return p
    if (sensorOn) return if (p.present) p else p.copy(present = true, offIn = null)
    val at = clearedAt ?: return p
    if (p.delay <= 0 || now - at > (p.delay + 2) * 1000L) return p
    return p.copy(present = false, offIn = p.delay, receivedAt = at)
}
