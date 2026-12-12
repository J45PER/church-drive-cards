package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry

/**
 * The brand icon of a known model, by what the device reports as its model (lower case, a part of it): a Hue Go is the Hue Go lamp, from the Custom brand icons
 * pack (`phu:go`). Add a model here when it has an icon of its own.
 */
private val MODEL_ICONS = listOf("hue go" to "phu:go")

/** The brand icon of a model, or null when it has none of its own. */
fun modelIcon(model: String?): String? { val m = model?.lowercase() ?: return null; return MODEL_ICONS.firstOrNull { (part, _) -> part in m }?.second }

/** The icon an entity shows wherever it is listed: its device's own brand icon (a Hue Go lamp), else [fallback] (what the entity itself says). */
fun entityIcon(entityId: String, registry: Registry, fallback: String?): String? = modelIcon(registry.modelOfEntity(entityId)) ?: fallback

/**
 * The icon for a device in Device health: its model's own brand icon (My Boy Hugo is a Hue Go lamp, not a network device), else a Custom brand icon set on one of its
 * entities in Home Assistant, else a bulb for a light. Null leaves the card's usual icon for what is wrong (a low battery, no answer).
 */
fun deviceIcon(item: DeviceHealthItem, entities: Map<String, EntityState>, registry: Registry): String? {
    modelIcon(registry.modelOf(item.deviceId))?.let { return it }
    item.entityIds.firstNotNullOfOrNull { id -> (registry.iconOf(id) ?: entities[id]?.str("icon"))?.takeIf { it.startsWith("phu:") } }?.let { return it }
    // A device with a filter reading is an air purifier: its own icon, not the filter or a bulb.
    if (item.filter != null) return "cd:air-purifier"
    // A bulb only for a plain light: an air purifier or a sensor can have a light among its entities, but is not one.
    if (item.battery == null && item.filter == null && item.entityIds.any { it.startsWith("light.") }) return "cd:bulb"
    return null
}
