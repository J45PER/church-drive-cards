"""Approval requests: a person who is away asks an administrator before changing some controls (rules in approvals_logic.py).

The apps ask first (church_drive/approvals/gate, then /request). As a back-up, a change a non-administrator makes through
Home Assistant itself while they need approval is put back and turned into the same request. Kept in
.storage/church_drive.approvals: the settings (which kinds of control need approval, and how long a request lasts) and the
recent requests. A request waits for an administrator, who approves it (the house makes the change) or denies it; one nobody
answers expires. The person who asked is told the answer by a notification and by the app.
"""

from __future__ import annotations

import logging
import time
from datetime import timedelta
from typing import Any

from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.helpers.event import async_track_state_change_event, async_track_time_interval
from homeassistant.helpers.storage import Store

from .approvals_logic import (
    APPROVED, CANCELLED, DENIED, EXPIRED, FAILED, PENDING,
    clean_settings, default_settings, expire_due, needs_approval, new_request, public, replace_same, tidy, visible_to,
)

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
EVENT_CHANGED = "church_drive_approvals_changed"
TAG = "church-drive-approval-"
GATED_DOMAINS = ("climate", "fan", "light", "lock", "alarm_control_panel", "cover")


class Approvals:
    def __init__(self, hass: HomeAssistant, people_getter) -> None:
        self.hass = hass
        self._people = people_getter  # a function: the People object, or None
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.approvals")
        self._settings: dict[str, Any] = default_settings()
        self._requests: list[dict[str, Any]] = []
        self._seq = 0
        self._unsubs: list[Any] = []
        self._putting_back: set[str] = set()

    # ---- life ------------------------------------------------------------

    async def async_load(self) -> None:
        data = await self._store.async_load() or {}
        self._settings = clean_settings(data.get("settings"))
        self._requests = [r for r in (data.get("requests") or []) if isinstance(r, dict) and "id" in r]
        self._seq = int(data.get("seq") or 0)

    def async_start(self) -> None:
        self._unsubs.append(async_track_time_interval(self.hass, self._on_minute, timedelta(minutes=1)))
        self._unsubs.append(self.hass.bus.async_listen("state_changed", self._on_state, event_filter=self._gated))

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsubs:
            unsub()
        self._unsubs.clear()

    async def _async_save(self) -> None:
        await self._store.async_save({"settings": self._settings, "requests": self._requests, "seq": self._seq})

    def _changed(self) -> None:
        self.hass.bus.async_fire(EVENT_CHANGED, {})

    # ---- who is who ----------------------------------------------------------

    def _person(self, user_id: str | None) -> dict[str, Any] | None:
        people = self._people()
        if people is None or not user_id:
            return None
        return next((p for p in people.people() if p.get("user_id") == user_id), None)

    def _admin_home(self) -> bool:
        people = self._people()
        return bool(people and any(p["admin"] and p["home"] == "home" for p in people.people()))

    def _is_admin(self, user_id: str | None) -> bool:
        person = self._person(user_id)
        return bool(person and person["admin"])

    def _name(self, entity_id: str) -> str:
        state = self.hass.states.get(entity_id)
        return (state.name if state else entity_id).strip()

    # ---- the rule ----------------------------------------------------------

    def settings(self) -> dict[str, Any]:
        return {"kinds": dict(self._settings["kinds"]), "minutes": self._settings["minutes"]}

    async def async_set_settings(self, change: dict[str, Any]) -> dict[str, Any]:
        self._settings = clean_settings(change, self._settings)
        await self._async_save()
        self._changed()
        return self.settings()

    def gate(self, user_id: str | None, entity_ids: list[str]) -> bool:
        """Does this login need approval to change these entities now?"""
        return needs_approval(self._settings, entity_ids, self._person(user_id), self._admin_home())

    # ---- requests ------------------------------------------------------------

    def listing(self, user_id: str | None) -> dict[str, Any]:
        person = self._person(user_id)
        admin = bool(person and person["admin"])
        mine = visible_to(self._requests, person["entity_id"] if person else None, admin)
        return {"requests": [public(r) for r in mine], "settings": self.settings(), "admin": admin, "now": time.time()}

    async def async_request(self, user_id: str | None, domain: str, service: str, data: dict[str, Any]) -> dict[str, Any]:
        """A person who needs approval asks for a change; the administrators are told."""
        person = self._person(user_id)
        entities = _entities(data)
        if person is None or not entities or not self.gate(user_id, entities):
            raise ValueError("No approval is needed")
        replace_same(self._requests, person["entity_id"], entities)
        self._seq += 1
        req = new_request(self._seq, person, entities, [self._name(e) for e in entities], domain, service,
                          {k: v for k, v in data.items() if k != "entity_id"}, time.time(), self._settings["minutes"])
        self._requests = tidy(self._requests + [req], time.time())
        await self._async_save()
        self._changed()
        await self._notify(
            "approval_request", None, "Approval request", f"{req['person_name']}: {req['text']}", f"{TAG}{req['id']}",
        )
        return public(req)

    async def async_answer(self, user_id: str | None, rid: int, approve: bool) -> dict[str, Any]:
        """An administrator approves (the house makes the change) or denies a waiting request."""
        if not self._is_admin(user_id):
            raise PermissionError("Only an administrator can answer")
        req = next((r for r in self._requests if r["id"] == rid), None)
        if req is None or req["status"] != PENDING:
            raise ValueError("That request is not waiting")
        if time.time() >= req["expires"]:
            await self._async_expire()
            raise ValueError("That request has expired")
        req["answered"] = time.time()
        if approve:
            req["status"] = APPROVED
            try:
                await self.hass.services.async_call(
                    req["domain"], req["service"], {"entity_id": req["entities"], **req["data"]}, blocking=True
                )
            except Exception as err:  # noqa: BLE001 - the person is told it did not go through
                _LOGGER.warning("Approved change %s failed: %s", req["text"], err)
                req["status"] = FAILED
        else:
            req["status"] = DENIED
        await self._async_save()
        self._changed()
        await self._tell_person(req)
        return public(req)

    async def async_cancel(self, user_id: str | None, rid: int) -> dict[str, Any]:
        person = self._person(user_id)
        req = next((r for r in self._requests if r["id"] == rid), None)
        if req is None or req["status"] != PENDING or not person or req["person"] != person["entity_id"]:
            raise ValueError("That request cannot be cancelled")
        req["status"] = CANCELLED
        req["answered"] = time.time()
        await self._async_save()
        self._changed()
        return public(req)

    # ---- expiry ----------------------------------------------------------------

    async def _on_minute(self, _now: Any = None) -> None:
        await self._async_expire()

    async def _async_expire(self) -> None:
        gone = expire_due(self._requests, time.time())
        before = len(self._requests)
        self._requests = tidy(self._requests, time.time())
        if gone or len(self._requests) != before:
            await self._async_save()
            self._changed()
        for req in gone:
            await self._tell_person(req)

    # ---- telling people --------------------------------------------------------------

    async def _tell_person(self, req: dict[str, Any]) -> None:
        title, message = {
            APPROVED: ("Approved", f"{req['text']} is done."),
            DENIED: ("Denied", f"Admin denied: {req['text']}. No change made."),
            EXPIRED: ("Request expired", f"No Admin answered. {req['text']} is unchanged."),
            FAILED: ("Not done", f"Approved, but {req['text']} did not go through."),
        }.get(req["status"], (None, None))
        if title:
            await self._notify("approval_result", [req["person"]], title, message, f"{TAG}{req['id']}")

    async def _notify(self, kind: str, only: list[str] | None, title: str, message: str, tag: str) -> None:
        people = self._people()
        if people is None:
            return
        try:
            await people.async_notify(kind, only, title, message, tag=tag)
        except Exception as err:  # noqa: BLE001 - the request is kept whether or not the notification went
            _LOGGER.warning("Couldn't send the approval notification: %s", err)

    # ---- the back-up: a change made some other way is put back and asked about ----------

    @staticmethod
    @callback
    def _gated(event_data: Any) -> bool:
        eid = event_data.get("entity_id", "") if hasattr(event_data, "get") else ""
        return eid.split(".", 1)[0] in GATED_DOMAINS

    async def _on_state(self, event: Event) -> None:
        eid = event.data.get("entity_id", "")
        user = event.context.user_id
        old, new = event.data.get("old_state"), event.data.get("new_state")
        if not user or old is None or new is None or eid in self._putting_back or old.state in ("unavailable", "unknown"):
            return
        if not self.gate(user, [eid]):
            return
        call = _change(eid, old, new)
        if call is None:
            return
        domain, service, data, back = call
        self._putting_back.add(eid)
        try:
            await self.hass.services.async_call(back[0], back[1], {"entity_id": eid, **back[2]}, blocking=True)
        except Exception as err:  # noqa: BLE001
            _LOGGER.warning("Couldn't put %s back: %s", eid, err)
        finally:
            self.hass.loop.call_later(5, self._putting_back.discard, eid)
        try:
            await self.async_request(user, domain, service, {"entity_id": eid, **data})
        except ValueError:
            pass


def _entities(data: dict[str, Any]) -> list[str]:
    value = data.get("entity_id")
    if isinstance(value, str):
        return [e.strip() for e in value.split(",") if e.strip()]
    if isinstance(value, (list, tuple)):
        return [str(e) for e in value]
    return []


def _change(eid: str, old: Any, new: Any) -> tuple[str, str, dict[str, Any], tuple[str, str, dict[str, Any]]] | None:
    """What a state change was (a call that would make it) and a call that puts it back, for heating and fans; None for anything else."""
    domain = eid.split(".", 1)[0]
    oa, na = old.attributes, new.attributes
    if domain == "climate":
        if new.attributes.get("temperature") != oa.get("temperature") and na.get("temperature") is not None and oa.get("temperature") is not None:
            return domain, "set_temperature", {"temperature": na["temperature"]}, (domain, "set_temperature", {"temperature": oa["temperature"]})
        if na.get("preset_mode") != oa.get("preset_mode") and na.get("preset_mode"):
            return domain, "set_preset_mode", {"preset_mode": na["preset_mode"]}, (domain, "set_preset_mode", {"preset_mode": oa.get("preset_mode") or "none"})
        if new.state != old.state and new.state in ("heat", "off"):
            return domain, "set_hvac_mode", {"hvac_mode": new.state}, (domain, "set_hvac_mode", {"hvac_mode": old.state})
    if domain == "fan":
        if na.get("preset_mode") != oa.get("preset_mode") and na.get("preset_mode"):
            back = ("set_preset_mode", {"preset_mode": oa["preset_mode"]}) if oa.get("preset_mode") else ("turn_on", {})
            return domain, "set_preset_mode", {"preset_mode": na["preset_mode"]}, (domain, back[0], back[1])
        if new.state != old.state and new.state in ("on", "off"):
            return domain, f"turn_{new.state}", {}, (domain, f"turn_{old.state}", {})
    return None
