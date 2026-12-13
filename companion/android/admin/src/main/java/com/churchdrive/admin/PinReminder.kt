package com.churchdrive.admin

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The house PIN reminder: the PIN encrypted (AES-256-GCM) on the phone that set it and written to `input_text.house_pin_reminder` as
 * `aesgcm$<iv base64>$<ciphertext base64>`. The key is not in an entity: any administrator's phone fetches it from Home Assistant
 * (`church_drive/pin/key`, administrators only) when it needs to show the PIN, and forgets it again. Home Assistant's states, history
 * and logbook only ever hold the encrypted text.
 */
object PinReminder {
    val ENTITY: String get() = com.churchdrive.app.ha.LiveEntities.id("house_pin_reminder", "input_text.house_pin_reminder")
    const val KEY_COMMAND = "church_drive/pin/key"
    const val SHOW_SECONDS = 15
    private const val PREFIX = "aesgcm"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val SHAPE = Regex("^aesgcm\\$[A-Za-z0-9+/=]+\\$[A-Za-z0-9+/=]+$")

    private fun key(base64Key: String): SecretKeySpec {
        val raw = Base64.getDecoder().decode(base64Key)
        require(raw.size == 32) { "key must be 32 bytes" }
        return SecretKeySpec(raw, "AES")
    }

    fun encrypt(pin: String, base64Key: String, iv: ByteArray = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(base64Key), GCMParameterSpec(TAG_BITS, iv))
        val ct = c.doFinal(pin.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return PREFIX + "$" + b64.encodeToString(iv) + "$" + b64.encodeToString(ct)
    }

    /** The PIN, or null when there is no reminder, it isn't in this format, the key is wrong or it was changed. */
    fun decrypt(stored: String?, base64Key: String): String? {
        if (stored == null || !SHAPE.matches(stored)) return null
        val parts = stored.split("$")
        return runCatching {
            val d = Base64.getDecoder()
            val iv = d.decode(parts[1])
            if (iv.size != IV_BYTES) return@runCatching null
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(base64Key), GCMParameterSpec(TAG_BITS, iv))
            String(c.doFinal(d.decode(parts[2])), Charsets.UTF_8).takeIf { HousePin.isValid(it) }
        }.getOrNull()
    }

    /** Whether Home Assistant holds a reminder in the right shape (it may not open with this key, though). */
    fun isSet(stored: String?): Boolean = stored != null && SHAPE.matches(stored)

    /** What to show: six dots, or the PIN. */
    fun masked(shown: String?): String = shown ?: "••••••"
}
