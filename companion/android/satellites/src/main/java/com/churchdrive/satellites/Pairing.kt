package com.churchdrive.satellites

/**
 * What a satellite's or panel's QR code says. A code is "S" (satellite) or "P" (panel) and five digits; older software shows six digits.
 * The kinds:
 *  - a screen: `clive://pair?d=<device name>&t=<code>`. The code is only there for the person to check against the one on the screen;
 *    it is never the encryption key.
 *  - a sticker: `clive://pair?id=RND1-000123-4&d=<device name>&k=<its own API key>` (satellite/tools/make_device.py). There is no screen to check
 *    against, so the person checks the ID on the sticker, and the satellite's own key is in the code, so there is no shared key to type.
 *  - a wall panel (the entrance panel): `clive://pair?kind=panel&d=<panel id>&t=<code>`. It has no Wi-Fi to send (it is already on the
 *    network and signed in to Home Assistant): the app only gives Home Assistant the code, on the Panels tab.
 *  - a room panel (the small wall panel): `clive://pair?kind=room&d=<device name>&t=<code>`. A new one may need the Wi-Fi sending
 *    over Bluetooth first; then Home Assistant is given the code and the room.
 */
data class PairCode(val device: String, val code: String, val id: DeviceId? = null, val key: String? = null, val panel: Boolean = false, val room: Boolean = false) {
    /** "S48 291", as the screen shows it. Empty for a sticker. */
    val spaced: String get() = if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

    /** What the person checks against the satellite: the code on its screen, or the ID on its sticker. */
    val shown: String get() = if (code.isNotEmpty()) spaced else id?.text ?: device

    companion object {
        fun parse(text: String?): PairCode? {
            val t = text?.trim() ?: return null
            if (!t.startsWith("clive://pair?")) return null
            val query = t.substringAfter('?').split('&').mapNotNull { part ->
                val i = part.indexOf('=')
                if (i <= 0) null else part.substring(0, i) to java.net.URLDecoder.decode(part.substring(i + 1), "UTF-8")
            }.toMap()
            if (query["kind"] == "panel") {
                val panelCode = query["t"]?.takeIf { com.churchdrive.app.ui.PanelsData.isCode(it) && it[0] != 'S' } ?: return null
                val panelId = query["d"]?.let { com.churchdrive.app.ui.PanelsData.idFor(it) } ?: return null
                return PairCode(panelId, panelCode, panel = true)
            }
            if (query["kind"] == "room") {
                val roomCode = query["t"]?.takeIf { com.churchdrive.app.ui.PanelsData.isCode(it) && it[0] != 'S' } ?: return null
                val device = query["d"]?.takeIf { it.isNotBlank() } ?: return null
                return PairCode(device, roomCode, room = true)
            }
            val id = query["id"]?.let { DeviceId.parse(it) ?: return null }
            val device = (query["d"] ?: id?.deviceName)?.takeIf { it.isNotBlank() } ?: return null
            val key = query["k"]?.takeIf { it.length in 40..48 }
            val code = query["t"]?.takeIf { Regex("S\\d{5}|\\d{4,8}").matches(it) }
            // A sticker has no screen code but carries its key; a screen has a code and no key.
            if (code == null && (key == null || id == null)) return null
            return PairCode(device, code ?: "", id, key)
        }
    }
}

/** The Improv Wi-Fi protocol's packets over Bluetooth (https://www.improv-wifi.com/ble/), as plain bytes so they can be tested. */
object Improv {
    const val SERVICE = "00467768-6228-2272-4663-277478268000"
    const val CURRENT_STATE = "00467768-6228-2272-4663-277478268001"
    const val ERROR_STATE = "00467768-6228-2272-4663-277478268002"
    const val RPC_COMMAND = "00467768-6228-2272-4663-277478268003"
    const val RPC_RESULT = "00467768-6228-2272-4663-277478268004"

    const val STATE_AUTHORIZATION_REQUIRED = 0x01
    const val STATE_AUTHORIZED = 0x02
    const val STATE_PROVISIONING = 0x03
    const val STATE_PROVISIONED = 0x04

    fun errorText(code: Int): String? = when (code) {
        0x00 -> null
        0x01 -> "The satellite didn't understand the message. Try again."
        0x02 -> "Firmware too old."
        0x03 -> "Couldn't join that Wi-Fi. Check the name and password."
        0x04 -> "The satellite isn't accepting Wi-Fi right now. Open Settings > Pair or reset on it so the code is showing, or hold its button for 3 seconds until it chimes if it has no screen."
        else -> "The satellite reported an error ($code)."
    }

    /** The "send Wi-Fi settings" command: command 1, then the length, the network name and the password, then a checksum of all of it. */
    fun wifiCommand(ssid: String, password: String): ByteArray {
        val s = ssid.toByteArray(Charsets.UTF_8)
        val p = password.toByteArray(Charsets.UTF_8)
        require(s.size in 1..255 && p.size <= 255) { "Wi-Fi name or password too long" }
        val data = byteArrayOf(s.size.toByte()) + s + byteArrayOf(p.size.toByte()) + p
        val body = byteArrayOf(0x01, data.size.toByte()) + data
        return body + checksum(body)
    }

    fun checksum(bytes: ByteArray): Byte = (bytes.sumOf { it.toInt() and 0xFF } and 0xFF).toByte()

    /** The strings in a result packet (for Wi-Fi settings: the address to visit next, if any), or null if the packet is damaged. */
    fun resultStrings(packet: ByteArray): List<String>? {
        if (packet.size < 3) return null
        val length = packet[1].toInt() and 0xFF
        if (packet.size < length + 3) return null
        if (checksum(packet.copyOfRange(0, length + 2)) != packet[length + 2]) return null
        val out = mutableListOf<String>()
        var i = 2
        while (i < length + 2) {
            val n = packet[i].toInt() and 0xFF
            if (i + 1 + n > length + 2) return null
            out += String(packet, i + 1, n, Charsets.UTF_8)
            i += 1 + n
        }
        return out
    }
}
