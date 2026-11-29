package com.churchdrive.app

import com.churchdrive.app.ui.LibraryScene
import com.churchdrive.app.ui.sceneSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class SceneManagerTest {
    private fun scene(custom: Boolean, pct: Int?, dynamic: Boolean = false) =
        LibraryScene("k", "Late glow", listOf(0xFFFF8A2B.toInt()), null, null, null, dynamic, custom, pct)

    @Test
    fun theLineUnderASceneShowsItsDefaultBrightness() {
        assertEquals("25%", sceneSummary(scene(true, 25)))
        assertEquals("100% · Animated", sceneSummary(scene(true, 100, true)))
        assertEquals("56% · Built in", sceneSummary(scene(false, 56)))
        assertEquals("Built in", sceneSummary(scene(false, null)))
    }
}

class SceneLookTest {
    private fun looks(json: String) = com.churchdrive.app.ui.SceneLooks.parse(org.json.JSONObject(json), null)

    @Test
    fun aChosenIconAndInkWinOverTheDefaults() {
        val l = looks("""{"scenes":[
            {"key":"bright","name":"Bright","custom":false,"hex":["#ffd9a0"],"icon":"cd:bulb-lit","look_icon":"cd:sun","ink":"white"},
            {"key":"relax","name":"Relax","custom":false,"hex":["#ffb066"]}]}""")
        assertEquals("cd:sun", l.icon("bright", "Bright"))
        assertEquals(false, l.darkInk("bright", "Bright"))
        assertEquals(null, l.darkInk("relax", "Relax"))
    }

    @Test
    fun aDraftCarriesItsIconAndInkToTheHouse() {
        val body = com.churchdrive.app.ui.sceneSaveBody(
            com.churchdrive.app.ui.SceneDraft(null, "Late glow", listOf("#ff8a2b"), 25, false, "cd:moon", "black"),
        ).getJSONObject("scene")
        assertEquals("cd:moon", body.getString("icon"))
        assertEquals("black", body.getString("ink"))
        val auto = com.churchdrive.app.ui.sceneSaveBody(com.churchdrive.app.ui.SceneDraft(null, "x", listOf("#ffffff"), 50, false)).getJSONObject("scene")
        assertEquals(false, auto.has("ink"))
        assertEquals(false, auto.has("icon"))
    }

    @Test
    fun theIconColourIsChosenOrWorkedOut() {
        assertEquals(true, com.churchdrive.app.ui.darkInkFor("black", listOf("#101010")))
        assertEquals(false, com.churchdrive.app.ui.darkInkFor("white", listOf("#ffffff")))
        assertEquals(true, com.churchdrive.app.ui.darkInkFor("auto", listOf("#ffffff")))
        assertEquals(false, com.churchdrive.app.ui.darkInkFor("auto", listOf("#101010")))
    }
}
