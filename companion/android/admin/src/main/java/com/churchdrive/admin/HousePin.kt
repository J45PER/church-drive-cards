package com.churchdrive.admin

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The house PIN's hash, as the entrance panel's card reads it from `input_text.house_pin_hash`.
 *
 * Never the PIN itself: `pbkdf2-sha256$<iterations>$<salt hex>$<hash hex>`, the hash being PBKDF2-HMAC-SHA256 of the PIN (UTF-8) with a
 * 16 byte random salt, 250000 iterations, 32 bytes, in lower case hex. The Home Assistant side has the same format in `panel_logic.py`
 * (`hash_pin`, `verify_pin`), and both are tested against the same strings.
 */
object HousePin {
    val ENTITY: String get() = com.churchdrive.app.ha.LiveEntities.id("house_pin_hash", "input_text.house_pin_hash")
    const val DIGITS = 6
    const val ITERATIONS = 250_000
    private const val PREFIX = "pbkdf2-sha256"
    private const val SALT_BYTES = 16
    private const val KEY_BYTES = 32
    private val FORMAT = Regex("^$PREFIX\\$(\\d{1,9})\\$([0-9a-f]{32})\\$([0-9a-f]{${KEY_BYTES * 2}})$")

    /** Exactly six digits (ASCII only). */
    fun isValid(pin: String): Boolean = pin.length == DIGITS && pin.all { it in '0'..'9' }

    /** Whether Home Assistant holds a hash in the right format (an empty helper, "unknown" or anything typed by hand is not). */
    fun isSet(stored: String?): Boolean = stored != null && FORMAT.matches(stored)

    fun hash(pin: String, salt: ByteArray = newSalt(), iterations: Int = ITERATIONS): String {
        require(isValid(pin)) { "A house PIN is six digits" }
        return "$PREFIX$$iterations$${salt.toHex()}$${derive(pin, salt, iterations, KEY_BYTES).toHex()}"
    }

    fun verify(pin: String, stored: String?): Boolean {
        val m = stored?.let { FORMAT.matchEntire(it) } ?: return false
        val iterations = m.groupValues[1].toInt()
        if (iterations <= 0 || !isValid(pin)) return false
        val expected = m.groupValues[3].hexToBytes()
        return MessageDigest.isEqual(derive(pin, m.groupValues[2].hexToBytes(), iterations, expected.size), expected)
    }

    private fun newSalt() = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    private fun derive(pin: String, salt: ByteArray, iterations: Int, bytes: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(), salt, iterations, bytes * 8)).encoded

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    private fun String.hexToBytes() = ByteArray(length / 2) { substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
