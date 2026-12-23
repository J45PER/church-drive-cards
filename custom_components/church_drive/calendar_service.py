"""The Calendar in Clive Tasks: people's Google and Outlook calendars, kept by the house.

Each person signs in once (Google on a web page the house serves, Outlook with a short code), and the house keeps the tokens.
The apps only ever ask the house: for events, to mark one as a task / done / not a task, to add an event, to show or hide a
calendar and give it a colour. Ticking a task off writes "✅ " in front of the title in the real calendar. Every event also gets
a push notification through the house's usual notices (Google push to the phone, with the calendar icon).

The rules are in calendar_logic.py, the web calls in calendar_providers.py. The house is set up with the Google and Microsoft
app keys in church_drive_calendar.json in the Home Assistant config folder (docs/CALENDAR.md); without them the app shows no sign-in.
What people chose is kept in .storage/church_drive.calendar. Everything here is per person: nobody sees anyone else's calendar.
"""

from __future__ import annotations

import asyncio
import html
import json
import logging
import secrets
import time
from datetime import datetime, timedelta
from typing import Any

from aiohttp import web

from homeassistant.components.http import HomeAssistantView
from homeassistant.const import EVENT_STATE_CHANGED
from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.event import async_call_later, async_track_time_interval
from homeassistant.helpers.network import NoURLAvailableError, get_url
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util
from homeassistant.util import slugify

from .const import DOMAIN
from .calendar_logic import (
    DEFAULT_COLOUR,
    SWATCHES,
    adopt_pref,
    clean_colour,
    clean_config,
    clean_model,
    CLIVE_NAME,
    clean_prefs,
    for_app,
    learn,
    notice_text,
    reminders_due,
    set_mark as mark_event,
    start_of,
    state_of,
    TICK,
    TICKS,
    ticked_title,
    unticked_title,
    visible,
)
from . import bins_logic as bl
from . import calendar_categories as cats
from . import clive_calendar_logic as cc
from .calendar_providers import (
    CalendarClient,
    ProviderError,
    google_create_body,
    google_sign_in_url,
    ms_sign_in_url,
    ms_create_body,
    token_fresh,
)

_LOGGER = logging.getLogger(__name__)

CONFIG_FILE = "church_drive_calendar.json"
STORE_VERSION = 1
KIND = "calendar_event"
APP_LINK = "clivetasks://calendar"  # opens the Tasks app again after Google sign-in
SYNC_EVERY = timedelta(minutes=10)
REMIND_EVERY = timedelta(minutes=1)
PAST_DAYS = 14  # events kept from this far back
AHEAD_DAYS = 180
CATCH_UP = 10 * 60  # seconds: a reminder missed by more than this (Home Assistant was off) is not sent late
CALLBACK_URL = "/api/church_drive/calendar/google"
MS_CALLBACK_URL = "/api/church_drive/calendar/microsoft"  # register this address (with the house's web address in front) as a Mobile and desktop redirect in the Entra app
# The colour each kind of task wears (My list and steps are the Tasks colour, Shared the to-do cyan), as in the apps.
CLIVE_COLOURS = {"cleaning": "#5991F2", "bins": "#71BBD6", cc.MINE: "#8498F5", cc.STEPS: "#8498F5", cc.SHARED: "#2FB2D8"}
HOUSE_ID = "house"
HOUSE_NAME = "Church Drive"  # the shared calendar everyone in the house sees, kept in one Microsoft account an administrator signs in
SIGN_IN_WAIT = 600  # seconds a Google sign-in page stays valid


class Calendars:
    """Everyone's calendars: sign-ins, the events fetched, what they chose, and the reminders."""

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.calendar")
        self._config: dict[str, dict[str, str]] = {}
        self._accounts: dict[str, list[dict[str, Any]]] = {}  # person -> [{"id", "provider", "email", "tokens", "broken"}]
        self._prefs: dict[str, dict[str, dict[str, Any]]] = {}
        self._house: dict[str, Any] | None = None  # the shared house account: {"id": "house", "provider": "microsoft", "email", "tokens", "broken"}
        self._house_lock = asyncio.Lock()
        self._primary: dict[str, str] = {}  # person -> the account that holds the Clive calendar
        self._order: dict[str, list[str]] = {}  # person -> account ids in the order they chose (an account not listed comes after)
        self._default: dict[str, str] = {}  # person -> the calendar a new task or event starts on in the + form
        self._clive: dict[str, dict[str, dict[str, Any]]] = {}  # person -> {task key: {"id", "sig", "tone"}} for the events written to it
        self._marks: dict[str, dict[str, str]] = {}
        self._model: dict[str, dict[str, dict[str, int]]] = {}
        self._cat_marks: dict[str, dict[str, str]] = {}  # person -> {event id: category} the person chose for items that are not tasks
        self._cat_model: dict[str, Any] = cats.clean_model(None)  # what Clive has learned about categories: shared by the whole house
        self._sent: dict[str, str] = {}
        self._last_check: float = 0.0
        self._cals: dict[str, list[dict[str, Any]]] = {}  # person -> calendars (every account)
        self._events: dict[str, list[dict[str, Any]]] = {}  # person -> events
        self._synced: dict[str, float] = {}
        self._pending: dict[str, dict[str, Any]] = {}  # person -> an Outlook sign-in waiting for its code
        self._states: dict[str, dict[str, Any]] = {}  # Google sign-in state -> {"person", "redirect", "until"}
        self._unsub: list[Any] = []
        self._todo_later: Any = None

    # ---- life --------------------------------------------------------------

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        self._accounts = {p: [a for a in lst if isinstance(a, dict) and a.get("id")] for p, lst in (data.get("accounts") or {}).items() if isinstance(lst, list)}
        house = data.get("house")
        self._house = {**house, "id": HOUSE_ID, "provider": "microsoft"} if isinstance(house, dict) and isinstance(house.get("tokens"), dict) else None
        self._prefs = {p: clean_prefs(v) for p, v in (data.get("prefs") or {}).items()}
        self._primary = {p: str(a) for p, a in (data.get("primary") or {}).items() if isinstance(a, str) and a}
        self._order = {p: [str(a) for a in v if isinstance(a, str)] for p, v in (data.get("order") or {}).items() if isinstance(v, list)}
        self._default = {p: str(c) for p, c in (data.get("default") or {}).items() if isinstance(c, str) and c}
        self._clive = {p: {k: dict(v) for k, v in m.items() if isinstance(v, dict)} for p, m in (data.get("clive") or {}).items() if isinstance(m, dict)}
        self._marks = {p: {k: v for k, v in m.items() if isinstance(k, str)} for p, m in (data.get("marks") or {}).items() if isinstance(m, dict)}
        self._model = {p: clean_model(v) for p, v in (data.get("model") or {}).items()}
        self._cat_marks = {p: {k: v for k, v in m.items() if isinstance(k, str) and v in cats.KEYS} for p, m in (data.get("cat_marks") or {}).items() if isinstance(m, dict)}
        self._cat_model = cats.clean_model(data.get("cat_model"))
        self._sent = {k: v for k, v in (data.get("sent") or {}).items() if isinstance(k, str)}
        self._last_check = float(data.get("last_check") or 0)
        # Logged (as warnings, so they show in the Home Assistant log) so a reset of colours or toggles can be traced: what was kept, for whom.
        _LOGGER.warning(
            "Calendar settings loaded: %d people with accounts, %d with calendar settings (%d calendars in all); stored data %s",
            len(self._accounts), len(self._prefs), sum(len(v) for v in self._prefs.values()), "found" if data else "EMPTY",
        )
        await self.hass.async_add_executor_job(self._load_config)
        self._unsub.append(async_track_time_interval(self.hass, self._on_sync, SYNC_EVERY))
        self._unsub.append(async_track_time_interval(self.hass, self._on_minute, REMIND_EVERY))
        self._unsub.append(self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._on_todo_state))
        if any(self._accounts.values()) or self._house:
            self.hass.async_create_task(self.async_sync())

    @callback
    def _on_todo_state(self, event: Event) -> None:
        """A to-do list changed (a task ticked, added or edited): the Clive calendar follows within seconds, not at the next 10 minute sync."""
        if not str(event.data.get("entity_id", "")).startswith("todo.") or not any(self._accounts.values()):
            return
        if self._todo_later is not None:
            self._todo_later()
        self._todo_later = async_call_later(self.hass, 4, self._after_todo)

    async def _after_todo(self, _now: Any = None) -> None:
        self._todo_later = None
        for person in [p for p, a in self._accounts.items() if a]:
            try:
                await self._sync_person(person)
            except Exception:  # noqa: BLE001
                _LOGGER.debug("Clive calendar follow-up failed for %s", person, exc_info=True)

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsub:
            unsub()
        self._unsub.clear()
        if self._todo_later is not None:
            self._todo_later()
            self._todo_later = None

    def _load_config(self) -> None:
        try:
            with open(self.hass.config.path(CONFIG_FILE), encoding="utf-8") as f:
                self._config = clean_config(json.load(f))
        except FileNotFoundError:
            self._config = {}
        except (OSError, ValueError):
            _LOGGER.warning("%s could not be read; calendar sign-in is off", CONFIG_FILE)
            self._config = {}

    async def _async_save(self) -> None:
        # The sent list only needs the last few days.
        cutoff = time.time() - 3 * 86400
        self._sent = {k: v for k, v in self._sent.items() if _stamp(v) > cutoff}
        await self._store.async_save({
            "accounts": self._accounts, "house": self._house, "prefs": self._prefs, "primary": self._primary, "order": self._order, "default": self._default, "clive": self._clive, "marks": self._marks, "model": self._model, "cat_marks": self._cat_marks, "cat_model": self._cat_model,
            "sent": self._sent, "last_check": self._last_check,
        })

    # ---- helpers -----------------------------------------------------------

    @property
    def _tz(self) -> Any:
        return dt_util.get_default_time_zone()

    def _client(self) -> CalendarClient:
        return CalendarClient(async_get_clientsession(self.hass))

    def _redirect(self) -> str:
        try:
            base = get_url(self.hass, prefer_external=True)
        except NoURLAvailableError:
            base = ""
        return base.rstrip("/") + CALLBACK_URL + "/callback" if base else ""

    def _ms_redirect(self) -> str:
        try:
            base = get_url(self.hass, prefer_external=True)
        except NoURLAvailableError:
            base = ""
        return base.rstrip("/") + MS_CALLBACK_URL + "/callback" if base else ""

    def _accts(self, person: str) -> list[dict[str, Any]]:
        """The person's own accounts, then the shared house account (every person sees the house calendar)."""
        return [*self._accounts.get(person, []), *([self._house] if self._house else [])]

    def _account(self, person: str, account_id: str) -> dict[str, Any] | None:
        return next((a for a in self._accts(person) if a["id"] == account_id), None)

    def _account_for_cal(self, person: str, cal_id: str) -> dict[str, Any] | None:
        prefix = "g" if cal_id.startswith("g:") else "m"
        for a in self._accts(person):
            if a["provider"][0] == prefix and any(c["id"] == cal_id and c.get("account") == a["id"] for c in self._cals.get(person, [])):
                return a
        return None

    async def _access(self, acct: dict[str, Any]) -> str:
        """A working access token for an account, renewed if it is about to run out."""
        tokens = acct.get("tokens") or {}
        if token_fresh(tokens):
            return str(tokens["access"])
        client = self._client()
        try:
            if acct["provider"] == "google":
                cfg = self._config.get("google") or {}
                fresh = await client.google_renew(cfg.get("client_id", ""), cfg.get("client_secret", ""), tokens)
            else:
                fresh = await client.ms_renew((self._config.get("microsoft") or {}).get("client_id", ""), tokens)
        except ProviderError as err:
            if err.status in (400, 401) or err.code in ("invalid_grant", "interaction_required"):
                acct["broken"] = True  # signed out at the provider: the person signs in again
                await self._async_save()
            raise
        acct["tokens"], acct["broken"] = fresh, False
        await self._async_save()
        return fresh["access"]

    # ---- signing in ----------------------------------------------------------

    def setup(self, person: str, admin: bool) -> dict[str, Any]:
        """What can be signed in (a provider is offered only when the house has its keys)."""
        return {
            "google": "google" in self._config,
            "microsoft": "microsoft" in self._config,
            "microsoft_link": bool(self._ms_redirect()),
            **({"redirect": self._redirect(), "microsoft_redirect": self._ms_redirect()} if admin else {}),
            "person": person,
        }

    def google_start(self, person: str) -> dict[str, Any]:
        cfg = self._config.get("google")
        if not cfg:
            raise ValueError("Google calendars aren't set up in the house yet")
        redirect = self._redirect()
        if not redirect:
            raise ValueError("The house has no address Google can come back to (set the external or internal URL)")
        now = time.time()
        self._states = {k: v for k, v in self._states.items() if v["until"] > now}
        state = secrets.token_urlsafe(24)
        self._states[state] = {"person": person, "redirect": redirect, "until": now + SIGN_IN_WAIT}
        return {"url": google_sign_in_url(cfg["client_id"], redirect, state)}

    async def async_google_callback(self, state: str, code: str) -> tuple[bool, str]:
        """Google sent the person back with a code: keep their tokens. (ok, a sentence for the page)"""
        info = self._states.pop(state, None)
        cfg = self._config.get("google")
        if not info or info.get("provider") == "microsoft" or info["until"] < time.time() or not cfg:
            return False, "That sign-in took too long or was already used. Start again in the app."
        client = self._client()
        try:
            tokens = await client.google_exchange(cfg["client_id"], cfg["client_secret"], info["redirect"], code)
            email = await client.google_account(tokens["access"])
        except ProviderError as err:
            _LOGGER.warning("Google calendar sign-in failed: %s", err)
            return False, "Google would not finish the sign-in. Start again in the app."
        await self._keep_account(info["person"], "google", email, tokens)
        return True, f"{email} is connected. You can close this page and go back to the app."

    def ms_link(self, person: str, house: bool = False) -> dict[str, Any]:
        """Outlook sign-in that sends the person back to the app: Microsoft's own page, then the house's callback page, then the app (PKCE, no secret)."""
        cfg = self._config.get("microsoft")
        if not cfg:
            raise ValueError("Outlook calendars aren't set up in the house yet")
        redirect = self._ms_redirect()
        if not redirect:
            raise ValueError("The house has no address Microsoft can come back to (set the external or internal URL)")
        now = time.time()
        self._states = {k: v for k, v in self._states.items() if v["until"] > now}
        state, verifier = secrets.token_urlsafe(24), secrets.token_urlsafe(48)
        self._states[state] = {"person": person, "redirect": redirect, "verifier": verifier, "provider": "microsoft", "house": house, "until": now + SIGN_IN_WAIT}
        return {"url": ms_sign_in_url(cfg["client_id"], redirect, state, verifier)}

    async def async_ms_callback(self, state: str, code: str) -> tuple[bool, str]:
        """Microsoft sent the person back with a code: keep their tokens. (ok, a sentence for the page)"""
        info = self._states.pop(state, None)
        cfg = self._config.get("microsoft")
        if not info or info.get("provider") != "microsoft" or info["until"] < time.time() or not cfg:
            return False, "That sign-in took too long or was already used. Start again in the app."
        client = self._client()
        try:
            tokens = await client.ms_exchange(cfg["client_id"], info["redirect"], code, info["verifier"])
            email = await client.ms_account(tokens["access"])
        except ProviderError as err:
            _LOGGER.warning("Outlook calendar sign-in failed: %s", err)
            return False, "Microsoft would not finish the sign-in. Start again in the app."
        if info.get("house"):
            self._house = {"id": HOUSE_ID, "provider": "microsoft", "email": email, "tokens": tokens, "broken": False}
            await self._async_save()
            self.hass.async_create_task(self.async_sync())
            return True, f"{email or 'The house account'} is now the house calendar. You can close this page and go back to the app."
        await self._keep_account(info["person"], "microsoft", email, tokens)
        return True, f"{email or 'Your account'} is connected. You can close this page and go back to the app."

    async def ms_start(self, person: str) -> dict[str, Any]:
        cfg = self._config.get("microsoft")
        if not cfg:
            raise ValueError("Outlook calendars aren't set up in the house yet")
        try:
            sign = await self._client().ms_start(cfg["client_id"])
        except ProviderError as err:
            raise ValueError(f"Microsoft would not start the sign-in: {err}") from err
        self._pending[person] = {**sign, "until": time.time() + sign["expires_in"]}
        return {"code": sign["code"], "url": sign["url"], "interval": sign["interval"], "expires_in": sign["expires_in"]}

    async def ms_poll(self, person: str) -> dict[str, Any]:
        """{"state": "wait" | "done" | "failed" | "none", "email"?}"""
        pend = self._pending.get(person)
        cfg = self._config.get("microsoft")
        if not pend or not cfg:
            return {"state": "none"}
        if pend["until"] < time.time():
            self._pending.pop(person, None)
            return {"state": "failed"}
        client = self._client()
        state, tokens = await client.ms_poll(cfg["client_id"], pend["device"])
        if state == "wait":
            return {"state": "wait"}
        self._pending.pop(person, None)
        if state != "done" or tokens is None:
            return {"state": "failed"}
        try:
            email = await client.ms_account(tokens["access"])
        except ProviderError:
            email = ""
        await self._keep_account(person, "microsoft", email, tokens)
        return {"state": "done", "email": email}

    async def _keep_account(self, person: str, provider: str, email: str, tokens: dict[str, Any]) -> None:
        accounts = self._accounts.setdefault(person, [])
        found = next((a for a in accounts if a["provider"] == provider and a.get("email") == email and email), None)
        if found:
            found["tokens"], found["broken"] = tokens, False
        else:
            accounts.append({"id": secrets.token_hex(4), "provider": provider, "email": email, "tokens": tokens, "broken": False})
        await self._async_save()
        self.hass.async_create_task(self.async_sync(person))

    async def async_remove_account(self, person: str, account_id: str) -> None:
        if account_id == HOUSE_ID:
            raise ValueError("Only an administrator can sign the house calendar out (Admin app)")
        self._accounts[person] = [a for a in self._accounts.get(person, []) if a["id"] != account_id]
        self._cals[person] = [c for c in self._cals.get(person, []) if c.get("account") != account_id]
        self._events[person] = [e for e in self._events.get(person, []) if any(c["id"] == e["cal"] for c in self._cals[person])]
        if person in self._order:
            self._order[person] = [a for a in self._order[person] if a != account_id]
        if self._primary.get(person) == account_id:
            self._primary.pop(person, None)  # the Clive calendar stays in that account, but nothing is written to it any more
            self._clive.pop(person, None)
        await self._async_save()

    def house_status(self) -> dict[str, Any]:
        h = self._house
        return {"signed_in": bool(h), "email": (h or {}).get("email", ""), "broken": bool((h or {}).get("broken")), "name": HOUSE_NAME, "can_link": "microsoft" in self._config and bool(self._ms_redirect())}

    async def async_house_remove(self) -> dict[str, Any]:
        """Sign the house calendar out: it leaves everyone's Calendars (the calendar itself stays in the Outlook account)."""
        self._house = None
        for person in list(self._cals):
            self._cals[person] = [c for c in self._cals[person] if c.get("account") != HOUSE_ID]
            self._events[person] = [e for e in self._events.get(person, []) if any(c["id"] == e["cal"] for c in self._cals[person])]
        await self._async_save()
        return self.house_status()

    def house_people(self) -> list[dict[str, str]]:
        """The people in the house who have a calendar account, with the email an invite goes to (their primary account first)."""
        people = self.hass.data.get(DOMAIN, {}).get("people")
        out: list[dict[str, str]] = []
        for p in (people.people() if people is not None else []):
            accts = [a for a in self._accounts.get(p["entity_id"], []) if a.get("email") and not a.get("broken")]
            accts.sort(key=lambda a: a["id"] != self._primary.get(p["entity_id"]))
            if accts:
                out.append({"name": str(p.get("first") or p["entity_id"]), "email": str(accts[0]["email"])})
        return out

    async def async_set_primary(self, person: str, account_id: str) -> dict[str, Any]:
        """Make one of the person's accounts the primary: it gets the Clive calendar (tasks with a day, a time and a reminder are written to it). Moving the
        primary removes the Clive calendar from the old account and makes it in the new one."""
        acct = self._account(person, account_id)
        if acct is None:
            raise ValueError("Pick one of your calendar accounts")
        if acct.get("broken"):
            raise ValueError("Sign in to that account again first")
        old = self._primary.get(person)
        if old == account_id:
            return self.calendars(person)
        if old:
            await self._drop_clive_calendar(person, old)
        self._primary[person] = account_id
        self._clive[person] = {}
        await self._async_save()
        await self.async_sync(person)
        return self.calendars(person)

    async def async_set_order(self, person: str, account_ids: list[str]) -> dict[str, Any]:
        """Put the person's accounts in this order (the Calendars sheet and the + form list them so). Accounts not named keep their place after these."""
        known = {a["id"] for a in self._accts(person)}
        seen: list[str] = []
        for a in account_ids:
            if a in known and a not in seen:
                seen.append(a)
        self._order[person] = seen
        await self._async_save()
        return self.calendars(person)

    async def async_set_default(self, person: str, cal_id: str) -> dict[str, Any]:
        """The calendar a new task or event starts on in the + form: one of the person's calendars that can be written to."""
        cal = next((c for c in self._cals.get(person, []) if c["id"] == cal_id and not c.get("clive")), None)
        if cal is None or not cal.get("writable"):
            raise ValueError("Pick a calendar you can add to")
        self._default[person] = cal_id
        await self._async_save()
        return self.calendars(person)

    async def _drop_clive_calendar(self, person: str, account_id: str) -> None:
        """Remove the Clive calendar (and with it its events) from an account that is no longer the primary."""
        acct = self._account(person, account_id)
        cal = next((c for c in self._cals.get(person, []) if c.get("clive") and c.get("account") == account_id), None)
        if acct is None or cal is None:
            return
        try:
            token = await self._access(acct)
            client = self._client()
            await (client.google_delete_calendar(token, cal["id"]) if acct["provider"] == "google" else client.ms_delete_calendar(token, cal["id"]))
        except ProviderError as err:
            _LOGGER.warning("Could not remove the %s calendar from %s: %s", CLIVE_NAME, acct.get("email"), err)
        self._cals[person] = [c for c in self._cals.get(person, []) if c is not cal]
        self._events[person] = [e for e in self._events.get(person, []) if e.get("cal") != cal["id"]]

    # ---- fetching ------------------------------------------------------------

    async def _on_sync(self, _now: Any = None) -> None:
        await self.async_sync()

    async def async_sync(self, only: str | None = None) -> None:
        persons = [only] if only else list(self._accounts)
        if not only and self._house:
            people = self.hass.data.get(DOMAIN, {}).get("people")
            persons += [p["entity_id"] for p in (people.people() if people is not None else []) if p["entity_id"] not in persons]
        for person in persons:
            try:
                await self._sync_person(person)
            except Exception:  # noqa: BLE001 - one person's calendar failing must not stop the others
                _LOGGER.warning("Calendar sync failed for %s", person, exc_info=True)

    async def _sync_person(self, person: str) -> None:
        client = self._client()
        now = dt_util.utcnow()
        start, end = (now - timedelta(days=PAST_DAYS)).isoformat(), (now + timedelta(days=AHEAD_DAYS)).isoformat()
        prefs = self._prefs.setdefault(person, {})
        primary = self._primary.get(person)
        live = {a["id"] for a in self._accts(person)}
        cals: list[dict[str, Any]] = []
        events: list[dict[str, Any]] = []
        for acct in self._accts(person):
            try:
                token = await self._access(acct)
                listed = await (client.google_calendars(token) if acct["provider"] == "google" else client.ms_calendars(token))
                if acct["id"] == HOUSE_ID:
                    # Only the house calendar of that account is used (made once if it is not there yet).
                    listed = [c for c in listed if c["name"] == HOUSE_NAME]
                    if not listed:
                        async with self._house_lock:
                            again = [c for c in await client.ms_calendars(token) if c["name"] == HOUSE_NAME]
                            listed = again or [await client.ms_create_calendar(token, HOUSE_NAME)]
            except ProviderError as err:
                _LOGGER.info("Calendar account %s for %s could not be read: %s", acct.get("email"), person, err)
                acct["broken"] = acct.get("broken") or err.status in (400, 401)
                # Keep what was known for it.
                cals += [c for c in self._cals.get(person, []) if c.get("account") == acct["id"]]
                events += [e for e in self._events.get(person, []) if any(c["id"] == e["cal"] and c.get("account") == acct["id"] for c in self._cals.get(person, []))]
                continue
            listed_ids = {c["id"] for c in listed}
            clive_cal: dict[str, Any] | None = None
            for cal in listed:
                cal["account"] = acct["id"]
                if acct["id"] == primary and cal["name"] == CLIVE_NAME and clive_cal is None:
                    clive_cal = cal  # the Clive calendar: no settings of its own, never hidden, never read for tasks
                    continue
                if cal["id"] not in prefs and adopt_pref(prefs, cal["id"], cal["name"], acct["id"], listed_ids, live):
                    _LOGGER.warning("Calendar %s changed its id, so its settings moved to the new one (%s)", cal["name"], person)
                elif cal["id"] not in prefs:
                    _LOGGER.warning("Calendar %s (%s) has no saved settings for %s, so it is given the defaults (%d calendars already set: %s)", cal["name"], cal["id"], person, len(prefs), [(p.get("name"), p.get("account"), i in listed_ids) for i, p in prefs.items()])
                    used = {p["colour"] for p in prefs.values()}
                    prefs[cal["id"]] = {"on": True, "tasks": True, "notify": True, "colour": next((s for s in (DEFAULT_COLOUR, *SWATCHES) if s not in used), DEFAULT_COLOUR)}
                prefs[cal["id"]].update(name=str(cal["name"])[:120], account=str(acct["id"])[:40])
                cals.append(cal)
                if not prefs[cal["id"]]["on"]:
                    continue
                try:
                    events += await (client.google_events(token, cal, start, end) if acct["provider"] == "google" else client.ms_events(token, cal, start, end))
                except ProviderError as err:
                    _LOGGER.info("Events of %s could not be read: %s", cal["name"], err)
                    events += [e for e in self._events.get(person, []) if e["cal"] == cal["id"]]
            if acct["id"] == primary:
                events += await self._sync_clive(person, acct, token, clive_cal, cals, client, start, end)
        self._cals[person], self._events[person], self._synced[person] = cals, events, time.time()
        self._promote_series(person)
        await self._async_save()

    # ---- the Clive calendar ------------------------------------------------------

    async def _sync_clive(self, person: str, acct: dict[str, Any], token: str, cal: dict[str, Any] | None, cals: list[dict[str, Any]], client: CalendarClient, start: str, end: str) -> list[dict[str, Any]]:
        """Make sure the primary account has its Clive calendar, write the person's dated tasks to it and return its events."""
        google = acct["provider"] == "google"
        tz = self._tz.key if hasattr(self._tz, "key") else "UTC"
        try:
            if cal is None:
                cal = await (client.google_create_calendar(token, CLIVE_NAME, tz) if google else client.ms_create_calendar(token, CLIVE_NAME))
                cal["account"] = acct["id"]
                _LOGGER.warning("Made the %s calendar in %s's primary account", CLIVE_NAME, person)
            cal["clive"] = True
            cals.append(cal)
            read = (lambda: client.google_events(token, cal, start, end)) if google else (lambda: client.ms_events(token, cal, start, end))
            existing = await read()
            wanted = await self._clive_wanted(person)
            if wanted is None:
                return existing  # the house could not say what the tasks are right now: leave the calendar as it is
            mapping = self._clive.setdefault(person, {})
            todo = cc.plan(wanted, mapping, existing)
            changed = False
            made: dict[str, str] = {}
            for key in todo["create"]:
                ev = wanted[key]
                body = (google_create_body if google else ms_create_body)(ev["title"], ev["start"], ev["end"], ev["all_day"], tz, ev["remind"])
                created = await (client.google_add(token, cal["id"], body) if google else client.ms_add(token, cal["id"], body))
                if created:
                    made[key] = created["id"]
                    changed = True
            for key, event_id in todo["update"]:
                ev = wanted[key]
                body = (google_create_body if google else ms_create_body)(ev["title"], ev["start"], ev["end"], ev["all_day"], tz, ev["remind"])
                await (client.google_update(token, cal["id"], event_id, body) if google else client.ms_update(token, event_id, body))
                changed = True
            for event_id in todo["delete"]:
                await (client.google_delete(token, cal["id"], event_id) if google else client.ms_delete(token, event_id))
                changed = True
            new_map = todo["mapping"]
            for key, event_id in made.items():
                new_map[key]["id"] = event_id
            self._clive[person] = {k: v for k, v in new_map.items() if v.get("id") or v.get("gone")}
            return await read() if changed else existing
        except ProviderError as err:
            _LOGGER.info("The Clive calendar of %s could not be updated: %s", person, err)
            return [e for e in self._events.get(person, []) if cal is not None and e["cal"] == cal["id"]]

    async def _clive_wanted(self, person: str) -> dict[str, dict[str, Any]] | None:
        """The events the person's tasks want in the Clive calendar, or None when the house cannot say (so nothing is deleted by mistake)."""
        data = self.hass.data.get(DOMAIN, {})
        people, alerts, shopping = data.get("people"), data.get("task_alerts"), data.get("shopping")
        if people is None or alerts is None:
            return None
        first = next((p["first"] for p in people.people() if p["entity_id"] == person), None)
        if first is None:
            return None
        tasks = await alerts.async_tasks_for(first)
        if tasks is None:
            return None
        mapping = self._clive.get(person, {})
        now = dt_util.now().replace(tzinfo=None)
        wanted = cc.wanted_tasks(tasks, alerts.leads(), alerts.shared_list, now=now)
        if shopping is not None:
            wanted.update(cc.wanted_steps(shopping.lists(first)))
        cleaning = await alerts.async_cleaning()
        if cleaning is None:
            return None
        wanted.update(cc.wanted_cleaning(cleaning, first, now=now))
        bins = data.get("bins")
        if bins is not None:
            collections, hour = bins.kept()
            wanted.update(cc.wanted_bins(collections, {b["key"]: b["label"] for b in bl.BINS}, hour, now.date()))
        # A step already done is only kept (ticked) when it was written before; times of repeating tasks that have passed stay, ticked.
        wanted = {k: v for k, v in wanted.items() if not v["done"] or k in mapping or v.get("rec") or k.startswith(("t|", "c|"))}
        live = {f"{t['todo']}|{t['uid']}" for t in tasks} | {f"{c['todo']}|{c['uid']}" for c in cleaning}
        wanted.update(cc.kept_past(mapping, wanted, live, now))
        return wanted

    # ---- what the app sees -----------------------------------------------------

    def calendars(self, person: str) -> dict[str, Any]:
        prefs = self._prefs.get(person, {})
        out = []
        primary = self._primary.get(person)
        order = self._order.get(person, [])
        accts = sorted(self._accts(person), key=lambda a: order.index(a["id"]) if a["id"] in order else len(order) + (0 if a["id"] == HOUSE_ID and not order else 1))
        for acct in accts:
            entry: dict[str, Any] = {
                "id": acct["id"], "provider": acct["provider"], "email": acct.get("email", ""), "broken": bool(acct.get("broken")),
                "primary": acct["id"] == primary, "house": acct["id"] == HOUSE_ID,
                "calendars": [
                    {"id": c["id"], "name": c["name"], "on": prefs.get(c["id"], {}).get("on", True), "colour": prefs.get(c["id"], {}).get("colour", DEFAULT_COLOUR), "tasks": prefs.get(c["id"], {}).get("tasks", True), "notify": prefs.get(c["id"], {}).get("notify", True), "writable": c.get("writable", False)}
                    for c in self._cals.get(person, []) if c.get("account") == acct["id"] and not c.get("clive")
                ],
            }
            if acct["id"] == primary:
                clive = next((c for c in self._cals.get(person, []) if c.get("clive") and c.get("account") == acct["id"]), None)
                entry["clive"] = {"id": clive["id"] if clive else "", "name": CLIVE_NAME}
            out.append(entry)
        want = self._default.get(person, "")
        default = want if any(c["id"] == want and c["writable"] for a in out for c in a["calendars"]) else ""
        return {"accounts": out, "swatches": [DEFAULT_COLOUR, *SWATCHES], "synced": self._synced.get(person), "default": default}

    def events(self, person: str, start: str | None = None, end: str | None = None) -> dict[str, Any]:
        """The person's visible events, each with its state (task, done, not, none), in start order. Optionally only those in a window (ISO dates)."""
        tz = self._tz
        cat_marks = self._cat_marks.get(person, {})
        prefs, marks, model = self._prefs.get(person, {}), self._marks.get(person, {}), self._model.get(person, {})
        lo = datetime.fromisoformat(start).replace(tzinfo=tz) if start else None
        hi = datetime.fromisoformat(end).replace(tzinfo=tz) if end else None
        out = []
        clive_ids = {c["id"] for c in self._cals.get(person, []) if c.get("clive")}
        mapping = self._clive.get(person, {})
        for e in visible(self._events.get(person, []), prefs):
            at = start_of(e, tz)
            if at is None or (lo and at < lo) or (hi and at >= hi):
                continue
            if e.get("cal") in clive_ids:
                # The Clive calendar's events are tasks already: never offered or marked as tasks, and each wears its kind of task.
                tone = cc.tone_of(mapping, e["id"]) or cc.MINE
                out.append((at, {**e, "tasks": False, "state": "none", "why": "", "due": "", "colour": CLIVE_COLOURS.get(tone, CLIVE_COLOURS[cc.MINE]), "clive": tone, "bins": cc.bins_of(mapping, e["id"]), **({"task": t} if (t := cc.task_of(mapping, e["id"])) else {})}))
                continue
            out.append((at, for_app(e, marks, model, prefs, tz, cat_marks, self._cat_model)))
        return {"events": [e for _, e in sorted(out, key=lambda p: p[0])], "synced": self._synced.get(person)}

    # ---- what a person changes -------------------------------------------------

    async def async_set_pref(self, person: str, cal_id: str, on: bool | None, colour: str | None, tasks: bool | None = None, notify: bool | None = None) -> dict[str, Any]:
        prefs = self._prefs.setdefault(person, {})
        if cal_id not in prefs:
            raise ValueError("That calendar isn't one of yours")
        if on is not None:
            prefs[cal_id]["on"] = bool(on)
        if tasks is not None:
            prefs[cal_id]["tasks"] = bool(tasks)
        if notify is not None:
            prefs[cal_id]["notify"] = bool(notify)
        if colour is not None:
            clean = clean_colour(colour)
            if not clean:
                raise ValueError("Pick one of the calendar colours")
            prefs[cal_id]["colour"] = clean
        _LOGGER.warning("Calendar %s changed by %s: on=%s tasks=%s notify=%s colour=%s", cal_id, person, on, tasks, notify, colour)
        await self._async_save()
        if on:
            self.hass.async_create_task(self.async_sync(person))  # its events are fetched now it is shown
        return self.calendars(person)

    def _promote_series(self, person: str) -> None:
        """A "not a task" or category chosen for one date before choices followed the series now covers the whole repeating event."""
        for store in (self._marks.setdefault(person, {}), self._cat_marks.setdefault(person, {})):
            for e in self._events.get(person, []):
                series = e.get("series")
                if not series or series in store:
                    continue
                mark = store.get(e["id"])
                if mark is not None and (mark == "not" or store is self._cat_marks[person]):
                    store[series] = mark

    def _find(self, person: str, event_id: str) -> dict[str, Any] | None:
        return next((e for e in self._events.get(person, []) if e["id"] == event_id), None)

    async def async_set_mark(self, person: str, event_id: str, state: str | None) -> dict[str, Any]:
        """Mark an event as a task, done, not a task, or clear it. A task ticked off (or back) is written to the real calendar."""
        ev = self._find(person, event_id)
        if ev is None:
            raise ValueError("That event isn't in your calendar any more")
        if state not in (None, "task", "done", "not"):
            raise ValueError("A mark is task, done or not")
        if not self._prefs.get(person, {}).get(ev["cal"], {}).get("tasks", True):
            raise ValueError("That calendar is set to no tasks")
        marks = self._marks.setdefault(person, {})
        model = self._model.setdefault(person, {"yes": {}, "not": {}})
        was = state_of(ev, marks, model)[0]
        if state in ("task", "not") and state != was:
            model = self._model[person] = learn(model, ev["title"], state)
        series = ev.get("series")
        if series and state == "not":
            # "Not a task" is remembered for the whole repeating series (payday every month), not just this one date.
            self._marks[person] = mark_event(mark_event(marks, event_id, None), series, "not")
        else:
            self._marks[person] = mark_event(marks, event_id, state)
            if series and state is None:
                self._marks[person] = mark_event(self._marks[person], series, None)
        written = True
        want_tick = state == "done"
        if (not str(ev["title"]).startswith(TICK)) if want_tick else str(ev["title"]).startswith(TICKS):
            written = await self._write_title(person, ev, want_tick)
        await self._async_save()
        return {"event": for_app(ev, self._marks[person], model, self._prefs.get(person, {}), self._tz, self._cat_marks.get(person, {}), self._cat_model), "written": written}

    async def _write_title(self, person: str, ev: dict[str, Any], done: bool) -> bool:
        acct = self._account_for_cal(person, ev["cal"])
        cal = next((c for c in self._cals.get(person, []) if c["id"] == ev["cal"]), None)
        if acct is None or cal is None or not cal.get("writable"):
            return False  # a calendar that is read-only: the tick stays in Clive only
        try:
            token = await self._access(acct)
            client = self._client()
            if acct["provider"] == "google":
                await client.google_set_title(token, ev["cal"], ev["id"], ev["title"], done)
            else:
                await client.ms_set_title(token, ev["id"], ev["title"], done)
        except ProviderError as err:
            _LOGGER.info("Could not tick %s in the calendar: %s", ev["id"], err)
            return False
        ev["title"] = ticked_title(ev["title"]) if done else unticked_title(ev["title"])
        return True

    async def async_set_category(self, person: str, event_id: str, category: str | None) -> dict[str, Any]:
        """Give an item that is not a task a category (or clear it, so Clive guesses again). What was chosen is remembered for the whole house."""
        ev = self._find(person, event_id)
        if ev is None:
            raise ValueError("That event isn't in your calendar any more")
        if category is not None and category not in cats.KEYS:
            raise ValueError("That isn't one of the categories")
        marks = self._cat_marks.setdefault(person, {})
        self._cat_model = cats.learn(self._cat_model, ev["title"], category)
        series = ev.get("series")
        if series:  # a category belongs to the whole repeating series
            self._cat_marks[person] = cats.set_mark(cats.set_mark(marks, event_id, None), series, category)
        else:
            self._cat_marks[person] = cats.set_mark(marks, event_id, category)
        await self._async_save()
        return {"event": for_app(
            ev, self._marks.get(person, {}), self._model.get(person, {}), self._prefs.get(person, {}), self._tz, self._cat_marks[person], self._cat_model,
        )}

    async def async_add(
        self, person: str, cal_id: str, title: str, start: str, end: str, all_day: bool, remind: int | None, task: bool,
        people: list[str] | None = None, no_remind: bool = False,
    ) -> dict[str, Any]:
        acct = self._account_for_cal(person, cal_id)
        cal = next((c for c in self._cals.get(person, []) if c["id"] == cal_id), None)
        if acct is None or cal is None:
            raise ValueError("Pick one of your calendars")
        if not cal.get("writable"):
            raise ValueError("That calendar is read-only")
        title = title.strip()
        if not title:
            raise ValueError("Give the event a title")
        tz = self._tz.key if hasattr(self._tz, "key") else "UTC"
        try:
            token = await self._access(acct)
            client = self._client()
            if acct["provider"] == "google":
                created = await client.google_add(token, cal_id, google_create_body(title, start, end, all_day, tz, remind, people, no_remind))
            else:
                created = await client.ms_add(token, cal_id, ms_create_body(title, start, end, all_day, tz, remind, people, no_remind))
        except ProviderError as err:
            raise ValueError(f"The calendar would not take it: {err}") from err
        if created is None:
            raise ValueError("The calendar would not take it")
        self._share_event(person, cal_id, created)
        if task:
            self._marks[person] = mark_event(self._marks.setdefault(person, {}), created["id"], "task")
        await self._async_save()
        return for_app(created, self._marks.get(person, {}), self._model.get(person, {}), self._prefs.get(person, {}), self._tz, self._cat_marks.get(person, {}), self._cat_model)

    def _share_event(self, person: str, cal_id: str, event: dict[str, Any]) -> None:
        """Keep an event that was just written: for the person, and for everyone else too when it is in the shared house calendar."""
        house = any(c["id"] == cal_id and c.get("account") == HOUSE_ID for c in self._cals.get(person, []))
        for who in ({*self._events, person} if house else {person}):
            self._events.setdefault(who, []).append(dict(event))

    def _utc(self, value: str, all_day: bool) -> str:
        """A time from the app (local, or with an offset) as the cached events keep it: UTC, or just the day for an all-day event."""
        if all_day:
            return value[:10]
        moment = datetime.fromisoformat(value.replace("Z", "+00:00"))
        return (moment if moment.tzinfo else moment.replace(tzinfo=self._tz)).astimezone(dt_util.UTC).isoformat()

    def _writable_event(self, person: str, event_id: str) -> tuple[dict[str, Any], dict[str, Any], dict[str, Any]]:
        """The event, its calendar and the account that holds it, or an error sentence for the person."""
        ev = self._find(person, event_id)
        if ev is None:
            raise ValueError("That event isn't in your calendar any more")
        cal = next((c for c in self._cals.get(person, []) if c["id"] == ev["cal"]), None)
        acct = self._account_for_cal(person, ev["cal"])
        if cal is None or acct is None:
            raise ValueError("That event's calendar isn't one of yours")
        if cal.get("clive"):
            raise ValueError("That is one of Clive's tasks: change the task instead")
        if not cal.get("writable"):
            raise ValueError("That calendar is read-only")
        return ev, cal, acct

    async def async_update_event(
        self, person: str, event_id: str, cal_id: str, title: str, start: str, end: str, all_day: bool, remind: int | None, no_remind: bool, people: list[str],
    ) -> dict[str, Any]:
        """Change an event: its title, time, reminder, people, and the calendar it is in (it is made again in the new one and the old one removed)."""
        ev, cal, acct = self._writable_event(person, event_id)
        title = title.strip()
        if not title:
            raise ValueError("Give the event a title")
        if cal_id != ev["cal"]:
            await self._write_new(person, cal_id, title, start, end, all_day, remind, no_remind, people)
            await self.async_delete_event(person, event_id)
            return self.events(person)
        tz = self._tz.key if hasattr(self._tz, "key") else "UTC"
        try:
            token = await self._access(acct)
            client = self._client()
            if acct["provider"] == "google":
                await client.google_update(token, ev["cal"], ev["id"], google_create_body(title, start, end, all_day, tz, remind, people, no_remind))
            else:
                await client.ms_update(token, ev["id"], ms_create_body(title, start, end, all_day, tz, remind, people, no_remind))
        except ProviderError as err:
            raise ValueError(f"The calendar would not take that change: {err}") from err
        new = {"title": title, "start": self._utc(start, all_day), "end": self._utc(end, all_day), "all_day": bool(all_day), "people": list(people)}
        if remind is not None or no_remind:
            new["remind"] = None if no_remind else remind
        for events in self._events.values():
            for e in events:
                if e["id"] == ev["id"]:
                    e.update(new)
        await self._async_save()
        self.hass.async_create_task(self.async_sync(person))
        return self.events(person)

    async def _write_new(self, person: str, cal_id: str, title: str, start: str, end: str, all_day: bool, remind: int | None, no_remind: bool, people: list[str]) -> None:
        await self.async_add(person, cal_id, title, start, end, all_day, remind, False, people, no_remind)

    async def async_delete_event(self, person: str, event_id: str) -> dict[str, Any]:
        """Delete an event from its real calendar (and from everyone's view when it is in the house calendar)."""
        ev, cal, acct = self._writable_event(person, event_id)
        try:
            token = await self._access(acct)
            client = self._client()
            if acct["provider"] == "google":
                await client.google_delete(token, ev["cal"], ev["id"])
            else:
                await client.ms_delete(token, ev["id"])
        except ProviderError as err:
            raise ValueError(f"The calendar would not delete it: {err}") from err
        for who, events in self._events.items():
            self._events[who] = [e for e in events if e["id"] != ev["id"]]
        for marks in self._marks.values():
            marks.pop(ev["id"], None)
        await self._async_save()
        return self.events(person)

    # ---- reminders ---------------------------------------------------------------

    async def _on_minute(self, _now: Any = None) -> None:
        people = self.hass.data.get(DOMAIN, {}).get("people")
        now = time.time()
        after = max(self._last_check or now - 60, now - CATCH_UP)
        self._last_check = now
        if people is None:
            return
        tz = self._tz
        lo, hi = datetime.fromtimestamp(after, tz), datetime.fromtimestamp(now, tz)
        changed = False
        for person, events in self._events.items():
            prefs, marks, model = self._prefs.get(person, {}), self._marks.get(person, {}), self._model.get(person, {})
            clive_ids = {c["id"] for c in self._cals.get(person, []) if c.get("clive")}
            # The Clive calendar's events are tasks the house already reminds about (task_alerts.py), so they are not reminded twice.
            # A task always reminds; any other event only when its calendar's notifications switch is on (the default).
            live = [
                e for e in visible(events, prefs)
                if e.get("cal") not in clive_ids and state_of(e, marks, model)[0] != "done"
                and (state_of(e, marks, model)[0] == "task" or prefs.get(e.get("cal"), {}).get("notify", True))
            ]
            for ev in reminders_due(live, lo, hi, tz):
                key = f"{person}|{ev['id']}|{ev['start']}"
                if key in self._sent:
                    continue
                self._sent[key] = datetime.fromtimestamp(now, tz).isoformat()
                changed = True
                title, message = notice_text(ev, tz, hi)
                try:
                    await people.async_notify(
                        KIND, [person], title, message, tag=f"calendar-{slugify(ev['id'])[:40]}",
                        link=f"/dashboard-mobile/calendar?event={ev['id']}",
                    )
                except Exception:  # noqa: BLE001 - one notice failing must not stop the rest
                    _LOGGER.warning("Could not send a calendar notice for %s", ev["id"], exc_info=True)
        if changed:
            await self._async_save()


def _stamp(value: str) -> float:
    try:
        return datetime.fromisoformat(value).timestamp()
    except (TypeError, ValueError):
        return 0.0


def _callback_page(ok: bool, text: str) -> web.Response:
    page = (
        "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
        "<title>Clive calendar</title><body style='margin:0;min-height:100vh;display:grid;place-items:center;background:#0B0E13;color:#EEF1F5;"
        "font:18px system-ui,sans-serif;text-align:center;padding:24px'><div><div style='font-size:48px;color:"
        + ("#B5DB63" if ok else "#FF9C8A") + "'>" + ("✓" if ok else "!") + "</div><p>" + html.escape(text) + "</p>"
        + (
            f"<p><a href='{APP_LINK}' style='color:#B5DB63;font-weight:600'>Back to Clive</a></p>"
            f"<script>setTimeout(function(){{location.href='{APP_LINK}'}},600)</script>"
            if ok
            else ""
        )
        + "</div>"
    )
    return web.Response(text=page, content_type="text/html", headers={"Cache-Control": "no-store"})


class CalendarGoogleView(HomeAssistantView):
    """Where Google sends a person back after they sign in. Open to anyone (it is a web page Google redirects to); the one-use state
    in the address ties it to the person who started the sign-in."""

    url = CALLBACK_URL + "/callback"
    name = "church_drive:calendar:google"
    requires_auth = False

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass

    async def get(self, request: web.Request) -> web.Response:
        service = self.hass.data.get(DOMAIN, {}).get("calendars")
        q = request.query
        if service is None:
            ok, text = False, "Calendars aren't running in the house."
        elif q.get("error") or not q.get("code") or not q.get("state"):
            ok, text = False, "Google did not sign you in. Start again in the app."
        else:
            ok, text = await service.async_google_callback(q["state"], q["code"])
        return _callback_page(ok, text)


class CalendarMicrosoftView(HomeAssistantView):
    """Where Microsoft sends a person back after they sign in to Outlook (the same idea as Google's page)."""

    url = MS_CALLBACK_URL + "/callback"
    name = "church_drive:calendar:microsoft"
    requires_auth = False

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass

    async def get(self, request: web.Request) -> web.Response:
        service = self.hass.data.get(DOMAIN, {}).get("calendars")
        q = request.query
        if service is None:
            ok, text = False, "Calendars aren't running in the house."
        elif q.get("error") or not q.get("code") or not q.get("state"):
            ok, text = False, "Microsoft did not sign you in. Start again in the app."
        else:
            ok, text = await service.async_ms_callback(q["state"], q["code"])
        return _callback_page(ok, text)


# ---- websocket commands (any signed-in person; each only ever sees their own calendars) --------------

import voluptuous as vol  # noqa: E402

from homeassistant.components import websocket_api  # noqa: E402
from homeassistant.helpers import config_validation as cv  # noqa: E402

WS = "church_drive/calendar"
_DAY = vol.Match(r"^\d{4}-\d{2}-\d{2}$")


def _who(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> tuple[Calendars, str] | None:
    """The calendar service and the person asking, or None after an error has been sent."""
    service = hass.data.get(DOMAIN, {}).get("calendars")
    if service is None:
        connection.send_error(msg["id"], "not_ready", "Calendars aren't running")
        return None
    people = hass.data.get(DOMAIN, {}).get("people")
    person = people.person_for_user(connection.user.id if connection.user else None) if people is not None else ""
    if not person:
        connection.send_error(msg["id"], "no_person", "Your login isn't linked to a person in the house")
        return None
    return service, person


def _answering(fn: Any) -> Any:
    """Run a handler that may raise ValueError (its text is shown to the person)."""

    async def run(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
        got = _who(hass, connection, msg)
        if got is None:
            return
        try:
            connection.send_result(msg["id"], await fn(got[0], got[1], msg, connection))
        except ValueError as err:
            connection.send_error(msg["id"], "invalid_format", str(err))

    return run


def _command(schema: dict[Any, Any], fn: Any) -> Any:
    handler = websocket_api.async_response(_answering(fn))
    return websocket_api.websocket_command({vol.Required("type"): schema.pop("type"), **schema})(handler)


async def _setup(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return {**s.setup(person, bool(conn.user and conn.user.is_admin)), **s.calendars(person), "categories": cats.listing()}


async def _events(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return s.events(person, msg.get("start"), msg.get("end"))


async def _refresh(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    await s.async_sync(person)
    return {**s.calendars(person), **s.events(person, msg.get("start"), msg.get("end"))}


async def _pref(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_set_pref(person, msg["calendar"], msg.get("on"), msg.get("colour"), msg.get("tasks"), msg.get("notify"))


async def _order(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_set_order(person, msg["accounts"])


async def _default(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_set_default(person, msg["calendar"])


async def _primary(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_set_primary(person, msg["account"])


async def _mark(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_set_mark(person, msg["event"], msg.get("state"))


async def _category(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_set_category(person, msg["event"], msg.get("category"))


async def _add(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_add(
        person, msg["calendar"], msg["title"], msg["start"], msg["end"], msg.get("all_day", False), msg.get("remind"), msg.get("task", False),
        msg.get("people"), bool(msg.get("no_remind")),
    )


async def _update(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_update_event(
        person, msg["event"], msg["calendar"], msg["title"], msg["start"], msg["end"], msg.get("all_day", False), msg.get("remind"),
        bool(msg.get("no_remind")), msg.get("people") or [],
    )


async def _delete(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.async_delete_event(person, msg["event"])


async def _people(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return {"people": s.house_people()}


def _admin(conn: Any) -> None:
    if not (conn.user and conn.user.is_admin):
        raise ValueError("Only an administrator can do that")


async def _house(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    _admin(conn)
    return s.house_status()


async def _house_link(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    _admin(conn)
    return s.ms_link(person, house=True)


async def _house_remove(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    _admin(conn)
    return await s.async_house_remove()


async def _google_start(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return s.google_start(person)


async def _ms_link(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return s.ms_link(person)


async def _ms_start(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.ms_start(person)


async def _ms_poll(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    return await s.ms_poll(person)


async def _remove(s: Calendars, person: str, msg: dict[str, Any], conn: Any) -> dict[str, Any]:
    await s.async_remove_account(person, msg["account"])
    return s.calendars(person)


_RANGE = {vol.Optional("start"): _DAY, vol.Optional("end"): _DAY}
COMMANDS = [
    _command({"type": f"{WS}/setup"}, _setup),
    _command({"type": f"{WS}/events", **_RANGE}, _events),
    _command({"type": f"{WS}/refresh", **_RANGE}, _refresh),
    _command({"type": f"{WS}/pref", vol.Required("calendar"): cv.string, vol.Optional("on"): bool, vol.Optional("tasks"): bool, vol.Optional("notify"): bool, vol.Optional("colour"): cv.string}, _pref),
    _command({"type": f"{WS}/mark", vol.Required("event"): cv.string, vol.Required("state"): vol.Any(None, "task", "done", "not")}, _mark),
    _command({
        "type": f"{WS}/add", vol.Required("calendar"): cv.string, vol.Required("title"): vol.All(cv.string, vol.Length(max=200)),
        vol.Required("start"): cv.string, vol.Required("end"): cv.string, vol.Optional("all_day"): bool,
        vol.Optional("remind"): vol.Any(None, vol.All(vol.Coerce(int), vol.Range(min=0, max=40320))), vol.Optional("task"): bool,
        vol.Optional("no_remind"): bool, vol.Optional("people"): [vol.All(cv.string, vol.Length(max=254))],
    }, _add),
    _command({
        "type": f"{WS}/update", vol.Required("event"): cv.string, vol.Required("calendar"): cv.string, vol.Required("title"): vol.All(cv.string, vol.Length(max=200)),
        vol.Required("start"): cv.string, vol.Required("end"): cv.string, vol.Optional("all_day"): bool,
        vol.Optional("remind"): vol.Any(None, vol.All(vol.Coerce(int), vol.Range(min=0, max=40320))), vol.Optional("no_remind"): bool,
        vol.Optional("people"): [vol.All(cv.string, vol.Length(max=254))],
    }, _update),
    _command({"type": f"{WS}/category", vol.Required("event"): cv.string, vol.Required("category"): vol.Any(None, cv.string)}, _category),
    _command({"type": f"{WS}/delete", vol.Required("event"): cv.string}, _delete),
    _command({"type": f"{WS}/people"}, _people),
    _command({"type": f"{WS}/house"}, _house),
    _command({"type": f"{WS}/house_link"}, _house_link),
    _command({"type": f"{WS}/house_remove"}, _house_remove),
    _command({"type": f"{WS}/google_start"}, _google_start),
    _command({"type": f"{WS}/microsoft_link"}, _ms_link),
    _command({"type": f"{WS}/microsoft_start"}, _ms_start),
    _command({"type": f"{WS}/microsoft_poll"}, _ms_poll),
    _command({"type": f"{WS}/remove_account", vol.Required("account"): cv.string}, _remove),
    _command({"type": f"{WS}/primary", vol.Required("account"): cv.string}, _primary),
    _command({"type": f"{WS}/order", vol.Required("accounts"): [vol.All(cv.string, vol.Length(max=254))]}, _order),
    _command({"type": f"{WS}/default", vol.Required("calendar"): cv.string}, _default),
]
