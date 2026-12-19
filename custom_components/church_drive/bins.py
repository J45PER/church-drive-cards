"""Bin collections: the schedule the house keeps, read from a photo of the council's calendar, and the evening-before reminder.

The rules are in bins_logic.py. The schedule is kept across restarts (`church_drive.bins`). A photo is read by the same AI Task that reads
Snap to Shop's photos (so the model is set in one place) and is NOT saved by the read: the person checks what was found in the app and
saves it. At the set hour each evening, if bins go out tomorrow, everyone with the "Bin day" notice on is told which ones, once.
"""

from __future__ import annotations

import logging
from typing import Any, Callable

import aiohttp

from homeassistant.core import Context, HomeAssistant, callback
from homeassistant.helpers.event import async_track_time_change
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from homeassistant.helpers.aiohttp_client import async_create_clientsession

from . import bins_logic as bl
from . import bolsover_logic as bo

_LOGGER = logging.getLogger(__name__)

STORE_KEY = "church_drive.bins"
LINK = "/church-drive-todo/bins"
SESSION_URL = (
    "https://selfservice.bolsover.gov.uk/authapi/isauthenticated?uri=https%253A%252F%252Fselfservice.bolsover.gov.uk%252Fservice%252FCheck_your_Bin_Day"
    "&hostname=selfservice.bolsover.gov.uk&withCredentials=true"
)
LOOKUP_URL = "https://selfservice.bolsover.gov.uk/apibroker/runLookup"
HEADERS = {
    "Content-Type": "application/json", "Accept": "application/json", "User-Agent": "Mozilla/5.0", "X-Requested-With": "XMLHttpRequest",
    "Referer": "https://selfservice.bolsover.gov.uk/fillform/?iframe_id=fillform-frame-1&db_id=",
}


class Bins:
    """The bin schedule, its photo reader and the evening reminder."""

    def __init__(self, hass: HomeAssistant, people: Any, snap: Any) -> None:
        self.hass = hass
        self._people = people
        self._snap = snap
        self._store: Store = Store(hass, 1, STORE_KEY)
        self._collections: list[dict[str, Any]] = []
        self._hour = bl.DEFAULT_HOUR
        self._last = ""  # the day the reminder last went, so it goes once
        self._low = ""  # the day the "dates running low" nudge last went
        self._holiday = ""  # the bank holiday the check-the-calendar nudge last went for
        self._uprn = ""  # the house's address number for the council's bin day lookup
        self._web: Any = None  # a web session that keeps cookies (the council's lookup needs the cookie it gives with its session)
        self._unsub: list[Callable[[], None]] = []

    # ---- life ------------------------------------------------------------

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        self._collections = bl.clean(data.get("collections"))
        self._hour = bl.hour_ok(data.get("hour"))
        self._last = str(data.get("last") or "")
        self._uprn = bo.uprn_ok(data.get("uprn"))
        self._low = str(data.get("low") or "")
        self._holiday = str(data.get("holiday") or "")
        self._listen()

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsub:
            unsub()
        self._unsub.clear()

    def _listen(self) -> None:
        self.async_stop()
        self._unsub.append(async_track_time_change(self.hass, self._on_time, hour=self._hour, minute=0, second=0))
        self._unsub.append(async_track_time_change(self.hass, self._on_refresh, hour=3, minute=40, second=0))

    async def _async_save(self) -> None:
        await self._store.async_save({"collections": self._collections, "hour": self._hour, "last": self._last, "uprn": self._uprn, "low": self._low, "holiday": self._holiday})

    # ---- what the apps ask for ---------------------------------------------

    def schedule(self) -> dict[str, Any]:
        today = dt_util.now().date()
        return {
            "bins": bl.BINS,
            "collections": bl.upcoming(self._collections, today, bl.MAX_COLLECTIONS),
            "hour": self._hour,
            "uprn": self._uprn,
            "today": today.isoformat(),
        }

    async def async_read_photo(self, image: str, context: Context | None = None) -> dict[str, Any]:
        """Reads a photo of the calendar into collections for the person to check. Nothing is kept until they save."""
        today = dt_util.now().date()
        found = await self._snap.async_read_image(image, bl.prompt(today), bl.STRUCTURE, "Church Drive bin calendar", context)
        collections = bl.clean(found, today)
        if not collections:
            return {"status": "unreadable"}
        return {"status": "found", "collections": collections, "bins": bl.BINS}

    async def async_lookup(self, uprn: Any) -> list[dict[str, Any]]:
        """The council's dates for an address (Bolsover's own lookup): collections from today for about seven months."""
        number = bo.uprn_ok(uprn)
        if not number:
            raise ValueError("That isn't an address number (a UPRN is digits only)")
        # Home Assistant's shared web session keeps no cookies, and the council refuses the lookup without the ones its session call sets.
        if self._web is None:
            self._web = async_create_clientsession(self.hass, cookie_jar=aiohttp.CookieJar())
        session = self._web
        session.cookie_jar.clear()
        timeout = aiohttp.ClientTimeout(total=20)
        try:
            async with session.get(SESSION_URL, timeout=timeout) as r:
                r.raise_for_status()
                sid = (await r.json(content_type=None))["auth-session"]
            params = {"id": "6023d37e037c3", "repeat_against": "", "noRetry": "true", "getOnlyTokens": "undefined", "log_id": "", "app_name": "AF-Renderer::Self", "_": str(int(dt_util.utcnow().timestamp() * 1000)), "sid": sid}
            body = {"formValues": {"Bin Collection": {"uprnLoggedIn": {"value": bo.lookup_key(number)}}}}
            async with session.post(LOOKUP_URL, json=body, headers=HEADERS, params=params, timeout=timeout) as r:
                r.raise_for_status()
                answer = await r.json(content_type=None)
        except (aiohttp.ClientError, KeyError, ValueError, TimeoutError) as err:
            _LOGGER.warning("The council's bin day lookup failed: %s", err)
            raise ValueError("Couldn't reach the council's bin day lookup just now") from err
        return bo.collections_from(bo.row_of(answer), dt_util.now().date())

    async def async_set_uprn(self, uprn: Any) -> None:
        self._uprn = bo.uprn_ok(uprn)
        await self._async_save()

    async def _on_refresh(self, _now: Any) -> None:
        """Each night: when the schedule is running out and the house has an address number, the council's later dates are added."""
        today = dt_util.now().date()
        if not self._uprn or not bo.needs_more(self._collections, today):
            return
        try:
            fresh = await self.async_lookup(self._uprn)
        except ValueError:
            return
        self._collections = bl.clean(bo.extend(self._collections, fresh, today), today)
        await self._async_save()

    def schedule(self) -> tuple[list[dict[str, Any]], int]:
        """The collections kept and the hour of the evening reminder (for the Clive calendar)."""
        return list(self._collections), self._hour

    async def async_save(self, collections: list[Any], hour: Any = None, uprn: Any = None) -> dict[str, Any]:
        """Keeps the schedule the person checked (replacing the old one), and the reminder hour and address number when given."""
        if uprn is not None:
            self._uprn = bo.uprn_ok(uprn)
        self._collections = bl.clean(collections, dt_util.now().date())
        if hour is not None and bl.hour_ok(hour) != self._hour:
            self._hour = bl.hour_ok(hour)
            self._listen()
        await self._async_save()
        return self.schedule()

    # ---- the evening reminder ------------------------------------------------

    async def _on_time(self, _now: Any) -> None:
        await self.async_remind()
        await self.async_nudge()

    async def async_nudge(self) -> int:
        """The two nudges to everyone: the schedule is running out of dates, and a bank holiday is near (collections can move). Returns how many went."""
        if self._people is None:
            return 0
        today = dt_util.now().date()
        sent = 0
        low = bl.low_nudge(self._collections, today, self._low)
        if low is not None:
            self._low = today.isoformat()
            await self._async_save()
            await self._people.async_notify("bin_reminder", None, low[0], low[1], tag="church-drive-bins-low", link=LINK)
            sent += 1
        holiday = bl.holiday_nudge(today, self._holiday)
        if holiday is not None:
            self._holiday = holiday[2]
            await self._async_save()
            await self._people.async_notify("bin_reminder", None, holiday[0], holiday[1], tag="church-drive-bins-holiday", link=LINK)
            sent += 1
        return sent

    async def async_remind(self) -> bool:
        """Tells everyone which bins go out tomorrow, once a day. True when it was sent."""
        today = dt_util.now().date()
        found = bl.due_reminder(self._collections, today, self._last)
        if found is None or self._people is None:
            return False
        self._last = today.isoformat()
        await self._async_save()
        title, message = found
        await self._people.async_notify("bin_reminder", None, title, message, tag="church-drive-bins", link=LINK)
        return True
