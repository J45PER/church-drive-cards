package com.churchdrive.app

import com.churchdrive.app.ui.presenceFor
import com.churchdrive.app.ui.toPlainMap
import com.churchdrive.uikit.Presence
import com.churchdrive.uikit.parsePresence
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The presence logic itself (parsing, wording, countdown) is the shared kit's and is tested there (cd-ui-kit); this is what the app adds: JSON in, rooms to lights. */
class PresenceTest {
    @Test fun theHousesJsonAnswerGoesThroughTheKitsParser() {
        val answer = JSONObject(
            """{"lights":{"light.a":{"present":true,"off_in":null,"delay":20,"sensor":"Cloakroom","sensors":["binary_sensor.c"],"lux":["sensor.l"]},
                "light.b":{"present":false,"off_in":12,"delay":20,"sensor":"Hall","motion":true,"then":"dim"}}}""",
        )
        val m = parsePresence(answer.toPlainMap(), 1000L)!!
        assertEquals(true, m["light.a"]!!.present)
        // JSON null is a real null (org.json's JSONObject.NULL would not be).
        assertNull(m["light.a"]!!.offIn)
        assertEquals(listOf("binary_sensor.c"), m["light.a"]!!.sensors)
        assertEquals(listOf("sensor.l"), m["light.a"]!!.lux)
        assertEquals(12, m["light.b"]!!.offIn)
        assertEquals(true, m["light.b"]!!.motion)
        assertEquals("dim", m["light.b"]!!.then)
    }

    private fun light(id: String, vararg members: String) =
        com.churchdrive.app.ha.EntityState(id, "off", JSONObject().apply { if (members.isNotEmpty()) put("entity_id", org.json.JSONArray(members.toList())) })

    @Test fun aRoomTakesThePresenceOfALightOrZoneInsideIt() {
        val room = light("light.landing", "light.lower_main", "light.upper_main", "light.spot_1")
        val zone = light("light.landing_main", "light.lower_main", "light.upper_main")
        val other = light("light.kitchen", "light.k1")
        val entities = listOf(room, zone, other).associateBy { it.entityId }
        val p = Presence(false, 4, 10, "Landings")
        val all = mapOf("light.landing_main" to p)
        assertEquals(p, presenceFor(room, null, entities, all))
        assertNull(presenceFor(other, null, entities, all))
        assertEquals(p, presenceFor(zone, null, entities, all))
        assertNull(presenceFor(room, null, entities, emptyMap()))
    }

    @Test fun aSingleLightCardTakesThePresenceOfTheGroupMadeOnlyOfIt() {
        val bulb = light("light.front_light")
        val group = light("light.front", "light.front_light")
        val other = light("light.porch")
        val entities = listOf(bulb, group, other).associateBy { it.entityId }
        val p = Presence(false, null, 30, "Front", 0L, true)
        val all = mapOf("light.front" to p)
        assertEquals(p, presenceFor(bulb, null, entities, all))
        assertNull(presenceFor(other, null, entities, all))
    }
}
