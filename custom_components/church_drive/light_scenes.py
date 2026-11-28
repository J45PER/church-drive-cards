"""Which scenes each individual light shows, kept in the house for everyone (rules in light_scenes_logic.py).

Kept in .storage/church_drive.light_scenes as the scenes hidden per light. Anyone signed in can change a light's list from its settings.
"""

from __future__ import annotations

from typing import Any

from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

from .light_scenes_logic import clean, with_light

STORE_VERSION = 1
EVENT_CHANGED = "church_drive_light_scenes_changed"


class LightScenes:
    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.light_scenes")
        self._hidden: dict[str, list[str]] = {}

    async def async_load(self) -> None:
        data = await self._store.async_load() or {}
        self._hidden = clean(data.get("hidden"))

    def listing(self) -> dict[str, Any]:
        return {"hidden": {entity: list(keys) for entity, keys in self._hidden.items()}}

    async def async_set(self, entity: Any, keys: Any) -> dict[str, Any]:
        """Replace one light's hidden scenes (cleaned); an empty list shows them all again."""
        self._hidden = with_light(self._hidden, entity, keys)
        await self._store.async_save({"hidden": self._hidden})
        self.hass.bus.async_fire(EVENT_CHANGED, {})
        return self.listing()
