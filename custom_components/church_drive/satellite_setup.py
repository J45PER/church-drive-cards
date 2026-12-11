"""The Home Assistant side of setting up a satellite for anyone (rules and steps: satellite_setup_logic.py)."""

from __future__ import annotations

from typing import Any

from homeassistant import config_entries
from homeassistant.core import HomeAssistant
from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er

from .satellite_setup_logic import add_to_house, clean_name, is_satellite_entity, valid_host, valid_key


async def async_add(hass: HomeAssistant, host: str, key: str | None) -> dict[str, Any]:
    """Adds the ESPHome satellite at `host` (validated by the caller)."""

    async def init() -> dict[str, Any]:
        return await hass.config_entries.flow.async_init("esphome", context={"source": config_entries.SOURCE_USER})

    async def configure(flow_id: str, data: dict[str, Any]) -> dict[str, Any]:
        return await hass.config_entries.flow.async_configure(flow_id, data)

    return await add_to_house(init, configure, host, key)


def areas(hass: HomeAssistant) -> list[dict[str, str]]:
    return sorted(({"area_id": a.id, "name": a.name} for a in ar.async_get(hass).async_list_areas()), key=lambda a: a["name"].lower())


def _device(hass: HomeAssistant, entity_id: str) -> dr.DeviceEntry | None:
    entry = er.async_get(hass).async_get(entity_id)
    if entry is None or not is_satellite_entity(entity_id, entry.platform) or not entry.device_id:
        return None
    return dr.async_get(hass).async_get(entry.device_id)


def room(hass: HomeAssistant, entity_id: str) -> dict[str, Any] | None:
    """The satellite's room (area id or None) and the rooms there are; None if the entity isn't a satellite."""
    device = _device(hass, entity_id)
    if device is None:
        return None
    return {"area_id": device.area_id, "areas": areas(hass)}


def place(hass: HomeAssistant, entity_id: str, name: Any, area_id: Any, set_area: bool) -> str | None:
    """Renames the satellite and/or moves it to a room. Returns an error code, or None when done."""
    device = _device(hass, entity_id)
    if device is None:
        return "not_a_satellite"
    changes: dict[str, Any] = {}
    if name is not None:
        cleaned = clean_name(name)
        if cleaned is None:
            return "bad_name"
        changes["name_by_user"] = cleaned
    if set_area:
        if area_id is not None and ar.async_get(hass).async_get_area(area_id) is None:
            return "unknown_area"
        changes["area_id"] = area_id
    if changes:
        dr.async_get(hass).async_update_device(device.id, **changes)
    return None


def check_add(host: Any, key: Any) -> str | None:
    """An error code for a request that is not a satellite on the local network, else None."""
    if not valid_host(host):
        return "bad_host"
    if key not in (None, "") and not valid_key(key):
        return "bad_key"
    return None
