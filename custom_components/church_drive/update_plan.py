"""The planned-update flag (rules in update_plan_logic.py).

Set with `church_drive.update_planned` just before a Home Assistant update and cleared with `church_drive.update_done`. It is kept in the store
so it survives the restart, and clears itself a minute after Home Assistant has started again (or when it lapses). The apps read it from
`sensor.church_drive_update` while Home Assistant is up, and remember it when the line drops, so they show "Home Assistant updating".
"""

from __future__ import annotations

import logging
import time
from datetime import timedelta
from typing import Any

from homeassistant.const import EVENT_CALL_SERVICE, EVENT_HOMEASSISTANT_STARTED, EVENT_HOMEASSISTANT_STOP
from homeassistant.core import CALLBACK_TYPE, HomeAssistant, callback
from homeassistant.helpers.dispatcher import async_dispatcher_send
from homeassistant.helpers.event import async_call_later, async_track_point_in_time
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from .update_plan_logic import (
    QUIET_END, TAG, TITLE, back_text, clean_held, is_quiet, quiet_ends, live, new_plan, overnight_text, restarting_text, starting_text,
)

_LOGGER = logging.getLogger(__name__)
STORE_KEY = "church_drive.update_plan"
SIGNAL_UPDATE_PLAN = "church_drive_update_plan_signal"
SETTLE_SECONDS = 60
BACK_DELAY_SECONDS = 15  # let the push service come up before saying "back"


class UpdatePlan:
    def __init__(self, hass: HomeAssistant, version: str = "", notify: Any = None) -> None:
        self._hass = hass
        self._version = version
        self._notify = notify  # async (title, message, tag) -> None, to everyone; None = no announcements
        self._store: Store[dict] = Store(hass, 1, STORE_KEY)
        self.plan: dict[str, Any] | None = None
        self.held: list[str] = []
        self._timers: list[CALLBACK_TYPE] = []
        self._summary_timer: CALLBACK_TYPE | None = None
        self._listeners: list[CALLBACK_TYPE] = []

    async def _save(self) -> None:
        await self._store.async_save({"plan": self.plan, "held": self.held})

    async def async_load(self) -> None:
        saved = await self._store.async_load()
        if isinstance(saved, dict) and "plan" in saved:
            self.held = clean_held(saved.get("held"))
            saved = saved.get("plan")
        self.plan = live(saved, time.time())
        if self.held:
            self._arm_summary()
        if self.plan is not None:
            self.plan = {**self.plan, "restarted": True}
            # Home Assistant restarted with an update planned: it is done once it has settled, or when the plan lapses.
            self._arm_expiry()
            if self._hass.is_running:
                self._settle()
            else:
                self._timers.append(self._hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STARTED, lambda _e: self._settle()))

    @callback
    def async_stop(self) -> None:
        for cancel in self._timers:
            cancel()
        self._timers = []
        for cancel in self._listeners:
            cancel()
        self._listeners = []

    @callback
    def async_shutdown(self) -> None:
        self.async_stop()
        if self._summary_timer is not None:
            self._summary_timer()
            self._summary_timer = None

    def _settle(self) -> None:
        self._timers.append(async_call_later(self._hass, SETTLE_SECONDS, self._done))
        self._timers.append(async_call_later(self._hass, BACK_DELAY_SECONDS, self._say_back))

    def _quiet_now(self) -> bool:
        now = dt_util.now()
        return is_quiet(now.hour, now.minute, now.weekday())

    async def _say(self, message: str) -> None:
        if self._notify is None:
            return
        try:
            await self._notify(TITLE, message, TAG)
        except Exception:  # noqa: BLE001 - an announcement must never get in the way of the update
            _LOGGER.exception("The update notice couldn't be sent")

    async def _say_back(self, _now: Any = None) -> None:
        if self.plan is None or self.plan.get("silent"):
            return  # a silent update says nothing, not even the summary afterwards
        if self._quiet_now():
            self.held = [*self.held, self._version][-10:]
            await self._save()
            self._arm_summary()
        else:
            await self._say(back_text(self._version))

    def _arm_summary(self) -> None:
        if self._summary_timer is not None:
            self._summary_timer()
        end = quiet_ends(dt_util.now())
        self._summary_timer = async_track_point_in_time(self._hass, self._send_summary, end)

    async def _send_summary(self, _now: Any = None) -> None:
        self._summary_timer = None
        held, self.held = self.held, []
        await self._save()
        if held:
            await self._say(overnight_text(held))

    @callback
    def _on_call(self, event: Any) -> None:
        d = event.data or {}
        if d.get("domain") == "homeassistant" and d.get("service") in ("restart", "stop"):
            self._hass.async_create_task(self._say_restarting())

    @callback
    def _on_stop(self, _event: Any) -> None:
        self._hass.async_create_task(self._say_restarting())

    async def _say_restarting(self) -> None:
        if self.plan is None or self.plan.get("restarted"):
            return
        self.plan = {**self.plan, "restarted": True}
        await self._save()
        if not self.plan.get("silent") and not self._quiet_now():
            await self._say(restarting_text())

    def _arm_expiry(self) -> None:
        if self.plan is not None:
            self._timers.append(async_call_later(self._hass, max(1.0, self.plan["until"] - time.time()), self._done))

    async def _done(self, _now: Any = None) -> None:
        await self.async_clear()

    async def async_plan(self, version: Any = None, minutes: Any = None, silent: bool = False) -> dict[str, Any]:
        self.async_stop()
        self.plan = new_plan(version, minutes, time.time(), silent)
        self._arm_expiry()
        await self._save()
        self._listeners = [
            self._hass.bus.async_listen(EVENT_CALL_SERVICE, self._on_call),
            self._hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STOP, self._on_stop),
        ]
        async_dispatcher_send(self._hass, SIGNAL_UPDATE_PLAN)
        if not silent and not self._quiet_now():
            await self._say(starting_text())
        return self.plan

    async def async_clear(self) -> None:
        self.async_stop()
        if self.plan is None:
            return
        self.plan = None
        await self._save()
        async_dispatcher_send(self._hass, SIGNAL_UPDATE_PLAN)
