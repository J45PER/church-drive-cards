package com.churchdrive.app

import com.churchdrive.app.ui.CarExtras
import com.churchdrive.app.ui.CarRow
import com.churchdrive.app.ui.carCommandWords
import com.churchdrive.app.ui.carItems
import com.churchdrive.app.ui.carReadyTime
import com.churchdrive.app.ui.carShortName
import com.churchdrive.app.ui.carTargetStep
import com.churchdrive.app.ui.carView
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CarViewTest {
    private fun car(extras: CarExtras) = CarRow("d", "Car", 62.0, "", null, "", false, false, "", "", emptyList(), extras = extras)

    @Test
    fun eachCarOffersOnlyWhatItHas() {
        val electric = car(CarExtras(target = "number.t", ready = "select.r"))
        assertEquals(listOf("range", "status", "target", "ready"), carItems(electric))
        assertEquals(setOf("range", "status"), carView(electric, null).collapsed)
        val kept = JSONObject().put("collapsed", JSONArray().put("target").put("fuel")).put("expanded", JSONArray())
        assertEquals(setOf("target"), carView(electric, kept).collapsed)
        assertEquals(emptySet<String>(), carView(electric, kept).expanded)
    }

    @Test
    fun aPressIsFollowedToTheCarsAnswer() {
        val t = 1_000_000L
        assertEquals("Sending…", carCommandWords("WakeUp: Complete", t - 60_000, t, t + 1_000))
        assertEquals("Done", carCommandWords("Lights: Complete", t + 14_000, t, t + 15_000))
        assertEquals(null, carCommandWords("Lights: Complete", t + 14_000, t, t + 30_000))
        assertEquals("Failed", carCommandWords("Horn: Failed", t + 5_000, t, t + 6_000))
        assertEquals("No answer", carCommandWords("", 0, t, t + 61_000))
    }

    @Test
    fun namesTargetsAndTimes() {
        assertEquals("VW ID.5", carShortName("Volkswagen ID.5 (Electric Vehicle)"))
        assertEquals(100, carTargetStep(98.0, 5))
        assertEquals("06:30", carReadyTime("06:20"))
        assertEquals("00:00", carReadyTime("23:50"))
    }
}
