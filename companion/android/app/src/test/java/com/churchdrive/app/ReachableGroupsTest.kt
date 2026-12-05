package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.withReachableGroups
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ReachableGroupsTest {
    private fun light(id: String, state: String, members: List<String>? = null) =
        EntityState(id, state, JSONObject().also { o -> members?.let { o.put("entity_id", JSONArray(it)) } })

    private fun world(group: String, vararg members: Pair<String, String>): Map<String, EntityState> =
        (members.map { light(it.first, it.second) } + light("light.room", group, members.map { it.first })).associateBy { it.entityId }

    @Test fun aRoomHeldOnOnlyByAnUnreachableLightReadsOff() {
        val w = world("on", "light.a" to "off", "light.b" to "off", "light.hugo" to "unavailable")
        assertEquals("off", withReachableGroups(w)["light.room"]!!.state)
    }

    @Test fun aRoomWithAReachableLightOnStaysOn() {
        val w = world("on", "light.a" to "on", "light.hugo" to "unavailable")
        assertEquals("on", withReachableGroups(w)["light.room"]!!.state)
    }

    @Test fun nothingChangesWhenEveryLightAnswersOrNoneDo() {
        val all = world("on", "light.a" to "off", "light.b" to "off")
        assertEquals("on", withReachableGroups(all)["light.room"]!!.state)
        val none = world("on", "light.a" to "unavailable", "light.b" to "unavailable")
        assertEquals("on", withReachableGroups(none)["light.room"]!!.state)
    }

    @Test fun aGroupThatIsOffOrASingleLightIsLeftAlone() {
        val w = world("off", "light.a" to "off", "light.hugo" to "unavailable")
        assertEquals(w, withReachableGroups(w))
        assertEquals("unavailable", withReachableGroups(w)["light.hugo"]!!.state)
    }
}
