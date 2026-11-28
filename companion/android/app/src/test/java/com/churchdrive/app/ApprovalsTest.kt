package com.churchdrive.app

import com.churchdrive.app.ui.ApprovalStatus
import com.churchdrive.app.ui.ApprovalWords
import com.churchdrive.app.ui.APPROVAL_DOMAINS
import com.churchdrive.app.ui.describeChange
import com.churchdrive.app.ui.parseApprovals
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApprovalsTest {
    @Test
    fun theHousesListIsRead() {
        val result = JSONObject("""{"requests":[{"id":3,"person":"person.ian","person_name":"Ian","text":"Upstairs heating to 23°","status":"pending","expires":1000.5}],"admin":true}""")
        val list = parseApprovals(result)!!
        assertEquals(1, list.size)
        assertEquals(3, list[0].id)
        assertEquals("Ian", list[0].personName)
        assertEquals(ApprovalStatus.PENDING, list[0].status)
        assertNull(parseApprovals(null))
        assertEquals(0, parseApprovals(JSONObject("""{"requests":[]}"""))!!.size)
    }

    @Test
    fun changesAreDescribedAsTheHouseDescribesThem() {
        assertEquals("Upstairs heating to 23°", describeChange("Upstairs heating", "set_temperature", JSONObject().put("temperature", 23.0)))
        assertEquals("Upstairs heating to 19.5°", describeChange("Upstairs heating", "set_temperature", JSONObject().put("temperature", 19.5)))
        assertEquals("Upstairs to Eco", describeChange("Upstairs", "set_preset_mode", JSONObject().put("preset_mode", "eco")))
        assertEquals("Purifier to Turbo", describeChange("Purifier", "set_preset_mode", JSONObject().put("preset_mode", "turbo")))
        assertEquals("Bedroom fan to 66%", describeChange("Bedroom fan", "set_percentage", JSONObject().put("percentage", 66)))
        assertEquals("Bedroom fan off", describeChange("Bedroom fan", "turn_off", JSONObject()))
    }

    @Test
    fun theWordsArePlainAndSayAdminNotAName() {
        assertEquals("You are currently away and require Admin approval to change Upstairs heating to 23°.", ApprovalWords.ask("Upstairs heating to 23°"))
        assertEquals("Admin approval requested: Upstairs heating to 23°.", ApprovalWords.waiting("Upstairs heating to 23°"))
        assertEquals("Admin denied: Upstairs heating to 23°. No change made.", ApprovalWords.denied("Upstairs heating to 23°"))
        assertEquals("Ian is away and requests to change Upstairs heating to 23°.", ApprovalWords.admin("Ian", "Upstairs heating to 23°"))
    }

    @Test
    fun theControlsChecked() {
        assertTrue("climate" in APPROVAL_DOMAINS && "fan" in APPROVAL_DOMAINS)
        assertTrue("media_player" !in APPROVAL_DOMAINS)
    }
}
