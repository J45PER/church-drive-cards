package com.churchdrive.app.ui

import org.json.JSONArray
import org.json.JSONObject

/**
 * One card on a room panel's Home page: a light slider or a device's health line (one row), or the airer, a fan or heating (two rows).
 * [icon] is a device line's icon key and [group] what Add entities lists it under; Home Assistant gives both and neither is saved.
 */
data class RoomCard(val type: String, val name: String = "", val lights: List<String> = emptyList(), val entity: String = "", val icon: String = "", val group: String = "")

data class RoomPanel(
    val id: String, val name: String, val area: String, val colour: String, val items: List<RoomCard>,
    val brightness: Int, val idleSeconds: Int, val nightDim: Boolean, val nightFrom: String, val nightTo: String,
    val alerts: Map<String, Boolean>, val scenes: List<String>,
)

data class RoomColour(val name: String, val hex: String, val builtin: Boolean)

data class RoomPanelList(val panels: List<RoomPanel>, val colours: List<RoomColour>)

/** What a panel in one room can show. */
data class RoomOffer(val lights: List<Pair<String, String>>, val cards: List<RoomCard>)

/** The rules behind the room panel pages (kept apart from the screen so they can be tested). Home Assistant checks everything again. */
object RoomPanelsData {
    /** What to tell the person when Home Assistant wouldn't pair a room panel (its error code). */
    fun pairError(code: String?): String = when (code) {
        "wrong_code" -> "No panel is showing that code. Check the code on its screen."
        "no_panel" -> "No panel showing a code is on the Wi-Fi yet. If it's new, send it the Wi-Fi, give it a moment and try again."
        "locked" -> "Too many wrong codes. Wait five minutes and try again."
        "unknown_command" -> "Update Clive in Home Assistant first: it can't pair room panels yet."
        "unauthorized" -> "Only an administrator can add a room panel."
        else -> "The house didn't pair it" + (code?.let { " ($it)" } ?: "") + "."
    }

    /** The `room_panels/pair` command's fields. An empty name lets Home Assistant call it after the room. */
    fun pairFields(code: String, name: String, area: String, colour: String): JSONObject =
        JSONObject().put("code", code).put("name", name.trim()).put("area", area).put("colour", colour)

    const val PageRows = 4
    const val MaxScenes = 9

    fun rows(card: RoomCard) = if (card.type == "slider" || card.type == "device") 1 else 2

    /** The icon a card that isn't a slider is shown with. */
    fun icon(card: RoomCard): String = when (card.type) {
        "airer" -> "cd:airer"
        "climate" -> "cd:thermostat"
        "device" -> when (card.icon) {
            "eero" -> "phu:eero"
            "aqara" -> "phu:aqara"
            "hue" -> "phu:hue-only"
            "ha" -> "si:homeassistant"
            "net" -> "cd:device-network"
            else -> "cd:device-server"
        }
        else -> "mdi:fan"
    }

    /** What Add entities' drop-down offers for a room, in this order. */
    fun groups(offer: RoomOffer): List<String> =
        listOfNotNull("Lights".takeIf { offer.lights.isNotEmpty() }) + listOf("Cleaning", "Climate", "Device health").filter { g -> offer.cards.any { it.group == g } }

    /** True when the card is already on the panel: it can only be there once. */
    fun has(items: List<RoomCard>, card: RoomCard) = items.any { it.type == card.type && it.entity == card.entity }

    /** The cards split into pages of four rows, in order; a card is never split (as Home Assistant does it). */
    fun pages(items: List<RoomCard>): List<List<RoomCard>> {
        val out = mutableListOf(mutableListOf<RoomCard>())
        var used = 0
        items.forEach {
            if (used + rows(it) > PageRows) { out.add(mutableListOf()); used = 0 }
            out.last().add(it)
            used += rows(it)
        }
        return out
    }

    fun title(card: RoomCard) = when (card.type) {
        "slider" -> card.name
        "airer" -> "Airer"
        else -> card.name.ifBlank { card.entity.substringAfter('.').replace('_', ' ').replaceFirstChar { c -> c.uppercase() } }
    }

    /** The line under a card's name in the editor. */
    fun describe(card: RoomCard, lights: List<Pair<String, String>>): String = when (card.type) {
        "slider" -> "Slider · " + card.lights.joinToString { id -> lights.firstOrNull { it.first == id }?.second ?: id.substringAfter('.').replace('_', ' ') }.ifEmpty { "No lights yet" }
        "airer" -> "Airer card"
        "climate" -> "Thermostat card"
        "device" -> "Device health"
        else -> "Fan card"
    }

    /** What "Add entities" makes of the ticks: the lights together on one slider, then the airer. */
    fun added(lights: List<String>, name: String, airer: Boolean, others: List<RoomCard> = emptyList()): List<RoomCard> = listOfNotNull(
        if (lights.isNotEmpty()) RoomCard("slider", name.trim().ifEmpty { "Lights" }, lights) else null,
        if (airer) RoomCard("airer") else null,
    ) + others

    fun move(items: List<RoomCard>, at: Int, by: Int): List<RoomCard> {
        val to = at + by
        if (at !in items.indices || to !in items.indices) return items
        return items.toMutableList().apply { add(to, removeAt(at)) }
    }

    /** A scene switched on or off in a room's list: at most nine, and never none. */
    fun toggleScene(scenes: List<String>, key: String): List<String> = when {
        key in scenes -> if (scenes.size > 1) scenes - key else scenes
        scenes.size < MaxScenes -> scenes + key
        else -> scenes
    }

    /** A new panel's id from its name ("Office panel" gives "office"). */
    fun idFor(name: String): String? = PanelsData.idFor(name)

    fun cardJson(c: RoomCard): JSONObject = JSONObject().put("type", c.type).apply {
        if (c.type == "slider") put("name", c.name).put("lights", JSONArray(c.lights))
        else if (c.entity.isNotEmpty()) put("entity", c.entity)
    }

    fun itemsJson(items: List<RoomCard>): JSONArray = JSONArray().apply { items.forEach { put(cardJson(it)) } }

    private fun strings(a: JSONArray?) = a?.let { (0 until it.length()).map { i -> it.optString(i) } }.orEmpty()

    private fun objects(a: JSONArray?) = a?.let { (0 until it.length()).mapNotNull { i -> it.optJSONObject(i) } }.orEmpty()

    private fun card(o: JSONObject) =
        RoomCard(o.optString("type"), o.optString("name"), strings(o.optJSONArray("lights")), o.optString("entity"), o.optString("icon"), o.optString("group"))

    /** A `church_drive/room_panels` result, or null if it isn't one. */
    fun parse(result: Any?): RoomPanelList? {
        val o = result as? JSONObject ?: return null
        val panels = o.optJSONArray("panels") ?: return null
        val colours = o.optJSONArray("colours") ?: return null
        return RoomPanelList(
            objects(panels).map { p ->
                val screen = p.optJSONObject("screen") ?: JSONObject()
                val alerts = p.optJSONObject("alerts") ?: JSONObject()
                RoomPanel(
                    p.optString("panel"), p.optString("name"), p.optString("area"), p.optString("colour"), objects(p.optJSONArray("items")).map(::card),
                    screen.optInt("brightness", 80), screen.optInt("idle_s", 60), screen.optBoolean("night_dim", true),
                    screen.optString("night_from", "22:00"), screen.optString("night_to", "07:00"),
                    listOf("airer", "lights", "cold").associateWith { alerts.optBoolean(it, true) }, strings(p.optJSONArray("scenes")),
                )
            },
            objects(colours).map { RoomColour(it.optString("name"), it.optString("hex"), it.optBoolean("builtin")) },
        )
    }

    fun parseRoom(result: Any?): RoomOffer? {
        val o = result as? JSONObject ?: return null
        val lights = o.optJSONArray("lights") ?: return null
        return RoomOffer(objects(lights).map { it.optString("entity") to it.optString("name") }, objects(o.optJSONArray("cards")).map(::card))
    }
}
