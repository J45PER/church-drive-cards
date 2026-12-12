package com.churchdrive.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatTest {
    @Test fun readsVersions() {
        assertEquals(Triple(1, 2, 3), Compat.parse("1.2.3"))
        assertEquals(Triple(1, 0, 0), Compat.parse("v1.0.0 (45)"))
        assertNull(Compat.parse("dev"))
        assertNull(Compat.parse(null))
    }

    @Test fun olderMeansLowerAndOnlyWhenBothReadable() {
        assertTrue(Compat.isOlder("0.226.0", "1.0.0"))
        assertTrue(Compat.isOlder("1.0.9", "1.1.0"))
        assertFalse(Compat.isOlder("1.0.0", "1.0.0"))
        assertFalse(Compat.isOlder("1.2.0", "1.1.9"))
        assertFalse(Compat.isOlder("x", "1.0.0"))
        assertFalse(Compat.isOlder("1.0.0", null))
    }

    @Test fun anAppOlderThanTheHouseMinimumIsTold() {
        val v = Compat.verdict(JSONObject("""{"format":1,"integration":"1.3.0","min_apps":"1.2.0"}"""), "1.1.0")
        assertTrue(v.appTooOld)
        assertFalse(v.integrationTooOld)
        assertTrue(v.anyProblem)
    }

    @Test fun anIntegrationOlderThanTheAppNeedsIsTold() {
        val v = Compat.verdict(JSONObject("""{"format":1,"integration":"0.226.0","min_apps":"1.0.0"}"""), "1.0.0")
        assertFalse(v.appTooOld)
        assertTrue(v.integrationTooOld)
    }

    @Test fun matchingVersionsSayNothing() {
        assertFalse(Compat.verdict(JSONObject("""{"integration":"1.0.0","min_apps":"1.0.0"}"""), "1.0.0").anyProblem)
        assertFalse(Compat.verdict(JSONObject("""{"integration":"1.5.0","min_apps":"1.0.0"}"""), "1.4.0").anyProblem)
    }

    @Test fun missingOrUnreadableFailsOpen() {
        assertFalse(Compat.verdict(null, "1.0.0").anyProblem)
        assertFalse(Compat.verdict(JSONObject("{}"), "1.0.0").anyProblem)
        assertFalse(Compat.verdict(JSONObject("""{"integration":"dev","min_apps":"soon"}"""), "1.0.0").anyProblem)
        assertFalse(Compat.verdict(JSONObject("""{"min_apps":"9.0.0"}"""), "dev").anyProblem)
    }

    @Test fun anOlderHouseNeedsNoNewFields() {
        // The reply gains fields over time; an app ignores the ones it doesn't know.
        assertFalse(Compat.verdict(JSONObject("""{"format":1,"integration":"1.0.0","min_apps":"1.0.0","later":{"a":1}}"""), "1.0.0").anyProblem)
    }

    @Test fun anUpdateIsRequiredOnlyBelowTheMinimumNamedForThatApp() {
        val reply = JSONObject("""{"format":1,"integration":"1.10.0","min_apps":"1.0.0","min_by_app":{"todo":"1.11.0"}}""")
        assertTrue(Compat.updateRequired(reply, "todo", "1.10.0"))
        assertFalse(Compat.updateRequired(reply, "todo", "1.11.0"))
        assertFalse(Compat.updateRequired(reply, "admin", "1.0.0"))
        assertFalse(Compat.updateRequired(JSONObject("""{"min_apps":"9.0.0"}"""), "todo", "1.0.0"))
        assertFalse(Compat.updateRequired(null, "todo", "1.0.0"))
    }
}
