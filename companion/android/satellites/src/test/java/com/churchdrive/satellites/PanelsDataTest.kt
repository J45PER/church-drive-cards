package com.churchdrive.satellites

import com.churchdrive.app.ui.PanelsData

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelsDataTest {
    @Test fun parsesTheList() {
        val r = JSONObject("""{"panels":[{"panel":"entrance","name":"Entrance panel","paired":true,"connected":false,"state":"listening"},{"panel":"hall","name":"","paired":false,"connected":false}]}""")
        val p = PanelsData.parse(r)!!
        assertEquals(listOf("entrance", "hall"), p.map { it.id })
        assertEquals("hall", p[1].name)
        assertEquals("idle", p[1].state)
        assertTrue(p[0].paired)
    }

    @Test fun notAListIsNull() {
        assertNull(PanelsData.parse(null))
        assertNull(PanelsData.parse(JSONObject("{}")))
        assertNull(PanelsData.parse("nope"))
    }

    @Test fun idsFromNames() {
        assertEquals("entrance", PanelsData.idFor("Entrance panel"))
        assertEquals("front_door", PanelsData.idFor(" Front door! "))
        assertNull(PanelsData.idFor(""))
        assertNull(PanelsData.idFor("123"))
        assertEquals("panel", PanelsData.idFor("Panel"))
    }

    @Test fun codes() {
        listOf("012345", "S48291", "P48291").forEach { assertTrue(PanelsData.isCode(it)) }
        listOf("", "12345", "1234567", "12345a", "X48291", "PP8291", "s48291").forEach { assertFalse(PanelsData.isCode(it)) }
        assertEquals("P48291", PanelsData.cleanCode("p48 291 9"))
    }

    @Test fun everyKnownErrorHasWords() {
        listOf("wrong", "expired", "locked", "exists", "bad_id", "unknown_panel", "unknown_command", null, "zzz").forEach { assertTrue(PanelsData.errorText(it).isNotBlank()) }
    }

    @Test fun namesAPanelAddedFromItsQrCode() {
        assertEquals("Entrance panel", PanelsData.nameFor("entrance"))
        assertEquals("Front door panel", PanelsData.nameFor("front_door"))
    }

    @Test fun saysWhyTheHouseRefused() {
        assertEquals(true, PanelsData.errorText("unauthorized").contains("administrator"))
        assertEquals(true, PanelsData.errorText("not_ready").contains("aren't running"))
        assertEquals(true, PanelsData.errorText("no_line").contains("Can't reach"))
        assertEquals(true, PanelsData.errorText("no_answer").contains("Can't reach"))
        assertEquals(true, PanelsData.errorText("unknown_command").contains("0.223.0"))
        assertEquals(false, PanelsData.errorText("unknown_command").contains("0.222"))
        // A code that isn't known is named, so a fault can be reported.
        assertEquals(true, PanelsData.errorText("weird").contains("weird"))
        assertEquals("That didn't work. Try again.", PanelsData.errorText(null))
    }
}
