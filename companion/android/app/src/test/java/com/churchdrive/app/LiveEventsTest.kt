package com.churchdrive.app

import com.churchdrive.app.ha.liveEventsMessage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Church Drive's own events go through the house's `church_drive/subscribe`, which anyone signed in may use (Home Assistant's own only lets administrators). */
class LiveEventsTest {
    private fun subscribe(event: String) = JSONObject().put("id", 7).put("type", "subscribe_events").put("event_type", event)

    @Test
    fun aChurchDriveEventIsAskedForThroughTheHouseCommand() {
        val m = liveEventsMessage(subscribe("church_drive_assistant_show"))!!
        assertEquals("church_drive/subscribe", m.getString("type"))
        assertEquals("church_drive_assistant_show", m.getString("event_type"))
        assertEquals(7, m.getInt("id"))
    }

    @Test
    fun aHomeAssistantEventIsLeftAlone() {
        assertNull(liveEventsMessage(subscribe("state_changed")))
    }

    @Test
    fun otherCommandsAreLeftAlone() {
        assertNull(liveEventsMessage(JSONObject().put("id", 3).put("type", "render_template").put("template", "church_drive_x")))
    }

    @Test
    fun theOriginalMessageIsNotChanged() {
        val original = subscribe("church_drive_shopping_changed")
        liveEventsMessage(original)
        assertEquals("subscribe_events", original.getString("type"))
    }
}
