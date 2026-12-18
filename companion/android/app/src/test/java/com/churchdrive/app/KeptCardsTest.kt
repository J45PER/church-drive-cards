package com.churchdrive.app

import com.churchdrive.app.ui.ClimateHistory
import com.churchdrive.app.ui.Reading
import com.churchdrive.app.ui.climateHistoryFromJson
import com.churchdrive.app.ui.climateHistoryToJson
import com.churchdrive.app.ui.guardStatusFromJson
import com.churchdrive.app.ui.guardStatusToJson
import com.churchdrive.app.ui.GuardStatus
import com.churchdrive.app.ui.QuickSetting
import com.churchdrive.app.ui.visibleQuick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeptCardsTest {
    private val graph = ClimateHistory(
        temps = listOf(Reading(1_000, 18.5), Reading(2_000, 19.0)),
        hums = listOf(Reading(1_000, 60.0), Reading(2_000, 61.0)),
        targets = listOf(Reading(1_500, 20.0)),
    )

    @Test fun aKeptGraphComesBackAsItWas() {
        val back = climateHistoryFromJson(climateHistoryToJson(graph, savedAt = 10_000), now = 20_000)
        assertEquals(graph, back)
    }

    @Test fun aGraphKeptTooLongAgoIsNotShown() {
        assertNull(climateHistoryFromJson(climateHistoryToJson(graph, savedAt = 0), now = 13 * 3_600_000L))
        assertNotNull(climateHistoryFromJson(climateHistoryToJson(graph, savedAt = 0), now = 11 * 3_600_000L))
    }

    @Test fun anUnreadableOrEmptyCopyIsIgnored() {
        assertNull(climateHistoryFromJson(null, now = 1))
        assertNull(climateHistoryFromJson("not json", now = 1))
        assertNull(climateHistoryFromJson(climateHistoryToJson(ClimateHistory(emptyList(), emptyList(), emptyList()), 1), now = 2))
    }

    @Test fun theGuardsLastAnswerKeepsOffThereBeforeTheHouseAnswers() {
        val quick = listOf(QuickSetting("Off", "off", null), QuickSetting("Heat", "heat", null))
        val kept = guardStatusFromJson(guardStatusToJson(GuardStatus(true)))
        assertEquals(listOf("Off", "Heat"), visibleQuick(quick, kept).map { it.name })
        // A person it was hidden from still has it hidden, and nothing kept at all still hides it.
        assertEquals(listOf("Heat"), visibleQuick(quick, guardStatusFromJson(guardStatusToJson(GuardStatus(false)))).map { it.name })
        assertNull(guardStatusFromJson(null))
        assertTrue(visibleQuick(quick, null).none { it.hvacMode == "off" })
    }
}
