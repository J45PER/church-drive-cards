"""Devices a person has confirmed are off: kept out of the "not responding" house tasks until they have been back for a couple of minutes."""

from __future__ import annotations

import logging
import time
from datetime import timedelta
from typing import Any

from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers import device_registry as dr, entity_registry as er
from homeassistant.helpers.event import async_track_time_interval
from homeassistant.helpers.storage import Store

from .confirmed_off_logic import LABEL, TASKS_LIST, device_name, is_back, key_for

_LOGGER = logging.getLogger(__name__)
STORE_KEY = "church_drive.confirmed_off"
CHECK_S = 30
UNREADABLE = ("unavailable", "unknown")


class ConfirmedOff:
    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store[dict] = Store(hass, 1, STORE_KEY)
        self.items: dict[str, dict[str, Any]] = {}  # key -> {name, device_id, entities, at}
        self._unsub: Any = None

    async def async_start(self) -> None:
        self.items = (await self._store.async_load() or {}).get("items", {})
        self._unsub = async_track_time_interval(self.hass, self._tick, timedelta(seconds=CHECK_S))

    @callback
    def async_stop(self) -> None:
        if self._unsub:
            self._unsub()
            self._unsub = None

    def _find(self, name: str) -> tuple[str | None, list[str]]:
        """The device (registry id) and the entities that a task's name stands for."""
        entities: list[str] = []
        want = key_for(name)
        devices = (self.hass.states.get("sensor.church_drive_device_health") or None)
        health = (devices.attributes.get("devices") if devices else None) or {}
        entities += [eid for eid, d in health.items() if key_for(str(d.get("name", ""))) == want]
        device_id = None
        for dev in dr.async_get(self.hass).devices.values():
            if want in (key_for(dev.name_by_user or ""), key_for(dev.name or "")):
                device_id = dev.id
                entities += [e.entity_id for e in er.async_entries_for_device(er.async_get(self.hass), dev.id)]
                break
        if device_id is None:
            for state in self.hass.states.async_all():
                if key_for(str(state.name)) == want:
                    entities.append(state.entity_id)
        return device_id, list(dict.fromkeys(entities))

    def _label(self, record: dict[str, Any], on: bool) -> None:
        """Put the ignore label on (or take it off) the device, or on each entity when there is no device."""
        def change(old: set[str]) -> set[str]:
            return old | {LABEL} if on else old - {LABEL}

        if record.get("device_id"):
            reg = dr.async_get(self.hass)
            dev = reg.async_get(record["device_id"])
            if dev:
                reg.async_update_device(dev.id, labels=change(set(dev.labels)))
            return
        reg_e = er.async_get(self.hass)
        for eid in record.get("entities", []):
            ent = reg_e.async_get(eid)
            if ent:
                reg_e.async_update_entity(eid, labels=change(set(ent.labels)))

    async def async_confirm(self, item: str) -> dict[str, Any]:
        name = device_name(item)
        if not name:
            return {"ok": False, "error": "not_a_device_task"}
        device_id, entities = self._find(name)
        key = key_for(name)
        if key not in self.items:
            if not device_id and not entities:
                return {"ok": False, "error": "device_not_found"}
            record = {"name": name, "device_id": device_id, "entities": entities, "at": time.time()}
            self.items[key] = record
            self._label(record, True)
            await self._store.async_save({"items": self.items})
        try:
            await self.hass.services.async_call("todo", "remove_item", {"entity_id": TASKS_LIST, "item": [item.strip()]}, blocking=True)
        except Exception:  # noqa: BLE001 - the task may already be gone; the device stays confirmed
            _LOGGER.debug("The to-do task for %s was already gone", name)
        return {"ok": True, "name": name}

    async def _tick(self, _now: Any = None) -> None:
        now = time.time()
        gone = []
        for key, record in self.items.items():
            readings = []
            for eid in record.get("entities", []):
                state = self.hass.states.get(eid)
                if state is not None:
                    readings.append((state.state not in UNREADABLE, state.last_changed.timestamp()))
            if is_back(readings, now):
                gone.append(key)
        for key in gone:
            self._label(self.items.pop(key), False)
        if gone:
            await self._store.async_save({"items": self.items})
