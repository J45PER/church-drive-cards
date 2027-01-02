"""Church Drive sensors.

- Device health: how many watched devices need attention. Its `devices`
  attribute holds each watched entity's status for the cards (the Device
  Health card and the "not responding" banner on device cards).
- People: how many people live here. Its attributes say who they are and who
  gets each kind of notification, for automations and templates:
  `assign` ({kind: [first names]}), `everyone` ({kind: true when set to
  everyone}) and `people` (name, first, entity_id, admin, home, place, zone,
  places, list): `place` is where they are in their own words (Home, Work,
  a zone's name, Away), `zone` the zone's name when it's not Home.
- Assistant: the voice assistant's name, so its Assist prompt can say
  `{{ states('sensor.church_drive_assistant') }}` and never hard-codes it.
"""

from __future__ import annotations

from datetime import datetime, timezone
from typing import Any

from homeassistant.components.sensor import SensorEntity
from homeassistant.config_entries import ConfigEntry
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.dispatcher import async_dispatcher_connect
from homeassistant.helpers.entity_platform import AddEntitiesCallback

from .const import CONF_ASSISTANT_NAME, DEFAULT_ASSISTANT_NAME, DOMAIN, SIGNAL_HEALTH
from .colours import SIGNAL_COLOURS
from .proposals import SIGNAL_PROPOSALS
from .people import SIGNAL_PEOPLE
from .update_plan import SIGNAL_UPDATE_PLAN
from .panels import SIGNAL_PANEL_ADDED, PanelManager, get_manager, panel_signal


async def async_setup_entry(
    hass: HomeAssistant, entry: ConfigEntry, async_add_entities: AddEntitiesCallback
) -> None:
    entities: list[SensorEntity] = [AssistantSensor(entry)]
    if hass.data[DOMAIN].get("health") is not None:
        entities.append(DeviceHealthSensor(hass))
    if hass.data[DOMAIN].get("people") is not None:
        entities.append(PeopleSensor(hass))
    if hass.data[DOMAIN].get("colours") is not None:
        entities.append(ColoursSensor(hass))
    if hass.data[DOMAIN].get("proposals") is not None:
        entities.append(ProposalsSensor(hass))
    if hass.data[DOMAIN].get("update_plan") is not None:
        entities.append(UpdatePlanSensor(hass))
    async_add_entities(entities)
    _add_panel_codes(hass, entry, async_add_entities)


def _add_panel_codes(hass: HomeAssistant, entry: ConfigEntry, async_add_entities: AddEntitiesCallback) -> None:
    """Each wall panel's pairing code, now and as panels are added."""
    manager = get_manager(hass)
    if manager is None:
        return
    known: set[str] = set()

    @callback
    def add(panel_id: str) -> None:
        if panel_id not in known and manager.exists(panel_id):
            known.add(panel_id)
            async_add_entities([PanelPairingCode(manager, panel_id)])

    for panel_id in manager.ids():
        add(panel_id)
    entry.async_on_unload(async_dispatcher_connect(hass, SIGNAL_PANEL_ADDED, add))


class PanelPairingCode(SensorEntity):
    """The code a wall panel shows on its Pair or reset sheet (the panel's card reads this, config key `pairing_code_entity`).

    It changes every ten minutes, after a reset and after it has been used. An administrator types it into Clive Admin to confirm the panel in front of them.
    """

    _attr_should_poll = False
    _attr_has_entity_name = True
    _attr_name = "Pairing code"
    _attr_icon = "mdi:shield-key"

    def __init__(self, manager: PanelManager, panel_id: str) -> None:
        self._manager = manager
        self._panel = panel_id
        self._attr_unique_id = f"{panel_id}_pairing_code"
        self._attr_device_info = manager.device_info(panel_id)

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, panel_signal(self._panel), self.async_write_ha_state))

    @property
    def available(self) -> bool:
        return self._manager.exists(self._panel)

    @property
    def native_value(self) -> str | None:
        code = self._manager.code(self._panel)
        return code[0] if code else None

    @property
    def extra_state_attributes(self) -> dict[str, object]:
        code = self._manager.code(self._panel)
        return {"panel": self._panel, "paired": self._manager.paired(self._panel), "expires": datetime.fromtimestamp(code[1], timezone.utc).isoformat() if code else None}


class AssistantSensor(SensorEntity):
    """The voice assistant's name (changed in Church Drive's options, which reload the entry)."""

    _attr_should_poll = False
    _attr_icon = "mdi:account-voice"
    _attr_name = "Church Drive assistant"
    _attr_unique_id = f"{DOMAIN}_assistant"

    def __init__(self, entry: ConfigEntry) -> None:
        self._entry = entry

    @property
    def native_value(self) -> str:
        return (self._entry.options.get(CONF_ASSISTANT_NAME) or "").strip() or DEFAULT_ASSISTANT_NAME


class ColoursSensor(SensorEntity):
    """The colour palettes' revision, with the glow palette of each kind of Clive card as an attribute (clive_show_card reads it)."""

    _attr_should_poll = False
    _attr_icon = "mdi:palette"
    _attr_name = "Church Drive colours"
    _attr_unique_id = f"{DOMAIN}_colours"

    def __init__(self, hass: HomeAssistant) -> None:
        self._hass = hass

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_COLOURS, self.async_write_ha_state))

    @property
    def native_value(self) -> int:
        return self._hass.data[DOMAIN]["colours"].revision

    @property
    def extra_state_attributes(self) -> dict[str, Any]:
        return {"kind_palettes": self._hass.data[DOMAIN]["colours"].config["kind_palettes"]}


class ProposalsSensor(SensorEntity):
    """How many changes sent from the Manager website wait to be checked, with each as an attribute so they can be read, checked and applied."""

    _attr_should_poll = False
    _attr_icon = "mdi:clipboard-check-outline"
    _attr_name = "Church Drive proposals"
    _attr_unique_id = f"{DOMAIN}_proposals"

    def __init__(self, hass: HomeAssistant) -> None:
        self._hass = hass

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_PROPOSALS, self.async_write_ha_state))

    @property
    def native_value(self) -> int:
        return len(self._hass.data[DOMAIN]["proposals"].pending)

    @property
    def extra_state_attributes(self) -> dict[str, Any]:
        return {"pending": self._hass.data[DOMAIN]["proposals"].pending}


class UpdatePlanSensor(SensorEntity):
    """"planned" while a Home Assistant update has been announced (with its `version` and `until`), otherwise "none". The apps read it to say
    "Home Assistant updating" instead of "No connection" while the house restarts."""

    _attr_should_poll = False
    _attr_icon = "mdi:update"
    _attr_name = "Church Drive update"
    _attr_unique_id = f"{DOMAIN}_update"

    def __init__(self, hass: HomeAssistant) -> None:
        self._hass = hass

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_UPDATE_PLAN, self.async_write_ha_state))

    @property
    def native_value(self) -> str:
        return "planned" if self._hass.data[DOMAIN]["update_plan"].plan else "none"

    @property
    def extra_state_attributes(self) -> dict[str, Any]:
        plan = self._hass.data[DOMAIN]["update_plan"].plan or {}
        return {"version": plan.get("version", ""), "until": plan.get("until"), "restarted": bool(plan.get("restarted"))}


class DeviceHealthSensor(SensorEntity):
    """Number of watched devices that look stale; details as attributes."""

    _attr_should_poll = False
    _attr_icon = "mdi:heart-pulse"
    _attr_name = "Church Drive device health"
    _attr_unique_id = f"{DOMAIN}_device_health"
    _attr_native_unit_of_measurement = "devices"

    def __init__(self, hass: HomeAssistant) -> None:
        self._health = hass.data[DOMAIN]["health"]

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_HEALTH, self._update))

    @callback
    def _update(self) -> None:
        self.async_write_ha_state()

    @property
    def native_value(self) -> int:
        return sum(1 for d in self._health.summary().values() if d["status"] != "ok")

    @property
    def extra_state_attributes(self) -> dict[str, Any]:
        return {"devices": self._health.summary()}


class PeopleSensor(SensorEntity):
    """The house's people and who gets each kind of notification."""

    _attr_should_poll = False
    _attr_icon = "mdi:account-group"
    _attr_name = "Church Drive people"
    _attr_unique_id = f"{DOMAIN}_people"
    _attr_native_unit_of_measurement = "people"

    def __init__(self, hass: HomeAssistant) -> None:
        self._people = hass.data[DOMAIN]["people"]

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_PEOPLE, self._update))

    @callback
    def _update(self) -> None:
        self.async_write_ha_state()

    @property
    def native_value(self) -> int:
        return len(self._people.people())

    @property
    def extra_state_attributes(self) -> dict[str, Any]:
        people = [
            {k: p[k] for k in ("name", "first", "entity_id", "admin", "home", "place", "zone", "places", "cars", "picture", "list", "located", "stale", "since", "why", "raw")}
            for p in self._people.people()
        ]
        return {
            "people": people,
            "assign": self._people.assigned_names(),
            "car_views": self._people.car_views(),
            "everyone": self._people.everyone(),
            "access": self._people.access_entities(),
            "computers": self._people.computers(),
            "push": self._people.push_services(),
            "rev": self._people.rev,
        }
