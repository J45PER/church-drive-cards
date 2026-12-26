package com.churchdrive.satellites

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingTest {
    @Test fun readsTheQrCode() {
        val c = PairCode.parse("clive://pair?d=clive-round&t=482913")!!
        assertEquals("clive-round", c.device)
        assertEquals("482913", c.code)
        assertEquals("482 913", c.spaced)
    }

    @Test fun readsLetterCodes() {
        assertEquals("S48 291", PairCode.parse("clive://pair?d=clive-round&t=S48291")!!.spaced)
        assertEquals(true, PairCode.parse("clive://pair?kind=room&d=clive-panel&t=P48291")!!.room)
        assertEquals(true, PairCode.parse("clive://pair?kind=panel&d=entrance&t=P48291")!!.panel)
        assertNull(PairCode.parse("clive://pair?kind=room&d=clive-panel&t=S48291"))
        assertNull(PairCode.parse("clive://pair?d=clive-round&t=P48291"))
    }

    @Test fun refusesOtherCodes() {
        assertNull(PairCode.parse(null))
        assertNull(PairCode.parse("https://example.com"))
        assertNull(PairCode.parse("clive://pair?d=&t=482913"))
        assertNull(PairCode.parse("clive://pair?d=box&t=12ab56"))
        assertNull(PairCode.parse("clive://pair?d=box"))
    }

    @Test fun buildsTheWifiCommandWithItsChecksum() {
        val p = Improv.wifiCommand("ab", "cd")
        // command 1, length 6, then 2 "ab" 2 "cd", then the sum of everything before it
        val body = byteArrayOf(0x01, 0x06, 0x02, 'a'.code.toByte(), 'b'.code.toByte(), 0x02, 'c'.code.toByte(), 'd'.code.toByte())
        assertArrayEquals(body + Improv.checksum(body), p)
        assertEquals(((1 + 6 + 2 + 97 + 98 + 2 + 99 + 100) and 0xFF).toByte(), p.last())
    }

    @Test fun readsTheResultStrings() {
        val body = byteArrayOf(0x01, 0x05, 0x04, 'h'.code.toByte(), 't'.code.toByte(), 't'.code.toByte(), 'p'.code.toByte())
        assertEquals(listOf("http"), Improv.resultStrings(body + Improv.checksum(body)))
        assertNull(Improv.resultStrings(body + 0x00))
        assertNull(Improv.resultStrings(byteArrayOf(0x01)))
    }

    @Test fun explainsErrors() {
        assertNull(Improv.errorText(0))
        assertEquals(true, Improv.errorText(0x03)!!.contains("Wi-Fi"))
        assertEquals(true, Improv.errorText(0x04)!!.contains("Pair or reset"))
    }

    @Test fun aWallPanelCodeIsOnlyAPanelCode() {
        val p = PairCode.parse("clive://pair?kind=panel&d=Entrance%20panel&t=482913")!!
        assertEquals(true, p.panel)
        assertEquals("entrance", p.device)
        assertEquals("482913", p.code)
        // Not a satellite's code: no Wi-Fi, no key, no ID.
        assertNull(p.key)
        assertNull(p.id)
        assertEquals(false, PairCode.parse("clive://pair?d=clive-round&t=482913")!!.panel)
    }

    @Test fun aBadPanelCodeIsRefused() {
        assertNull(PairCode.parse("clive://pair?kind=panel&d=entrance"))
        assertNull(PairCode.parse("clive://pair?kind=panel&d=entrance&t=12345"))
        assertNull(PairCode.parse("clive://pair?kind=panel&d=entrance&t=12345a"))
        assertNull(PairCode.parse("clive://pair?kind=panel&d=123&t=482913"))
        assertNull(PairCode.parse("clive://pair?kind=panel&t=482913"))
    }

    @Test fun aRoomPanelsCode() {
        val p = PairCode.parse("clive://pair?kind=room&d=clive-panel-a1b2c3&t=482913")!!
        assertEquals("clive-panel-a1b2c3", p.device)
        assertEquals("482 913", p.spaced)
        assertEquals(true, p.room)
        assertEquals(false, p.panel)
        assertNull(PairCode.parse("clive://pair?kind=room&d=clive-panel&t=12345"))
        assertNull(PairCode.parse("clive://pair?kind=room&t=482913"))
    }
}
