"""The house check: on the hour (and when an administrator asks) make sure the house is as its schedules say (rules in house_check_logic.py).

It looks at what each routine, blind, fan and purifier schedule last said and at the presence sensors whose rooms have emptied, and puts right any
device that does not match: a light left on in an empty room, a blind that missed its close, a fan that missed its off. A device somebody changed by
hand lately is left alone. Every fix is a line in Activity, and the last check is kept for the Clive Admin row.

Kept in .storage/church_drive.house_check (only the last result). Websocket church_drive/house_check (read) and church_drive/house_check/run (admin).
"""

from __future__ import annotations

import asyncio
import logging
import time
from typing import Any, Callable

from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.event import async_track_time_change
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from .blind_schedule import BlindSchedule
from .blind_schedule_logic import due_between_at, mode_at
from .const import DOMAIN
from .house_check_logic import FIX, HAND, LOOK_BACK, STARTUP_S, UNREADABLE, clean_result, last_moment, room_is_empty, state_matches, summary_line, verdict
from .routines_logic import call_for, domain_of, occurrences

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
EVENT_CHANGED = "church_drive_house_check_changed"
CALL_TIMEOUT = 30


class HouseCheck:
    """Runs the hourly check and keeps its last result."""

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.house_check")
        self._last: dict[str, Any] | None = None
        self._unsub: list[Callable[[], None]] = []
        self._lock = asyncio.Lock()
        self._started = time.monotonic()

    async def async_start(self) -> None:
        self._last = clean_result((await self._store.async_load() or {}).get("last"))
        self._started = time.monotonic()
        # Half a minute past the hour: a routine due on the hour has been sent by then.
        self._unsub.append(async_track_time_change(self.hass, self._on_hour, minute=0, second=30))

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsub:
            unsub()
        self._unsub.clear()

    def status(self) -> dict[str, Any]:
        """The last check, for the app, with the line the row shows."""
        last = self._last
        return {
            "last": last,
            "line": summary_line(len(last["fixed"]), last["checked"], len(last["left"])) if last else "Not run yet",
            "running": self._lock.locked(),
        }

    @callback
    def _on_hour(self, _now: Any) -> None:
        if time.monotonic() - self._started < STARTUP_S:
            return
        self.hass.async_create_task(self.async_run("the hourly check"))

    # ---- the check ----------------------------------------------------------

    async def async_run(self, by: str) -> dict[str, Any]:
        """Check everything now. A check already running is waited for, not run twice."""
        if self._lock.locked():
            async with self._lock:
                return self.status()
        async with self._lock:
            self.hass.bus.async_fire(EVENT_CHANGED, {"running": True})
            now = dt_util.now()
            out: dict[str, Any] = {"checked": 0, "fixed": [], "left": [], "failed": []}
            for part in (self._routines, self._sensors, self._blinds):
                try:
                    await part(now, out)
                except Exception:  # noqa: BLE001 - one part failing must not stop the rest
                    _LOGGER.exception("House check: %s failed", getattr(part, "__name__", "a part"))
                    out["failed"].append(getattr(part, "__name__", "a part").strip("_"))
            self._last = clean_result({"at": now.isoformat(timespec="minutes"), "by": by, **out})
            await self._store.async_save({"last": self._last})
            self._note(by, out)
            self.hass.bus.async_fire(EVENT_CHANGED, {"running": False})
            return self.status()

    def _name(self, entity: str) -> str:
        state = self.hass.states.get(entity)
        return state.name if state is not None else entity

    def _note(self, by: str, out: dict[str, Any]) -> None:
        activity = self.hass.data.get(DOMAIN, {}).get("activity")
        if activity is None or not (out["fixed"] or out["failed"]):
            return
        text = summary_line(len(out["fixed"]), out["checked"], len(out["left"])) + (": " + ", ".join(out["fixed"][:6]) if out["fixed"] else "")
        activity.note_sensor("House check", text)

    async def _judge(self, entity: str, matches: bool | None, moment: Any, now: Any, out: dict[str, Any], label: str, fix: tuple[str, str, dict[str, Any]]) -> None:
        """Count one device, and put it right if it should be."""
        state = self.hass.states.get(entity)
        if state is None or matches is None or state.state in UNREADABLE:
            return
        out["checked"] += 1
        what = verdict(state.state, matches, moment, dt_util.as_local(state.last_changed), now)
        if what == HAND:
            out["left"].append(f"{self._name(entity)} ({label})")
        elif what == FIX:
            domain, service, data = fix
            try:
                async with asyncio.timeout(CALL_TIMEOUT):
                    await self.hass.services.async_call(domain, service, data, blocking=True)
                out["fixed"].append(f"{self._name(entity)} ({label})")
            except Exception as err:  # noqa: BLE001 - a device that does not answer is reported, not retried here
                _LOGGER.warning("House check: %s did not take %s.%s: %s", entity, domain, service, err)
                out["failed"].append(f"{self._name(entity)} ({label})")

    # ---- the parts ------------------------------------------------------------

    async def _routines(self, now: Any, out: dict[str, Any]) -> None:
        routines = self.hass.data.get(DOMAIN, {}).get("routines")
        actions = self.hass.data.get(DOMAIN, {}).get("sensor_actions")
        if routines is None:
            return
        latest: dict[str, tuple[Any, dict[str, Any]]] = {}  # entity -> (moment, routine)
        for item in routines.items():
            if not item["enabled"] or item["when"]["kind"] != "repeat":
                continue
            found = occurrences(item, now - LOOK_BACK, now, routines.sun)
            if not found:
                continue
            for entity in item["entities"]:
                if entity not in latest or found[-1] > latest[entity][0]:
                    latest[entity] = (found[-1], item)
        for entity, (moment, item) in latest.items():
            if actions is not None and actions.holding(entity):
                continue  # somebody is in the room (or the light is about to go back): not now
            state = self.hass.states.get(entity)
            if state is None:
                continue
            domain = domain_of(entity)
            if item["action"] == "scene":
                active = self.hass.data.get(DOMAIN, {}).get("active", {}).get(entity)
                matches: bool | None = state.state == "on" and active == item["value"]
            else:
                matches = state_matches(domain, item["action"], state.state)
            await self._judge(entity, matches, moment, now, out, item["name"], call_for(entity, item["action"], item["value"]))

    async def _sensors(self, now: Any, out: dict[str, Any]) -> None:
        actions = self.hass.data.get(DOMAIN, {}).get("sensor_actions")
        if actions is None:
            return
        for item in actions.items():
            if not item["enabled"] or item["off_action"] != "off":
                continue
            states = [self.hass.states.get(s) for s in item["sensors"]]
            if any(s is None for s in states):
                continue
            emptied = room_is_empty([s.state for s in states], [dt_util.as_local(s.last_changed) for s in states], item["off_delay"], now)
            if emptied is None:
                continue
            for light in item["lights"]:
                state = self.hass.states.get(light)
                if state is None or state.state in ("unavailable", "unknown"):
                    continue
                await self._judge(light, state.state == "off", emptied, now, out, f"{item['name']} room empty", ("light", "turn_off", {"entity_id": light}))

    async def _blinds(self, now: Any, out: dict[str, Any]) -> None:
        blinds = self.hass.data.get(DOMAIN, {}).get("blind_schedule")
        if blinds is None:
            return
        for entity, cfg in blinds.config().items():
            if not cfg["enabled"]:
                continue
            due = due_between_at(cfg["schedules"], now - LOOK_BACK, now)
            if due is None:
                continue
            action, moment = due
            state = self.hass.states.get(entity)
            if state is None:
                continue
            domain = domain_of(entity)
            # A blind opens and closes; a fan or humidifier turns on and off.
            matches = state_matches(domain, action if domain == "cover" else ("on" if action == "open" else "off"), state.state)
            mode = mode_at(cfg["schedules"], moment.weekday(), moment.strftime("%H:%M")) if action == "open" else None
            await self._judge(entity, matches, moment, now, out, f"{action} schedule", BlindSchedule._call(entity, action, mode))
