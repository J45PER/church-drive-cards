package com.churchdrive.app

import com.churchdrive.app.house.TaskNotices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TaskNoticesTest {
    @Test fun taskKindsBelongToTheTasksApp() {
        listOf("todo_due", "todo_overdue", "todo_new", "todo_summary", "bin_reminder", "shopping_reminder", "calendar_event").forEach { assertTrue(TaskNotices.isTask(it), it) }
        listOf("smoke", "doorbell", "clive_actions", null).forEach { assertFalse(TaskNotices.isTask(it), it.toString()) }
    }

    @Test fun kindsWithoutATaskOpenTheirOwnTab() {
        assertEquals("Calendar", TaskNotices.tabFor("calendar_event"))
        assertEquals("Shopping", TaskNotices.tabFor("shopping_reminder"))
        assertNull(TaskNotices.tabFor("bin_reminder"))
    }
}
