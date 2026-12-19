package com.churchdrive.app

import com.churchdrive.app.house.TaskNotices
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class TaskNoticesTest {
    @Test fun taskKindsBelongToTheTasksApp() {
        listOf("todo_due", "todo_overdue", "todo_new", "todo_summary", "bin_reminder", "shopping_reminder", "calendar_event").forEach { assertTrue(it, TaskNotices.isTask(it)) }
        listOf("smoke", "doorbell", "clive_actions", null).forEach { assertFalse(it.toString(), TaskNotices.isTask(it)) }
    }

    @Test fun kindsWithoutATaskOpenTheirOwnTab() {
        assertEquals("Calendar", TaskNotices.tabFor("calendar_event"))
        assertEquals("Shopping", TaskNotices.tabFor("shopping_reminder"))
        assertNull(TaskNotices.tabFor("bin_reminder"))
    }
}
