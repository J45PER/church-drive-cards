"""Sweeps the automatic to-do tasks as soon as a job is settled, instead of at the next quarter-hour (tasks_watch_logic.py)."""

from __future__ import annotations

from typing import Any

from homeassistant.const import EVENT_STATE_CHANGED
from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.helpers.event import async_call_later

from .const import EVENT_TASKS_RECHECK
from .tasks_watch_logic import DEFAULT_LOW_BELOW, should_sweep

SETTLE_S = 8  # a burst of changes (a restart, many batteries reporting) makes one sweep, this long after the last
THRESHOLD = "input_number.to_do_battery_low_below"


class TasksWatch:
    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._unsub: Any = None
        self._timer: Any = None

    @callback
    def async_start(self) -> None:
        self._unsub = self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._changed)

    @callback
    def async_stop(self) -> None:
        if self._unsub:
            self._unsub()
            self._unsub = None
        if self._timer:
            self._timer()
            self._timer = None

    def _low_below(self) -> float:
        try:
            return float(self.hass.states.get(THRESHOLD).state)  # type: ignore[union-attr]
        except (AttributeError, TypeError, ValueError):
            return DEFAULT_LOW_BELOW

    @callback
    def _changed(self, event: Event) -> None:
        entity_id = event.data.get("entity_id", "")
        if not entity_id.startswith(("update.", "sensor.", "binary_sensor.")):
            return
        old, new = event.data.get("old_state"), event.data.get("new_state")
        if old is None or new is None:
            return
        if not should_sweep(entity_id, old.state, new.state, self._low_below()):
            return
        if self._timer:
            self._timer()
        self._timer = async_call_later(self.hass, SETTLE_S, self._fire)

    @callback
    def _fire(self, _now: Any = None) -> None:
        self._timer = None
        self.hass.bus.async_fire(EVENT_TASKS_RECHECK, {})
