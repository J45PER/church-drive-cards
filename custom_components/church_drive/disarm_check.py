"""Asks "was that you?" when the alarm is turned off by someone who is away, and asks their phone where it is.

The rules are in disarm_check_logic.py. When the alarm goes from on to off, the house works out who did it (their login, the app's note, or the name
Ring gives). If that person's phone does not say home, it asks the phone for a fresh position, waits a minute, and only if they still show as away
sends them a notification with two buttons: "Yes, it was me" (nothing more) and "No, set it again" (the alarm is set to away and the administrators
are told). Nobody answering changes nothing.
"""

from __future__ import annotations

import asyncio
import logging
import time
from typing import Any

from homeassistant.const import EVENT_STATE_CHANGED
from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.util import dt as dt_util

from . import disarm_check_logic as logic
from .notice_actions_logic import page_uri, verb

_LOGGER = logging.getLogger(__name__)

ALARM = "alarm_control_panel.church_drive_alarm"
SET_BY = "input_text.church_drive_alarm_set_by"


def _timestamp(text: Any) -> float | None:
    when = dt_util.parse_datetime(str(text))
    return when.timestamp() if when else None


class DisarmCheck:
    def __init__(self, hass: HomeAssistant, people: Any, ask_after: float = logic.ASK_AFTER_S) -> None:
        self.hass = hass
        self._people = people
        self._ask_after = ask_after
        self._unsub: Any = None
        self._pending: dict[str, Any] | None = None  # the question last asked: {"person": entity id, "at": time}

    def async_start(self) -> None:
        self._unsub = self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._on_state, event_filter=self._is_alarm)

    @callback
    def async_stop(self) -> None:
        if self._unsub:
            self._unsub()
            self._unsub = None

    @staticmethod
    @callback
    def _is_alarm(data: Any) -> bool:
        return data.get("entity_id") == ALARM

    @callback
    def _on_state(self, event: Event) -> None:
        old, new = event.data.get("old_state"), event.data.get("new_state")
        if new is None or not logic.should_check(old.state if old else None, new.state):
            return
        self.hass.async_create_task(self._check(new))

    async def _who(self, new: Any) -> str:
        """The person who turned it off ("" when it can't be told). Waits a little for Ring to give a name when nothing else does."""
        people = self._people.people()
        user_person = self._people.person_for_user(new.context.user_id if new.context else None)
        waited = 0.0
        while True:
            set_by = self.hass.states.get(SET_BY)
            alarm = self.hass.states.get(ALARM)
            ring = str((alarm.attributes.get("lastDisarmedBy") if alarm else "") or "")
            known = logic.ring_knows(alarm.attributes if alarm else {}, new.last_changed.timestamp(), _timestamp)
            who = logic.pick_person(user_person, ring if known else "", set_by.state if set_by else "", time.time(), people)
            if who or user_person or waited >= logic.RING_WAIT_S:
                return who
            await asyncio.sleep(2)
            waited += 2

    async def _check(self, new: Any) -> None:
        try:
            who = await self._who(new)
            if not who:
                return
            state = self.hass.states.get(who)
            if not logic.is_away(state.state if state else None):
                return
            await self._people.async_locate(who)
            await asyncio.sleep(self._ask_after)
            alarm = self.hass.states.get(ALARM)
            state = self.hass.states.get(who)
            if alarm is None or alarm.state != "disarmed" or not logic.is_away(state.state if state else None):
                return  # set again meanwhile, or the phone has caught up: nothing to ask
            self._pending = {"person": who, "at": time.time()}
            await self._people.async_notify(
                None, [who], logic.ask_title(), logic.ask_text(), tag=logic.TAG, link=page_uri("security"), critical=False,
                extra={"actions": [verb("disarm_ok", "Yes, it was me"), verb("rearm", "No, set it again")]},
            )
        except Exception:  # noqa: BLE001 - this must never break the listener
            _LOGGER.exception("The alarm-off check failed")

    async def async_answer(self, name: str) -> None:
        """A button on the question was pressed ("disarm_ok" or "rearm"); only counts soon after it was asked."""
        pending, self._pending = self._pending, None
        if pending is None or not logic.answer_valid(pending["at"], time.time()):
            return
        if name != "rearm":
            return
        alarm = self.hass.states.get(ALARM)
        if alarm is None or alarm.state != "disarmed":
            return  # someone has already set it
        await self.hass.services.async_call("alarm_control_panel", "alarm_arm_away", {"entity_id": ALARM}, blocking=True)
        person = next((p for p in self._people.people() if p["entity_id"] == pending["person"]), None)
        admins = [p["entity_id"] for p in self._people.people() if p["admin"] and p["entity_id"] != pending["person"]]
        if admins and person:
            await self._people.async_notify(None, admins, logic.rearmed_title(), logic.rearmed_text(person["first"]), tag=logic.ADMIN_TAG, link=page_uri("security"))
