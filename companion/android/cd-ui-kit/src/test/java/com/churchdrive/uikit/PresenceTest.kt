package com.churchdrive.uikit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PresenceTest {
    // The shape of the house's answer as plain Kotlin (what a host's JSON converts to).
    private val answer: Map<String, Any?> = mapOf(
        "lights" to mapOf(
            "light.a" to mapOf("present" to true, "off_in" to null, "delay" to 20, "sensor" to "Cloakroom"),
            "light.b" to mapOf("present" to false, "off_in" to 12, "delay" to 20, "sensor" to "Hall"),
        ),
    )

    @Test fun theHousesAnswerIsRead() {
        val m = parsePresence(answer, 1000L)!!
        assertEquals(true, m["light.a"]!!.present)
        assertNull(m["light.a"]!!.offIn)
        assertEquals(12, m["light.b"]!!.offIn)
        assertEquals("Hall", m["light.b"]!!.sensor)
        assertEquals(1000L, m["light.b"]!!.receivedAt)
        assertNull(parsePresence(null, 0L))
        assertNull(parsePresence(mapOf("x" to 1), 0L))
    }

    @Test fun everyFieldOfTheContractIsRead() {
        val m = parsePresence(
            mapOf("lights" to mapOf("light.entrance" to mapOf(
                "present" to false, "off_in" to 12, "delay" to 30, "motion" to true, "then" to "dim", "lux" to listOf("sensor.l", "", "sensor.m"),
                "dark_lux" to 20, "only_dark" to true, "sensors" to listOf("binary_sensor.m"),
            ))), 5L,
        )!!.getValue("light.entrance")
        assertEquals(12, m.offIn); assertEquals(30, m.delay); assertEquals(true, m.motion); assertEquals("dim", m.then)
        assertEquals(listOf("sensor.l", "sensor.m"), m.lux); assertEquals(20, m.darkLux); assertEquals(true, m.onlyDark)
        assertEquals(listOf("binary_sensor.m"), m.sensors)
    }

    @Test fun missingFieldsTakeTheirDefaultsAndNumbersMayBeAnyNumberType() {
        val p = parsePresence(mapOf("lights" to mapOf("light.a" to mapOf("present" to false, "off_in" to 7L, "delay" to 4.0, "then" to " "))), 0L)!!.getValue("light.a")
        assertEquals(7, p.offIn); assertEquals(4, p.delay); assertEquals("off", p.then); assertEquals(30, p.darkLux)
        assertEquals(false, p.motion); assertEquals(emptyList<String>(), p.sensors)
        // A light that is not an object is skipped, not fatal.
        assertEquals(setOf("light.ok"), parsePresence(mapOf("lights" to mapOf("light.bad" to 3, "light.ok" to emptyMap<String, Any?>())), 0L)!!.keys)
    }

    @Test fun theCountdownRunsDownFromWhenTheHouseAnswered() {
        val p = parsePresence(answer, 1000L)!!["light.b"]!!
        assertEquals(12, p.remaining(1000L))
        assertEquals(7, p.remaining(6000L))
        assertEquals(0, p.remaining(60_000L))
        assertNull(parsePresence(answer, 0L)!!["light.a"]!!.remaining(5000L))
    }

    @Test fun theLineAndBarFollowThePresence() {
        val here = Presence(true, null, 20, "S")
        assertEquals("Someone's in", presenceLine(here, null))
        assertEquals(1f, presenceFraction(here, null), 0f)
        val going = Presence(false, 10, 20, "S")
        assertEquals("Off in 5 s", presenceLine(going, 5))
        assertEquals(0.25f, presenceFraction(going, 5), 0.001f)
        val empty = Presence(false, null, 20, "S")
        assertEquals("Nobody in", presenceLine(empty, null))
        assertEquals(0f, presenceFraction(empty, null), 0f)
        // No delay known: the bar cannot drain, so it reads empty rather than dividing by zero.
        assertEquals(0f, presenceFraction(Presence(false, 4, 0), 4), 0f)
    }

    @Test fun aMotionDetectorSaysMotionNotSomeone() {
        val motion = Presence(true, null, 10, "Landings", 0L, true)
        assertEquals("Motion detected", presenceLine(motion, null))
        assertEquals("No motion", presenceLine(motion.copy(present = false), null))
        assertEquals("Off in 3 s", presenceLine(motion.copy(present = false, offIn = 3), 3))
        assertEquals("Returning in 7 s", presenceLine(Presence(false, 7, 30, "Front", 0L, true, "restore"), 7))
        assertEquals("Dimming in 7 s", presenceLine(Presence(false, 7, 30, "Front", 0L, true, "dim"), 7))
        assertEquals("Off in 7 s", presenceLine(Presence(false, 7, 30, "Front", 0L, true), 7))
    }

    @Test fun theCountdownStartsWhenTheSensorClearsNotWhenTheAnswerComes() {
        val stale = Presence(true, null, 5, "S", receivedAt = 1000L, sensors = listOf("binary_sensor.s"))
        // The sensor cleared at 10 000 and the answer still says someone is in: the countdown runs from the clearing.
        val live = withLive(stale, sensorOn = false, clearedAt = 10_000L, now = 10_000L)!!
        assertEquals(false, live.present)
        assertEquals(5, live.remaining(10_000L))
        assertEquals(3, live.remaining(12_000L))
        // Someone is in again: it reads in, whatever the answer says.
        val going = Presence(false, 3, 5, "S", receivedAt = 1000L)
        assertEquals(true, withLive(going, sensorOn = true, clearedAt = null, now = 2000L)!!.present)
        // Long after the countdown, the house's answer is used again; no sensors known: the answer is used as it is.
        assertEquals(going, withLive(going, sensorOn = false, clearedAt = 10_000L, now = 30_000L))
        assertEquals(going, withLive(going, sensorOn = null, clearedAt = null, now = 0L))
        assertNull(withLive(null, true, null, 0L))
        // The sensor says clear but never saw it clear (the app started with it clear): the answer stands.
        assertEquals(stale, withLive(stale, sensorOn = false, clearedAt = null, now = 0L))
    }
}
