package com.churchdrive.satellites

import com.churchdrive.app.ui.LightLayout
import com.churchdrive.app.ui.RoomPanelList
import com.churchdrive.app.ui.RoomPanelsData
import org.json.JSONArray
import org.json.JSONObject

/** What a device is: its word, and its icon (a satellite's is the app's own drawing). */
enum class DeviceKind(val label: String, val icon: String?) {
    Satellite("Satellite", null),
    Room("Room panel", "cd:view-dashboard"),
    Entrance("Entrance panel", "cd:device-screen"),
}

data class HouseArea(val id: String, val name: String, val icon: String?, /** The name of the floor Home Assistant has it on. */ val floor: String?)

/** A floor as the Lighting page shows it: its title, its icon and the rooms it lists. */
data class HouseFloor(val title: String, val icon: String?, val areas: Set<String>)

data class DeviceUpdate(val entity: String, val available: Boolean, val latest: String?, val installing: Boolean)

/** One device as `church_drive/devices` sends it. A satellite's entry only adds what its own entities don't say: its room and the room's temperature. */
data class HaDevice(
    val kind: DeviceKind, val id: String, val name: String, val area: String?, val online: Boolean, val version: String?,
    val signal: Int?, val ip: String?, val uptime: Long?, val temperature: String?, val update: DeviceUpdate?, val restart: String?, val paired: Boolean,
    /** The button that looks for newer software now, when it has one. */
    val check: String? = null,
) {
    companion object {
        private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

        /** Null if it isn't a device list: the command failed or the house is too old to have it. */
        fun parse(result: Any?): List<HaDevice>? {
            val list = (result as? JSONObject)?.optJSONArray("devices") ?: return null
            return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { o ->
                val kind = when (o.optString("kind")) {
                    "satellite" -> DeviceKind.Satellite
                    "room" -> DeviceKind.Room
                    "entrance" -> DeviceKind.Entrance
                    else -> return@mapNotNull null
                }
                val update = o.optJSONObject("update")?.let { u ->
                    u.text("entity_id")?.let { DeviceUpdate(it, u.optBoolean("available"), u.text("latest"), u.optBoolean("installing")) }
                }
                HaDevice(
                    kind, o.optString("id"), o.text("name") ?: o.optString("id"), o.text("area_id"), o.optBoolean("online"), o.text("version"),
                    if (o.isNull("signal")) null else o.optInt("signal"), o.text("ip"), if (o.isNull("uptime")) null else o.optLong("uptime"),
                    o.text("temperature"), update, o.text("restart"), o.optBoolean("paired", true), o.text("check"),
                )
            }
        }
    }
}

data class House(
    val areas: List<HouseArea> = emptyList(),
    val floors: List<HouseFloor> = emptyList(),
    val devices: List<HaDevice> = emptyList(),
    val panels: RoomPanelList = RoomPanelList(emptyList(), emptyList()),
) {
    fun area(id: String?) = areas.firstOrNull { it.id == id }

    companion object {
        private fun objects(result: Any?) = (result as? JSONArray)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }

        fun areas(areaList: Any?, floorList: Any?): List<HouseArea>? {
            val floors = objects(floorList).orEmpty().associate { it.optString("floor_id") to it.optString("name") }
            return objects(areaList)?.map {
                HouseArea(
                    it.optString("area_id"), it.optString("name"), it.optString("icon").takeIf { s -> s.isNotBlank() && s != "null" },
                    floors[it.optString("floor_id")],
                )
            }?.sortedBy { it.name.lowercase() }
        }

        fun floors(layout: LightLayout): List<HouseFloor> =
            layout.floors.map { (title, rooms) -> HouseFloor(title, layout.looks[title]?.icon, rooms.mapNotNull { it.area }.toSet()) }
    }
}

/** One card on the Satellites or Panels page. */
data class Device(
    val kind: DeviceKind, val id: String, val name: String, val area: String?, val online: Boolean, val version: String?,
    val signal: Int?, val ip: String?, val uptime: Long?, val temperature: String?, val update: DeviceUpdate?,
    /** What its "Screen" or "Shows" row says. */
    val shows: String,
    val restart: String? = null,
    val paired: Boolean = true,
    val check: String? = null,
)

object Devices {
    fun satellites(sats: List<Satellite>, house: House): List<Device> = sats.map { s ->
        val extra = house.devices.firstOrNull { it.kind == DeviceKind.Satellite && it.id == s.slug }
        Device(
            DeviceKind.Satellite, s.slug, s.name, extra?.area, s.online, s.firmware?.substringBefore(' '), s.signal?.toIntOrNull(), s.ip, s.uptimeSeconds,
            extra?.temperature, s.update?.let { DeviceUpdate(it.entity, it.available, it.latest, it.installing) },
            if (!s.hasScreen) "No screen" else s.design?.label ?: "Round 3.4″ display",
            restart = if ("restart" in s.buttons) s.button("restart") else null,
        )
    }

    fun panels(house: House): List<Device> = house.devices.filter { it.kind != DeviceKind.Satellite }.map { d ->
        val shows = if (d.kind == DeviceKind.Entrance) "Entrance app"
        else house.panels.panels.firstOrNull { it.id == d.id }?.items?.joinToString { RoomPanelsData.title(it) }?.ifBlank { null } ?: "Nothing yet"
        Device(d.kind, d.id, d.name, d.area, d.online, d.version, d.signal, d.ip, d.uptime, d.temperature, d.update, shows, d.restart, d.paired, d.check)
    }.sortedBy { it.name.lowercase() }

    data class FloorGroup(val title: String, val icon: String?, val devices: List<Device>)

    /**
     * The devices floor by floor, in the Lighting page's order, leaving out floors with none. A room the Lighting page doesn't list goes on
     * the floor Home Assistant has it on; a device with no floor at all (no room, or outdoors) comes last, under "Elsewhere".
     */
    fun byFloor(devices: List<Device>, house: House): List<FloorGroup> {
        fun floorOf(device: Device): HouseFloor? {
            val area = device.area ?: return null
            return house.floors.firstOrNull { area in it.areas }
                ?: house.area(area)?.floor?.let { name -> house.floors.firstOrNull { it.title.equals(name, ignoreCase = true) } }
        }
        val grouped = devices.groupBy { floorOf(it)?.title }
        return house.floors.mapNotNull { f -> grouped[f.title]?.let { FloorGroup(f.title, f.icon, it) } } +
            listOfNotNull(grouped[null]?.let { FloorGroup("Elsewhere", "cd:home", it) })
    }
}
