package com.churchdrive.app

import com.churchdrive.app.house.ClockRinger
import com.churchdrive.app.ui.ClockRequest
import com.churchdrive.app.ui.ClockText
import com.churchdrive.app.ui.UpcomingItem
import com.churchdrive.app.ui.blindPlan
import com.churchdrive.app.ui.comingRows
import com.churchdrive.app.ui.comingShown
import com.churchdrive.app.ui.timeLeft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ClockTextTest {
    private val now = LocalDateTime.of(2026, 12, 11, 20, 30)

    @Test fun timersAsPeopleSayThem() {
        assertEquals(ClockRequest.Timer(600, ""), ClockText.parse("Set a timer for 10 minutes"))
        assertEquals(ClockRequest.Timer(5400, "pasta"), ClockText.parse("set a pasta timer for 1 hour 30 minutes"))
        assertEquals(ClockRequest.Timer(1200, ""), ClockText.parse("set a 20 minute timer"))
        assertEquals(ClockRequest.Timer(1800, ""), ClockText.parse("set a timer for half an hour"))
        assertEquals(ClockRequest.Timer(90, "eggs"), ClockText.parse("start a timer for 90 seconds called eggs"))
    }

    @Test fun aRecogniserWritesAHyphenAndMayLeaveOutTheVerb() {
        assertEquals(ClockRequest.Timer(120, ""), ClockText.parse("set a 2-minute timer"))
        assertEquals(ClockRequest.Timer(600, ""), ClockText.parse("Set a 10-minute timer."))
        assertEquals(ClockRequest.Timer(120, ""), ClockText.parse("timer for two minutes"))
    }

    @Test fun twoSentencesRunTogetherByTheRecogniser() {
        assertEquals(ClockRequest.Timer(60, ""), ClockText.parse("Minute timer. Set a one minute timer."))
        assertEquals(null, ClockText.parse("Hello there. How are you?"))
    }

    @Test fun aHeatingTimerIsLeftToClive() {
        assertNull(ClockText.parse("set the heating timer for 10 minutes"))
        assertNull(ClockText.parse("what is the weather"))
    }

    @Test fun alarmsAndCancelling() {
        val a = ClockText.parse("set an alarm for 7am on weekdays") as ClockRequest.Alarm
        assertEquals(listOf(7, "am", listOf(0, 1, 2, 3, 4)), listOf(a.hour, a.ap, a.days))
        assertEquals(6, (ClockText.parse("wake me up at 6.45") as ClockRequest.Alarm).hour)
        assertEquals(ClockRequest.Cancel("timer", "", false), ClockText.parse("cancel the timer"))
        assertTrue((ClockText.parse("cancel all alarms") as ClockRequest.Cancel).all)
    }

    @Test fun aSevenWithNoAmOrPmIsTheNextSeven() {
        assertEquals(LocalDateTime.of(2026, 12, 12, 7, 0), ClockText.nextTime(7, 0, "", now, emptyList()))
        // Weekdays only: Friday evening goes to Monday.
        assertEquals(LocalDateTime.of(2026, 12, 14, 7, 0), ClockText.nextTime(7, 0, "am", now, listOf(0, 1, 2, 3, 4)))
    }

    @Test fun aRepeatingAlarmMovesToItsNextDay() {
        assertEquals(LocalDateTime.of(2026, 12, 14, 7, 0), ClockRinger.nextRing("07:00", listOf(0, 1, 2, 3, 4), now))
    }

    @Test fun whatIsLeftOnATimer() {
        assertEquals("8:00", timeLeft(now.plusMinutes(8), now))
        assertEquals("1:05:00", timeLeft(now.plusMinutes(65), now))
        assertEquals("0:00", timeLeft(now.minusMinutes(1), now))
    }

    private fun item(title: String, at: String, src: String, entity: String = "cover.blind", kind: String = "blind", clockId: String = "", mine: Boolean = false) =
        UpcomingItem(at = at, date = at.take(10), time = at.takeLast(5), title = title, kind = kind, src = src, by = "", card = "", tapTo = "", tapId = "", tapEntity = "", tapPage = "", entity = entity, clockId = clockId, mine = mine)

    @Test fun aBlindsNextActionIsCliveFirstAndTheRestIsTheNext24Hours() {
        val items = listOf(
            item("Close Blind", "2026-12-11T21:00", "device"), item("Open Blind", "2026-12-12T07:00", "device"),
            item("Open Hayley's bedroom blind", "2026-12-11T21:15", "clive"), item("Close Blind", "2026-12-12T21:00", "device"), item("Other blind", "2026-12-11T22:00", "device", entity = "cover.other"),
        )
        val plan = blindPlan(items, "cover.blind", now, admin = true)
        assertEquals("Open Hayley's bedroom blind", plan.next?.title)
        assertEquals(listOf("Close Blind", "Open Blind"), plan.shown.map { it.title }) // the 21:00 tomorrow is past 24 hours
        assertEquals(false, plan.more)
    }

    @Test fun moreThanThreeBecomesTwoAndAMorePillForAnAdminOnly() {
        val many = (1..5).map { item("Open Blind", "2026-12-11T21:0$it", "device") }
        assertEquals(true, blindPlan(many, "cover.blind", now, admin = true).more)
        assertEquals(2, blindPlan(many, "cover.blind", now, admin = true).shown.size)
        assertEquals(3, blindPlan(many, "cover.blind", now, admin = false).shown.size)
    }

    @Test fun theHomeCardShowsCliveAndOwnTimersButNotSomeoneElses() {
        val items = listOf(
            item("Open Hayley's bedroom blind", "2026-12-11T21:15", "clive"),
            item("Pasta timer", "2026-12-11T20:40", "clive", kind = "timer", clockId = "a1", mine = true),
            item("Hayley's alarm", "2026-12-12T06:45", "clive", kind = "wake", clockId = "b2", mine = false),
            item("Front: off at 23:00", "2026-12-11T23:00", "user", kind = "light"),
        )
        val rows = comingRows(items, emptyList(), now)
        assertEquals(listOf("Pasta timer", "Open Hayley's bedroom blind"), rows.map { it.title })
        assertEquals("timer", rows[0].kind)
        assertEquals("act", rows[1].kind)
    }

    @Test fun theListShowsEveryoneThePersonMaySeeAndTheCardOnlyTheirOwn() {
        val items = listOf(
            item("Pasta timer", "2026-12-11T20:40", "clive", kind = "timer", clockId = "a1", mine = true),
            item("Hayley's alarm", "2026-12-12T06:45", "clive", kind = "wake", clockId = "b2", mine = false),
        )
        assertEquals(1, comingRows(items, emptyList(), now).size)
        assertEquals(2, comingRows(items, emptyList(), now, everything = true).size)
    }

    @Test fun aRoutineMadeInTheAppIsNotOnTheCardOnlyOneAskedOfClive() {
        val items = listOf(item("Front: evening theme", "2026-12-11T21:30", "user", kind = "light"), item("Lamp off at 22:30", "2026-12-11T22:30", "clive", kind = "light"))
        assertEquals(listOf("Lamp off at 22:30"), comingRows(items, emptyList(), now).map { it.title })
    }

    @Test fun theCardShowsThreeRowsOrTwoAndAMorePill() {
        val rows = (1..5).map { comingRows(listOf(item("Open $it", "2026-12-11T21:0$it", "clive")), emptyList(), now)[0] }
        assertEquals(3 to 0, comingShown(rows.take(3)).let { it.first.size to it.second })
        assertEquals(2 to 3, comingShown(rows).let { it.first.size to it.second })
    }
}
