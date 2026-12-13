package com.churchdrive.app

import com.churchdrive.app.ui.CdIcons
import com.churchdrive.app.ui.LiveIcons
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveIconsTest {
    private val text = File("../../../custom_components/church_drive/frontend/clive/icons.json").readText()

    @After fun reset() = LiveIcons.clearForTest()

    @Test
    fun everyServedHouseIconIsUnderstood() {
        val icons = JSONObject(text).getJSONObject("icons")
        val cd = icons.keys().asSequence().filter { it.startsWith("cd:") }.toList()
        val parsed = LiveIcons.parse(text)
        assertEquals("every served cd: icon has plain filled paths", cd.map { it.removePrefix("cd:") }.sorted(), parsed.keys.sorted())
        assertTrue(parsed.size > 300)
    }

    @Test
    fun markupWithAScaleAndAnOpacityKeepsBoth() {
        val one = LiveIcons.parseMarkup("<g transform='translate(100 100) scale(1.2391) translate(-100 -100)' opacity='0.50'><path fill-rule='evenodd' d='M0,0 L1,1 Z'/></g><path fill-rule='evenodd' d='M2,2 Z'/>")!!
        assertEquals(2, one.size)
        assertEquals(1.2391f, one[0].scale, 0f)
        assertEquals(0.5f, one[0].alpha, 0f)
        assertEquals(1f, one[1].scale, 0f)
        assertNull("a circle or a stroke is not understood", LiveIcons.parseMarkup("<circle cx='1' cy='1' r='1'/>"))
    }

    @Test
    fun servedDrawingsWinAndCompiledOnesStayForOtherNames() {
        val compiledFan = CdIcons.icons.getValue("fan-off")
        assertTrue(LiveIcons.useForTest(text))
        assertNotEquals("the served fan-off is used", compiledFan.map { it.d }, CdIcons.icons.getValue("fan-off").map { it.d })
        assertTrue("a name only the apps have is kept", CdIcons.icons.containsKey("battery-10") && CdIcons.icons.containsKey("chat"))
        assertTrue("a name only the house serves is added", CdIcons.icons.containsKey("paw"))
    }

    @Test
    fun anUnreadableFileChangesNothing() {
        assertEquals(false, LiveIcons.useForTest("not json"))
        assertEquals(false, LiveIcons.useForTest("""{"icons":{}}"""))
        assertTrue(LiveIcons.served.isEmpty())
    }
}
