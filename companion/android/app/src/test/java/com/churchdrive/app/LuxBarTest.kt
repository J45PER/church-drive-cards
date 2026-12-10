package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.LuxScale
import com.churchdrive.app.ui.luxReading
import com.churchdrive.app.ui.parseLuxHistory
import com.churchdrive.app.ui.toPlainMap
import com.churchdrive.uikit.parsePresence
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LuxBarTest {
    @Test fun theDarkEndOfTheBarIsStretched() {
        assertEquals(0.245f, LuxScale.position(30f), 0.01f)
        assertEquals(1f, LuxScale.position(900f), 0f)
        assertEquals(0f, LuxScale.position(-5f), 0f)
    }

    @Test fun aPositionGivesItsLevelInFives() {
        assertEquals(30, LuxScale.level(LuxScale.position(30f)))
        assertEquals(180, LuxScale.level(LuxScale.position(180f)))
        assertEquals(5, LuxScale.level(0f))
        assertEquals(500, LuxScale.level(1f))
    }

    @Test fun darkMeansBelowTheLevel() {
        assertTrue(LuxScale.isDark(12f, 30))
        assertFalse(LuxScale.isDark(30f, 30))
        assertEquals(LuxScale.Dark, LuxScale.colour(12f, 30))
        assertEquals(LuxScale.Daylight, LuxScale.colour(180f, 30))
        assertEquals(LuxScale.Daylight, LuxScale.colour(null, 30))
    }

    @Test fun theRoomsReadingIsTheBrightestSensor() {
        val states = mapOf("sensor.a" to EntityState("sensor.a", "120", JSONObject()), "sensor.b" to EntityState("sensor.b", "unavailable", JSONObject()), "sensor.c" to EntityState("sensor.c", "300", JSONObject()))
        assertEquals(300f, luxReading(states, listOf("sensor.a", "sensor.b", "sensor.c"))!!, 0f)
        assertNull(luxReading(states, listOf("sensor.b", "sensor.missing")))
    }

    @Test fun theHistoryIsReadFromTheHouse() {
        val h = parseLuxHistory(JSONObject("""{"levels":[null,4.0,120.5],"on":[[0.75,0.875],[0.9,1.0]]}"""))!!
        assertEquals(listOf(null, 4f, 120.5f), h.levels)
        assertEquals(listOf(0.75f to 0.875f, 0.9f to 1.0f), h.on)
        assertNull(parseLuxHistory(JSONObject("{}")))
        assertNull(parseLuxHistory(null))
    }

    @Test fun aLightsPresenceCarriesItsSensorsAndDarkLevel() {
        val p = parsePresence(JSONObject("""{"lights":{"light.landing":{"present":false,"off_in":null,"delay":60,"sensor":"Landings","lux":["sensor.l","sensor.u"],"dark_lux":45,"only_dark":true}}}""").toPlainMap(), 0L)!!["light.landing"]!!
        assertEquals(listOf("sensor.l", "sensor.u"), p.lux)
        assertEquals(45, p.darkLux)
        assertTrue(p.onlyDark)
        val old = parsePresence(JSONObject("""{"lights":{"light.x":{"present":true,"delay":0,"sensor":"X"}}}""").toPlainMap(), 0L)!!["light.x"]!!
        assertEquals(emptyList<String>(), old.lux)
        assertEquals(30, old.darkLux)
    }
}
