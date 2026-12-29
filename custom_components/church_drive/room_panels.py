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
            {"panel": i, **r, "items": [self._named(c) for c in r["items"]], "colour_hex": rules.hex_of(r["colour"], self.colours), "pages": len(rules.pages(r["items"])), "scenes": self.room_scenes(r["area"])}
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

    def _house_entities(self, domain: str) -> list[str]:
        entities = er.async_get(self._hass).entities.values()
        return sorted(e.entity_id for e in entities if e.domain == domain and not (e.disabled_by or e.hidden_by or e.entity_category))

    def _named(self, card: dict) -> dict:
        """A stored card with the name (and a device's icon) the apps show; neither is stored."""
        if card["type"] == "device":
            look = self.health_devices().get(card["entity"]) or {"name": "Device", "icon": "server"}
            return {**card, "name": look["name"], "icon": look["icon"]}
        return {**card, "name": self._name(card["entity"])} if card.get("entity") else card

    # ---- device health

    def health_devices(self) -> dict[str, dict[str, Any]]:
        """The devices that can have a health line, by device id: name, icon key, kind, entities and address."""
        entries: dict[str, list] = {}
        for entry in er.async_get(self._hass).entities.values():
            if entry.device_id and not entry.disabled_by:
                entries.setdefault(entry.device_id, []).append(entry)
        out: dict[str, dict[str, Any]] = {}
        for device_id, device in dr.async_get(self._hass).devices.items():
            its = entries.get(device_id) or []
            name = " ".join(str(device.name_by_user or device.name or "").split())
            kind = rules.device_kind({e.platform for e in its}, name, str(device.model or "")) if its and not device.disabled_by else None
            if not kind:
                continue
            if kind == "ping":  # the device is named by its address; the check by what it checks
                check = next((e.entity_id for e in its if e.domain == "binary_sensor"), None)
                if not check:
                    continue
                name = self._name(check)
            out[device_id] = {
                "name": name, "kind": kind, "icon": rules.device_icon(kind, name, str(device.manufacturer or "")),
                "entities": sorted(e.entity_id for e in its), "version": device.sw_version,
                "ip": next((str(v) for k, v in device.identifiers if k == "upnp_host"), ""),
            }
        # A ping check of the router is the router's own line, not a second one.
        routers = {d["name"].casefold() for d in out.values() if d["kind"] == "router"}
        return dict(sorted(((i, d) for i, d in out.items() if not (d["kind"] == "ping" and d["name"].casefold() in routers)), key=lambda x: x[1]["name"].casefold()))

    def _speed(self, entity_ids: list[str]) -> str:
        found = {}
        for entity_id in entity_ids:
            state = self._hass.states.get(entity_id)
            if state and state.attributes.get("device_class") == "data_rate":
                for way in ("download", "upload"):
                    if way in entity_id:
                        found.setdefault(way, state.state)
        return rules.speed_text(found.get("download"), found.get("upload"))

    def speed_entities(self) -> list[str]:
        """The house's own speed test, from the Speedtest integration."""
        entities = er.async_get(self._hass).entities.values()
        return sorted(e.entity_id for e in entities if e.platform == "speedtestdotnet" and e.domain == "sensor" and not e.disabled_by)

    def health(self, device_id: str, devices: dict | None = None) -> dict[str, Any]:
        """A device line's figures: one detail, and whether it answers. Only whether an entity has a state is read, never a code."""
        device = (devices if devices is not None else self.health_devices()).get(device_id)
        if not device:
            return {"d": "Data not available"}
        states = [s for s in (self._hass.states.get(e) for e in device["entities"]) if s is not None]
        if device["kind"] == "ping":
            on = any(s.state == "on" for s in states)
            detail = self._speed(self.speed_entities()) if "internet" in device["name"].casefold() else ""
        elif device["kind"] == "router":
            on = any(s.state != "unavailable" for s in states)
            detail = "  ·  ".join(x for x in (device["ip"], self._speed(device["entities"])) if x)
        else:
            on = any(s.state != "unavailable" for s in states) or device["name"] == "Home Assistant Core"
            detail = device["version"] or next((str(v) for s in states if (v := s.attributes.get("installed_version"))), "")
        return {"d": detail, "on": on}

    def room(self, area: str) -> dict[str, Any]:
        """What a panel in [area] can show: its lights, its cards and what it starts with."""
        lights = []
        for entity_id in self._area_entities(area, "light"):
            state = self._hass.states.get(entity_id)
            members = state.attributes.get("entity_id") if state else None
            lights.append({"entity": entity_id, "name": self._name(entity_id), "members": list(members) if members else None})
        airer = AIRER_SWITCH in self._area_entities(area, "switch")
        cards: list[dict[str, Any]] = [{"type": "airer", "name": CARD_NAMES["airer"], "group": rules.CARD_GROUPS["airer"]}] if airer else []
        for kind, domain in rules.ENTITY_CARDS.items():
            # A thermostat heats more than the room it hangs in, so every one is offered.
            found = self._house_entities(domain) if kind == "climate" else self._area_entities(area, domain)
            cards += [{"type": kind, "entity": e, "name": self._name(e), "group": rules.CARD_GROUPS[kind]} for e in found]
        cards += [{"type": "device", "entity": i, "name": d["name"], "icon": d["icon"], "group": rules.CARD_GROUPS["device"]} for i, d in self.health_devices().items()]
        return {"area": area, "lights": lights, "cards": cards, "suggested": rules.suggest_items(lights, airer), "scenes": self.room_scenes(area)}
