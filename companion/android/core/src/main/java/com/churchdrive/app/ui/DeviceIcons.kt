package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry

/**
 * The brand icon of a known model, by what the device reports as its model (lower case, a part of it): a Hue Go is the Hue Go lamp, from the Custom brand icons
 * pack (`phu:go`). Add a model here when it has an icon of its own.
 */
private val MODEL_ICONS get() = LiveRules.models

/** The brand icon of a model, or null when it has none of its own. */
fun modelIcon(model: String?): String? { val m = model?.lowercase() ?: return null; return MODEL_ICONS.firstOrNull { (part, _) -> part in m }?.second }

/** The icon an entity shows wherever it is listed: its device's own brand icon (a Hue Go lamp), else [fallback] (what the entity itself says). */
fun entityIcon(entityId: String, registry: Registry, fallback: String?): String? = modelIcon(registry.modelOfEntity(entityId)) ?: fallback

/**
 * The icon for a device in Device health: its model's own brand icon (My Boy Hugo is a Hue Go lamp, not a network device), else an icon set on one of its entities in Home Assistant
 * (a brand icon or one of Church Drive's own, which the Manager sets), else a bulb for a light. Null leaves the card's usual icon for what is wrong (a low battery, no answer).
 */
fun deviceIcon(item: DeviceHealthItem, entities: Map<String, EntityState>, registry: Registry): String? {
    modelIcon(registry.modelOf(item.deviceId))?.let { return it }
    item.entityIds.firstNotNullOfOrNull { id -> (registry.iconOf(id) ?: entities[id]?.str("icon"))?.takeIf { icon -> LiveRules.entityIconPrefixes.any { icon.startsWith(it) } } }?.let { return it }
    // A device with a filter reading is an air purifier: its own icon, not the filter or a bulb.
    if (item.filter != null) return LiveRules.filterIcon
    kindIcon(item, entities)?.let { return it }
    // A bulb only for a plain light: an air purifier or a sensor can have a light among its entities, but is not one.
    if (item.battery == null && item.entityIds.any { it.startsWith("light.") }) return LiveRules.plainLightIcon
    if (item.battery != null || item.batteryLow) return LiveRules.batteryIcon
    return null
}

/** What a device is, from its entities: a door contact, a window, a smoke or CO alarm, a motion sensor, a camera, a lock... Null when nothing says. */
private fun kindIcon(item: DeviceHealthItem, entities: Map<String, EntityState>): String? {
    val found = item.entityIds.mapNotNull { id -> entities[id]?.let { id to it.str("device_class").orEmpty() } }
    fun has(domain: String, classes: Set<String>) = found.any { (id, dc) -> id.startsWith("$domain.") && (classes.isEmpty() || dc in classes) }
    return LiveRules.kinds.firstOrNull { k ->
        has(k.domain, k.classes) &&
            (k.andHasDomain == null || has(k.andHasDomain, k.andHasClasses)) &&
            (k.unlessDomain == null || found.none { (id, _) -> id.startsWith("${k.unlessDomain}.") && k.unlessContains != null && k.unlessContains in id })
    }?.icon
}
