package com.churchdrive.app

import com.churchdrive.app.house.HouseLink
import com.churchdrive.app.house.LinkLevel
import com.churchdrive.app.house.LinkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseLinkTest {
    private val time: (Long) -> String = { "11:41" }

    @Test
    fun listeningIsGoodAndSaysSince() {
        val (level, text) = HouseLink.words(LinkState.Listening(0), time)
        assertEquals(LinkLevel.Good, level)
        assertEquals("Connected. Listening for the house since 11:41.", text)
    }

    @Test
    fun refusedGivesTheHousesReasonInPlainWords() {
        val (level, text) = HouseLink.words(LinkState.Refused("not_found"), time)
        assertEquals(LinkLevel.Bad, level)
        assertEquals("Connected, but the house did not accept the push channel: not found. Tap to try again.", text)
        assertTrue(HouseLink.words(LinkState.Refused(null), time).second.endsWith("push channel. Tap to try again."))
    }

    @Test
    fun downAndSignedOutAndOff() {
        assertEquals(LinkLevel.Warn, HouseLink.words(LinkState.Down, time).first)
        assertEquals(LinkLevel.Bad, HouseLink.words(LinkState.SignedOut, time).first)
        assertEquals(LinkLevel.Quiet, HouseLink.words(LinkState.Off, time).first)
    }
}
