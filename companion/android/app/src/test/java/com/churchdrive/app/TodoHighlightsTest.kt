package com.churchdrive.app

import com.churchdrive.app.ui.TodoItem
import com.churchdrive.app.ui.todoHighlights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class TodoHighlightsTest {
    private val now = LocalDateTime.of(2026, 10, 4, 12, 0)
    private fun item(uid: String, summary: String, due: String? = null, done: Boolean = false, note: String? = null) = TodoItem(uid, summary, done, due, note)

    @Test
    fun overdueAndSoonestFirstThenListOrder() {
        val lists = mapOf(
            "todo.priorities_jamie" to listOf(item("a", "Later", "2026-10-09"), item("b", "Overdue", "2026-10-01"), item("c", "No date")),
            "todo.priorities_everyone" to listOf(item("d", "Shared today", "2026-10-04")),
        )
        val rows = todoHighlights(lists, "Jamie", now, ZoneOffset.UTC)
        assertEquals(listOf("Overdue", "Shared today", "Later", "No date"), rows.map { it.text })
        assertTrue(rows[0].overdue)
        assertFalse(rows[1].overdue)
        assertEquals("cd:group", rows[1].icon)
        assertEquals("cd:person", rows[0].icon)
    }

    @Test
    fun finishedTasksAreLeftOut() {
        val rows = todoHighlights(mapOf("todo.priorities_jamie" to listOf(item("a", "Done", done = true), item("b", "Open"))), "Jamie", now, ZoneOffset.UTC)
        assertEquals(listOf("Open"), rows.map { it.text })
    }

    @Test
    fun theHousesJobsAreOnlyForThePersonOrEveryone() {
        val lists = mapOf(
            "todo.priorities_automatic" to listOf(
                item("h1", "Kitchen", note = "Automatic · Battery low · for Hayley"),
                item("h2", "Hall", note = "Automatic · Battery low · for Jamie"),
                item("h3", "Garage", note = "Automatic · Device not responding"),
            ),
        )
        val rows = todoHighlights(lists, "Jamie", now, ZoneOffset.UTC)
        assertEquals(listOf("Hall", "Garage"), rows.map { it.text })
        assertTrue(rows.all { it.auto })
        assertEquals("mdi:battery-alert-variant-outline", rows[0].icon)
    }

    @Test
    fun aShoppingListHasNoTickAndAnIconOfItsOwn() {
        val note = "• Milk\nchurch-drive-shopping:aaaaaa111111"
        val rows = todoHighlights(mapOf("todo.priorities_jamie" to listOf(item("s", "Shopping: Weekly (0 of 1)", note = note), item("t", "Ring school"))), "Jamie", now, ZoneOffset.UTC)
        assertEquals(listOf("Shopping: Weekly (0 of 1)", "Ring school"), rows.map { it.text })
        assertTrue(rows[0].auto)
        assertEquals("cd:cart", rows[0].icon)
        assertFalse(rows[1].auto)
    }

    @Test
    fun aChoreShowsForThePersonItNamesOrEveryone() {
        val lists = mapOf(
            "todo.cleaning" to listOf(
                item("c1", "Change bedding", "2026-10-04", note = "Every 2 weeks: Sun 10:00 · for Jamie"),
                item("c2", "Bins", "2026-10-04", note = "Every day 09:00 · for everyone"),
                item("c3", "Hoover", "2026-10-04", note = "Every day 09:00 · for Hayley"),
                item("c4", "Dust", "2026-10-04", note = "Every day 09:00 · no reminders"),
                item("c5", "Mop", "2026-10-20", note = "Every 2 weeks: Sun 10:00 · for Jamie"),
            ),
        )
        val rows = todoHighlights(lists, "Jamie", now, ZoneOffset.UTC)
        assertEquals(listOf("Change bedding", "Bins"), rows.map { it.text })
        assertEquals("cd:sparkles", rows[0].icon)
        assertFalse(rows[0].auto)
    }

    @Test
    fun aRepeatingTaskShowsOnlyWhenDueWithinTwoDays() {
        val lists = mapOf(
            "todo.priorities_jamie" to listOf(
                item("a", "Bins", "2026-10-05", note = "Every 1 days · for Jamie"),
                item("b", "Gutters", "2026-10-20", note = "Every 2 weeks: Mon 09:00"),
                item("c", "Once only", "2026-10-20"),
            ),
        )
        val rows = todoHighlights(lists, "Jamie", now, ZoneOffset.UTC)
        assertEquals(listOf("Bins", "Once only"), rows.map { it.text })
    }

    @org.junit.Test
    fun theIconCountsTasksDueTodayAndOverdueOnly() {
        val a = com.churchdrive.app.ui.TodoItem("1", "Late", false, "2026-11-23", null)
        val b = com.churchdrive.app.ui.TodoItem("2", "Today", false, "2026-11-24T15:00:00", null)
        val c = com.churchdrive.app.ui.TodoItem("3", "Later", false, "2026-11-25", null)
        val d = com.churchdrive.app.ui.TodoItem("4", "Undated", false, null, null)
        val e = com.churchdrive.app.ui.TodoItem("5", "Done", true, "2026-11-20", null)
        org.junit.Assert.assertEquals(2, com.churchdrive.app.ui.tasksDueCount(listOf(listOf(a, b), listOf(c, d, e)), "2026-11-24"))
        org.junit.Assert.assertEquals("15 min before", com.churchdrive.app.ui.leadLabel(15))
        org.junit.Assert.assertEquals("No reminder", com.churchdrive.app.ui.leadLabel(null))
    }

    @org.junit.Test
    fun eachKindOfTaskHasItsOwnColourAndTheSharedListIsNotPurple() {
        fun h(list: String = "todo.mine", overdue: Boolean = false, auto: Boolean = false, shopping: Boolean = false, steps: Boolean = false) =
            com.churchdrive.app.ui.Highlight("u", list, "t", overdue, auto, "cd:person", shopping, steps)
        val t = com.churchdrive.app.ui.highlightTone(h())
        assertEquals(com.churchdrive.app.ui.Tone.Tasks, t)
        assertEquals(com.churchdrive.app.ui.Tone.TodoShared, com.churchdrive.app.ui.highlightTone(h(list = com.churchdrive.app.ui.SHARED_LIST)))
        assertEquals(com.churchdrive.app.ui.Tone.Red, com.churchdrive.app.ui.highlightTone(h(overdue = true, list = com.churchdrive.app.ui.SHARED_LIST)))
        assertEquals(com.churchdrive.app.ui.Tone.Calendar, com.churchdrive.app.ui.highlightTone(h(steps = true, auto = true)))
        assertEquals(com.churchdrive.app.ui.Tone.Shopping, com.churchdrive.app.ui.highlightTone(h(shopping = true, auto = true)))
        assertEquals(com.churchdrive.app.ui.Tone.TodoHouse, com.churchdrive.app.ui.highlightTone(h(auto = true)))
        // The tint is strong enough to tell the lists apart.
        assertTrue(com.churchdrive.app.ui.HIGHLIGHT_TINT >= 0.3f)
    }
}
