package com.churchdrive.app.ui

import org.json.JSONObject

// What a car card shows (pure, so it's unit-tested). The ids match the dashboard's car-view.js and the integration's car_view_logic.py.

val CAR_ITEMS: Map<String, String> = linkedMapOf(
    "range" to "Battery and range", "status" to "Status", "fuel" to "Fuel and range", "precon" to "Preconditioning", "remote" to "Lock, lights and horn",
    "unlock" to "Slide to unlock", "doors" to "Doors and boot", "trip" to "Last trip", "v12" to "12 V battery", "target" to "Charge target", "ready" to "Ready-by time",
)

private val CAR_FOLDED = setOf("range", "status", "fuel", "precon")

/** The items this car can show, by what it has. */
fun carItems(car: CarRow): List<String> {
    val x = car.extras
    return CAR_ITEMS.keys.filter {
        when (it) {
            "fuel" -> car.hasFuel
            "precon" -> x.preconStart.isNotEmpty() || x.preconStop.isNotEmpty()
            "remote" -> x.lock.isNotEmpty() || x.lights.isNotEmpty() || x.horn.isNotEmpty()
            "unlock" -> x.unlock.isNotEmpty()
            "doors" -> x.doors.isNotEmpty() || x.boot.isNotEmpty()
            "trip" -> x.trip.isNotEmpty()
            "v12" -> x.v12.isNotEmpty()
            "target" -> x.target.isNotEmpty()
            "ready" -> x.ready.isNotEmpty()
            else -> true
        }
    }
}

data class CarViewChoice(val collapsed: Set<String>, val expanded: Set<String>)

/** The person's kept choice ({collapsed, expanded}), else the usual. */
fun carView(car: CarRow, kept: JSONObject?): CarViewChoice {
    val all = carItems(car)
    fun pick(key: String, usual: (String) -> Boolean): Set<String> {
        val list = kept?.optJSONArray(key) ?: return all.filter(usual).toSet()
        val chosen = (0 until list.length()).map { list.optString(it) }.toSet()
        return all.filter { it in chosen }.toSet()
    }
    return CarViewChoice(pick("collapsed") { it in CAR_FOLDED }, pick("expanded") { true })
}

/** How long the car has to answer a button before it reads "No answer", and how long the answer stays. */
const val CAR_ANSWER_MS = 60_000L
const val CAR_SHOWN_MS = 5_000L

/** A button press and when it was made. */
data class CarPress(val act: String, val at: Long)

/**
 * Where a press has got to, from the car's command status ("Lights: Accepted", then "…: Complete"): "Sending…", "Done", "Failed",
 * "No answer", or null once there is nothing left to show.
 */
fun carCommandWords(status: String, changed: Long, pressed: Long, now: Long): String? {
    val answered = changed >= pressed - 2_000 && !status.startsWith("WakeUp:", ignoreCase = true)
    val word = if (answered) status.substringAfterLast(':').trim() else ""
    val done = Regex("^(complete|success)", RegexOption.IGNORE_CASE).containsMatchIn(word)
    val failed = Regex("fail|error|timeout|refused|rejected|denied", RegexOption.IGNORE_CASE).containsMatchIn(word)
    if (done || failed) return if (now - changed >= CAR_SHOWN_MS) null else if (done) "Done" else "Failed"
    if (now - pressed < CAR_ANSWER_MS) return "Sending…"
    return if (now - pressed < CAR_ANSWER_MS + CAR_SHOWN_MS) "No answer" else null
}

/** "Volkswagen ID.5 (Electric Vehicle)" is "VW ID.5". */
fun carShortName(name: String): String =
    name.replace(Regex("\\s*\\([^)]*\\)"), "").replace(Regex("^Volkswagen ", RegexOption.IGNORE_CASE), "VW ").trim().ifEmpty { "Car" }

/** The charge target one step up or down, kept between 5 and 100. */
fun carTargetStep(now: Double, by: Int): Int = (Math.round(now).toInt() + by).coerceIn(5, 100)

/** A picked "HH:mm" as the nearest half hour, which is what Octopus takes. */
fun carReadyTime(picked: String): String {
    val parts = picked.split(":").mapNotNull { it.toIntOrNull() }
    if (parts.size < 2) return picked
    val halves = ((parts[0] * 60 + parts[1] + 15) / 30) % 48
    return "%02d:%02d".format(java.util.Locale.UK, halves / 2, halves % 2 * 30)
}
