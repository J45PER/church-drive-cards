package com.churchdrive.admin

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinReminderTest {
    private val key = Base64.getEncoder().encodeToString(ByteArray(32) { it.toByte() })
    private val other = Base64.getEncoder().encodeToString(ByteArray(32) { (it + 1).toByte() })

    @Test fun roundTrips() {
        val s = PinReminder.encrypt("123456", key)
        assertTrue(PinReminder.isSet(s))
        assertEquals("123456", PinReminder.decrypt(s, key))
    }

    @Test fun theStoredTextNeverHoldsThePin() = assertFalse(PinReminder.encrypt("123456", key).contains("123456"))

    @Test fun eachSaveIsDifferent() = assertNotEquals(PinReminder.encrypt("123456", key), PinReminder.encrypt("123456", key))

    @Test fun theWrongKeyOrTamperingOpensNothing() {
        val s = PinReminder.encrypt("123456", key)
        assertNull(PinReminder.decrypt(s, other))
        val parts = s.split("$")
        val flipped = Base64.getDecoder().decode(parts[2]).also { it[0] = (it[0].toInt() xor 1).toByte() }
        assertNull(PinReminder.decrypt(parts[0] + "$" + parts[1] + "$" + Base64.getEncoder().encodeToString(flipped), key))
    }

    @Test fun noReminderOrJunkIsNull() {
        for (bad in listOf(null, "", "unknown", "aesgcm$", "aesgcm\$a\$b", "pbkdf2-sha256\$1\$a\$b")) assertNull(PinReminder.decrypt(bad, key))
        assertFalse(PinReminder.isSet("unknown"))
        assertFalse(PinReminder.isSet(null))
    }

    @Test fun maskedShowsDotsUntilShown() {
        assertEquals("••••••", PinReminder.masked(null))
        assertEquals("123456", PinReminder.masked("123456"))
    }
}
