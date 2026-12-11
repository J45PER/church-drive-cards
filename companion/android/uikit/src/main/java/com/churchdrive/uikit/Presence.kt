package com.churchdrive.uikit

/**
 * What a presence sensor says about a light it looks after: whether someone is there and, once the room has emptied, how long until the light goes off
 * ([offIn] seconds when the house answered, at [receivedAt], a millisecond clock reading the caller chooses: the same clock must be passed to [remaining]).
 * Reading the house's answer (JSON) is each app's job; this is only what it means.
 */
data class Presence(
    val present: Boolean,
    val offIn: Int?,
    val delay: Int,
    val receivedAt: Long = 0L,
    /** A motion detector (sees movement only) rather than a presence sensor: changes the wording. */
    val motion: Boolean = false,
    /** What the countdown ends in: "off", "restore" or "dim". */
    val then: String = "off",
    val lux: List<String> = emptyList(),
    val darkLux: Int = 30,
    val onlyDark: Boolean = false,
    /** The sensors looking after the light, so an app can follow them live. */
    val sensors: List<String> = emptyList(),
) {
    /** Seconds left until the light goes off at [now], or null when nobody has left. */
    fun remaining(now: Long): Int? = offIn?.let { (it - (now - receivedAt) / 1000).toInt().coerceAtLeast(0) }
}

/** The line for a light's card: "Someone's in", "Off in 12 s" or "Nobody in", and for a motion detector "Motion detected" and "No motion". */
fun presenceLine(p: Presence, remaining: Int?): String = when {
    p.present -> if (p.motion) "Motion detected" else "Someone's in"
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
 * [p] as the sensors say it is now: the house's answer only comes when asked, but a sensor's state is pushed at once, so while a sensor says someone is in
 * it reads "in", and when the last one clears (at [clearedAt], a reading of the same clock as [now]) the countdown runs from that moment.
 */
fun withLive(p: Presence?, sensorOn: Boolean?, clearedAt: Long?, now: Long): Presence? {
    if (p == null || sensorOn == null) return p
    if (sensorOn) return if (p.present) p else p.copy(present = true, offIn = null)
    val at = clearedAt ?: return p
    if (p.delay <= 0 || now - at > (p.delay + 2) * 1000L) return p
    return p.copy(present = false, offIn = p.delay, receivedAt = at)
}
