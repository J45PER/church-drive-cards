package com.churchdrive.app.ha

import org.json.JSONObject

data class EntityState(
    val entityId: String,
    val state: String,
    val attributes: JSONObject,
    /** When the state last changed (ISO 8601), as Home Assistant sends it. */
    val lastChanged: String? = null,
) {
    val friendlyName: String
        get() = attributes.optString("friendly_name", entityId)

    val available: Boolean get() = state != "unavailable" && state != "unknown"

    /** A numeric attribute, or null when it's missing. */
    fun num(attr: String): Double? =
        if (attributes.has(attr) && !attributes.isNull(attr)) attributes.optDouble(attr).takeIf { !it.isNaN() } else null

    fun str(attr: String): String? =
        if (attributes.has(attr) && !attributes.isNull(attr)) attributes.optString(attr) else null

    /** Whether a light can be dimmed: it declares any colour mode other than plain on/off. */
    fun dimmable(): Boolean {
        val modes = attributes.optJSONArray("supported_color_modes")
        return if (modes != null) (0 until modes.length()).any { modes.getString(it) != "onoff" }
        else num("brightness") != null
    }

    /** A light's live colour as [r, g, b], when it reports one. */
    fun rgb(): IntArray? = attributes.optJSONArray("rgb_color")?.takeIf { it.length() == 3 }
        ?.let { intArrayOf(it.getInt(0), it.getInt(1), it.getInt(2)) }

    fun options(): List<String> =
        attributes.optJSONArray("options")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()

    companion object {
        fun fromJson(o: JSONObject) = EntityState(
            entityId = o.getString("entity_id"),
            state = o.optString("state", "unknown"),
            attributes = o.optJSONObject("attributes") ?: JSONObject(),
            lastChanged = o.optString("last_changed").takeIf { it.isNotBlank() },
        )
    }
}

enum class ConnectionState { Disconnected, Connecting, Connected, AuthFailed }

/** A service call: domain, service, target entity, extra data. */
typealias CallService = (domain: String, service: String, entityId: String, data: JSONObject) -> Unit

fun data(vararg pairs: Pair<String, Any>): JSONObject = JSONObject().apply { pairs.forEach { put(it.first, it.second) } }

/**
 * A text value, or null when it's missing, JSON null or blank. (org.json's own `optString` gives the text "null"
 * for a JSON null, which is how a name of `null` once showed up on screen.)
 */
fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

/**
 * A room or zone of lights (Hue's, which list their lights in `entity_id`) is on while the bridge says so, and the bridge counts a light that has gone
 * unreachable as on, as it was when it last answered: a lamp left unplugged held its room on for days. Here a group whose reachable lights are all off
 * reads off, as long as some of its lights are unreachable. A group whose lights are all unreachable is left as it is, and so is everything else.
 */
fun withReachableGroups(entities: Map<String, EntityState>): Map<String, EntityState> {
    var out: MutableMap<String, EntityState>? = null
    for ((id, e) in entities) {
        if (e.state != "on" || !id.startsWith("light.")) continue
        val ids = e.attributes.optJSONArray("entity_id") ?: continue
        val members = (0 until ids.length()).map { ids.optString(it) }.filter { it.startsWith("light.") }.mapNotNull { entities[it] }
        val reachable = members.filter { it.available }
        if (reachable.isEmpty() || reachable.size == members.size || reachable.any { it.state == "on" }) continue
        if (out == null) out = entities.toMutableMap()
        out[id] = e.copy(state = "off")
    }
    return out ?: entities
}

