"""Wall panels in Home Assistant: each is an `assist_satellite` (its state is what the panel's card and the house read), has a pairing code
sensor and its own Clive conversation agent that speaks its answers through the panel (rules in panel_logic.py).

An administrator adds a panel (`church_drive.panel_add`, or the websocket command the Admin app uses), reads the code it shows and confirms
them (`church_drive.panel_pair`). Until then the panel is not paired and nothing is spoken on it. Reset puts it back there with a new code.
Nothing Clive says is sent to the panel as text: it gets the audio's address only.
"""

from __future__ import annotations

import asyncio
import logging
import time
import uuid
from datetime import timedelta
from typing import Any, Callable

from homeassistant.core import CALLBACK_TYPE, HomeAssistant, callback
from homeassistant.exceptions import HomeAssistantError
from homeassistant.helpers import device_registry as dr, entity_registry as er
from homeassistant.helpers.device_registry import DeviceInfo
from homeassistant.helpers.dispatcher import async_dispatcher_send
from homeassistant.helpers.event import async_track_time_interval
from homeassistant.helpers.storage import Store

from .const import DOMAIN
from .panel_logic import PairingCode, clean_panel_id, clean_state

_LOGGER = logging.getLogger(__name__)

STORE_KEY = "church_drive.panels"
SIGNAL_PANEL_ADDED = "church_drive_panel_added"
SIGNAL_PANEL_CHANGED = "church_drive_panel_changed_{}"
ANNOUNCE_SECONDS = 90
MODEL = "Shelly Wall Display XL"


def panel_signal(panel_id: str) -> str:
    return SIGNAL_PANEL_CHANGED.format(panel_id)


class PanelError(HomeAssistantError):
    """A panel request that cannot be done; `code` is the short reason the websocket commands send back."""

    def __init__(self, code: str, message: str) -> None:
        super().__init__(message)
        self.code = code


class PanelManager:
    """The panels, kept in storage; codes, states and who is listening are in memory only."""

    def __init__(self, hass: HomeAssistant) -> None:
        self._hass = hass
        self._store: Store[dict] = Store(hass, 1, STORE_KEY)
        self.records: dict[str, dict[str, Any]] = {}
        self._codes: dict[str, PairingCode] = {}
        self._states: dict[str, str] = {}
        self._listeners: dict[str, dict[int, Callable[[dict[str, Any]], None]]] = {}
        self._waiting: dict[str, asyncio.Future[None]] = {}
        self._next = 0
        self._unsub: CALLBACK_TYPE | None = None

    # ---- lifecycle

    async def async_load(self) -> None:
        saved = await self._store.async_load() or {}
        for raw_id, record in (saved.get("panels") or {}).items():
            panel_id = clean_panel_id(raw_id)
            if panel_id and isinstance(record, dict):
                self.records[panel_id] = {"name": str(record.get("name") or panel_id), "paired_at": record.get("paired_at"), "paired_by": record.get("paired_by")}
                self._codes[panel_id] = PairingCode(time.time())
                self._states[panel_id] = "idle"

    @callback
    def async_start(self) -> None:
        """A code that ran out is replaced (and shown) without anyone asking."""
        self._unsub = async_track_time_interval(self._hass, self._rotate_expired, timedelta(seconds=30))

    @callback
    def async_stop(self) -> None:
        if self._unsub:
            self._unsub()
            self._unsub = None

    async def _save(self) -> None:
        await self._store.async_save({"panels": self.records})

    @callback
    def _rotate_expired(self, _now: Any = None) -> None:
        now = time.time()
        for panel_id, code in self._codes.items():
            if code.expired(now):
                code.rotate(now)
                async_dispatcher_send(self._hass, panel_signal(panel_id))

    # ---- reading

    def ids(self) -> list[str]:
        return sorted(self.records)

    def listing(self) -> list[dict[str, Any]]:
        """What the Admin app and automations see. The pairing code is not in it: it is only on the panel and in its sensor."""
        return [
            {"panel": i, "name": r["name"], "paired": self.paired(i), "paired_at": r.get("paired_at"), "paired_by": r.get("paired_by"),
             "state": self._states.get(i, "idle"), "connected": self.connected(i)}
            for i, r in sorted(self.records.items())
        ]

    def exists(self, panel_id: str) -> bool:
        return panel_id in self.records

    def paired(self, panel_id: str) -> bool:
        return bool((self.records.get(panel_id) or {}).get("paired_at"))

    def name(self, panel_id: str) -> str:
        return (self.records.get(panel_id) or {}).get("name") or panel_id

    def state(self, panel_id: str) -> str:
        return self._states.get(panel_id, "idle")

    def connected(self, panel_id: str) -> bool:
        return bool(self._listeners.get(panel_id))

    def code(self, panel_id: str) -> tuple[str, float] | None:
        c = self._codes.get(panel_id)
        return (c.code, c.expires()) if c else None

    def device_info(self, panel_id: str) -> DeviceInfo:
        return DeviceInfo(identifiers={(DOMAIN, f"panel_{panel_id}")}, name=self.name(panel_id), manufacturer="Church Drive", model=MODEL)

    def satellite_entity_id(self, panel_id: str) -> str | None:
        """The panel's assist_satellite entity id, as the registry has it."""
        return er.async_get(self._hass).async_get_entity_id("assist_satellite", DOMAIN, f"{panel_id}_satellite")

    def panel_for_conversation(self, unique_id: str | None) -> str | None:
        for panel_id in self.records:
            if unique_id == f"{panel_id}_clive":
                return panel_id
        return None

    # ---- changing

    async def async_add(self, raw_id: Any, name: Any) -> str:
        panel_id = clean_panel_id(raw_id)
        if panel_id is None:
            raise PanelError("bad_id", "A panel's id is lower case letters, digits and underscores, starting with a letter")
        if panel_id in self.records:
            raise PanelError("exists", f"There is already a panel called {panel_id}")
        label = " ".join(str(name or "").split())[:40] or panel_id.replace("_", " ").capitalize() + " panel"
        self.records[panel_id] = {"name": label, "paired_at": None, "paired_by": None}
        self._codes[panel_id] = PairingCode(time.time())
        self._states[panel_id] = "idle"
        await self._save()
        async_dispatcher_send(self._hass, SIGNAL_PANEL_ADDED, panel_id)
        return panel_id

    async def async_remove(self, panel_id: str) -> None:
        self._need(panel_id)
        ent_reg = er.async_get(self._hass)
        device_ids: set[str] = set()
        for entry in list(er.async_entries_for_config_entry(ent_reg, self._config_entry_id())):
            if entry.unique_id.startswith(f"{panel_id}_"):
                if entry.device_id:
                    device_ids.add(entry.device_id)
                ent_reg.async_remove(entry.entity_id)
        for device_id in device_ids:  # found through its entities: looking a device up by identifier is deprecated in newer Home Assistant
            dr.async_get(self._hass).async_remove_device(device_id)
        for table in (self.records, self._codes, self._states, self._listeners):
            table.pop(panel_id, None)
        await self._save()

    def _config_entry_id(self) -> str:
        entries = self._hass.config_entries.async_entries(DOMAIN)
        return entries[0].entry_id if entries else ""

    def _need(self, panel_id: str) -> None:
        if panel_id not in self.records:
            raise PanelError("unknown_panel", f"There is no panel called {panel_id}")

    def showing(self, code: str) -> str | None:
        """The unpaired panel showing [code], without using the code up; None if there isn't one."""
        now = time.time()
        found = [panel_id for panel_id, c in self._codes.items()
                 if not self.records.get(panel_id, {}).get("paired") and not c.expired(now) and c.code == code]
        return found[0] if len(found) == 1 else None

    async def async_pair(self, panel_id: str, code: Any, user: str | None) -> None:
        """Confirm the code the panel shows. Anything but a right code leaves it unpaired."""
        self._need(panel_id)
        outcome = self._codes[panel_id].check(code, time.time())
        async_dispatcher_send(self._hass, panel_signal(panel_id))
        if outcome != "ok":
            raise PanelError(outcome, {"wrong": "That is not the code on the panel", "expired": "That code ran out; the panel shows a new one",
                                       "locked": "Too many wrong codes. Wait a few minutes"}[outcome])
        self.records[panel_id]["paired_at"] = time.time()
        self.records[panel_id]["paired_by"] = user
        await self._save()
        async_dispatcher_send(self._hass, panel_signal(panel_id))

    async def async_reset(self, panel_id: str) -> None:
        """Unpair: nothing is spoken on the panel until an administrator confirms its new code."""
        self._need(panel_id)
        self.records[panel_id]["paired_at"] = None
        self.records[panel_id]["paired_by"] = None
        self._codes[panel_id].rotate(time.time())
        self._states[panel_id] = "idle"
        await self._save()
        async_dispatcher_send(self._hass, panel_signal(panel_id))

    @callback
    def report_state(self, panel_id: str, raw: Any) -> None:
        """The panel says what it is doing (it listens on its own microphone, so only it knows)."""
        self._need(panel_id)
        state = clean_state(raw)
        if state is None:
            raise PanelError("bad_state", "The state is idle, listening, processing or responding")
        if not self.paired(panel_id):
            raise PanelError("not_paired", "The panel is not paired")
        self._states[panel_id] = state
        async_dispatcher_send(self._hass, panel_signal(panel_id))

    @callback
    def set_state(self, panel_id: str, state: str) -> None:
        """The house sets it (answering a question, announcing)."""
        if panel_id in self.records and clean_state(state):
            self._states[panel_id] = state
            async_dispatcher_send(self._hass, panel_signal(panel_id))

    # ---- speaking

    @callback
    def listen(self, panel_id: str, send: Callable[[dict[str, Any]], None]) -> CALLBACK_TYPE:
        """The panel's open line (websocket): what it is sent is audio to play. Returns the way to hang up."""
        self._need(panel_id)
        self._next += 1
        key = self._next
        self._listeners.setdefault(panel_id, {})[key] = send
        async_dispatcher_send(self._hass, panel_signal(panel_id))

        @callback
        def hang_up() -> None:
            self._listeners.get(panel_id, {}).pop(key, None)
            async_dispatcher_send(self._hass, panel_signal(panel_id))

        return hang_up

    async def async_speak(self, panel_id: str, url: str, preannounce_url: str | None = None) -> None:
        """Send the panel the address of audio and wait until it says it has played (or the time runs out).

        The message has no words in it, on purpose: nothing Clive says is written on the panel.
        """
        self._need(panel_id)
        if not self.paired(panel_id):
            raise PanelError("not_paired", "The panel is not paired, so it cannot speak")
        listeners = list(self._listeners.get(panel_id, {}).values())
        if not listeners:
            raise PanelError("not_connected", "The panel is not connected")
        announce_id = uuid.uuid4().hex
        done: asyncio.Future[None] = self._hass.loop.create_future()
        self._waiting[announce_id] = done
        try:
            for send in listeners:
                send({"type": "announce", "announce_id": announce_id, "url": url, "preannounce_url": preannounce_url})
            await asyncio.wait_for(done, ANNOUNCE_SECONDS)
        except TimeoutError:
            _LOGGER.warning("The %s panel did not say it had finished speaking", panel_id)
        finally:
            self._waiting.pop(announce_id, None)

    @callback
    def speak_done(self, announce_id: str) -> None:
        future = self._waiting.get(announce_id)
        if future and not future.done():
            future.set_result(None)


def get_manager(hass: HomeAssistant) -> PanelManager | None:
    return hass.data.get(DOMAIN, {}).get("panels")
