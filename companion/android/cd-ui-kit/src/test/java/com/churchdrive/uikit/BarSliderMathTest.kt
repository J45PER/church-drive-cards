package com.churchdrive.uikit

import org.junit.Assert.assertEquals
import org.junit.Test

class BarSliderMathTest {
    @Test fun aTouchBecomesALevelInsideTheBar() {
        assertEquals(0.5f, barLevelAt(150f, 300, null), 0f)
        assertEquals(0f, barLevelAt(-20f, 300, null), 0f)
        assertEquals(1f, barLevelAt(999f, 300, null), 0f)
        // A bar not yet measured (width 0) never divides by zero.
        assertEquals(1f, barLevelAt(10f, 0, null), 0f)
    }

    @Test fun theLevelMovesToItsNearestStep() {
        val fivePercent: (Float) -> Float = { f -> (Math.round(f * 20) / 20f) }
        assertEquals(0.35f, barLevelAt(104f, 300, fivePercent), 0.0001f)
        assertEquals(1f, barLevelAt(299f, 300, fivePercent), 0f)
    }

    @Test fun theAskedLevelStaysUntilTheDeviceReachesIt() {
        // A fade reports the levels on the way (and the old one first); only the asked level (give or take a hair) gives the bar back to the device.
        assertEquals(false, askedReached(0.6f, 0.45f))
        assertEquals(false, askedReached(0.6f, 0.5f))
        assertEquals(true, askedReached(0.6f, 0.6f))
        assertEquals(true, askedReached(0.6f, 0.59f))
    }
}
