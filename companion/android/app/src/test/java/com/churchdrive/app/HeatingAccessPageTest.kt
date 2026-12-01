package com.churchdrive.app

import com.churchdrive.app.ui.heatingPeople
import com.churchdrive.app.ui.heatingReasonLine
import com.churchdrive.app.ui.heatingSummary
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class HeatingAccessPageTest {
    private fun person(id: String, name: String, admin: Boolean, can: Boolean) =
        JSONObject().put("person", id).put("name", name).put("admin", admin).put("can_turn_off", can)

    private val house = JSONObject().put(
        "people",
        JSONArray().put(person("person.ian", "Ian", false, false)).put(person("person.jamie", "Jamie", true, true)).put(person("person.diane", "Diane", false, true)),
    )

    @Test
    fun administratorsComeFirstThenByName() {
        assertEquals(listOf("Jamie", "Diane", "Ian"), heatingPeople(house).map { it.name })
    }

    @Test
    fun theSummaryNamesWhoHasOffHidden() {
        assertEquals("Off is hidden from Ian.", heatingSummary(heatingPeople(house)))
        val all = JSONObject().put("people", JSONArray().put(person("person.ian", "Ian", false, true)))
        assertEquals("Everyone can turn the heating off.", heatingSummary(heatingPeople(all)))
    }

    @Test
    fun anAdministratorIsNeverListedAsHidden() {
        val d = JSONObject().put("people", JSONArray().put(person("person.jamie", "Jamie", true, false)))
        assertEquals("Everyone can turn the heating off.", heatingSummary(heatingPeople(d)))
    }

    @Test
    fun aReasonReadsAsOneLine() {
        val e = JSONObject().put("who", "Ian").put("zone", "downstairs").put("reason", "too_cold")
        assertEquals("Ian · Downstairs · too cold", heatingReasonLine(e))
        assertEquals("Someone · Upstairs · just checking", heatingReasonLine(JSONObject().put("zone", "upstairs").put("reason", "just_checking")))
    }
}
