"""Room panels over ESPHome: pairing the one showing a code, then keeping it drawn and doing what is tapped on it.

A Clive Panel is an ESPHome device whose firmware says so (manufacturer church_drive, model clive_panel). It is sent its cards and
figures with its `configure` and `state` actions, and tells us what was tapped with the `esphome.clive_panel` event
(rules in room_panel_link_logic.py, settings in room_panels.py).
"""

from __future__ import annotations

import asyncio
import logging
import os
import time
from collections.abc import Callable
from datetime import datetime, timedelta
from typing import Any

from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.dispatcher import async_dispatcher_connect
from homeassistant.helpers.event import async_call_later, async_track_state_change_event, async_track_time_interval
from homeassistant.util import dt as dt_util

from . import room_panel_link_logic as rules
from .apply import members
from .const import DOMAIN, SIGNAL_ACTIVE
from .room_panel_logic import clean_id, clean_panel
from .select import SETTLE_SECONDS, colour_still_on, matches

_LOGGER = logging.getLogger(__name__)

MANUFACTURER = "church_drive"
MODEL = "clive_panel"
EVENT = "esphome.clive_panel"
CODE_ENTITY = "Pairing code"
INSIDE = "sensor.upstairs_temperature"
THERMOSTAT = "climate.upstairs"
WEATHER = "weather.forecast_home"
AIRER = "switch.heated_airer_plug"
# A new panel fetches its screen software from here over the home network (the screen can only take it over plain HTTP).
SCREEN_FILE = "terminal-eu.tft"
SCREEN_SOURCE = "https://github.com/ptaru/nspanel-terminal/raw/v0.8.0/firmware/terminal-eu.tft"
SCREEN_BYTES = 264936
ADOPT_SECONDS = 25
BOOST_SECONDS = 30 * 60
BOOST_DEGREES = 2


class PairError(ValueError):
    """Why a panel couldn't be paired: [code] for the apps, the message for a person."""

    def __init__(self, code: str, message: str) -> None:
        super().__init__(message)
        self.code = code


class RoomPanelLink:
    """The live side of the room panels."""

    def __init__(self, hass: HomeAssistant, panels: Any, library: Any, airer: Callable[[], Any] = lambda: None) -> None:
        self._hass = hass
        self._panels = panels
        self._library = library
        self._airer = airer
        self._boost_off: Callable[[], None] | None = None
        self._guesses = rules.Guesses()
        self._stop: list[Callable[[], None]] = []
        self._states: Callable[[], None] | None = None

    @callback
    def async_start(self) -> None:
        self._stop.append(self._hass.bus.async_listen(EVENT, self._tapped))
        self._stop.append(async_dispatcher_connect(self._hass, SIGNAL_ACTIVE, self._scene_applied))
        self._watch()
        # Some of what the panel shows changes with no entity changing (tonight's airer, a boost's minutes).
        self._stop.append(async_track_time_interval(self._hass, self._async_push_all_states, timedelta(seconds=60)))
        self._arm_boost()
        self._hass.async_create_background_task(self.async_fetch_screen(), "church_drive_panel_screen")

    async def async_fetch_screen(self) -> None:
        """Keep the panel's screen software in config/www, where a new panel looks for it."""
        path = self._hass.config.path("www", SCREEN_FILE)
        if await self._hass.async_add_executor_job(lambda: os.path.exists(path) and os.path.getsize(path) == SCREEN_BYTES):
            return
        try:
            async with async_get_clientsession(self._hass).get(SCREEN_SOURCE, timeout=60) as response:
                response.raise_for_status()
                data = await response.read()
            if len(data) != SCREEN_BYTES:
                raise ValueError(f"{len(data)} bytes, expected {SCREEN_BYTES}")

            def save() -> None:
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "wb") as out:
                    out.write(data)

            await self._hass.async_add_executor_job(save)
        except Exception:  # noqa: BLE001
            _LOGGER.warning("Couldn't fetch the room panel's screen software; a new panel can't set its screen up until this works", exc_info=True)

    @callback
    def async_stop(self) -> None:
        for stop in [*self._stop, self._states, self._boost_off]:
            if stop:
                stop()
        self._stop, self._states, self._boost_off = [], None, None

    # ---- the devices

    def devices(self) -> dict[str, str]:
        """Every Clive Panel Home Assistant knows: device id to its ESPHome name."""
        out = {}
        for device in dr.async_get(self._hass).devices.values():
            if device.manufacturer != MANUFACTURER or device.model != MODEL:
                continue
            for entry_id in device.config_entries:
                entry = self._hass.config_entries.async_get_entry(entry_id)
                if entry and entry.domain == "esphome" and entry.data.get("device_name"):
                    out[device.id] = entry.data["device_name"]
        return out

    def codes(self) -> dict[str, str]:
        """The code on each panel that is showing one."""
        out = {}
        devices = self.devices()
        for entry in er.async_get(self._hass).entities.values():
            if entry.device_id in devices and entry.platform == "esphome" and entry.original_name == CODE_ENTITY:
                state = self._hass.states.get(entry.entity_id)
                if state and (code := rules.valid_code(state.state)):
                    out[entry.device_id] = code
        return out

    async def async_pair(self, code: str, name: str, area: str, colour: str = "") -> str:
        """Set up the panel showing [code] for a room; returns its panel id. Raises PairError."""
        now = time.time()
        if self._guesses.locked(now):
            raise PairError("locked", "Too many wrong codes. Wait five minutes")
        digits = rules.valid_code(code)
        if not digits:
            raise PairError("bad_code", "Type all six characters")
        if ar.async_get(self._hass).async_get_area(area) is None:
            raise PairError("no_room", "Choose a room")
        device = rules.match(digits, self.codes())
        if not device:
            device = await self._adopt(digits)
        if not device:
            # Only a code that doesn't match one on a screen is a guess; a panel still on its way isn't.
            if not self.codes():
                raise PairError("no_panel", "No Clive Panel showing a code is on the network yet")
            self._guesses.missed(now)
            raise PairError("wrong_code", "No panel is showing that code")
        node = self.devices()[device]
        panel_id = clean_id(node)
        if not panel_id:
            raise PairError("bad_name", "That panel's device name is too long to use")
        room = ar.async_get(self._hass).async_get_area(area).name
        await self._panels.async_set(panel_id, {"name": name or f"{room} panel", "area": area, "device": device, "node": node, **({"colour": colour} if colour else {})})
        self._watch()
        await self.async_push(panel_id)
        return panel_id

    async def _adopt(self, code: str) -> str | None:
        """A new panel on the Wi-Fi is only "discovered" so far: add the ones waiting, then look for the code again."""
        esphome = self._hass.config_entries.flow
        added = False
        for flow in esphome.async_progress_by_handler("esphome"):
            names = str((flow.get("context") or {}).get("title_placeholders", {}).get("name", "")).lower()
            if (flow.get("context") or {}).get("source") != "zeroconf" or not ("clive-panel" in names or "clive panel" in names):
                continue
            try:
                await esphome.async_configure(flow["flow_id"], {})
                added = True
            except Exception:  # noqa: BLE001
                _LOGGER.warning("Couldn't add the discovered panel %s", names, exc_info=True)
        if not added:
            return None
        for _ in range(ADOPT_SECONDS):
            if device := rules.match(code, self.codes()):
                return device
            await asyncio.sleep(1)
        return None

    # ---- sending

    def _scene_names(self, area: str) -> list[str]:
        found = [self._library.find(key) for key in self._panels.room_scenes(area)] if self._library else []
        return [scene[1]["name"] for scene in found if scene]

    def _get(self, entity_id: str) -> tuple[str, dict] | None:
        state = self._hass.states.get(entity_id)
        return None if state is None or state.state in ("unavailable", "unknown") else (state.state, dict(state.attributes))

    async def _call(self, node: str, action: str, payload: dict) -> None:
        service = f"{node.replace('-', '_')}_{action}"
        if not self._hass.services.has_service("esphome", service):
            return  # the panel is off or away; it asks again when it connects
        try:
            await self._hass.services.async_call("esphome", service, {"payload": rules.compact(payload)}, blocking=True)
        except Exception:  # noqa: BLE001
            _LOGGER.warning("The room panel %s didn't take %s", node, action, exc_info=True)

    def _looks(self, record: dict) -> dict[str, dict]:
        """The name and icon of each thermostat and device line, by the card's entity."""
        devices = self._panels.health_devices() if any(c["type"] == "device" for c in record["items"]) else {}
        out = {}
        for card in record["items"]:
            if card["type"] == "device":
                out[card["entity"]] = devices.get(card["entity"]) or {"name": "Device", "icon": "server"}
            elif card["type"] == "climate":
                found = self._hass.states.get(card["entity"])
                out[card["entity"]] = {"name": (found.attributes.get("friendly_name") if found else None) or "Heating"}
        return out

    def _device_figures(self, record: dict) -> dict[str, dict]:
        wanted = [c["entity"] for c in rules.cards(record) if c["type"] == "device"]
        if not wanted:
            return {}
        devices = self._panels.health_devices()
        return {i: self._panels.health(i, devices) for i in wanted}

    def preview(self, panel_id: str, settings: dict | None = None) -> dict[str, Any]:
        """What the panel is sent, with [settings] tried on but not saved: the app draws its preview from this."""
        record = self._panels.panels.get(panel_id)
        if not record:
            raise ValueError("There is no such panel")
        record = {**clean_panel(settings or {}, record), "speaks": 2}
        return {"config": self._config_for(record), "state": self._state_for(record)}

    def _config_for(self, record: dict) -> dict[str, Any]:
        colour = next((c["hex"] for c in self._panels.listing()["colours"] if c["name"] == record["colour"]), "#00674F")
        return rules.config(record, colour, self._scene_names(record["area"]), self._looks(record))

    @callback
    def _scene_applied(self) -> None:
        """A scene was applied somewhere: light its tile now, and check again once the lights have settled."""
        self._hass.async_create_task(self._async_push_all_states())
        async_call_later(self._hass, SETTLE_SECONDS + 1, self._async_push_all_states)

    def _scene_on(self, record: dict) -> str:
        """The name of the room's scene that is on now, or empty."""
        lights = rules.room_lights(record)
        if not lights or not self._library:
            return ""
        data = self._hass.data.get(DOMAIN, {})
        active = data.get("active", {})
        scenes = self._library.all()
        found = rules.last_scene(lights, {e: members(self._hass, e) for e in active}, active, data.get("applied_wall", {}))
        if found is None or found[0] not in scenes:
            return ""
        key, since = found
        room = ar.async_get(self._hass).async_get_area(record["area"])
        spec = scenes[key]
        on = time.time() - since < SETTLE_SECONDS or (
            colour_still_on(self._hass, lights, room.name if room else record["name"], since) if spec["kind"] == "colour" else matches(self._hass, spec, lights, False)
        )
        return spec["name"] if on else ""

    async def async_push_state(self, panel_id: str) -> None:
        record = self._panels.panels.get(panel_id)
        if record and record.get("node"):
            await self._call(await self._node(panel_id, record), "state", self._state_for(record))

    async def _node(self, panel_id: str, record: dict) -> str:
        """The panel's ESPHome name now: new software can rename it (the self-updating build adds its address to the name)."""
        node = self.devices().get(record.get("device"), record["node"])
        if node != record["node"]:
            await self._panels.async_set(panel_id, {"node": node})
        return node

    def _state_for(self, record: dict) -> dict[str, Any]:
        out = rules.state(record, self._get, INSIDE, THERMOSTAT, WEATHER, AIRER, self._device_figures(record))
        area = ar.async_get(self._hass).async_get_area(record["area"])
        running = self._hass.states.get(AIRER)
        since = self._clock_text(running.last_changed) if running and running.state == "on" else ""
        people = [p.state for p in self._hass.states.async_all("person")]
        away = bool(people) and "home" not in people
        out["n"] = rules.notes(record, self._get, area.name if area else record["name"], INSIDE, THERMOSTAT, AIRER, away, since)
        if (airer := self._airer()) is not None and any(c["type"] == "airer" for c in rules.cards(record)):
            out["air"] = rules.air(airer.status(), bool(running and running.state == "on"), self._clock_text)
        out["scene"] = self._scene_on(record)
        boost = self._panels.boost
        out["boost"] = max(1, round((boost["until"] - time.time()) / 60)) if boost else 0
        return out

    @staticmethod
    def _clock_text(when: Any) -> str:
        """A time of day here, from a datetime, a timestamp or an ISO string."""
        if isinstance(when, (int, float)):
            when = dt_util.utc_from_timestamp(when)
        elif isinstance(when, str):
            when = dt_util.parse_datetime(when)
        return dt_util.as_local(when).strftime("%H:%M") if isinstance(when, datetime) else ""

    async def _async_push_all_states(self, _now: Any = None) -> None:
        for panel_id in list(self._panels.panels):
            await self.async_push_state(panel_id)

    # ---- heating boost: the thermostat up two degrees for half an hour, then back

    async def _async_boost(self, on: bool) -> None:
        boost = self._panels.boost
        if on and not boost:
            state = self._hass.states.get(THERMOSTAT)
            before = state.attributes.get("temperature") if state else None
            if before is None:
                return
            raised = min(float(state.attributes.get("max_temp", 32)), float(before) + BOOST_DEGREES)
            await self._panels.async_set_boost({"until": time.time() + BOOST_SECONDS, "before": float(before), "raised": raised})
            await self._hass.services.async_call("climate", "set_temperature", {"entity_id": THERMOSTAT, "temperature": raised}, blocking=True)
            self._arm_boost()
        elif not on and boost:
            await self._async_end_boost()

    @callback
    def _arm_boost(self) -> None:
        if self._boost_off:
            self._boost_off()
            self._boost_off = None
        if boost := self._panels.boost:
            self._boost_off = async_call_later(self._hass, max(1.0, boost["until"] - time.time()), self._async_end_boost)

    async def _async_end_boost(self, _now: Any = None) -> None:
        boost = self._panels.boost
        if not boost:
            return
        await self._panels.async_set_boost(None)
        self._arm_boost()
        state = self._hass.states.get(THERMOSTAT)
        # Someone who has changed the temperature since keeps what they chose.
        if state and state.attributes.get("temperature") == boost["raised"]:
            await self._hass.services.async_call("climate", "set_temperature", {"entity_id": THERMOSTAT, "temperature": boost["before"]}, blocking=True)
        await self._async_push_all_states()

    # ---- what only the integration can do for a tap

    async def _async_own(self, panel_id: str, record: dict, action: str, value: str) -> bool:
        """Screen settings, the airer's start and the boost; True when [action] was one of them."""
        if action == "screen":
            if change := rules.screen_change(value):
                await self._panels.async_set(panel_id, {"screen": change})
            return True
        if action == "boost":
            await self._async_boost(value == "on")
        elif action in ("airer_start", "airer_minutes", "airer_tonight", "airer_stop"):
            airer = self._airer()
            if airer is None or not any(c["type"] == "airer" for c in rules.cards(record)):
                return False
            try:
                if action == "airer_stop":
                    await airer.async_stop_run()
                elif action == "airer_minutes":
                    await airer.async_set_settings({"minutes": int(value)})
                elif action == "airer_start":
                    await airer.async_start_run(None, value == "normal", False)
                elif value != "on":
                    status = airer.status()
                    if status["waiting"]:
                        await airer.async_stop_run()
                    else:
                        await airer.async_answer(0)
                elif airer.status()["settings"]["daily"]:
                    await airer.async_answer(airer.status()["settings"]["minutes"])
                else:
                    await airer.async_start_run(None, False, True)  # at the next cheap rate
            except ValueError as err:
                _LOGGER.warning("The airer didn't take %s from a room panel: %s", action, err)
        else:
            return False
        await self.async_push_state(panel_id)
        return True

    async def async_push(self, panel_id: str) -> None:
        """Send a panel everything: what to draw, then its figures."""
        record = self._panels.panels.get(panel_id)
        if not record or not record.get("node"):
            return
        await self._call(await self._node(panel_id, record), "configure", self._config_for(record))
        await self.async_push_state(panel_id)

    async def async_refresh(self) -> None:
        """After settings, colours or scenes changed: watch the right entities and redraw every panel."""
        self._watch()
        for panel_id in list(self._panels.panels):
            await self.async_push(panel_id)

    async def async_unpair(self, node: str) -> None:
        """A removed panel goes back to showing its code."""
        await self._call(node, "unpair", {})
        self._watch()

    @callback
    def _watch(self) -> None:
        if self._states:
            self._states()
            self._states = None
        paired = {i: r for i, r in self._panels.panels.items() if r.get("node")}
        wanted = {i: set(rules.watched(r, INSIDE, THERMOSTAT, WEATHER, AIRER)) for i, r in paired.items()}
        if any(c["type"] == "device" for r in paired.values() for c in rules.cards(r)):
            devices = self._panels.health_devices()
            for panel_id, record in paired.items():
                for card in rules.cards(record):
                    if card["type"] == "device" and (device := devices.get(card["entity"])):
                        # A hub's scenes and switches say nothing about its health; its checks and versions do.
                        wanted[panel_id].update(e for e in device["entities"] if e.split(".")[0] in ("binary_sensor", "update"))
        entities = sorted(set().union(*wanted.values())) if wanted else []
        if not entities:
            return

        @callback
        def changed(event: Event) -> None:
            for panel_id, its in wanted.items():
                if event.data["entity_id"] in its:
                    self._hass.async_create_task(self.async_push_state(panel_id))

        self._states = async_track_state_change_event(self._hass, entities, changed)

    # ---- taps

    async def _tapped(self, event: Event) -> None:
        device = event.data.get("device_id")
        found = next(((i, r) for i, r in self._panels.panels.items() if device and r.get("device") == device), None)
        if not found:
            # A panel that believes it is paired but isn't any more (removed while it was off) goes back to its code.
            if event.data.get("action") == "hello" and event.data.get("value") == "paired" and (node := self.devices().get(device)):
                await self.async_unpair(node)
            return
        panel_id, record = found
        if event.data.get("action") == "hello":  # it has just started or reconnected
            speaks = int(str(event.data.get("card") or "0")) if str(event.data.get("card") or "0").isdigit() else 0
            if speaks != record.get("speaks", 0):
                await self._panels.async_set(panel_id, {"speaks": speaks})
                self._watch()
            await self.async_push(panel_id)
            return
        if await self._async_own(panel_id, record, str(event.data.get("action")), str(event.data.get("value"))):
            return
        for domain, service, data in rules.actions(record, dict(event.data), self._scene_names(record["area"]), AIRER):
            await self._hass.services.async_call(domain, service, data, context=event.context)
