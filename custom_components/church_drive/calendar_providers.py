"""Talking to Google Calendar and Outlook (Microsoft Graph) for the Calendar in Clive Tasks.

No Home Assistant in here: the requests go through a web session that is handed in (Home Assistant's own, or a fake one in the
tests). The house signs each person in once: Google through a web page (sign in, come back with a code), Outlook by a device
code (a short code typed at microsoft.com/devicelogin, so there is no secret and no redirect address). The house keeps the
tokens; the apps only ever ask the house.

A person's tokens are kept as {"access", "refresh", "expires"} (expires is a unix time).
"""

from __future__ import annotations

import base64
import hashlib
import time
from typing import Any
from urllib.parse import urlencode

from .calendar_logic import from_google, from_microsoft, ticked_title, unticked_title

GOOGLE_AUTH = "https://accounts.google.com/o/oauth2/v2/auth"
GOOGLE_TOKEN = "https://oauth2.googleapis.com/token"
GOOGLE_API = "https://www.googleapis.com/calendar/v3"
GOOGLE_SCOPES = ("https://www.googleapis.com/auth/calendar", "https://www.googleapis.com/auth/userinfo.email")
MS_BASE = "https://login.microsoftonline.com/common/oauth2/v2.0"  # work or school and personal accounts (outlook.com, hotmail); the app registration says which are allowed
MS_AUTH = f"{MS_BASE}/authorize"
MS_DEVICE = f"{MS_BASE}/devicecode"
MS_TOKEN = f"{MS_BASE}/token"
MS_API = "https://graph.microsoft.com/v1.0"
MS_SCOPES = ("Calendars.ReadWrite", "offline_access", "User.Read")
EARLY = 60  # seconds: a token this close to running out is renewed first


class ProviderError(Exception):
    """A provider said no (or could not be reached). `status` is the web status, 0 for no answer."""

    def __init__(self, message: str, status: int = 0, code: str = "") -> None:
        super().__init__(message)
        self.status = status
        self.code = code


# ---- tokens (plain, tested alone) -----------------------------------------------------------------


def tokens_from(resp: dict[str, Any], now: float | None = None, old_refresh: str = "") -> dict[str, Any]:
    """The kept tokens from a token answer. A renewal often does not repeat the refresh token, so the old one stays."""
    now = time.time() if now is None else now
    access = str(resp.get("access_token") or "")
    if not access:
        raise ProviderError("The sign-in answer had no access token", code="no_token")
    return {
        "access": access,
        "refresh": str(resp.get("refresh_token") or old_refresh or ""),
        "expires": now + float(resp.get("expires_in") or 3600),
    }


def token_fresh(tokens: dict[str, Any] | None, now: float | None = None) -> bool:
    now = time.time() if now is None else now
    return bool(tokens and tokens.get("access") and float(tokens.get("expires") or 0) - EARLY > now)


# ---- Google sign-in --------------------------------------------------------------------------------


def google_sign_in_url(client_id: str, redirect: str, state: str) -> str:
    """The Google page a person signs in on. offline + consent so Google always hands back a refresh token."""
    return GOOGLE_AUTH + "?" + urlencode({
        "client_id": client_id, "redirect_uri": redirect, "response_type": "code", "scope": " ".join(GOOGLE_SCOPES),
        "access_type": "offline", "prompt": "consent", "state": state, "include_granted_scopes": "true",
    })


def google_code_form(client_id: str, secret: str, redirect: str, code: str) -> dict[str, str]:
    return {"client_id": client_id, "client_secret": secret, "redirect_uri": redirect, "code": code, "grant_type": "authorization_code"}


def google_refresh_form(client_id: str, secret: str, refresh: str) -> dict[str, str]:
    return {"client_id": client_id, "client_secret": secret, "refresh_token": refresh, "grant_type": "refresh_token"}


# ---- Outlook sign-in -------------------------------------------------------------------------------


def ms_device_form(client_id: str) -> dict[str, str]:
    return {"client_id": client_id, "scope": " ".join(MS_SCOPES)}


def ms_poll_form(client_id: str, device_code: str) -> dict[str, str]:
    return {"client_id": client_id, "grant_type": "urn:ietf:params:oauth:grant-type:device_code", "device_code": device_code}


def pkce_challenge(verifier: str) -> str:
    """The S256 challenge for a PKCE verifier (RFC 7636): base64url of the SHA-256, no padding."""
    return base64.urlsafe_b64encode(hashlib.sha256(verifier.encode("ascii")).digest()).rstrip(b"=").decode("ascii")


def ms_sign_in_url(client_id: str, redirect: str, state: str, verifier: str) -> str:
    """The Microsoft page a person signs in on, which sends them back to [redirect] (no secret: PKCE proves it is the same app)."""
    return MS_AUTH + "?" + urlencode({
        "client_id": client_id, "redirect_uri": redirect, "response_type": "code", "response_mode": "query", "scope": " ".join(MS_SCOPES),
        "state": state, "code_challenge": pkce_challenge(verifier), "code_challenge_method": "S256", "prompt": "select_account",
    })


def ms_code_form(client_id: str, redirect: str, code: str, verifier: str) -> dict[str, str]:
    return {"client_id": client_id, "grant_type": "authorization_code", "code": code, "redirect_uri": redirect, "code_verifier": verifier, "scope": " ".join(MS_SCOPES)}


def ms_refresh_form(client_id: str, refresh: str) -> dict[str, str]:
    return {"client_id": client_id, "grant_type": "refresh_token", "refresh_token": refresh, "scope": " ".join(MS_SCOPES)}


def device_sign_in(resp: dict[str, Any]) -> dict[str, Any]:
    """What the app shows while a person types the code: {code, url, device, interval, expires_in}."""
    if not resp.get("device_code") or not resp.get("user_code"):
        raise ProviderError("Microsoft did not give a sign-in code", code="no_device_code")
    return {
        "code": str(resp["user_code"]), "url": str(resp.get("verification_uri") or "https://microsoft.com/devicelogin"),
        "device": str(resp["device_code"]), "interval": max(2, int(resp.get("interval") or 5)), "expires_in": int(resp.get("expires_in") or 900),
    }


def device_poll_state(resp: dict[str, Any]) -> str:
    """'done' (tokens in the answer), 'wait' (not typed yet, or asked too fast), or 'failed' (declined, expired, or other)."""
    if resp.get("access_token"):
        return "done"
    return "wait" if resp.get("error") in ("authorization_pending", "slow_down") else "failed"


# ---- what to send for an event ---------------------------------------------------------------------


def google_create_body(title: str, start: str, end: str, all_day: bool, tz: str, remind: int | None = None, people: list[str] | None = None, no_remind: bool = False) -> dict[str, Any]:
    body: dict[str, Any] = {"summary": str(title)[:200]}
    if all_day:
        body["start"], body["end"] = {"date": start[:10]}, {"date": end[:10]}
    else:
        body["start"], body["end"] = {"dateTime": start, "timeZone": tz}, {"dateTime": end, "timeZone": tz}
    if remind is not None:
        body["reminders"] = {"useDefault": False, "overrides": [{"method": "popup", "minutes": int(remind)}]}
    elif no_remind:
        body["reminders"] = {"useDefault": False, "overrides": []}
    if people is not None:
        body["attendees"] = [{"email": e} for e in people]
    return body


def ms_create_body(title: str, start: str, end: str, all_day: bool, tz: str, remind: int | None = None, people: list[str] | None = None, no_remind: bool = False) -> dict[str, Any]:
    def at(value: str) -> dict[str, str]:
        return {"dateTime": (value[:10] + "T00:00:00") if all_day else value.replace("Z", "")[:19], "timeZone": tz if not all_day else "UTC"}

    body: dict[str, Any] = {"subject": str(title)[:200], "start": at(start), "end": at(end), "isAllDay": bool(all_day)}
    if remind is not None:
        body["isReminderOn"], body["reminderMinutesBeforeStart"] = True, int(remind)
    elif no_remind:
        body["isReminderOn"] = False
    if people is not None:
        body["attendees"] = [{"emailAddress": {"address": e}, "type": "required"} for e in people]
    return body


def title_patch(provider: str, title: str, done: bool) -> dict[str, str]:
    """The change that ticks a task off (or back): only the title, with the tick in front."""
    new = ticked_title(title) if done else unticked_title(title)
    return {"summary" if provider == "google" else "subject": new}


# ---- the client --------------------------------------------------------------------------------------


class CalendarClient:
    """Reads and writes calendars for one signed-in person. `session` is an aiohttp-style client session."""

    def __init__(self, session: Any) -> None:
        self.session = session

    async def _call(self, method: str, url: str, token: str = "", params: dict[str, Any] | None = None, json: Any = None, form: dict[str, str] | None = None, headers: dict[str, str] | None = None) -> Any:
        head = {"Accept": "application/json", **(headers or {})}
        if token:
            head["Authorization"] = f"Bearer {token}"
        kw: dict[str, Any] = {"headers": head, "params": params}
        if json is not None:
            kw["json"] = json
        if form is not None:
            kw["data"] = form
        try:
            async with self.session.request(method, url, **kw) as r:
                try:
                    data = await r.json(content_type=None)
                except Exception:  # noqa: BLE001 - an empty answer (204) is fine
                    data = {}
                status = int(r.status)
        except ProviderError:
            raise
        except Exception as err:  # noqa: BLE001 - the network went wrong
            raise ProviderError(f"Could not reach the calendar service: {err}") from err
        if status >= 400:
            e = data.get("error") if isinstance(data, dict) else None
            msg = (e.get("message") if isinstance(e, dict) else e) or f"HTTP {status}"
            code = (e.get("code") if isinstance(e, dict) else "") or (data.get("error") if isinstance(data, dict) and isinstance(data.get("error"), str) else "")
            raise ProviderError(str(msg), status=status, code=str(code or ""))
        return data if data is not None else {}

    # sign-in
    async def google_exchange(self, client_id: str, secret: str, redirect: str, code: str, now: float | None = None) -> dict[str, Any]:
        return tokens_from(await self._call("POST", GOOGLE_TOKEN, form=google_code_form(client_id, secret, redirect, code)), now)

    async def google_renew(self, client_id: str, secret: str, tokens: dict[str, Any], now: float | None = None) -> dict[str, Any]:
        resp = await self._call("POST", GOOGLE_TOKEN, form=google_refresh_form(client_id, secret, str(tokens.get("refresh") or "")))
        return tokens_from(resp, now, str(tokens.get("refresh") or ""))

    async def ms_exchange(self, client_id: str, redirect: str, code: str, verifier: str, now: float | None = None) -> dict[str, Any]:
        return tokens_from(await self._call("POST", MS_TOKEN, form=ms_code_form(client_id, redirect, code, verifier)), now)

    async def ms_start(self, client_id: str) -> dict[str, Any]:
        return device_sign_in(await self._call("POST", MS_DEVICE, form=ms_device_form(client_id)))

    async def ms_poll(self, client_id: str, device_code: str, now: float | None = None) -> tuple[str, dict[str, Any] | None]:
        """('wait' | 'done' | 'failed', tokens or None). The polling answer is a 400 while it waits, so that is read here."""
        try:
            resp = await self._call("POST", MS_TOKEN, form=ms_poll_form(client_id, device_code))
        except ProviderError as err:
            return ("wait" if err.code in ("authorization_pending", "slow_down") else "failed"), None
        state = device_poll_state(resp)
        return state, (tokens_from(resp, now) if state == "done" else None)

    async def ms_renew(self, client_id: str, tokens: dict[str, Any], now: float | None = None) -> dict[str, Any]:
        resp = await self._call("POST", MS_TOKEN, form=ms_refresh_form(client_id, str(tokens.get("refresh") or "")))
        return tokens_from(resp, now, str(tokens.get("refresh") or ""))

    # who and which calendars
    async def google_account(self, token: str) -> str:
        data = await self._call("GET", "https://www.googleapis.com/oauth2/v2/userinfo", token)
        return str(data.get("email") or "")

    async def ms_account(self, token: str) -> str:
        data = await self._call("GET", f"{MS_API}/me", token, params={"$select": "mail,userPrincipalName"})
        return str(data.get("mail") or data.get("userPrincipalName") or "")

    async def google_calendars(self, token: str) -> list[dict[str, Any]]:
        data = await self._call("GET", f"{GOOGLE_API}/users/me/calendarList", token, params={"minAccessRole": "reader"})
        return [
            {"id": f"g:{c['id']}", "name": str(c.get("summaryOverride") or c.get("summary") or c["id"]), "colour": str(c.get("backgroundColor") or ""),
             "writable": c.get("accessRole") in ("owner", "writer"), "reminders": c.get("defaultReminders") or []}
            for c in data.get("items", []) if isinstance(c, dict) and c.get("id")
        ]

    async def ms_calendars(self, token: str) -> list[dict[str, Any]]:
        data = await self._call("GET", f"{MS_API}/me/calendars", token)
        return [
            {"id": f"m:{c['id']}", "name": str(c.get("name") or "Calendar"), "colour": "", "writable": bool(c.get("canEdit", True)), "reminders": []}
            for c in data.get("value", []) if isinstance(c, dict) and c.get("id")
        ]

    # events
    async def google_events(self, token: str, cal: dict[str, Any], start_iso: str, end_iso: str) -> list[dict[str, Any]]:
        raw_id = str(cal["id"])[2:]
        out: list[dict[str, Any]] = []
        page = ""
        for _ in range(10):
            params = {"timeMin": start_iso, "timeMax": end_iso, "singleEvents": "true", "orderBy": "startTime", "maxResults": 250}
            if page:
                params["pageToken"] = page
            data = await self._call("GET", f"{GOOGLE_API}/calendars/{_quote(raw_id)}/events", token, params=params)
            for item in data.get("items", []):
                ev = from_google(item, str(cal["id"]), cal.get("reminders"))
                if ev:
                    out.append(ev)
            page = str(data.get("nextPageToken") or "")
            if not page:
                break
        return out

    async def ms_events(self, token: str, cal: dict[str, Any], start_iso: str, end_iso: str) -> list[dict[str, Any]]:
        raw_id = str(cal["id"])[2:]
        out: list[dict[str, Any]] = []
        url: str | None = f"{MS_API}/me/calendars/{_quote(raw_id)}/calendarView"
        params: dict[str, Any] | None = {"startDateTime": start_iso, "endDateTime": end_iso, "$top": 250, "$orderby": "start/dateTime"}
        for _ in range(10):
            data = await self._call("GET", url, token, params=params, headers={"Prefer": 'outlook.timezone="UTC"'})
            for item in data.get("value", []):
                ev = from_microsoft(item, str(cal["id"]))
                if ev:
                    out.append(ev)
            url, params = data.get("@odata.nextLink"), None
            if not url:
                break
        return out

    # writing
    async def google_set_title(self, token: str, cal_id: str, event_id: str, title: str, done: bool) -> None:
        await self._call("PATCH", f"{GOOGLE_API}/calendars/{_quote(cal_id[2:])}/events/{_quote(event_id[2:])}", token, json=title_patch("google", title, done))

    async def ms_set_title(self, token: str, event_id: str, title: str, done: bool) -> None:
        await self._call("PATCH", f"{MS_API}/me/events/{_quote(event_id[2:])}", token, json=title_patch("microsoft", title, done))

    async def google_add(self, token: str, cal_id: str, body: dict[str, Any]) -> dict[str, Any] | None:
        return from_google(await self._call("POST", f"{GOOGLE_API}/calendars/{_quote(cal_id[2:])}/events", token, json=body), cal_id)

    async def ms_add(self, token: str, cal_id: str, body: dict[str, Any]) -> dict[str, Any] | None:
        return from_microsoft(
            await self._call("POST", f"{MS_API}/me/calendars/{_quote(cal_id[2:])}/events", token, json=body, headers={"Prefer": 'outlook.timezone="UTC"'}), cal_id
        )

    # a calendar of our own (the Clive calendar) and the events written to it
    async def google_create_calendar(self, token: str, name: str, tz: str) -> dict[str, Any]:
        data = await self._call("POST", f"{GOOGLE_API}/calendars", token, json={"summary": name, "timeZone": tz})
        return {"id": f"g:{data['id']}", "name": name, "colour": "", "writable": True, "reminders": []}

    async def ms_create_calendar(self, token: str, name: str) -> dict[str, Any]:
        data = await self._call("POST", f"{MS_API}/me/calendars", token, json={"name": name})
        return {"id": f"m:{data['id']}", "name": name, "colour": "", "writable": True, "reminders": []}

    async def google_delete_calendar(self, token: str, cal_id: str) -> None:
        await self._call("DELETE", f"{GOOGLE_API}/calendars/{_quote(cal_id[2:])}", token)

    async def ms_delete_calendar(self, token: str, cal_id: str) -> None:
        await self._call("DELETE", f"{MS_API}/me/calendars/{_quote(cal_id[2:])}", token)

    async def google_update(self, token: str, cal_id: str, event_id: str, body: dict[str, Any]) -> None:
        await self._call("PATCH", f"{GOOGLE_API}/calendars/{_quote(cal_id[2:])}/events/{_quote(event_id[2:])}", token, json=body)

    async def ms_update(self, token: str, event_id: str, body: dict[str, Any]) -> None:
        await self._call("PATCH", f"{MS_API}/me/events/{_quote(event_id[2:])}", token, json=body)

    async def google_delete(self, token: str, cal_id: str, event_id: str) -> None:
        await self._call("DELETE", f"{GOOGLE_API}/calendars/{_quote(cal_id[2:])}/events/{_quote(event_id[2:])}", token)

    async def ms_delete(self, token: str, event_id: str) -> None:
        await self._call("DELETE", f"{MS_API}/me/events/{_quote(event_id[2:])}", token)


def _quote(value: str) -> str:
    from urllib.parse import quote

    return quote(str(value), safe="")
