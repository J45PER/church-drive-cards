package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState

/** One reading a device has, as a percent: its battery, filter, signal, or how recently it was heard. [weight] is how much it counts towards the overall score. */
data class HealthReading(val key: String, val label: String, val percent: Int, val weight: Int)

/** A signal reading as a percent, or null when [e] is not one: a strength in dBm (-95 is nothing, -50 full), a percent, or a Zigbee link quality (0 to 255). */
fun signalPercent(e: EntityState): Int? {
    val v = e.state.toDoubleOrNull() ?: return null
    val id = e.entityId
    val deviceClass = e.str("device_class")
    return when {
        "linkquality" in id || "link_quality" in id -> Math.round(v / LiveRules.linkQualityMax * 100).toInt().coerceIn(0, 100)
        deviceClass == "signal_strength" || "rssi" in id || "signal_strength" in id ->
            (if (e.str("unit_of_measurement") == "dBm" || v < 0) Math.round((v - LiveRules.dbmNothing) / (LiveRules.dbmFull - LiveRules.dbmNothing) * 100).toInt() else Math.round(v).toInt()).coerceIn(0, 100)
        else -> null
    }
}

/** How recently a device was heard, as a percent: full for the first hours, easing to half and then to nothing (the hours are in the rules). */
fun heardPercent(heard: String?, now: Long = System.currentTimeMillis()): Int? {
    val at = parseMillis(heard) ?: return null
    val hours = (now - at) / 3_600_000.0
    val full = LiveRules.heardFullHours; val half = LiveRules.heardHalfHours; val zero = LiveRules.heardZeroHours
    return when {
        hours <= full -> 100
        hours <= half -> Math.round(100 - (hours - full) / (half - full) * 50).toInt()
        hours <= zero -> Math.round(50 - (hours - half) / (zero - half) * 50).toInt()
        else -> 0
    }
}

/** The readings a device has: battery, filter, signal, and how recently it was heard (not when it is not responding). */
fun DeviceHealthItem.readings(now: Long = System.currentTimeMillis()): List<HealthReading> {
    val w = LiveRules.scoreWeights
    return listOfNotNull(
        battery?.let { HealthReading("battery", "Battery", it, w.getValue("battery")) },
        filter?.let { HealthReading("filter", "Filter", it, w.getValue("filter")) },
        signal?.let { HealthReading("signal", "Signal", it, w.getValue("signal")) },
        if (offline) null else heardPercent(heard, now)?.let { HealthReading("heard", "Heard", it, w.getValue("heard")) },
    )
}

/**
 * The overall health score, 0 to 100: a weighted average of the readings, held down by the weakest (never more than the cap above the lowest, and never above the stale cap
 * when the house says it stopped responding). A device that is not responding scores 0; one with no readings scores by its level. The numbers are in the rules.
 */
fun DeviceHealthItem.score(now: Long = System.currentTimeMillis()): Int {
    if (offline) return 0
    val r = readings(now)
    if (r.isEmpty()) return when (level) { HealthLevel.Bad -> LiveRules.noReadingsBad; HealthLevel.Warn -> LiveRules.noReadingsWarn; HealthLevel.Ok -> LiveRules.noReadingsFine }
    var score = r.sumOf { it.percent * it.weight }.toDouble() / r.sumOf { it.weight }
    score = minOf(score, (r.minOf { it.percent } + LiveRules.scoreCapAboveLowest).toDouble())
    if (staleReason != null) score = minOf(score, LiveRules.scoreStaleCap.toDouble())
    return Math.round(score).toInt().coerceIn(0, 100)
}
