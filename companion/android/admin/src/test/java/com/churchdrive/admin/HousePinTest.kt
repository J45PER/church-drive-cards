package com.churchdrive.admin

import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HousePinTest {
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    @Test fun pbkdf2VectorMatchesTheEntrancePanelsCard() {
        // password / salt / 1 iteration: the vector in EntrancePin.kt's test (the Entrance card) and in test/panel_logic_test.py.
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec("password".toCharArray(), "salt".toByteArray(), 1, 256)).encoded
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", hex(key))
    }

    @Test fun sameStringAsHomeAssistantsPythonForAKnownSalt() {
        val salt = ByteArray(16) { it.toByte() }
        assertEquals(
            "pbkdf2-sha256\$1000\$000102030405060708090a0b0c0d0e0f\$6e3849111be8d3070634220666e93c55dbfd75e923f34d35716805464c0a7eaf",
            HousePin.hash("123456", salt, 1000),
        )
    }

    @Test fun formatOfARealHash() {
        val h = HousePin.hash("482916")
        val parts = h.split("$")
        assertEquals(listOf("pbkdf2-sha256", "250000"), parts.take(2))
        assertEquals(32, parts[2].length)
        assertEquals(64, parts[3].length)
        assertEquals(h, h.lowercase())
        assertTrue(h.length <= 255)
        assertTrue(HousePin.isSet(h))
    }

    @Test fun saltsDiffer() = assertNotEquals(HousePin.hash("123456"), HousePin.hash("123456"))

    @Test fun verify() {
        val h = HousePin.hash("482916", iterations = 1000)
        assertTrue(HousePin.verify("482916", h))
        assertFalse(HousePin.verify("482917", h))
        assertFalse(HousePin.verify("48291", h))
        assertFalse(HousePin.verify("482916", ""))
        assertFalse(HousePin.verify("482916", null))
        assertFalse(HousePin.verify("482916", "pbkdf2-sha256\$0\$${"0".repeat(32)}\$${"0".repeat(64)}"))
    }

    @Test fun onlySixAsciiDigits() {
        assertTrue(HousePin.isValid("000000"))
        listOf("", "12345", "1234567", "12345a", " 12345", "١٢٣٤٥٦").forEach { assertFalse(it, HousePin.isValid(it)) }
    }

    @Test fun isSetNeedsTheExactFormat() {
        assertFalse(HousePin.isSet(null))
        assertFalse(HousePin.isSet("unknown"))
        assertFalse(HousePin.isSet(""))
        assertFalse(HousePin.isSet("PBKDF2-SHA256\$1000\$${"0".repeat(32)}\$${"0".repeat(64)}"))
        assertTrue(HousePin.isSet("pbkdf2-sha256\$1000\$${"0".repeat(32)}\$${"0".repeat(64)}"))
    }

    @Test fun equalDigestsCompareEqual() = assertTrue(MessageDigest.isEqual(byteArrayOf(1, 2), byteArrayOf(1, 2)))
}
