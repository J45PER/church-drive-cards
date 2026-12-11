"""Timers and alarms: kept by the house, rung where they were set (rules in clock_logic.py).

Someone asks Clive on a device ("set a timer for 10 minutes", "alarm for 7am"): the router (conversation.py) makes the item here. When it is due the
house rings it where it was set: a notification on the owner's phone, or an announcement on the satellite or wall panel. A timer is then gone; an
alarm that repeats stays and waits for its next time, a one-off alarm is gone. Kept in .storage/church_drive.clock, so a restart keeps them (one that
ended while Home Assistant was off rings late, up to 10 minutes, and is otherwise dropped). The app lists them (websocket church_drive/clock).
"""

from __future__ import annotations

import logging
from datetime import timedelta
from typing import Any, Callable

from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.event import async_track_point_in_time
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from .clock_logic import MAX_ITEMS, due, next_ring, title_of

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
EVENT_CHANGED = "church_drive_clock_changed"
LATE = timedelta(minutes=10)


class Clock:
    """The timers and alarms, rung on time and kept across restarts."""

    def __init__(self, hass: HomeAssistant, people: Any, panels: Any = None) -> None:
        self.hass = hass
        self._people = people
        self._panels = panels
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.clock")
        self._items: dict[str, dict[str, Any]] = {}
        self._unsub: dict[str, Callable[[], None]] = {}

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        now = dt_util.now()
        for item in data.get("items", []):
            if isinstance(item, dict) and item.get("id") and item.get("kind") in ("timer", "alarm"):
                self._items[item["id"]] = item
        for item in list(self._items.values()):
            ring = next_ring(item, now)
            if ring is None and item["kind"] == "timer":
                try:
                    ended = dt_util.as_local(dt_util.parse_datetime(item["ends"]) or now) if item.get("ends") else now
                except (ValueError, TypeError):
                    ended = now
                late = now - ended.replace(tzinfo=now.tzinfo) if ended.tzinfo is None else now - ended
                if late <= LATE:
                    self.hass.async_create_task(self._ring(item["id"]))
                else:
                    self._items.pop(item["id"], None)
            else:
                self._arm(item)
        await self._save()

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsub.values():
            unsub()
        self._unsub.clear()

    async def _save(self) -> None:
        await self._store.async_save({"items": list(self._items.values())})

    def _changed(self) -> None:
        self.hass.bus.async_fire(EVENT_CHANGED)

    def _arm(self, item: dict[str, Any]) -> None:
        old = self._unsub.pop(item["id"], None)
        if old:
            old()
        at = next_ring(item, dt_util.now())
        if at is None:
            return

        async def go(_now: Any, item_id: str = item["id"]) -> None:
            await self._ring(item_id)

        self._unsub[item["id"]] = async_track_point_in_time(self.hass, go, at)

    def all(self) -> list[dict[str, Any]]:
        now = dt_util.now()
        return sorted(self._items.values(), key=lambda i: (next_ring(i, now) or now).isoformat())

    def get(self, item_id: str) -> dict[str, Any] | None:
        return self._items.get(item_id)

    async def async_add(self, item: dict[str, Any]) -> dict[str, Any]:
        if len(self._items) >= MAX_ITEMS:
            raise ValueError("There are too many timers and alarms already")
        self._items[item["id"]] = item
        self._arm(item)
        await self._save()
        self._changed()
        return item

    async def async_remove(self, item_id: str) -> bool:
        item = self._items.pop(item_id, None)
        unsub = self._unsub.pop(item_id, None)
        if unsub:
            unsub()
        if item is None:
            return False
        await self._save()
        self._changed()
        return True

    async def async_mark_armed(self, item_id: str, armed: bool = True) -> bool:
        """The owner's phone has set its own alarm for this item (so it rings there even with the house off), and the house need not ring it too."""
        item = self._items.get(item_id)
        if item is None:
            return False
        if bool(item.get("armed")) != armed:
            item["armed"] = armed
            await self._save()
        return True

    async def _ring(self, item_id: str) -> None:
        item = self._items.get(item_id)
        if item is None:
            return
        self._unsub.pop(item_id, None)
        if item["kind"] == "timer" or not item.get("days"):
            self._items.pop(item_id, None)
        else:
            self._arm(item)
        await self._save()
        self._changed()
        await self._announce(item)

    async def _announce(self, item: dict[str, Any]) -> None:
        name = title_of(item)
        if item["kind"] == "timer":
            title, message = name, f"{name} is done"
        else:
            title, message = name, f"{item['time']}" + (f" · {item['name']}" if item.get("name") else "")
        device = str(item.get("device") or "")
        try:
            if device.startswith(("sat:", "panel:")):
                satellite = device[4:] if device.startswith("sat:") else (self._panels.satellite_entity_id(device[6:]) if self._panels else None)
                if satellite:
                    await self.hass.services.async_call("assist_satellite", "announce", {"entity_id": satellite, "message": message, "preannounce": True}, blocking=True)
            elif item.get("armed"):
                return  # the phone rings it itself
            elif item.get("owner") and self._people is not None:
                await self._people.async_notify(None, [item["owner"]], title, message, "", f"clock-{item['id']}", "", "", True, None, None)
        except Exception as err:  # noqa: BLE001 - a failed ring must not stop the others
            _LOGGER.warning("Clock: could not ring %s: %s", name, err)
