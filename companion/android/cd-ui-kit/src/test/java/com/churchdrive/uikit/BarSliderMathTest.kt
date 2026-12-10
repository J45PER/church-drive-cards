package com.churchdrive.uikit

import androidx.compose.ui.unit.dp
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

    @Test fun theHandleLeavesRoomAboveAndBelow() {
        assertEquals(36.dp, handleHeight(60.dp))
        assertEquals(48.dp, handleHeight(72.dp))
        assertEquals(16.dp, handleHeight(30.dp))
    }
}
