"""Heating guard: who may turn the heating off, why people change it by hand, and putting back a zone turned off at the Nest.

The rules are in heating_guard_logic.py. This listens to the thermostats (`climate.*` that have a `input_boolean.clive_climate_<zone>_auto`,
the zones Clive looks after), keeps what an administrator chose in Manager and the reasons people gave, and acts:
- a zone turned off by a login (the Clive app, the dashboard) is noted as switched off on purpose, with one reminder after a day, unless the
  person is one an administrator has hidden Off from: then it is turned back on within seconds and they are told why (from any screen);
- a zone turned off with no login and no automation behind it (the Nest's own dial or app) while Clive is in charge of it is put back in the mode
  it was in after two minutes, and a notification (kind clive_actions) says so.
Stored in .storage/church_drive.heating_guard.
"""

from __future__ import annotations

import logging
import time
from datetime import timedelta
from typing import Any, Callable

from homeassistant.const import EVENT_STATE_CHANGED
from homeassistant.core import Context, Event, HomeAssistant, callback
from homeassistant.helpers.event import async_call_later, async_track_time_interval
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from . import heating_guard_logic as logic

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
EVENT_CHANGED = "church_drive_heating_guard_changed"
CHECK_EVERY = timedelta(minutes=10)


class HeatingGuard:
    def __init__(self, hass: HomeAssistant, notify: Callable[..., Any] | None, first_name_for_user: Callable[[str | None], str], assistant_name: Callable[[], str],
                 person_for_user: Callable[[str | None], str] | None = None, is_admin_user: Callable[[str | None], bool] | None = None) -> None:
        self.hass = hass
        self._person_for_user = person_for_user
        self._is_admin_user = is_admin_user
        self._notify = notify
        self._first_name_for_user = first_name_for_user
        self._assistant_name = assistant_name
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.heating_guard")
        self.state: dict[str, Any] = logic.clean_state(None)
        self._unsubs: list[Callable[[], None]] = []
        self._waiting: dict[str, Callable[[], None]] = {}  # zone -> cancel of its pending put-back

    async def async_start(self) -> None:
        self.state = logic.clean_state(await self._store.async_load())
        self._unsubs = [
            self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._on_climate, event_filter=self._is_climate),
            async_track_time_interval(self.hass, self._check_reminders, CHECK_EVERY),
        ]

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsubs:
            unsub()
        self._unsubs = []
        for cancel in self._waiting.values():
            cancel()
        self._waiting = {}
        self._save(now=True)

    @staticmethod
    @callback
    def _is_climate(data: Any) -> bool:
        return str(data.get("entity_id", "")).startswith("climate.")

    def _save(self, now: bool = False) -> None:
        self._store.async_delay_save(lambda: self.state, 0 if now else 5)

    # ---- the people's side --------------------------------------------

    def status_for(self, person_id: str, is_admin: bool) -> dict[str, Any]:
        return logic.status(self.state, person_id, is_admin)

    def admin_view(self, people: list[dict[str, Any]]) -> dict[str, Any]:
        """Everyone with whether they see Off (administrators always do), and the last reasons given."""
        rows = [
            {"person": p["entity_id"], "name": p.get("first") or p.get("name", ""), "admin": bool(p.get("admin")),
             "can_turn_off": logic.can_turn_off(self.state["blocked"], p["entity_id"], bool(p.get("admin")))}
            for p in people
        ]
        return {"people": rows, "log": list(reversed(self.state["log"][-30:])), "off_zones": sorted(self.state["off"])}

    async def async_set_allowed(self, person_id: str, allowed: bool) -> None:
        self.state["blocked"] = logic.set_allowed(self.state["blocked"], person_id, allowed)
        self._save()
        self.hass.bus.async_fire(EVENT_CHANGED)

    async def async_record(self, zone: str, reason: str, action: str, user_id: str | None, mode: str = "", target: float | None = None) -> None:
        if logic.clean_reason(reason) is None:
            raise ValueError("Unknown reason")
        entry = logic.make_entry(time.time(), zone, reason, action, self._first_name_for_user(user_id), mode, target)
        self.state["log"] = logic.prune(self.state["log"] + [entry], time.time())
        self._save()

    # ---- the thermostats ----------------------------------------------

    def _controlled(self, zone: str) -> bool:
        s = self.hass.states.get(f"input_boolean.clive_climate_{zone}_auto")
        return s is not None and s.state == "on"

    @callback
    def _on_climate(self, event: Event) -> None:
        new = event.data.get("new_state")
        old = event.data.get("old_state")
        if new is None or old is None:
            return
        zone = logic.zone_of(new.entity_id)
        if self.hass.states.get(f"input_boolean.clive_climate_{zone}_auto") is None:
            return  # not a zone Clive looks after
        if new.state != "off":
            # Back on (by anyone): no longer switched off on purpose, nothing to put back.
            if self.state["off"].pop(zone, None) is not None:
                self._save()
            cancel = self._waiting.pop(zone, None)
            if cancel:
                cancel()
            return
        if old.state == "off":
            return
        ctx = event.context
        source = logic.classify(ctx.user_id, ctx.parent_id)
        if source == "person" and self._blocked_from_off(ctx.user_id) and self._controlled(zone):
            # Off is hidden from this person: no screen of ours offers it, so it came from somewhere that doesn't ask (the Home Assistant app).
            person = self._person_for_user(ctx.user_id) if self._person_for_user else ""
            self._waiting[zone] = async_call_later(self.hass, logic.BLOCKED_PUT_BACK_S, callback(lambda _now, z=zone, o=old, p=person: self.hass.async_create_task(self._put_back_blocked(z, o, p))))
            return
        if source == "person":
            self.state["off"][zone] = {"since": time.time(), "by": self._first_name_for_user(ctx.user_id), "reminded": False}
            self._save()
        elif source == "outside" and self._controlled(zone):
            self._waiting[zone] = async_call_later(self.hass, logic.RESTORE_AFTER_S, callback(lambda _now, z=zone, o=old: self.hass.async_create_task(self._put_back(z, o))))

    def _blocked_from_off(self, user_id: str | None) -> bool:
        person = self._person_for_user(user_id) if self._person_for_user else ""
        admin = bool(self._is_admin_user(user_id)) if self._is_admin_user else False
        return logic.should_block_off("person", self.state["blocked"], person, admin)

    async def _restore(self, zone: str, old: Any, now: Any) -> bool:
        """Turn a zone back on in the mode (and Eco) it was in. False if it couldn't."""
        entity = f"climate.{zone}"
        mode = logic.previous_mode(old.state, list(now.attributes.get("hvac_modes") or []))
        if mode is None:
            return False
        try:
            await self.hass.services.async_call("climate", "set_hvac_mode", {"entity_id": entity, "hvac_mode": mode}, blocking=True, context=Context())
        except Exception:  # noqa: BLE001
            _LOGGER.exception("Couldn't put %s back on", entity)
            return False
        preset = old.attributes.get("preset_mode")
        if preset and preset != "none" and preset in (now.attributes.get("preset_modes") or []):
            try:
                await self.hass.services.async_call("climate", "set_preset_mode", {"entity_id": entity, "preset_mode": preset}, blocking=True, context=Context())
            except Exception:  # noqa: BLE001
                _LOGGER.exception("Couldn't put %s back on its preset", entity)
        return True

    async def _put_back_blocked(self, zone: str, old: Any, person: str) -> None:
        """A person with Off hidden turned the zone off anyway: turn it back on and tell them (only them)."""
        self._waiting.pop(zone, None)
        now = self.hass.states.get(f"climate.{zone}")
        if now is None or now.state != "off" or not self._controlled(zone):
            return
        if not await self._restore(zone, old, now):
            return
        if self._notify is not None and person:
            title, message = logic.blocked_off_text(self._zone_name(zone), self._assistant_name())
            try:
                await self._notify(None, [person], title, message, "", f"church-drive-heating-guard-{zone}-blocked")
            except Exception:  # noqa: BLE001
                _LOGGER.exception("Couldn't send the heating guard's notice")

    async def _put_back(self, zone: str, old: Any) -> None:
        self._waiting.pop(zone, None)
        entity = f"climate.{zone}"
        now = self.hass.states.get(entity)
        if now is None or not logic.should_put_back("outside", now.state, self._controlled(zone), zone in self.state["off"]):
            return
        if not await self._restore(zone, old, now):
            return
        await self._say(zone, *logic.put_back_text(self._zone_name(zone), self._assistant_name()), tag=f"church-drive-heating-guard-{zone}")

    def _zone_name(self, zone: str) -> str:
        s = self.hass.states.get(f"climate.{zone}")
        return str(s.attributes.get("friendly_name") or zone.replace("_", " ").title()) if s else zone.replace("_", " ").title()

    async def _say(self, zone: str, title: str, message: str, tag: str) -> None:
        if self._notify is None:
            return
        try:
            await self._notify("clive_actions", None, title, message, "", tag)
        except Exception:  # noqa: BLE001
            _LOGGER.exception("Couldn't send the heating guard's notice")

    async def _check_reminders(self, _now: Any) -> None:
        now = time.time()
        for zone, entry in list(self.state["off"].items()):
            cur = self.hass.states.get(f"climate.{zone}")
            if cur is None or cur.state != "off":
                self.state["off"].pop(zone, None)
                self._save()
                continue
            if not logic.reminder_due(entry, now):
                continue
            entry["reminded"] = True
            self._save()
            since = dt_util.as_local(dt_util.utc_from_timestamp(entry["since"]))
            yesterday = since.date() != dt_util.now().date()
            await self._say(zone, *logic.reminder_text(self._zone_name(zone), entry["since"], self._assistant_name(), since.strftime("%H:%M"), yesterday), tag=f"church-drive-heating-guard-{zone}-off")
