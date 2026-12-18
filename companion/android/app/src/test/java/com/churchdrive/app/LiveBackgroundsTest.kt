package com.churchdrive.app

import androidx.compose.ui.graphics.Color
import com.churchdrive.app.ui.BackgroundSetting
import com.churchdrive.app.ui.LiveBackgrounds
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.backgroundWash
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBackgroundsTest {
    @After fun forget() = LiveBackgrounds.clearForTest()

    private val file = """{"designs":[{"id":"drift","name":"Drift","phone":{"w":200,"h":412,"shapes":[["M0 0L10 0L10 10Z",0.2]]},"wide":{"w":640,"h":360,"shapes":[["M0 0L10 0L10 10Z",0.2]]}}]}"""

    @Test fun designsAreParsed() {
        assertTrue(LiveBackgrounds.useForTest(file))
        val d = LiveBackgrounds.designs.value.single()
        assertEquals("Drift", d.name)
        assertEquals(640f, d.wide.w)
    }

    @Test fun badFilesAreIgnored() {
        assertFalse(LiveBackgrounds.useForTest("""{"designs":[]}"""))
        assertFalse(LiveBackgrounds.useForTest("not json"))
    }

    @Test fun settingParsesAndClamps() {
        val s = BackgroundSetting.parse(JSONObject("""{"design":"tide","source":"sample","sample":"red","colour":99,"strength":1,"level":99,"person":"jamie"}"""))!!
        assertEquals(40, s.colour)
        assertEquals(4, s.strength)
        assertEquals(10, s.level)
        assertNull(BackgroundSetting.parse(JSONObject("""{"error":1}""")))
    }

    @Test fun offMeansNoDesignAndNoColour() {
        assertTrue(BackgroundSetting(design = "none", source = "none").off)
        assertFalse(BackgroundSetting(design = "none", source = "page").off)
        assertFalse(BackgroundSetting(design = "tide", source = "none").off)
    }

    @Test fun washFollowsTheSource() {
        assertEquals(emptyList<Color>(), backgroundWash(BackgroundSetting(source = "none"), null))
        assertEquals(1, backgroundWash(BackgroundSetting(source = "sample", sample = "red"), null).size)
        assertEquals(3, backgroundWash(BackgroundSetting(source = "page"), Tone.Agenda).size)
        // The page colours follow the page's tone: Lights and Agenda are not the same wash.
        assertTrue(backgroundWash(BackgroundSetting(source = "page"), Tone.Lights) != backgroundWash(BackgroundSetting(source = "page"), Tone.Agenda))
    }

    @Test fun theWalkthroughShowsOnlyWhenTheHouseSaysItIsNotDone() {
        // An older house doesn't send the field, so nothing is shown; the new house sends false until the walkthrough is done or skipped.
        assertTrue(BackgroundSetting.parse(JSONObject("""{"design":"tide"}"""))!!.walkthroughSeen)
        assertFalse(BackgroundSetting.parse(JSONObject("""{"design":"none","walkthrough_seen":false}"""))!!.walkthroughSeen)
        assertTrue(BackgroundSetting.parse(JSONObject("""{"design":"none","walkthrough_seen":true}"""))!!.walkthroughSeen)
        assertFalse(BackgroundSetting(walkthroughSeen = false).toJson().getBoolean("walkthrough_seen"))
    }
}
