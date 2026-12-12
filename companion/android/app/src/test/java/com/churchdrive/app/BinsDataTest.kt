package com.churchdrive.app

import com.churchdrive.app.ui.BinDay
import com.churchdrive.app.ui.addBinDay
import com.churchdrive.app.ui.changeBinDay
import com.churchdrive.app.ui.binLabels
import com.churchdrive.app.ui.binDayLabel
import com.churchdrive.app.ui.binDaysFrom
import com.churchdrive.app.ui.hourLabel
import com.churchdrive.app.ui.parseBinSchedule
import com.churchdrive.app.ui.toggleBin
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BinsDataTest {
    private val today = LocalDate.of(2026, 12, 11)

    @Test
    fun readsTheScheduleAndDropsWhatItDoesNotKnow() {
        val s = parseBinSchedule(
            JSONObject("""{"hour":20,"uprn":"1000312345","today":"2026-12-11","collections":[
              {"date":"2026-12-24","bins":["recycling","general","mystery"]},{"date":"2026-12-17","bins":["food"]},{"date":"2026-12-18","bins":["nothing"]}]}"""),
        )!!
        assertEquals(20, s.hour)
        assertEquals("1000312345", s.uprn)
        assertEquals(listOf(BinDay("2026-12-17", listOf("food")), BinDay("2026-12-24", listOf("general", "recycling"))), s.days)
        assertNull(parseBinSchedule(null))
        assertNotNull(parseBinSchedule(JSONObject("{}")))
    }

    @Test
    fun saysTodayAndTomorrowThenTheDate() {
        assertEquals("Today", binDayLabel("2026-12-11", today))
        assertEquals("Tomorrow", binDayLabel("2026-12-12", today))
        assertEquals("Thu 17 Dec", binDayLabel("2026-12-17", today))
    }

    @Test
    fun pastDaysAreLeftOut() {
        val days = listOf(BinDay("2026-12-10", listOf("general")), BinDay("2026-12-11", listOf("general")), BinDay("2026-12-18", listOf("garden")))
        assertEquals(listOf("2026-12-11", "2026-12-18"), binDaysFrom(days, today).map { it.date })
    }

    @Test
    fun aBinIsPutOutOrTakenBackAndADayWithNoneIsGone() {
        val days = listOf(BinDay("2026-12-17", listOf("general")))
        assertEquals(listOf("general", "food"), toggleBin(days, "2026-12-17", "food").single().bins)
        assertEquals(emptyList<BinDay>(), toggleBin(days, "2026-12-17", "general"))
    }

    @Test
    fun aDayIsAddedInOrderAndJoinedWithOneAlreadyThere() {
        val days = listOf(BinDay("2026-12-24", listOf("garden")))
        val added = addBinDay(days, "2026-12-17", listOf("recycling", "general"))
        assertEquals(listOf("2026-12-17", "2026-12-24"), added.map { it.date })
        assertEquals(listOf("general", "recycling"), added.first().bins)
        assertEquals(listOf("general", "garden"), addBinDay(days, "2026-12-24", listOf("general")).single().bins)
    }

    @Test
    fun theColoursReadAsPeopleSayThem() {
        assertEquals("General Waste (Black)", binLabels(listOf("general")))
        assertEquals("General Waste (Black) and Recycling Bin (Burgundy)", binLabels(listOf("recycling", "general")))
        assertEquals("General Waste (Black), Recycling Bin (Burgundy) and Garden Waste (Green)", binLabels(listOf("general", "recycling", "garden")))
        assertEquals("", binLabels(emptyList()))
    }

    @Test
    fun theReminderHourReadsAsATime() {
        assertEquals("7pm", hourLabel(19))
        assertEquals("9am", hourLabel(9))
        assertEquals("midday", hourLabel(12))
    }

    @Test
    fun aDayCanMoveToAnotherDateAndChangeItsBins() {
        val days = listOf(BinDay("2026-12-17", listOf("food")), BinDay("2026-12-24", listOf("general")))
        // Thursday 24th is collected on the 23rd because of Christmas.
        assertEquals(listOf(BinDay("2026-12-17", listOf("food")), BinDay("2026-12-23", listOf("general"))), changeBinDay(days, "2026-12-24", "2026-12-23", listOf("general")))
        // Moving onto a day that already has bins joins them, in the usual order.
        assertEquals(listOf(BinDay("2026-12-17", listOf("general", "food"))), changeBinDay(days.take(1) + BinDay("2026-12-24", listOf("general")), "2026-12-24", "2026-12-17", listOf("general")))
        // No bins left takes the day away.
        assertEquals(listOf(BinDay("2026-12-17", listOf("food"))), changeBinDay(days, "2026-12-24", "2026-12-24", emptyList()))
    }
}
