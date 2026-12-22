package com.churchdrive.app

import com.churchdrive.app.ui.CALENDAR_LIST
import com.churchdrive.app.ui.CalEvent
import com.churchdrive.app.ui.CalState
import com.churchdrive.app.ui.Highlight
import com.churchdrive.app.ui.byKey
import com.churchdrive.app.ui.calColour
import com.churchdrive.app.ui.calendarHighlights
import com.churchdrive.app.ui.dayDots
import com.churchdrive.app.ui.eventTime
import com.churchdrive.app.ui.eventsOn
import com.churchdrive.app.ui.markMessage
import com.churchdrive.app.ui.mergeHighlights
import com.churchdrive.app.ui.monthGrid
import com.churchdrive.app.ui.parseCalEvents
import com.churchdrive.app.ui.parseCalSetup
import com.churchdrive.app.ui.tapMark
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarDataTest {
    private val zone = ZoneId.of("Europe/London")

    private fun ev(
        id: String = "g:1", title: String = "Dentist", start: String = "2026-12-18T09:00:00+00:00", end: String = "2026-12-18T10:00:00+00:00",
        allDay: Boolean = false, state: String = CalState.NONE, colour: String = "#B5DB63",
    ) = CalEvent(id, "g:cal", title, start, end, allDay, null, state, "", "", colour)

    @Test fun theHousesEventsAreRead() {
        val raw = JSONObject(
            """{"events":[{"id":"g:1","cal":"g:c","title":"Pay school trip","start":"2026-12-18T12:00:00+00:00","end":"2026-12-18T13:00:00+00:00",
            "all_day":false,"remind":60,"state":"task","why":"Starts with “Pay”","due":"2026-12-18 12:00","colour":"#B5DB63"},{"nope":1}]}""",
        )
        val got = parseCalEvents(raw)
        assertEquals(1, got.size)
        assertEquals(60, got[0].remind)
        assertEquals(CalState.TASK, got[0].state)
        assertTrue(parseCalEvents(null).isEmpty())
    }

    @Test fun accountsAndTheirCalendarsAreRead() {
        val s = parseCalSetup(
            JSONObject(
                """{"google":true,"microsoft":false,"swatches":["#B5DB63"],"redirect":"https://x/cb","accounts":[{"id":"a","provider":"google","email":"j@x.com","broken":false,
                "calendars":[{"id":"g:p","name":"Jamie","on":false,"colour":"#8AB4F8","writable":true}]}]}""",
            ),
        )!!
        assertTrue(s.google); assertFalse(s.microsoft)
        assertEquals("j@x.com", s.accounts[0].email)
        assertFalse(s.accounts[0].calendars[0].on)
    }

    @Test fun anEventIsOnItsOwnDayInLocalTime() {
        // 23:30 UTC on a summer day is the next day in London.
        val late = ev(start = "2026-07-01T23:30:00+00:00", end = "2026-07-02T00:30:00+00:00")
        assertEquals(1, eventsOn(listOf(late), LocalDate.of(2026, 7, 2), zone).size)
        assertEquals(0, eventsOn(listOf(late), LocalDate.of(2026, 7, 1), zone).size)
    }

    @Test fun anAllDayEventCoversEachDayItLasts() {
        val trip = ev(start = "2026-12-22", end = "2026-12-24", allDay = true)  // 22nd and 23rd (the end is exclusive)
        assertEquals(1, eventsOn(listOf(trip), LocalDate.of(2026, 12, 23), zone).size)
        assertEquals(0, eventsOn(listOf(trip), LocalDate.of(2026, 12, 24), zone).size)
    }

    @Test fun aDayListsAllDayFirstThenByTime() {
        val a = ev("a", "Late", "2026-12-18T17:00:00+00:00")
        val b = ev("b", "Early", "2026-12-18T08:00:00+00:00")
        val c = ev("c", "Birthday", "2026-12-18", "2026-12-19", allDay = true)
        assertEquals(listOf("c", "b", "a"), eventsOn(listOf(a, b, c), LocalDate.of(2026, 12, 18), zone).map { it.id })
        assertEquals("All day", eventTime(c, zone))
        assertEquals("08:00", eventTime(b, zone))
    }

    @Test fun dotsAreOnePerColourAndAtMostThree() {
        val list = listOf("#1", "#1", "#2", "#3", "#4").mapIndexed { i, c -> ev("e$i", start = "2026-12-18T0$i:00:00+00:00", colour = c) }
        assertEquals(listOf("#1", "#2", "#3"), dayDots(list, LocalDate.of(2026, 12, 18), zone))
    }

    @Test fun theMonthGridIsSixMondayFirstWeeks() {
        val g = monthGrid(YearMonth.of(2026, 12))
        assertEquals(42, g.size)
        assertEquals(DayOfWeek.MONDAY, g[0].dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 30), g[0])
        assertTrue(g.contains(LocalDate.of(2026, 12, 31)))
    }

    @Test fun aTapOnlyTogglesATask() {
        assertEquals(CalState.DONE, tapMark(CalState.TASK))
        assertEquals(CalState.TASK, tapMark(CalState.DONE))
        assertNull(tapMark(CalState.NONE))
        assertNull(tapMark(CalState.NOT))  // done can never tip into not-a-task by accident
        assertTrue(markMessage(CalState.DONE).contains("calendar"))
    }

    @Test fun colourReadsOrFallsBackToGrey() {
        assertEquals(0xFFB5DB63.toInt(), calColour("#B5DB63"))
        assertEquals(0xFF9AA0A6.toInt(), calColour("nonsense"))
    }

    @Test fun onlyWaitingTasksReachTheHighlights() {
        val now = LocalDateTime.of(2026, 12, 18, 10, 0)
        val events = listOf(
            ev("a", "Pay school trip money", "2026-12-18T12:00:00+00:00", state = CalState.TASK),
            ev("b", "Done one", "2026-12-18T12:00:00+00:00", state = CalState.DONE),
            ev("c", "Not a task", "2026-12-18T12:00:00+00:00", state = CalState.NOT),
            ev("d", "Plain event", "2026-12-18T12:00:00+00:00"),
            ev("e", "Far away", "2027-02-01T12:00:00+00:00", state = CalState.TASK),
            ev("f", "Missed", "2026-12-17T09:00:00+00:00", state = CalState.TASK),
        )
        val got = calendarHighlights(events, now, zone)
        assertEquals(listOf("f", "a"), got.map { it.uid })
        assertEquals("Pay school trip money · 12:00", got[1].text)
        assertTrue(got[0].overdue); assertFalse(got[1].overdue)
        assertTrue(got.all { it.list == CALENDAR_LIST && !it.auto })
    }

    @Test fun anAllDayTaskHasNoTimeAndIsOverdueOnlyAfterItsDay() {
        val now = LocalDateTime.of(2026, 12, 18, 15, 0)
        val today = ev("a", "Renew passport", "2026-12-18", "2026-12-19", allDay = true, state = CalState.TASK)
        val yesterday = ev("b", "Book MOT", "2026-12-17", "2026-12-18", allDay = true, state = CalState.TASK)
        val got = calendarHighlights(listOf(today, yesterday), now, zone)
        assertEquals("Renew passport", got.first { it.uid == "a" }.text)
        assertFalse(got.first { it.uid == "a" }.overdue)
        assertTrue(got.first { it.uid == "b" }.overdue)
    }

    @Test fun mergedHighlightsPutOverdueFirstThenSoonest() {
        fun h(uid: String, overdue: Boolean, at: LocalDateTime?) = Highlight(uid, "x", uid, overdue, false, "cd:person", at = at)
        val t = LocalDateTime.of(2026, 12, 18, 12, 0)
        val merged = mergeHighlights(
            listOf(h("todo-late", false, t.plusHours(5)), h("todo-none", false, null)),
            listOf(h("cal-soon", false, t), h("cal-over", true, t.minusDays(1))),
        )
        assertEquals(listOf("cal-over", "cal-soon", "todo-late", "todo-none"), merged.map { it.uid })
    }

    @Test fun anEventsCategoryIsReadAndAnOlderHouseGivesEvent() {
        val raw = JSONObject(
            """{"events":[{"id":"g:1","cal":"g:c","title":"Dentist","start":"2026-12-18T12:00:00+00:00","end":"2026-12-18T13:00:00+00:00","state":"not","cat":"medical","cat_by":"clive","cat_why":"“Dentist” in the title"},
            {"id":"g:2","cal":"g:c","title":"Old house","start":"2026-12-18T12:00:00+00:00","end":"2026-12-18T13:00:00+00:00"}]}""",
        )
        val events = parseCalEvents(raw)
        assertEquals(Triple("medical", "clive", "“Dentist” in the title"), Triple(events[0].cat, events[0].catBy, events[0].catWhy))
        assertEquals(Pair("event", "none"), Pair(events[1].cat, events[1].catBy))
    }

    @Test fun theHousesCategoriesAreReadAndTheBuiltInListHasTwentyFour() {
        assertEquals(26, com.churchdrive.app.ui.CAL_CATEGORIES.size)
        assertEquals(26, com.churchdrive.app.ui.CAL_CATEGORIES.map { it.key }.toSet().size)
        val cats = com.churchdrive.app.ui.parseCalCategories(JSONObject("""{"categories":[{"key":"gardening","name":"Gardening","icon":"cd:flower"},{"key":"x"}]}"""))
        assertEquals(listOf("gardening", "x"), cats.map { it.key })
        assertEquals("cd:calendar", cats[1].icon)
        assertEquals("Event", cats.byKey("unknown").name)
        assertEquals("Gardening", cats.byKey("gardening").name)
        assertTrue(parseCalSetup(JSONObject("""{"google":true,"accounts":[],"swatches":[],"categories":[{"key":"a","name":"A","icon":"cd:pin"}]}"""))!!.categories.size == 1)
        assertTrue(parseCalSetup(JSONObject("""{"google":true,"accounts":[],"swatches":[]}"""))!!.categories.isEmpty())
    }

    @Test fun theLineUnderACategoryTellsWhereItCameFrom() {
        assertEquals("You chose this", com.churchdrive.app.ui.catSub("you", ""))
        assertEquals("Clive guessed from “Dentist” in the title", com.churchdrive.app.ui.catSub("clive", "“Dentist” in the title"))
        assertEquals("Clive wasn't sure, so it's an Event", com.churchdrive.app.ui.catSub("none", ""))
    }

    @Test fun aCliveEventKnowsTheTaskItCameFrom() {
        val events = parseCalEvents(JSONObject("""{"events":[{"id":"a","title":"Screenwash","start":"2026-12-23T13:00:00","clive":"mine","task":{"list":"todo.mine","uid":"u1"}},{"id":"b","title":"Bins","start":"2026-12-23","clive":"bins"}]}"""))
        assertEquals(com.churchdrive.app.ui.CalTask("todo.mine", "u1"), events[0].task)
        assertNull(events[1].task)
    }
}
