package com.churchdrive.app.ha

import org.json.JSONArray
import org.json.JSONObject

/**
 * Which entities belong to which device, and the devices' names, from Home Assistant's registries. The cards
 * use it to find a sensor's neighbours on the same device, such as a smoke alarm's battery.
 */
class Registry(
    private val entityDevice: Map<String, String>,
    private val deviceNames: Map<String, String>,
    private val entityArea: Map<String, String> = emptyMap(),
    private val deviceArea: Map<String, String> = emptyMap(),
    private val entityPlatform: Map<String, String> = emptyMap(),
    private val hidden: Set<String> = emptySet(),
    private val labels: Map<String, Set<String>> = emptyMap(),
    private val deviceModel: Map<String, String> = emptyMap(),
    private val entityIcon: Map<String, String> = emptyMap(),
    private val deviceLabels: Map<String, Set<String>> = emptyMap(),
) {
    /** The labels set on a device in Home Assistant (their ids). */
    fun labelsOfDevice(deviceId: String): Set<String> = deviceLabels[deviceId].orEmpty()

    /** The model a device reports ("Hue go"), or null. */
    fun modelOf(deviceId: String): String? = deviceModel[deviceId]

    /** The model of the device an entity belongs to, or null. */
    fun modelOfEntity(entityId: String): String? = entityDevice[entityId]?.let { deviceModel[it] }

    /** The icon set on an entity in the registry (`phu:go`, `mdi:...`), or null. */
    fun iconOf(entityId: String): String? = entityIcon[entityId]

    /** The labels set on an entity in Home Assistant (their ids, such as `away_security_light`). */
    fun labelsOf(entityId: String): Set<String> = labels[entityId].orEmpty()

    private val byDevice: Map<String, List<String>> =
        entityDevice.entries.groupBy({ it.value }, { it.key })

    /** The device's name (the one set by the user, else its own), or null. */
    fun deviceName(entityId: String): String? = entityDevice[entityId]?.let { deviceNames[it] }

    /** The area an entity is in: its own, else its device's. */
    fun areaOf(entityId: String): String? = entityArea[entityId] ?: entityDevice[entityId]?.let { deviceArea[it] }

    /** The integration an entity comes from (`webostv`, `mobile_app`...), or null. */
    fun platformOf(entityId: String): String? = entityPlatform[entityId]

    /** The device an entity belongs to, or null. */
    fun deviceOf(entityId: String): String? = entityDevice[entityId]

    /** A device's name by its id (the one set by the user, else its own), or null. */
    fun deviceNameById(device: String): String? = deviceNames[device]

    /** The entities (not hidden) of devices made by one of [platforms], by device id. */
    fun devicesOfPlatforms(platforms: Set<String>): Map<String, List<String>> =
        entityDevice.entries.filter { entityPlatform[it.key] in platforms && it.key !in hidden }.groupBy({ it.value }, { it.key })

    /** Every device that has entities. */
    fun deviceIds(): Set<String> = byDevice.keys

    /** A device's entities (not hidden), in registry order. */
    fun entitiesOfDevice(device: String): List<String> = byDevice[device].orEmpty().filter { it !in hidden }

    /** The other entities on the same device as [entityId], in registry order. */
    fun siblings(entityId: String): List<String> {
        val device = entityDevice[entityId] ?: return emptyList()
        return byDevice[device].orEmpty().filter { it != entityId }
    }

    companion object {
        val Empty = Registry(emptyMap(), emptyMap())

        /** [entities] is `config/entity_registry/list_for_display`; [devices] is `config/device_registry/list`. */
        fun parse(entities: Any?, devices: Any?): Registry {
            val list = (entities as? JSONObject)?.optJSONArray("entities")
            val entityDevice = mutableMapOf<String, String>()
            val entityArea = mutableMapOf<String, String>()
            val platform = mutableMapOf<String, String>()
            val hiddenIds = mutableSetOf<String>()
            val labelMap = mutableMapOf<String, Set<String>>()
            val icons = mutableMapOf<String, String>()
            for (i in 0 until (list?.length() ?: 0)) {
                val e = list?.optJSONObject(i) ?: continue
                val id = e.text("ei")
                val device = e.text("di")
                if (id != null && device != null) entityDevice[id] = device
                val area = e.text("ai")
                if (id != null && area != null) entityArea[id] = area
                e.text("pl")?.let { if (id != null) platform[id] = it }
                e.text("ic")?.let { if (id != null) icons[id] = it }
                if (id != null && e.optBoolean("hb")) hiddenIds += id
                val lb = e.optJSONArray("lb")
                if (id != null && lb != null && lb.length() > 0) labelMap[id] = (0 until lb.length()).mapNotNull { lb.optString(it).takeIf { l -> l.isNotBlank() } }.toSet()
            }
            val names = mutableMapOf<String, String>()
            val deviceArea = mutableMapOf<String, String>()
            val models = mutableMapOf<String, String>()
            val deviceLabelMap = mutableMapOf<String, Set<String>>()
            val d = devices as? JSONArray
            for (i in 0 until (d?.length() ?: 0)) {
                val o = d?.optJSONObject(i) ?: continue
                val name = o.text("name_by_user") ?: o.text("name")
                val id = o.text("id")
                if (name != null && id != null) names[id] = name
                val area = o.text("area_id")
                if (area != null && id != null) deviceArea[id] = area
                o.text("model")?.let { if (id != null) models[id] = it }
                val dl = o.optJSONArray("labels")
                if (id != null && dl != null && dl.length() > 0) deviceLabelMap[id] = (0 until dl.length()).mapNotNull { dl.optString(it).takeIf { l -> l.isNotBlank() } }.toSet()
            }
            return Registry(entityDevice, names, entityArea, deviceArea, platform, hiddenIds, labelMap, models, icons, deviceLabelMap)
        }
    }
}
