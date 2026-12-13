package com.churchdrive.app

import com.churchdrive.app.ha.LiveEntities
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveEntitiesTest {
    @After fun reset() = LiveEntities.clearForTest()

    @Test
    fun theBuiltInIdIsTheAnswerUntilTheHouseSaysOtherwise() {
        assertEquals("vacuum.gregg", LiveEntities.id("vacuum", "vacuum.gregg"))
        assertTrue(LiveEntities.use(JSONObject("""{"ids":{"vacuum":"vacuum.gregg_2"}}""")))
        assertEquals("vacuum.gregg_2", LiveEntities.id("vacuum", "vacuum.gregg"))
        assertEquals("a role the house does not list keeps its built-in id", "select.x", LiveEntities.id("other", "select.x"))
    }

    @Test
    fun onlyWellFormedEntityIdsAreTaken() {
        assertTrue(LiveEntities.use(JSONObject("""{"ids":{"a":"sensor.ok_one","b":"not an entity","c":"Sensor.Bad","d":""}}""")))
        assertEquals("sensor.ok_one", LiveEntities.id("a", "x.y"))
        assertEquals("x.b", LiveEntities.id("b", "x.b"))
        assertEquals("x.c", LiveEntities.id("c", "x.c"))
        assertEquals("x.d", LiveEntities.id("d", "x.d"))
    }

    @Test
    fun anUnreadableAnswerChangesNothing() {
        assertFalse(LiveEntities.use(JSONObject("""{}""")))
        assertFalse(LiveEntities.use(JSONObject("""{"ids":{"a":"nope"}}""")))
        assertEquals("x.a", LiveEntities.id("a", "x.a"))
    }
}
