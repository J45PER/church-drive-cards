package com.churchdrive.uikit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PresenceTest {
    private val still = Presence(present = false, offIn = null, delay = 30)

    @Test fun wording() {
        assertEquals("Nobody in", presenceLine(still, null))
        assertEquals("No motion", presenceLine(still.copy(motion = true), null))
        assertEquals("Someone's in", presenceLine(still.copy(present = true), null))
        assertEquals("Motion detected", presenceLine(still.copy(present = true, motion = true), null))
        assertEquals("Off in 12 s", presenceLine(still, 12))
        assertEquals("Dimming in 5 s", presenceLine(still.copy(then = "dim"), 5))
        assertEquals("Returning in 5 s", presenceLine(still.copy(then = "restore"), 5))
    }

    @Test fun countdownBarDrains() {
        val p = still.copy(offIn = 30)
        assertEquals(1f, presenceFraction(p.copy(present = true), null), 0f)
        assertEquals(0.5f, presenceFraction(p, 15), 0f)
        assertEquals(0f, presenceFraction(p, null), 0f)
        assertEquals(20, p.remaining(10_000L))
        assertEquals(0, p.remaining(99_000L))
    }

    @Test fun liveSensorOverridesTheLastAnswer() {
        assertEquals(true, withLive(still, true, null, 5_000L)!!.present)
        val gone = withLive(still.copy(present = true), false, 4_000L, 10_000L)!!
        assertEquals(false, gone.present); assertEquals(30, gone.offIn); assertEquals(4_000L, gone.receivedAt)
        assertEquals(still, withLive(still, false, 0L, 999_000L))
        assertNull(withLive(null, true, null, 0L))
    }
}
