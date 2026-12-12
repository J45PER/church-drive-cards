"""The planned-update flag (rules in update_plan_logic.py).

Set with `church_drive.update_planned` just before a Home Assistant update and cleared with `church_drive.update_done`. It is kept in the store
so it survives the restart, and clears itself a minute after Home Assistant has started again (or when it lapses). The apps read it from
`sensor.church_drive_update` while Home Assistant is up, and remember it when the line drops, so they show "Home Assistant updating".
"""

from __future__ import annotations

import time
from typing import Any

from homeassistant.const import EVENT_HOMEASSISTANT_STARTED
from homeassistant.core import CALLBACK_TYPE, HomeAssistant, callback
from homeassistant.helpers.dispatcher import async_dispatcher_send
from homeassistant.helpers.event import async_call_later
from homeassistant.helpers.storage import Store

from .update_plan_logic import live, new_plan

STORE_KEY = "church_drive.update_plan"
SIGNAL_UPDATE_PLAN = "church_drive_update_plan_signal"
SETTLE_SECONDS = 60


class UpdatePlan:
    def __init__(self, hass: HomeAssistant) -> None:
        self._hass = hass
        self._store: Store[dict] = Store(hass, 1, STORE_KEY)
        self.plan: dict[str, Any] | None = None
        self._timers: list[CALLBACK_TYPE] = []

    async def async_load(self) -> None:
        self.plan = live(await self._store.async_load(), time.time())
        if self.plan is not None:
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

    def _settle(self) -> None:
        self._timers.append(async_call_later(self._hass, SETTLE_SECONDS, self._done))

    def _arm_expiry(self) -> None:
        if self.plan is not None:
            self._timers.append(async_call_later(self._hass, max(1.0, self.plan["until"] - time.time()), self._done))

    async def _done(self, _now: Any = None) -> None:
        await self.async_clear()

    async def async_plan(self, version: Any = None, minutes: Any = None) -> dict[str, Any]:
        self.async_stop()
        self.plan = new_plan(version, minutes, time.time())
        self._arm_expiry()
        await self._store.async_save(self.plan)
        async_dispatcher_send(self._hass, SIGNAL_UPDATE_PLAN)
        return self.plan

    async def async_clear(self) -> None:
        self.async_stop()
        if self.plan is None:
            return
        self.plan = None
        await self._store.async_save({})
        async_dispatcher_send(self._hass, SIGNAL_UPDATE_PLAN)
