package com.churchdrive.app

import com.churchdrive.app.ui.GuardAction
import com.churchdrive.app.ui.GuardReason
import com.churchdrive.app.ui.GuardStatus
import com.churchdrive.app.ui.QuickSetting
import com.churchdrive.app.ui.DEFAULT_QUICK
import com.churchdrive.app.ui.guardActionFor
import com.churchdrive.app.ui.guardNightLine
import com.churchdrive.app.ui.guardReasonBody
import com.churchdrive.app.ui.guardWords
import com.churchdrive.app.ui.parseGuardStatus
import com.churchdrive.app.ui.visibleQuick
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatingGuardDataTest {
    @Test
    fun theOffButtonShowsOnlyWhenTheHouseSaysSo() {
        // Until the house answers (or if the answer was lost) Off stays hidden.
        assertEquals(listOf("Heat", "Eco"), visibleQuick(DEFAULT_QUICK, null).map { it.name })
        assertEquals(3, visibleQuick(DEFAULT_QUICK, GuardStatus(true)).size)
        val ian = visibleQuick(DEFAULT_QUICK, GuardStatus(false))
        assertEquals(listOf("Heat", "Eco"), ian.map { it.name })
    }

    @Test
    fun anOlderHouseHasNoGuard() {
        assertNull(parseGuardStatus(null))
        assertNull(parseGuardStatus(JSONObject()))
        assertFalse(parseGuardStatus(JSONObject().put("can_turn_off", false))!!.canTurnOff)
        assertTrue(parseGuardStatus(JSONObject().put("can_turn_off", true))!!.canTurnOff)
    }

    @Test
    fun offAndEcoAreAskedAboutButHeatIsNot() {
        assertEquals(GuardAction.Off, guardActionFor(QuickSetting("Off", "off", null), false))
        assertEquals(GuardAction.Mode, guardActionFor(QuickSetting("Eco", null, "eco"), false))
        assertNull(guardActionFor(QuickSetting("Eco", null, "eco"), true))
        assertNull(guardActionFor(QuickSetting("Heat", "heat", null), false))
    }

    @Test
    fun theNightLineFollowsTheWindowAndTheMode() {
        assertEquals("At 00:00 tonight the heating goes on Eco by itself until 06:00. There's no need to turn it down.", guardNightLine("Eco", "00:00", "06:00", "21:40"))
        assertEquals("Eco is on now, until 06:00. The heating is already set back for the night.", guardNightLine("Eco", "00:00", "06:00", "02:10"))
        assertTrue(guardNightLine("Off", "00:00", "06:00", "02:10")!!.startsWith("The heating is off now"))
        assertNull(guardNightLine("Smart", "00:00", "06:00", "02:10"))
    }

    @Test
    fun theWordsFollowIdleOrHeatingAndWhatWasTried() {
        val idle = guardWords("Clive", true, GuardAction.Down)
        assertEquals("Clive is looking after this", idle.title)
        assertTrue(idle.why.startsWith("Heating is idle because the room is warm."))
        assertTrue(idle.why.contains("keep their heat for hours"))
        assertEquals("To turn it down now only switches off the smart features that help Clive learn how to manage the climate.", idle.cost)
        assertTrue(guardWords("Clive", false, GuardAction.Off).why.startsWith("Heating is on because"))
        assertTrue(guardWords("Clive", true, GuardAction.Off).cost.startsWith("To turn it off now"))
    }

    @Test
    fun onlyJustCheckingChangesNothing() {
        assertTrue(GuardReason.TooCold.applies)
        assertTrue(GuardReason.TooHot.applies)
        assertFalse(GuardReason.JustChecking.applies)
    }

    @Test
    fun theReasonMessageCarriesWhatTheHouseKeeps() {
        val b = guardReasonBody("downstairs", GuardReason.TooCold, GuardAction.Down, "heat", 18.0)
        assertEquals("downstairs", b.getString("zone"))
        assertEquals("too_cold", b.getString("reason"))
        assertEquals("down", b.getString("action"))
        assertEquals("heat", b.getString("mode"))
        assertEquals(18.0, b.getDouble("target"), 0.0)
        assertFalse(guardReasonBody("downstairs", GuardReason.JustChecking, GuardAction.Off, null, null).has("target"))
    }
}
