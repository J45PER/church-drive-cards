package com.churchdrive.app

import com.churchdrive.app.ui.LiveLogos
import com.churchdrive.app.ui.carMake
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Logos and make names Home Assistant serves (design/clive/logos.json) are used without an app update, over the built-in ones. */
class LiveLogosTest {
    @After fun forget() = LiveLogos.clearForTest()

    @Test fun theShippedFileIsUnderstood() {
        val text = File("../../../design/clive/logos.json").readText()
        val served = LiveLogos.parse(text)!!
        assertTrue(served.own.containsKey("vauxhall"))
        assertEquals("Vauxhall", served.carMakes["astra"])
    }

    @Test fun aServedMakeBeatsTheBuiltInListAndAnOldHouseChangesNothing() {
        assertEquals("Vauxhall", carMake("Astra GSe"))
        assertEquals("Volkswagen", carMake("Volkswagen ID.5"))
        assertTrue(LiveLogos.useForTest("""{"car_makes":{"Zafira":"Vauxhall"},"own":{"newmake":"M0 0 L1 1"}}"""))
        assertEquals("Vauxhall", carMake("Zafira Life"))
        assertEquals("M0 0 L1 1", LiveLogos.own["newmake"])
    }

    @Test fun somethingThatIsNotALogosFileIsIgnored() {
        assertNull(LiveLogos.parse("""{"format":1}"""))
        assertEquals(false, LiveLogos.useForTest("""not json"""))
        assertEquals(emptyMap<String, String>(), LiveLogos.own)
    }
}
