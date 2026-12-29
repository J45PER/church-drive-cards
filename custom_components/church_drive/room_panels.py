"""Room panels: the settings of each small wall panel that controls one room, the saved room colours and each room's scene list.

Home Assistant is the one source for all three; the apps and the panels read them from here (rules in room_panel_logic.py).
The voice wall panels (panels.py) are a separate thing.
"""

from __future__ import annotations

from typing import Any

from homeassistant.core import HomeAssistant
from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er
from homeassistant.helpers.storage import Store

from . import room_panel_logic as rules

STORE_KEY = "church_drive.room_panels"
AIRER_SWITCH = "switch.heated_airer_plug"
CARD_NAMES = {"airer": "Airer"}


class RoomPanels:
    """The panels, colours and scene lists, kept in storage."""

    def __init__(self, hass: HomeAssistant) -> None:
        self._hass = hass
        self._store: Store[dict] = Store(hass, 1, STORE_KEY)
        self.panels: dict[str, dict[str, Any]] = {}
        self.colours: list[dict[str, str]] = []
        self.scenes: dict[str, list[str]] = {}
        self.boost: dict | None = None  # a heating boost under way, so a restart still puts the temperature back

    async def async_load(self) -> None:
        saved = await self._store.async_load() or {}
        for raw_id, record in (saved.get("panels") or {}).items():
            if panel_id := rules.clean_id(raw_id):
                self.panels[panel_id] = rules.clean_panel(record)
        for colour in saved.get("colours") or []:
            try:
                self.colours = rules.add_colour(self.colours, colour.get("name"), colour.get("hex"))
            except (ValueError, AttributeError):
                continue
        self.scenes = {str(a): rules.clean_scenes(k) for a, k in (saved.get("scenes") or {}).items()}
        boost = saved.get("boost")
        self.boost = boost if isinstance(boost, dict) and {"until", "before", "raised"} <= set(boost) else None

    async def _save(self) -> None:
        await self._store.async_save({"panels": self.panels, "colours": self.colours, "scenes": self.scenes, "boost": self.boost})

    async def async_set_boost(self, boost: dict | None) -> None:
        self.boost = boost
        await self._save()

    # ---- panels

    def listing(self) -> dict[str, Any]:
        panels = [
            {"panel": i, **r, "colour_hex": rules.hex_of(r["colour"], self.colours), "pages": len(rules.pages(r["items"])), "scenes": self.room_scenes(r["area"])}
            for i, r in sorted(self.panels.items())
        ]
        return {"panels": panels, "colours": rules.colour_list(self.colours), "card_rows": rules.CARD_ROWS, "page_rows": rules.PAGE_ROWS}

    async def async_set(self, raw_id: str, settings: dict[str, Any]) -> str:
        """Add a panel, or change some of its settings. A new panel, or one moved to another room, starts with that room's cards."""
        panel_id = rules.clean_id(raw_id)
        if not panel_id:
            raise ValueError("A panel needs a short id of letters and numbers")
        old = self.panels.get(panel_id)
        record = rules.clean_panel(settings, old)
        if "items" not in settings and (old is None or old["area"] != record["area"]):
            record["items"] = rules.clean_items(self.room(record["area"])["suggested"])
        self.panels[panel_id] = record
        await self._save()
        return panel_id

    async def async_remove(self, panel_id: str) -> None:
        if self.panels.pop(panel_id, None) is None:
            raise ValueError("There is no such panel")
        await self._save()

    # ---- colours

    async def async_add_colour(self, name: str, value: str) -> None:
        self.colours = rules.add_colour(self.colours, name, value)
        await self._save()

    async def async_delete_colour(self, name: str) -> None:
        """Delete one of the house's own colours; panels using it go back to the first."""
        kept = [c for c in self.colours if c["name"] != name]
        if len(kept) == len(self.colours):
            raise ValueError("Only colours you added can be deleted")
        self.colours = kept
        for record in self.panels.values():
            if record["colour"] == name:
                record["colour"] = rules.DEFAULT_COLOUR
        await self._save()

    # ---- rooms

    def room_scenes(self, area: str) -> list[str]:
        return rules.clean_scenes(self.scenes.get(area))

    async def async_set_scenes(self, area: str, keys: list[str]) -> list[str]:
        if ar.async_get(self._hass).async_get_area(area) is None:
            raise ValueError("There is no such room")
        self.scenes[area] = rules.clean_scenes(keys, self.room_scenes(area))
        await self._save()
        return self.scenes[area]

    def _area_entities(self, area: str, domain: str) -> list[str]:
        entities = er.async_get(self._hass)
        devices = dr.async_get(self._hass)
        out = []
        for entry in entities.entities.values():
            if entry.domain != domain or entry.disabled_by or entry.hidden_by or entry.entity_category:
                continue
            device = devices.async_get(entry.device_id) if entry.device_id else None
            if (entry.area_id or (device.area_id if device else None)) == area:
                out.append(entry.entity_id)
        return sorted(out)

    def _name(self, entity_id: str) -> str:
        state = self._hass.states.get(entity_id)
        return (state.attributes.get("friendly_name") if state else None) or entity_id

    def room(self, area: str) -> dict[str, Any]:
        """What a panel in [area] can show: its lights, its cards and what it starts with."""
        lights = []
        for entity_id in self._area_entities(area, "light"):
            state = self._hass.states.get(entity_id)
            members = state.attributes.get("entity_id") if state else None
            lights.append({"entity": entity_id, "name": self._name(entity_id), "members": list(members) if members else None})
        airer = AIRER_SWITCH in self._area_entities(area, "switch")
        cards: list[dict[str, Any]] = [{"type": "airer", "name": CARD_NAMES["airer"]}] if airer else []
        for kind, domain in rules.ENTITY_CARDS.items():
            cards += [{"type": kind, "entity": e, "name": self._name(e)} for e in self._area_entities(area, domain)]
        return {"area": area, "lights": lights, "cards": cards, "suggested": rules.suggest_items(lights, airer), "scenes": self.room_scenes(area)}
