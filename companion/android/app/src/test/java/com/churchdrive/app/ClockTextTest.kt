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

    @Test fun aTypedTimerNeedsNoVerb() {
        assertEquals(ClockRequest.Timer(60, ""), ClockText.parse("One minute timer"))
        assertEquals(ClockRequest.Timer(60, ""), ClockText.parse("1 min Timer"))
        assertEquals(ClockRequest.Timer(600, "pasta"), ClockText.parse("10 minute pasta timer"))
        assertEquals(ClockRequest.Timer(300, ""), ClockText.parse("timer 5 minutes"))
        assertNull(ClockText.parse("5 minute heating timer"))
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

    @Test fun askingHowLongIsLeftOrWhatIsSet() {
        assertEquals(ClockRequest.Query("timer", "", true), ClockText.parse("How long is left?"))
        assertEquals(ClockRequest.Query("timer", "", true), ClockText.parse("how long is left on my timer"))
        assertEquals(ClockRequest.Query("timer", "pasta", true), ClockText.parse("how much time is left on the pasta timer"))
        assertEquals(ClockRequest.Query("alarm", "", false), ClockText.parse("What alarms do I have?"))
        assertEquals(ClockRequest.Query("timer", "", false), ClockText.parse("do I have any timers"))
        assertEquals(ClockRequest.Query("both", "", false), ClockText.parse("what timers and alarms do I have"))
        assertEquals(ClockRequest.Query("both", "", false), ClockText.parse("show my alarms and timers"))
        assertNull(ClockText.parse("what time is it"))
        assertNull(ClockText.parse("how long is the film"))
    }

    private val zone = java.time.ZoneId.of("Europe/London")
    private fun ms(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()
    private fun timer(id: String, name: String, endsIn: Long, nowMs: Long) = ClockRinger.Armed(id, ClockText.title("timer", name), "timer", name, nowMs + endsIn * 1000, "", 480, "", emptyList(), false)
    private fun alarm(id: String, at: LocalDateTime, days: List<Int>) = ClockRinger.Armed(id, "Alarm", "alarm", "", ms(at), "", 0, "%02d:%02d".format(at.hour, at.minute), days, false)

    @Test fun theTimerAndAlarmCardsSayWhatIsSet() {
        val nowMs = ms(now)
        val t = com.churchdrive.app.ui.ClockCards.single(timer("t1", "pasta", 480, nowMs), nowMs, zone).fields
        assertEquals("timer", t.getString("mode")); assertEquals("Pasta timer", t.getString("title")); assertEquals("20:38", t.getString("clock"))
        assertEquals("Rings 20:38 · This phone", com.churchdrive.app.ui.ClockCards.detail(t, false))
        assertEquals("Rang 20:38 · This phone", com.churchdrive.app.ui.ClockCards.detail(t, true))
        assertEquals("Pasta timer finished", com.churchdrive.app.ui.ClockCards.doneTitle(t))
        val a = com.churchdrive.app.ui.ClockCards.single(alarm("a1", LocalDateTime.of(2026, 12, 12, 7, 0), listOf(0, 1, 2, 3, 4)), nowMs, zone).fields
        assertEquals("Weekdays · Rings tomorrow · This phone", com.churchdrive.app.ui.ClockCards.detail(a, false))
        assertEquals("Weekdays · Rang 07:00 · This phone", com.churchdrive.app.ui.ClockCards.detail(a, true))
    }

    @Test fun aCountdownReadsAsAClock() {
        assertEquals("8:00", com.churchdrive.app.ui.ClockCards.left(480_000))
        assertEquals("0:01", com.churchdrive.app.ui.ClockCards.left(1))
        assertEquals("1:05:00", com.churchdrive.app.ui.ClockCards.left(3_900_000))
        assertEquals("0:00", com.churchdrive.app.ui.ClockCards.left(-5))
        assertEquals("Weekdays", com.churchdrive.app.ui.ClockCards.repeatWord(listOf(4, 3, 2, 1, 0)))
        assertEquals("Mon, Wed", com.churchdrive.app.ui.ClockCards.repeatWord(listOf(0, 2)))
        assertEquals("", com.churchdrive.app.ui.ClockCards.repeatWord(emptyList()))
    }

    @Test fun theMorphRunsThenTheBadgePops() {
        val m = com.churchdrive.app.ui.ClockMotion
        assertEquals(0f, m.morph(0f, true), 0.001f); assertEquals(1f, m.morph(1f, true), 0.001f); assertEquals(1f, m.morph(1f, false), 0.001f)
        assertEquals(0f, m.badge(0.5f, false), 0f); assertEquals(0f, m.badge(0.7f, true), 0f); assertEquals(1f, m.badge(1f, true), 0.001f)
        assertEquals(0f, m.pop(0f), 0.001f); assertEquals(1f, m.pop(1f), 0.001f)
        assertTrue(m.pop(0.8f) > 1f)
        assertEquals(0f, m.ease(0f), 0f); assertEquals(1f, m.ease(1f), 0.001f)
    }

    @Test fun answeringWhatIsSetOrHowLongIsLeft() {
        val nowMs = ms(now)
        val pasta = timer("t1", "pasta", 125, nowMs)
        val wake = alarm("a1", LocalDateTime.of(2026, 12, 12, 7, 0), emptyList())
        val one = ClockRinger.answer(ClockRequest.Query("timer", "", true), listOf(pasta, wake), nowMs, zone)
        assertEquals("2 minutes 5 seconds left on the pasta timer.", one.speech)
        assertEquals("timer", one.card!!.fields.getString("mode"))
        val all = ClockRinger.answer(ClockRequest.Query("both", "", false), listOf(pasta, wake), nowMs, zone)
        assertEquals("You have 1 timer and 1 alarm.", all.speech)
        assertEquals("list", all.card!!.fields.getString("mode"))
        assertEquals(2, all.card!!.fields.getJSONArray("rows").length())
        val none = ClockRinger.answer(ClockRequest.Query("alarm", "", false), listOf(pasta), nowMs, zone)
        assertEquals("There are no alarms set here.", none.speech); assertNull(none.card)
        assertEquals("There is no timer running here.", ClockRinger.answer(ClockRequest.Query("timer", "", true), emptyList(), nowMs, zone).speech)
    }

    @Test fun aTimerTheHouseRefusesIsSetOnThePhone() {
        fun end(local: Boolean, type: String) = org.json.JSONObject(
            """{"type":"intent-end","data":{"processed_locally":$local,"intent_output":{"response":{"response_type":"$type"}}}}""",
        )
        val said = "Set a 30 minute timer."
        assertEquals(ClockRequest.Timer(1800, ""), ClockText.refusedByHouse(end(true, "error"), said))
        // Clive on the house did it: it is already made, and must not be made twice
        assertNull(ClockText.refusedByHouse(end(false, "action_done"), said))
        assertNull(ClockText.refusedByHouse(end(true, "action_done"), said))
        // some other failure is left to the house's own words
        assertNull(ClockText.refusedByHouse(end(true, "error"), "turn on the moon"))
    }

    @Test fun aSnoozedAlarmRingsTenMinutesOnAtAWholeMinute() {
        assertEquals(LocalDateTime.of(2026, 12, 12, 7, 11), ClockRinger.snoozeUntil(LocalDateTime.of(2026, 12, 12, 7, 0, 20)))
        assertEquals(LocalDateTime.of(2026, 12, 13, 0, 5), ClockRinger.snoozeUntil(LocalDateTime.of(2026, 12, 12, 23, 55)))
    }

    @Test fun aCardFollowsItsTimerOrAlarmOnThePhone() {
        val nowMs = ms(now)
        val ph = com.churchdrive.app.ui.ClockCards.Phase.values().associateBy { it.name }
        val pasta = timer("t1", "pasta", 480, nowMs)
        val c = com.churchdrive.app.ui.ClockCards
        assertEquals(ph.getValue("Running") to pasta.at, c.phase("timer", pasta.at, pasta, nowMs))
        // cancelled before its time
        assertEquals(ph.getValue("Cancelled") to pasta.at, c.phase("timer", pasta.at, null, nowMs + 1000))
        // gone because it rang
        assertEquals(ph.getValue("Done") to pasta.at, c.phase("timer", pasta.at, null, pasta.at + 1))
        // a minute added moves the end the card follows
        val more = pasta.copy(at = pasta.at + 60_000)
        assertEquals(ph.getValue("Running") to more.at, c.phase("timer", pasta.at, more, pasta.at + 5))
        // a repeating alarm that rang is Done even though it is set for tomorrow now
        val wake = alarm("a1", LocalDateTime.of(2026, 12, 12, 7, 0), listOf(0, 1, 2, 3, 4))
        val next = wake.copy(at = wake.at + 86_400_000)
        assertEquals(ph.getValue("Done") to wake.at, c.phase("alarm", wake.at, next, wake.at + 5))
        assertEquals(ph.getValue("Cancelled") to wake.at, c.phase("alarm", wake.at, null, wake.at - 1000))
        val f = c.single(pasta, nowMs, zone).fields
        assertEquals("Pasta timer cancelled", c.cancelledTitle(f)); assertEquals("Was due 20:38 · This phone", c.cancelledDetail(f))
    }

    @Test fun aTimerThatHasRunOutIsNotListedAsZeroLeft() {
        val ended = item("Pasta timer", now.withNano(0).toString().take(19), "clive", kind = "timer", clockId = "a1", mine = true)
        val running = item("Tea timer", now.plusSeconds(30).withNano(0).toString().take(19), "clive", kind = "timer", clockId = "a2", mine = true)
        assertEquals(listOf("Tea timer"), comingRows(listOf(ended, running), emptyList(), now).map { it.title })
    }
}
