package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.DeviceHealthItem
import com.churchdrive.app.ui.heardPercent
import com.churchdrive.app.ui.readings
import com.churchdrive.app.ui.score
import com.churchdrive.app.ui.signalPercent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.json.JSONObject
import java.io.File

/** The overall health score and the readings behind it: the same numbers as the website (design/clive/rules.json, device_health.score). */
class HealthScoreTest {
    private val now = java.time.Instant.parse("2026-12-14T12:00:00Z").toEpochMilli()
    private val oneHourAgo = "2026-12-14T11:00:00Z"

    private fun device(battery: Int? = null, filter: Int? = null, signal: Int? = null, offline: Boolean = false, stale: String? = null, heard: String? = oneHourAgo) =
        DeviceHealthItem("d", "Device", null, emptyList(), battery, false, filter, offline, stale, heard, signal = signal)

    @Test
    fun theScoreIsAWeightedAverageHeldDownByTheWeakestReading() {
        assertEquals(92, device(battery = 90).score(now))                                  // (90*4 + 100*1) / 5
        assertEquals(Math.round((90 * 4 + 60 * 3 + 80 * 2 + 100) / 10.0).toInt(), device(battery = 90, signal = 80, filter = 60).score(now))
        assertEquals(28, device(battery = 8, signal = 100, filter = 100).score(now))       // the average is 61, but never more than 20 above the weakest (8)
        assertEquals(0, device(battery = 90, offline = true).score(now))
        assertEquals(50, device(battery = 90, stale = "No reading for a day").score(now))
        assertEquals(100, device(heard = null).score(now))
    }

    @Test
    fun aDeviceHasTheReadingsItReports() {
        assertEquals(listOf("battery", "signal", "heard"), device(battery = 50, signal = 70).readings(now).map { it.key })
        assertEquals(listOf("battery"), device(battery = 50, offline = true).readings(now).map { it.key })
    }

    @Test
    fun howRecentlyItWasHeardEasesFromFullToNothing() {
        assertEquals(100, heardPercent("2026-12-14T09:00:00Z", now))
        assertEquals(50, heardPercent("2026-12-11T12:00:00Z", now))   // three days
        assertEquals(0, heardPercent("2026-11-01T12:00:00Z", now))
        assertNull(heardPercent(null, now))
    }

    @Test
    fun signalReadingsBecomePercentages() {
        fun e(id: String, state: String, vararg a: Pair<String, String>) = EntityState(id, state, JSONObject(a.toMap()))
        assertEquals(100, signalPercent(e("sensor.x_linkquality", "255")))
        assertEquals(20, signalPercent(e("sensor.x_linkquality", "51")))
        assertEquals(100, signalPercent(e("sensor.x_signal", "-50", "device_class" to "signal_strength", "unit_of_measurement" to "dBm")))
        assertEquals(0, signalPercent(e("sensor.x_signal", "-95", "device_class" to "signal_strength", "unit_of_measurement" to "dBm")))
        assertNull(signalPercent(e("sensor.temperature", "21")))
    }

    @Test
    fun theBuiltInNumbersAreTheOnesInTheRulesFile() {
        val rules = JSONObject(File("../../../design/clive/rules.json").readText()).getJSONObject("device_health").getJSONObject("score")
        val w = rules.getJSONObject("weights")
        assertEquals(listOf("battery", "filter", "signal", "heard").map { w.getInt(it) }, listOf("battery", "filter", "signal", "heard").map { com.churchdrive.app.ui.LiveRules.scoreWeights.getValue(it) })
        assertEquals(rules.getInt("cap_above_lowest"), com.churchdrive.app.ui.LiveRules.scoreCapAboveLowest)
        assertEquals(rules.getInt("stale_cap"), com.churchdrive.app.ui.LiveRules.scoreStaleCap)
    }
}
