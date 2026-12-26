"""Every Clive device in the house with its room, for the Satellites app's pages (rules: devices_logic.py)."""

from __future__ import annotations

from typing import Any

from homeassistant.core import HomeAssistant
from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er

from . import devices_logic as rules
from .const import DOMAIN


def _readings(hass: HomeAssistant, device_id: str) -> list[rules.Reading]:
    out = []
    for entry in er.async_entries_for_device(er.async_get(hass), device_id):
        state = hass.states.get(entry.entity_id)
        out.append(rules.Reading(
            entry.domain, str(entry.original_name or ""), entry.original_device_class or entry.device_class,
            entry.entity_category is not None, entry.entity_id,
            state.state if state else None, dict(state.attributes) if state else {},
        ))
    return out


def _area_temperature(hass: HomeAssistant, area_id: str | None) -> str | None:
    """The room's own temperature reading, as chosen on the room in Home Assistant."""
    area = ar.async_get(hass).async_get_area(area_id) if area_id else None
    entity_id = getattr(area, "temperature_entity_id", None)
    state = hass.states.get(entity_id) if entity_id else None
    return state.state if state and state.state not in rules.GONE else None


def _satellites(hass: HomeAssistant) -> list[dict[str, Any]]:
    registry, devices = er.async_get(hass), dr.async_get(hass)
    found: dict[str, dict[str, Any]] = {}
    for entry in registry.entities.values():
        if entry.platform != "esphome" or not entry.device_id:
            continue
        for domain, ending in (("select", "_design"), ("switch", "_follow_up_listening")):
            if entry.domain != domain or not entry.entity_id.endswith(ending):
                continue
            slug = entry.entity_id.split(".", 1)[1].removesuffix(ending)
            device = devices.async_get(entry.device_id)
            if device:
                area = device.area_id
                temperature = rules.temperature(_readings(hass, device.id)) or _area_temperature(hass, area)
                found[slug] = {"kind": "satellite", "id": slug, "area_id": area, "temperature": temperature}
    return list(found.values())


def _room_panels(hass: HomeAssistant) -> list[dict[str, Any]]:
    panels = hass.data[DOMAIN].get("room_panels")
    if panels is None:
        return []
    out = []
    for panel in panels.listing()["panels"]:
        device = dr.async_get(hass).async_get(panel.get("device") or "")
        readings = _readings(hass, device.id) if device else []
        health = rules.health(readings)
        health["temperature"] = health["temperature"] or _area_temperature(hass, panel.get("area"))
        out.append({
            "kind": "room", "id": panel["panel"], "name": panel["name"], "area_id": panel.get("area"),
            "online": rules.online(readings), "version": rules.version_of(device.sw_version if device else None), **health,
        })
    return out


def _entrance_panels(hass: HomeAssistant, manager: Any) -> list[dict[str, Any]]:
    if manager is None:
        return []
    registry, devices = er.async_get(hass), dr.async_get(hass)
    out = []
    for panel in manager.listing():
        entity_id = registry.async_get_entity_id("assist_satellite", DOMAIN, f"{panel['panel']}_satellite")
        entry = registry.async_get(entity_id) if entity_id else None
        device = devices.async_get(entry.device_id) if entry and entry.device_id else None
        area = (entry.area_id if entry else None) or (device.area_id if device else None)
        out.append({
            "kind": "entrance", "id": panel["panel"], "name": panel["name"], "area_id": area, "paired": panel["paired"],
            "online": panel["connected"], "temperature": _area_temperature(hass, area),
        })
    return out


def listing(hass: HomeAssistant, entrance: Any) -> list[dict[str, Any]]:
    return _satellites(hass) + _room_panels(hass) + _entrance_panels(hass, entrance)


def place_entrance(hass: HomeAssistant, manager: Any, panel_id: str, area_id: str | None) -> bool:
    """Puts an entrance panel in a room; False if Home Assistant has no device for it or there is no such room."""
    registry = er.async_get(hass)
    entity_id = registry.async_get_entity_id("assist_satellite", DOMAIN, f"{panel_id}_satellite")
    entry = registry.async_get(entity_id) if entity_id else None
    if not manager.exists(panel_id) or entry is None or not entry.device_id:
        return False
    if area_id and ar.async_get(hass).async_get_area(area_id) is None:
        return False
    dr.async_get(hass).async_update_device(entry.device_id, area_id=area_id or None)
    return True
