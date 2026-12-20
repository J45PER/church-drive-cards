"""Which sources of each media player are inputs, kept in Home Assistant's storage (the rules are in media_sources_logic.py)."""

from __future__ import annotations

from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

from .media_sources_logic import clean, move

STORE_KEY = "church_drive.media_sources"


class MediaSources:
    """What anyone moved between a player's inputs and apps; read by every app so they agree."""

    def __init__(self, hass: HomeAssistant) -> None:
        self._store: Store[dict] = Store(hass, 1, STORE_KEY)
        self.moved: dict[str, dict[str, list[str]]] = {}

    async def async_load(self) -> None:
        self.moved = clean(await self._store.async_load())

    async def async_move(self, entity_id: str, source: str, kind: str) -> dict[str, dict[str, list[str]]]:
        self.moved = move(self.moved, entity_id, source, kind)
        await self._store.async_save(self.moved)
        return self.moved
