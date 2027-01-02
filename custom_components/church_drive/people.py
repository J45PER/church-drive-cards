"""People and notifications: who lives here, their phones, and who gets what.

Everything is worked out from Home Assistant's own people, so nothing names
anyone. A person added in Home Assistant (Settings > People) is picked up by
itself:
- their phones: the companion-app devices on their person or signed in as
  them, each sending unless switched off in Manager, and each one showing
  where they are or not (the person's own device trackers, so an iPad left
  at home needn't say they're home);
- how old their location is: when a phone that shows where they are last
  sent one. A location older than a few hours (set in Manager) gets a
  silent "send your location" to the phone; if it still doesn't answer,
  the person is flagged "location old" (the app's location is off or
  blocked on the phone);
- their to-do list, "Priorities <first name>" (a Local To-do list), made if
  it doesn't exist;
- a column in Manager's notifications table, starting with whatever is set
  to "everyone";
- their places: the zones they go to, each with their own name for it
  ("Work", "Gym"), so cards can say "At work · Ashfield School".

Assignments are kept here (stored across restarts), per kind of notification
(see kinds.py): either "everyone" (anyone, now or later) or a list of people.
church_drive.notify sends a kind to whoever is assigned, on each of their
phones. Automations and templates read the assignments from
sensor.church_drive_people.

Every new to-do list change also fires `church_drive_todo_changed`
(entity_id, old, new open counts) with the change's context, so automations
can follow every list without naming them.
"""

from __future__ import annotations

import logging
from datetime import timedelta
from typing import Any

from homeassistant.const import EVENT_HOMEASSISTANT_STARTED, EVENT_STATE_CHANGED, EVENT_STATE_REPORTED
from homeassistant.core import CoreState, Context, Event, HomeAssistant, callback
from homeassistant.helpers import device_registry as dr
from homeassistant.helpers import entity_registry as er
from homeassistant.helpers.dispatcher import async_dispatcher_send
from homeassistant.helpers.event import async_call_later, async_track_time_interval
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util, location, slugify

from .access_logic import visible_map
from .car_view_logic import person_for_user, set_view
from .app_nudge_logic import oldest_running, should_nudge
from .tracks import async_tracks
from .notice_log import NoticeLog
from . import presence_logic
from .phone_logic import OWN_APP_IDS, leftover_entries, location_trackers
from .kinds import ARRIVALS, JOB_KINDS, KINDS, arrival_kind
from .notice_icons_logic import DEFAULT_ICONS, clean_icon, default_icon, icon_for
from .notice_actions_logic import actions_for, is_app_only_link, is_phone_action, tap_link_for
from .notice_samples import sample_for

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
SIGNAL_PEOPLE = "church_drive_people"
EVENT_TODO_CHANGED = "church_drive_todo_changed"
PERSON_KEYS = ("friendly_name", "user_id", "device_trackers", "entity_picture")
STALE_HOURS = 5 / 60  # a location older than this is "old": the phone is asked, and if it stays silent the person shows as Unknown (changeable in Manager; 5 minutes since 1.47.0, 30 minutes from 1.44.0, 6 hours before)
ASK_WAIT = timedelta(minutes=5)  # how long a phone gets to answer "send your location"
CHECK_EVERY = timedelta(minutes=5)
REASK_EVERY = timedelta(minutes=15)  # a phone that has not answered is asked again this often

# One-off: the switches the to-do automations used before this, carried over
# the first time this runs. <first> is the person's first name in lower case.
OLD_SWITCHES = {
    **{k: [f"input_boolean.to_do_{k}_{{first}}"] for k in JOB_KINDS},
    "todo_summary": ["input_boolean.to_do_reminders_{first}", "input_boolean.to_do_summary_{first}"],
    "todo_new": ["input_boolean.to_do_new_task_alerts_{first}"],
}
# Phones that were left out of "Church Drive: notify a person" before this.
OLD_PHONES_OFF = {"person.jamie": ["mobile_app_xitol_j45per_ipad", "mobile_app_xitol_j45per_pw4"]}


def _person_collection(hass: HomeAssistant, domain: str) -> Any:
    """The Person integration's storage collection, or None before it has loaded.

    Home Assistant 2026.11 keeps a PersonData object in hass.data["person"]
    (the collection is its storage_collection); earlier versions kept a
    (yaml, storage) tuple, so the collection was the second item."""
    data = hass.data.get(domain)
    if data is None:
        return None
    coll = getattr(data, "storage_collection", None)
    if coll is not None:
        return coll
    try:
        return data[1]
    except (TypeError, IndexError, KeyError):
        return None


def first_name(name: str) -> str:
    return (str(name or "").strip().split(" ") or [""])[0]


class People:
    """The house's people, their phones and their notification assignments."""

    def __init__(self, hass: HomeAssistant) -> None:
        self.notice_log = NoticeLog()
        self.fcm: Any = None  # Google push (fcm.py), when it's set up
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.people")
        self._data: dict[str, Any] = {"assign": {}, "phones_off": {}, "places": {}, "cars": {}, "car_views": {}, "access": {}, "seen": {}, "stale_hours": STALE_HOURS, "seeded": False, "icons": {}, "computers": []}
        self._admins: dict[str, bool] = {}
        self._owner: str | None = None
        self._unsubs: list = []
        self._unsub_started = None
        self._asked_lists: set[str] = set()
        self._asking = None
        self._asked: dict[str, Any] = {}  # tracker: when it was asked for a location
        self._asked_last: dict[str, Any] = {}  # when each phone was last asked (to ask again only after a while)
        self._stale: set[str] = set()  # people whose location is old
        self.rev = 0

    # ---- start / stop -------------------------------------------------

    async def async_start(self) -> None:
        stored = await self._store.async_load()
        if isinstance(stored, dict):
            self._data.update(stored)
            if self._data.get("stale_hours") in (6, 6.0, 0.5):
                self._data["stale_hours"] = STALE_HOURS  # an old default (6 hours, then 30 minutes): 5 minutes now
        await self._async_users()
        self._unsubs.append(self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._on_state, self._wanted))
        self._unsubs.append(self.hass.bus.async_listen(EVENT_STATE_REPORTED, self._on_report, self._tracker_event))
        self._unsubs.append(async_track_time_interval(self.hass, self._check_locations, CHECK_EVERY))
        if self.hass.state is CoreState.running:
            await self._async_ready()
        else:
            self._unsub_started = self.hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STARTED, self._started)

    async def _started(self, _event: Event) -> None:
        self._unsub_started = None  # a fired listen_once is gone already
        await self._async_ready()

    async def _async_remove_leftover_phones(self, _now: Any = None) -> None:
        """Takes away the Church Drive app's old registrations of a phone (the app only uses its newest)."""
        entries = self.hass.config_entries.async_entries("mobile_app")
        gone = leftover_entries(
            {"entry_id": c.entry_id, "app_id": c.data.get("app_id"), "user_id": c.data.get("user_id"), "device_name": c.data.get("device_name")}
            for c in entries
        )
        for entry_id in gone:
            _LOGGER.info("Removing an old registration of the Church Drive app (%s): the phone has a newer one", entry_id)
            try:
                await self.hass.config_entries.async_remove(entry_id)
            except Exception as err:  # noqa: BLE001 - one failing mustn't stop the rest
                _LOGGER.warning("Couldn't remove old phone registration %s: %s", entry_id, err)

    async def _async_own_app_locates(self, _now: Any = None) -> None:
        """Who's home or away comes from the Church Drive app on a phone, never from the Home Assistant app on it."""
        from homeassistant.components.person import DOMAIN as PERSON

        coll = _person_collection(self.hass, PERSON)
        if coll is None:
            return
        ent_reg = er.async_get(self.hass)
        own: dict[str, list[str]] = {}
        other: list[str] = []
        for entry in self.hass.config_entries.async_entries("mobile_app"):
            trackers = [e.entity_id for e in er.async_entries_for_config_entry(ent_reg, entry.entry_id) if e.domain == "device_tracker"]
            if entry.data.get("app_id") in OWN_APP_IDS:
                own.setdefault(entry.data.get("user_id") or "", []).extend(trackers)
            else:
                other.extend(trackers)
        for item in list(coll.async_items()):
            current = item.get("device_trackers") or []
            wanted = location_trackers(current, own.get(item.get("user_id") or "", []), other)
            if wanted != current:
                _LOGGER.info("%s: now located by the Church Drive app only (%s)", item.get("name"), wanted)
                try:
                    await coll.async_update_item(item["id"], {"device_trackers": wanted})
                except Exception as err:  # noqa: BLE001
                    _LOGGER.warning("Couldn't update the location phones of %s: %s", item.get("name"), err)
        self._changed()

    async def _async_nudge_app_updates(self, _now: Any = None) -> None:
        """Hourly: tell anyone whose Church Drive app is older than the house's version to update it (once per version,
        again after a few days if they haven't, and only in the day). The apps have their own version track: the newest
        is the one in the update list (tracks.py: the newest `apps-v` release, with tracks.json shipped with the integration as the floor)."""
        newest = ((await async_tracks(self.hass)).get("tracks") or {}).get("apps", {}).get("latest")
        if newest is None:
            return
        now = dt_util.now()
        sent = self._data.setdefault("nudged", {})
        for p in self.people():
            running = oldest_running(p["phones"], newest)  # the phone's app version as the house last heard it
            if running is None or not should_nudge(running, newest, sent.get(p["entity_id"]), now, now.hour):
                continue
            # Recorded before sending: a failure then means one missed nudge, never a notice every hour.
            sent[p["entity_id"]] = {"target": newest, "at": now.isoformat()}
            await self._async_save()
            try:
                await self.async_notify(
                    "app_update", [p["entity_id"]],
                    "Update the Church Drive app",
                    f"Version {newest} is ready.",
                    tag="church-drive-app-update",
                )
            except Exception as err:  # noqa: BLE001
                _LOGGER.warning("Couldn't tell %s to update the app: %s", p["first"], err)

    async def _async_ready(self) -> None:
        await self._async_remove_leftover_phones()
        await self._async_own_app_locates()
        self._unsubs.append(async_track_time_interval(self.hass, self._async_own_app_locates, timedelta(hours=1)))
        self._unsubs.append(async_track_time_interval(self.hass, self._async_remove_leftover_phones, timedelta(hours=1)))
        self._unsubs.append(async_track_time_interval(self.hass, self._async_nudge_app_updates, timedelta(hours=1)))
        if not self._data.get("seeded"):
            self._seed()
        self._fill_defaults()
        self._energy_off_by_default()
        await self._async_save()
        await self._async_make_lists()
        self._seed_seen()
        self._changed()

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsubs:
            unsub()
        self._unsubs.clear()
        if self._unsub_started is not None:
            self._unsub_started()
            self._unsub_started = None
        if self._asking is not None:
            self._asking()
            self._asking = None

    async def _async_save(self) -> None:
        await self._store.async_save(self._data)

    async def _async_users(self) -> None:
        users = await self.hass.auth.async_get_users()
        self._admins = {u.id: bool(u.is_admin) for u in users if not u.system_generated}
        self._owner = next((u.id for u in users if u.is_owner), None)

    @callback
    def _changed(self) -> None:
        self.rev += 1
        async_dispatcher_send(self.hass, SIGNAL_PEOPLE)

    # ---- state changes: people and to-do lists -----------------------

    @callback
    def _wanted(self, event_data: Any) -> bool:
        eid = event_data.get("entity_id", "") if hasattr(event_data, "get") else ""
        return eid.startswith(("person.", "todo.", "zone.", "device_tracker.")) or (eid.startswith("binary_sensor.") and eid.endswith("_home_wifi"))

    @callback
    def _on_state(self, event: Event) -> None:
        eid = event.data.get("entity_id", "")
        old, new = event.data.get("old_state"), event.data.get("new_state")
        if eid.startswith("device_tracker."):
            # A phone sent a location (not one restored at start-up: no old state).
            if old is not None and new is not None and new.state not in ("unknown", "unavailable"):
                self._saw(eid)
            return
        if eid.startswith("binary_sensor."):
            # A phone joined or left the home Wi-Fi: the person's Home / Unknown may change.
            if old is None or new is None or old.state != new.state:
                self._changed()
            return
        if eid.startswith("zone."):
            # A zone added or moved: phones only check zones when they send a
            # new location, so ask them for one (a still phone might not for
            # a long time).
            moved = new is not None and (
                old is None or any(old.attributes.get(k) != new.attributes.get(k) for k in ("latitude", "longitude", "radius"))
            )
            if moved and self.hass.state is CoreState.running:
                self._ask_locations()
            return
        if eid.startswith("todo."):
            o, n = _count(old), _count(new)
            if o is not None and n is not None and o != n:
                self.hass.bus.async_fire(
                    EVENT_TODO_CHANGED,
                    {"entity_id": eid, "old": o, "new": n},
                    context=new.context if new is not None else None,
                )
            return
        # A person added, removed, renamed, given a login or a phone (not
        # every location update).
        if old is None or new is None or any(old.attributes.get(k) != new.attributes.get(k) for k in PERSON_KEYS):
            self.hass.async_create_task(self._async_person_changed())
        elif old.state != new.state:
            self._changed()  # home / away, for the cards

    async def _async_ask_phone(self, phone: dict) -> None:
        """Ask one phone where it is now. A Church Drive phone is asked over Google push first (it reaches the phone even when the app's own
        connection to the house has dropped, which is when Home Assistant refuses the plain notice: "not connected to local push"), and over the
        usual notice when Google push is not set up for it."""
        event = {"message": "request_location_update", "data": {"ttl": 0, "priority": "high"}}
        if phone.get("own_app") and self.fcm is not None:
            try:
                if await self.fcm.async_send(phone["service"], event):
                    return
            except Exception as err:  # noqa: BLE001 - fall back to the usual notice
                _LOGGER.debug("Google push to %s failed: %s", phone["name"], err)
        await self.hass.services.async_call("notify", phone["service"], event, blocking=False)

    @callback
    def _ask_locations(self) -> None:
        """Ask every phone for its location now (at most once a minute)."""
        if self._asking is not None:
            return

        async def ask(_now: Any = None) -> None:
            self._asking = None
            for p in self.people():
                for phone in p["phones"]:
                    try:
                        await self._async_ask_phone(phone)
                    except Exception as err:  # noqa: BLE001
                        _LOGGER.debug("Couldn't ask %s for a location: %s", phone["name"], err)

        # A short wait, so several zone edits in a row ask once.
        self._asking = async_call_later(self.hass, 10, ask)

    async def _async_person_changed(self) -> None:
        await self._async_users()
        self._fill_defaults()
        self._energy_off_by_default()
        await self._async_save()
        await self._async_make_lists()
        self._changed()

    # ---- people and phones -------------------------------------------

    def people(self) -> list[dict[str, Any]]:
        """Everyone with a person entity, with their phones."""
        ent_reg = er.async_get(self.hass)
        dev_reg = dr.async_get(self.hass)
        notify = self.hass.services.async_services().get("notify", {})
        out = []
        for st in sorted(self.hass.states.async_all("person"), key=lambda s: s.name.lower()):
            user = st.attributes.get("user_id")
            first = first_name(st.name)
            phones = []
            wifi_devices: list[str] = []
            tracking = st.attributes.get("device_trackers") or []
            for tracker in self._phone_trackers(st):
                entry = ent_reg.async_get(tracker)
                if entry is None or entry.platform != "mobile_app" or not entry.device_id:
                    continue
                device = dev_reg.async_get(entry.device_id)
                if tracker in tracking:
                    wifi_devices.append(entry.device_id)
                service = f"mobile_app_{tracker.split('.', 1)[1]}"
                if service not in notify and device is not None:
                    service = f"mobile_app_{slugify(device.name or '')}"
                if service not in notify:
                    continue
                if any(p["service"] == service for p in phones):
                    continue  # leftover registrations share one notify name: list (and send to) the phone once
                seen = self._seen(tracker)
                config = self.hass.config_entries.async_get_entry(entry.config_entry_id) if entry.config_entry_id else None
                phones.append(
                    {
                        "own_app": bool(config and config.data.get("app_id") in ("com.churchdrive.manager", "com.churchdrive.app")),
                        "service": service,
                        "name": ((device.name_by_user or device.name) if device else tracker).strip(),
                        "model": (device.model or "") if device else "",
                        "apple": bool(device and (device.manufacturer or "").lower().startswith("apple")),
                        "version": str(config.data.get("app_version") or "") if config else "",
                        "on": service not in self._data["phones_off"].get(st.entity_id, []),
                        "tracker": tracker,
                        "tracks": tracker in tracking,
                        "seen": seen.isoformat() if seen else None,
                    }
                )
            located = self._located(st)
            wifi, wifi_at = self._wifi(wifi_devices)
            status, why = presence_logic.decide(st.state, wifi, wifi_at, dt_util.utcnow(), st.entity_id in self._stale)
            record = self._data.setdefault("presence", {})
            kept = presence_logic.since(record.get(st.entity_id), status, st.last_changed, dt_util.utcnow(), presence_logic.is_transient(status, why))
            if kept != record.get(st.entity_id):
                record[st.entity_id] = kept
                self._store.async_delay_save(lambda: self._data, 60)
            # The one Church Drive phone that says where they are (none, or more than one: no single main device yet).
            tracking_own = [ph["service"] for ph in phones if ph["own_app"] and ph["tracks"]]
            places = list(self._data.get("places", {}).get(st.entity_id, []))
            place, zone = self._place(self._nearest_zone(st), places)
            out.append(
                {
                    "entity_id": st.entity_id,
                    "name": st.name,
                    "first": first,
                    "user_id": user,
                    "admin": bool(user and self._admins.get(user)),
                    "home": status,  # Church Drive's word: location AND home Wi-Fi (presence_logic.py)
                    "raw": st.state,  # what the phone's location says, as Home Assistant has it
                    "why": why,
                    "since": kept["since"],
                    "place": place,
                    "zone": zone,
                    "places": places,
                    "cars": list(self._data.get("cars", {}).get(st.entity_id, [])),
                    "picture": st.attributes.get("entity_picture"),
                    "list": f"todo.priorities_{slugify(first)}",
                    "phones": phones,
                    "main": tracking_own[0] if len(tracking_own) == 1 else "",
                    "located": located.isoformat() if located else None,
                    "stale": st.entity_id in self._stale,
                }
            )
        return out

    # ---- locations: which phones show where someone is, and how old it is

    def _wifi(self, device_ids: list[str]) -> tuple[bool | None, Any]:
        """Whether the person's phone is on the home Wi-Fi, from the Church Drive app's `home_wifi` sensor (the most recently reported of their
        phones), and when it said so; (None, None) when no phone reports it."""
        ent_reg = er.async_get(self.hass)
        best: Any = None
        for device_id in device_ids:
            for e in er.async_entries_for_device(ent_reg, device_id):
                if e.domain != "binary_sensor" or not (e.unique_id or "").endswith("_home_wifi"):
                    continue
                st = self.hass.states.get(e.entity_id)
                if st is None or st.state not in ("on", "off"):
                    continue
                if best is None or st.last_updated > best.last_updated:
                    best = st
        return (best.state == "on", best.last_updated) if best is not None else (None, None)

    def _phone_trackers(self, st: Any) -> list[str]:
        """The person's device trackers plus every companion-app tracker
        signed in as them (one taken off the person still gets alerts)."""
        out = list(st.attributes.get("device_trackers") or [])
        user = st.attributes.get("user_id")
        if user:
            ent_reg = er.async_get(self.hass)
            for entry in self.hass.config_entries.async_entries("mobile_app"):
                if entry.data.get("user_id") != user:
                    continue
                for e in er.async_entries_for_config_entry(ent_reg, entry.entry_id):
                    if e.domain == "device_tracker" and e.entity_id not in out:
                        out.append(e.entity_id)
        return out

    @callback
    def _tracker_event(self, event_data: Any) -> bool:
        eid = event_data.get("entity_id", "") if hasattr(event_data, "get") else ""
        return eid.startswith("device_tracker.")

    @callback
    def _on_report(self, event: Event) -> None:
        """The same location sent again: still a sign the phone's sending."""
        new = event.data.get("new_state")
        if new is not None and new.state not in ("unknown", "unavailable"):
            self._saw(event.data.get("entity_id", ""))

    @callback
    def _saw(self, tracker: str) -> None:
        if not any(tracker in (st.attributes.get("device_trackers") or []) or tracker in self._phone_trackers(st)
                   for st in self.hass.states.async_all("person")):
            return
        self._data.setdefault("seen", {})[tracker] = dt_util.utcnow().isoformat()
        self._asked.pop(tracker, None)
        self._asked_last.pop(tracker, None)
        self._store.async_delay_save(lambda: self._data, 60)
        self._update_stale()

    @callback
    def _seed_seen(self) -> None:
        """First time a phone's seen: count from its state's last update."""
        seen = self._data.setdefault("seen", {})
        for st in self.hass.states.async_all("person"):
            for tracker in self._phone_trackers(st):
                t = self.hass.states.get(tracker)
                if tracker not in seen and t is not None and t.state not in ("unknown", "unavailable"):
                    seen[tracker] = t.last_updated.isoformat()

    def _seen(self, tracker: str) -> Any:
        when = self._data.get("seen", {}).get(tracker)
        return dt_util.parse_datetime(when) if when else None

    def _located(self, st: Any) -> Any:
        """When the person's location was last sent, by any phone showing it."""
        times = [self._seen(t) for t in st.attributes.get("device_trackers") or []]
        times = [t for t in times if t is not None]
        return max(times) if times else None

    def _is_stale(self, st: Any) -> bool:
        """Old, and asked for a new one at least 15 minutes ago with no answer."""
        located = self._located(st)
        trackers = st.attributes.get("device_trackers") or []
        if not trackers or located is None:
            return False
        now = dt_util.utcnow()
        if now - located < timedelta(hours=float(self._data.get("stale_hours") or STALE_HOURS)):
            return False
        # Silent for longer than the wait before asking plus the time it is given to answer: it has had its chance, whether or not this run of Home
        # Assistant has asked yet (it forgets who it asked at a restart, and a phone silent since the 17th stayed "home" for the first 15 minutes).
        if now - located >= timedelta(hours=float(self._data.get("stale_hours") or STALE_HOURS)) + ASK_WAIT:
            return True
        asked = [self._asked.get(t) for t in trackers]
        return any(a is not None and now - a >= ASK_WAIT for a in asked)

    @callback
    def _update_stale(self) -> None:
        stale = {st.entity_id for st in self.hass.states.async_all("person") if self._is_stale(st)}
        if stale != self._stale:
            self._stale = stale
            self._changed()

    async def _check_locations(self, _now: Any = None) -> None:
        """Every 10 minutes: ask phones with an old location to send one."""
        now = dt_util.utcnow()
        limit = timedelta(hours=float(self._data.get("stale_hours") or STALE_HOURS))
        for p in self.people():
            st = self.hass.states.get(p["entity_id"])
            located = self._located(st) if st is not None else None
            if located is None or now - located < limit:
                continue
            for phone in p["phones"]:
                tracker = phone.get("tracker")
                if not phone["tracks"] or not phone["service"]:
                    continue
                last = self._asked_last.get(tracker)
                if last is not None and now - last < REASK_EVERY:
                    continue  # asked already; ask again after a while
                self._asked_last[tracker] = now
                # The time a phone was first asked since it last answered is what decides "silent": asking again must not restart that wait
                # (it did, so the person flickered between Unknown and Home every half hour).
                self._asked.setdefault(tracker, now)
                try:
                    await self._async_ask_phone(phone)
                except Exception as err:  # noqa: BLE001
                    _LOGGER.debug("Couldn't ask %s for a location: %s", phone["name"], err)
        self._update_stale()

    async def async_set_tracking(self, person: str, tracker: str, on: bool) -> None:
        """Make a phone show where someone is, or not (the person's own device
        trackers, as in Settings > People)."""
        from homeassistant.components.person import DOMAIN as PERSON

        coll = _person_collection(self.hass, PERSON)
        if coll is None:
            raise ValueError("The Person integration isn't ready yet")
        entry = er.async_get(self.hass).async_get(person)
        item = next((i for i in coll.async_items() if entry is not None and i.get("id") == entry.unique_id), None)
        if item is None:
            raise ValueError(f"{person} isn't a person made in the app")
        trackers = [t for t in item.get("device_trackers") or [] if t != tracker]
        if on and any(p["tracker"] == tracker and not p["own_app"] for p in next((x["phones"] for x in self.people() if x["entity_id"] == person), [])) \
                and any(p["own_app"] for x in self.people() if x["entity_id"] == person for p in x["phones"]):
            raise ValueError("Where someone is comes from the Church Drive app, not the Home Assistant app")
        if on:
            trackers.append(tracker)
        await coll.async_update_item(item["id"], {"device_trackers": trackers})
        self._changed()

    async def async_set_main_phone(self, person: str, service: str, on: bool) -> None:
        """Make one of a person's Church Drive phones the only one that says where they are (on), or let all of their Church Drive phones say it again (off).
        Phones with the Home Assistant app are left as they are: where someone is already comes only from the Church Drive app."""
        from homeassistant.components.person import DOMAIN as PERSON

        phones = next((x["phones"] for x in self.people() if x["entity_id"] == person), [])
        own = [p for p in phones if p["own_app"]]
        phone = next((p for p in own if p["service"] == service), None)
        if phone is None:
            raise ValueError("That isn't one of this person's Church Drive phones")
        coll = _person_collection(self.hass, PERSON)
        if coll is None:
            raise ValueError("The Person integration isn't ready yet")
        entry = er.async_get(self.hass).async_get(person)
        item = next((i for i in coll.async_items() if entry is not None and i.get("id") == entry.unique_id), None)
        if item is None:
            raise ValueError(f"{person} isn't a person made in the app")
        ours = {p["tracker"] for p in own}
        trackers = [t for t in item.get("device_trackers") or [] if t not in ours]
        trackers += [phone["tracker"]] if on else [p["tracker"] for p in own]
        await coll.async_update_item(item["id"], {"device_trackers": trackers})
        self._changed()

    async def async_set_stale_hours(self, hours: float) -> None:
        self._data["stale_hours"] = max(5 / 60, min(72.0, float(hours)))
        await self._async_save()
        self._update_stale()
        self._changed()

    def stale_hours(self) -> float:
        return float(self._data.get("stale_hours") or STALE_HOURS)

    # ---- places: what each person calls the zones they go to -----------

    def _nearest_zone(self, st: Any) -> str:
        """The person's state, but where they're inside more than one zone (GPS
        accuracy wider than the zones), the zone whose centre is nearest: Home
        Assistant picks the smallest of them instead."""
        a = st.attributes
        zones = [self.hass.states.get(z) for z in a.get("in_zones") or []]
        zones = [z for z in zones if z is not None and z.entity_id != "zone.home"]
        lat, lon = a.get("latitude"), a.get("longitude")
        if len(zones) < 2 or lat is None or lon is None or st.state == "home":
            return st.state
        nearest = min(
            zones,
            key=lambda z: location.distance(lat, lon, z.attributes.get("latitude"), z.attributes.get("longitude")) or 0,
        )
        return nearest.name

    def _place(self, state: str, places: list[dict[str, str]]) -> tuple[str, str]:
        """(label, zone name) for where someone is: "Home", their name for a
        zone ("Work"), the zone's own name, "Away" or "Unknown"."""
        if state == "home":
            return "Home", ""
        if state in ("not_home",):
            return "Away", ""
        if state in ("unknown", "unavailable", ""):
            return "Unknown", ""
        for p in places:
            z = self.hass.states.get(p.get("zone", ""))
            if z is not None and z.name == state:
                return (p.get("name") or state), state
        return state, state

    async def async_set_places(self, person: str, places: list[dict[str, str]]) -> None:
        clean = [
            {"zone": str(p.get("zone", "")), "name": str(p.get("name", "")).strip()[:40]}
            for p in places
            if str(p.get("zone", "")).startswith("zone.") and p.get("zone") != "zone.home"
        ]
        self._data.setdefault("places", {})[person] = clean
        await self._async_save()
        self._changed()

    # ---- cars: whose car is whose (a car nobody has is everyone's) ------

    async def async_set_cars(self, person: str, cars: list[str]) -> None:
        clean = list(dict.fromkeys(str(c) for c in cars if c))
        self._data.setdefault("cars", {})[person] = clean
        await self._async_save()
        self._changed()

    def car_views(self) -> dict[str, Any]:
        """{person: {car device: {collapsed, expanded}}}: what their car cards show."""
        return dict(self._data.get("car_views", {}))

    async def async_set_car_view(self, user_id: str | None, car: str, collapsed: list[str], expanded: list[str]) -> bool:
        """The signed-in user's choice for one car card. False when the user is nobody's."""
        person = person_for_user(self.people(), user_id)
        if person is None:
            return False
        self._data["car_views"] = set_view(self.car_views(), person, car, collapsed, expanded)
        await self._async_save()
        self._changed()
        return True

    # ---- device access: who can use a device (only the restricted ones) --

    def access(self) -> dict[str, list[str]]:
        """{device id or entity id: [person entity ids]}: the devices only some
        people use. Anything not listed is everyone's."""
        return {k: list(v) for k, v in self._data.get("access", {}).items() if v}

    def access_entities(self) -> dict[str, list[str]]:
        """Who can see each device that is not everyone's, per entity (rules in access_logic.py): a device's entities all take its people, administrators
        are in every list, and a TV or speaker nobody was given to is for administrators only."""
        ent_reg = er.async_get(self.hass)
        assigned: dict[str, list[str]] = {}
        for key, people in self.access().items():
            if "." in key:
                assigned[key] = sorted(set(assigned.get(key, [])) | set(people))
                continue
            for entry in er.async_entries_for_device(ent_reg, key):
                assigned[entry.entity_id] = sorted(set(assigned.get(entry.entity_id, [])) | set(people))
        admins = [p["entity_id"] for p in self.people() if p["admin"]]
        computers = set(self.computers())
        return visible_map(assigned, [s.entity_id for s in self.hass.states.async_all("media_player") if s.entity_id not in computers], admins)

    # ---- personal devices: laptops and PCs that show up as media players (Cast), kept out of Media (Jamie, 2026-12-20)

    def computers(self) -> list[str]:
        """The entities an administrator marked as a personal device / computer: not TVs or speakers, shown under Personal devices in Admin."""
        return [str(e) for e in self._data.get("computers", []) if isinstance(e, str)]

    async def async_set_computer(self, entity: str, computer: bool) -> None:
        keep = [e for e in self.computers() if e != entity]
        if computer:
            keep.append(entity)
        self._data["computers"] = sorted(keep)
        await self._async_save()
        self._changed()

    async def async_set_access(self, key: str, people: list[str]) -> None:
        clean = list(dict.fromkeys(str(p) for p in people if str(p).startswith("person.")))
        access = self._data.setdefault("access", {})
        if clean:
            access[key] = clean
        else:
            access.pop(key, None)
        await self._async_save()
        self._changed()

    async def _async_make_lists(self) -> None:
        """Give everyone a "Priorities <first name>" to-do list if they haven't one."""
        if not self.hass.config_entries.async_entries("local_todo"):
            return  # Local To-do isn't in use here
        titles = {e.title.lower() for e in self.hass.config_entries.async_entries("local_todo")}
        for p in self.people():
            title = f"Priorities {p['first']}"
            if self.hass.states.get(p["list"]) is not None or title.lower() in titles or title in self._asked_lists:
                continue
            self._asked_lists.add(title)
            try:
                await self.hass.config_entries.flow.async_init(
                    "local_todo", context={"source": "user"}, data={"todo_list_name": title}
                )
                _LOGGER.info("Made the to-do list %s for %s", title, p["name"])
            except Exception:  # noqa: BLE001
                _LOGGER.exception("Couldn't make the to-do list %s", title)

    # ---- kinds and assignments ---------------------------------------

    def _catalogue(self) -> list[dict[str, Any]]:
        kinds = list(KINDS)
        for st in sorted(self.hass.states.async_all("person"), key=lambda s: s.name.lower()):
            kinds.append(arrival_kind(st.entity_id, first_name(st.name)))
        return kinds

    def _available(self, needs: list) -> bool:
        if not needs:
            return True
        ent_reg = er.async_get(self.hass)
        for need in needs:
            if need[0] == "domain" and self.hass.states.async_entity_ids(need[1]):
                return True
            if need[0] == "class" and any(
                s.attributes.get("device_class") == need[2] for s in self.hass.states.async_all(need[1])
            ):
                return True
            if need[0] == "platform" and any(e.platform == need[1] for e in ent_reg.entities.values()):
                return True
        return False

    def _default(self, kind: dict[str, Any]) -> dict[str, Any]:
        default = kind.get("default", "none")
        if default == "all":
            return {"all": True, "people": []}
        people = self.people()
        if default == "admins":
            return {"all": False, "people": [p["entity_id"] for p in people if p["admin"]]}
        if default == "jame":
            return {"all": False, "people": [p["entity_id"] for p in people if p["first"].lower() == "jame"]}
        if default == "owner":
            return {"all": False, "people": [p["entity_id"] for p in people if p["user_id"] == self._owner]}
        return {"all": False, "people": []}

    @callback
    def _fill_defaults(self) -> None:
        assign = self._data["assign"]
        for kind in self._catalogue():
            if kind["key"] not in assign:
                assign[kind["key"]] = self._default(kind)

    @callback
    def _energy_off_by_default(self) -> None:
        """Once: yesterday's energy cost used to start on for administrators; now it starts on for Jame only.
        Existing houses are moved over once (anything ticked afterwards in Manager is left alone). Cheap rate and
        power-down sessions are left as they were."""
        if not self._data.get("energy_off_default"):
            for kind in self._catalogue():
                if kind["key"] == "energy_cost":
                    self._data["assign"][kind["key"]] = self._default(kind)
            self._data["energy_off_default"] = True
        # 0.141.0 and 0.142.0 also moved "Cheap rate started" to Jame only; put it back to everyone, once, unless
        # someone has chosen otherwise since (it is only changed while it is still exactly that default).
        if not self._data.get("cheap_rate_back_on"):
            jame = self._default({"default": "jame"})
            current = self._data["assign"].get("cheap_rate") or {}
            if not current.get("all") and sorted(current.get("people", [])) == sorted(jame["people"]):
                self._data["assign"]["cheap_rate"] = {"all": True, "people": []}
            self._data["cheap_rate_back_on"] = True

    @callback
    def _seed(self) -> None:
        """First run: carry over the old to-do switches and phone choices."""
        people = self.people()
        assign = self._data["assign"]
        for key, patterns in OLD_SWITCHES.items():
            found, on = False, []
            for p in people:
                for pattern in patterns:
                    st = self.hass.states.get(pattern.format(first=slugify(p["first"])))
                    if st is not None:
                        found = True
                        if st.state == "on":
                            on.append(p["entity_id"])
                        break
            if found:
                assign[key] = {"all": False, "people": on}
        for person, services in OLD_PHONES_OFF.items():
            if self.hass.states.get(person) is not None:
                self._data["phones_off"].setdefault(person, list(services))
        self._data["seeded"] = True

    def kinds(self) -> list[dict[str, Any]]:
        """Every kind for Manager: whether it's available yet, and who's assigned."""
        out = []
        for kind in self._catalogue():
            a = self._data["assign"].get(kind["key"]) or {"all": False, "people": []}
            available = self._available(kind.get("needs", []))
            out.append(
                {
                    "key": kind["key"],
                    "group": kind["group"],
                    "name": kind["name"],
                    "note": kind.get("note", ""),
                    "critical": bool(kind.get("critical")),
                    "admin_only": bool(kind.get("admin_only")),
                    "available": available,
                    "all": bool(a.get("all")),
                    "people": list(a.get("people", [])),
                    "sample": self._sample(kind),
                    # The icon the notice carries: Manager's choice, else the built-in one (which may follow the notice).
                    "icon": (self._data.get("icons") or {}).get(kind["key"]) or DEFAULT_ICONS.get(kind["key"], "") or default_icon(kind["key"], "", kind["name"], ""),
                    "icon_default": DEFAULT_ICONS.get(kind["key"], "") or default_icon(kind["key"], "", kind["name"], ""),
                    "icon_follows": kind["key"] in ("alarm_mode", "safety_alarms", "clive_actions", "vacuum", "vacuum_messages"),
                    "icon_chosen": bool((self._data.get("icons") or {}).get(kind["key"])),
                }
            )
        return out

    def _sample(self, kind: dict[str, Any]) -> dict[str, Any]:
        """What this kind looks like: its words, whether it has a camera picture, and the titles of its buttons."""
        s = sample_for(kind["key"], kind["name"], kind.get("note", ""))
        image = f"/api/camera_proxy/camera.{s['camera']}_snapshot" if s["camera"] else ""
        buttons = actions_for(
            kind["key"], "", image, s["title"], exists=lambda e: self.hass.states.get(e) is not None
        )
        return {"title": s["title"], "message": s["message"], "picture": bool(image), "buttons": [b["title"] for b in buttons]}

    def recipients(self, kind: str | None, only: list[str] | None = None) -> list[dict[str, Any]]:
        """The people a kind goes to (optionally only some of them)."""
        people = self.people()
        if kind:
            a = self._data["assign"].get(kind)
            if a is None:
                return []
            spec = next((k for k in self._catalogue() if k["key"] == kind), {})
            chosen = people if a.get("all") else [p for p in people if p["entity_id"] in a.get("people", [])]
            if spec.get("admin_only"):
                chosen = [p for p in chosen if p["admin"]]
        else:
            chosen = people
        if only is not None:
            wanted = {str(x).strip().lower() for x in only}
            chosen = [
                p for p in chosen
                if p["entity_id"].lower() in wanted or p["first"].lower() in wanted or p["name"].lower() in wanted
            ]
        return chosen

    def push_services(self) -> list[str]:
        """The phones Google push can reach (the app reads this to know whether it can stop its own connection)."""
        return self.fcm.services() if self.fcm is not None else []

    def person_for_user(self, user_id: str | None) -> str:
        """The person entity linked to a Home Assistant login, or "" when there is none."""
        if not user_id:
            return ""
        for p in self.people():
            if p.get("user_id") == user_id:
                return p["entity_id"]
        return ""

    def may_tick(self, kind: str, person: str) -> bool:
        """Whether a person may be ticked for a kind: administrator-only kinds are for administrators."""
        spec = next((k for k in self._catalogue() if k["key"] == kind), None)
        if spec is None:
            return False
        if not spec.get("admin_only"):
            return True
        return any(p["entity_id"] == person and p["admin"] for p in self.people())

    def assigned_names(self) -> dict[str, list[str]]:
        """{kind: [first names]} for templates (house jobs use "Everyone")."""
        return {k["key"]: [p["first"] for p in self.recipients(k["key"])] for k in self._catalogue()}

    def everyone(self) -> dict[str, bool]:
        return {k: bool(v.get("all")) for k, v in self._data["assign"].items()}

    async def async_set(self, kind: str, person: str | None, on: bool) -> None:
        a = self._data["assign"].setdefault(kind, {"all": False, "people": []})
        if person is None:  # the "Everyone" switch
            # Off keeps everyone who has it now ticked; only people added later miss out.
            if not on and a.get("all"):
                a["people"] = [p["entity_id"] for p in self.people()]
            a["all"] = bool(on)
            if on:
                a["people"] = []
        else:
            if a.get("all"):
                # Turning one person off "everyone": everyone else stays on.
                a["all"] = False
                a["people"] = [p["entity_id"] for p in self.people()]
            people = [x for x in a.get("people", []) if x != person]
            if on:
                people.append(person)
            a["people"] = people
        await self._async_save()
        self._changed()

    async def async_set_icon(self, kind: str, icon: Any) -> bool:
        """Choose (or, with nothing, clear) the icon of a kind. False when the kind or the spec isn't one."""
        if not any(k["key"] == kind for k in self._catalogue()):
            return False
        spec = clean_icon(icon)
        if icon and not spec:
            return False
        icons = self._data.setdefault("icons", {})
        if spec:
            icons[kind] = spec
        else:
            icons.pop(kind, None)
        await self._async_save()
        self._changed()
        return True

    async def async_set_phone(self, person: str, service: str, on: bool) -> None:
        off = [s for s in self._data["phones_off"].get(person, []) if s != service]
        if not on:
            off.append(service)
        self._data["phones_off"][person] = off
        await self._async_save()
        self._changed()

    # ---- sending -----------------------------------------------------

    async def async_locate(self, person_id: str) -> int:
        """Asks a person's Church Drive phones where they are now: the order Home Assistant uses (`request_location_update`), which the app obeys
        and does not show. Returns how many phones were asked."""
        asked = 0
        for p in self.people():
            if p["entity_id"] != person_id:
                continue
            for phone in p["phones"]:
                if not phone.get("own_app"):
                    continue
                event = {"message": "request_location_update", "data": {"ttl": 0, "priority": "high"}}
                try:
                    if self.fcm is not None and await self.fcm.async_send(phone["service"], event):
                        asked += 1
                        continue
                    await self.hass.services.async_call("notify", phone["service"], event, blocking=True)
                    asked += 1
                except Exception as err:  # noqa: BLE001 - one phone failing mustn't stop the rest
                    _LOGGER.warning("Couldn't ask %s for its position: %s", phone["name"], err)
        return asked

    async def async_notify(
        self,
        kind: str | None,
        only: list[str] | None,
        title: str,
        message: str,
        admin_message: str = "",
        tag: str = "",
        link: str = "",
        image: str = "",
        critical: bool | None = None,
        extra: dict[str, Any] | None = None,
        context: Context | None = None,
        test: bool = False,
    ) -> dict[str, Any]:
        """Send a notification. `test` sends it to the people named in `only` whether or not they're ticked for
        the kind (a pretend one, to see how it looks); everything else about it is as for a real one."""
        spec = next((k for k in self._catalogue() if k["key"] == kind), {}) if kind else {}
        loud = bool(spec.get("critical")) if critical is None else bool(critical)
        # The buttons this kind carries (a task reminder brings its own).
        buttons = [] if (extra or {}).get("actions") else actions_for(
            kind, tag, image, title, exists=lambda e: self.hass.states.get(e) is not None
        )
        # Where a tap on the notification goes (the right page or device for its kind).
        link = tap_link_for(kind, tag, link, [s.entity_id for s in self.hass.states.async_all("binary_sensor")] if kind == "battery_report" else None)
        sent: list[str] = []
        phones = 0
        for p in self.recipients(None if test else kind, only):
            seq = self.notice_log.next_seq(int(dt_util.utcnow().timestamp() * 1000))
            text = message + (f"\n{admin_message}" if admin_message and p["admin"] else "")
            # The Church Drive app goes first. Once it has the notice, the person's Home Assistant app copies (on any of their
            # devices) are not sent; if the app can't be reached, they are sent as before.
            on = sorted((ph for ph in p["phones"] if ph["on"]), key=lambda ph: not ph.get("own_app"))
            # Everyone has the Church Drive app: it is the only place notices go. A person without it still gets the Home Assistant app's.
            on = [ph for ph in on if ph.get("own_app")] or on
            covered: set[str] = set()
            missed: dict[str, Any] | None = None
            elsewhere = False
            for phone in on:
                if not phone.get("own_app") and covered:
                    continue  # the Church Drive app has it: the Home Assistant app on any of their devices is only a fallback
                data: dict[str, Any] = {"group": kind or "church-drive"}
                if tag:
                    data["tag"] = tag
                # The Home Assistant app can't open the Church Drive app's own links; it just opens the app.
                if link and (phone.get("own_app") or not is_app_only_link(link)):
                    data["url"] = link
                    data["clickAction"] = link
                if image:
                    data["image"] = image
                if loud:
                    if phone["apple"]:
                        data["push"] = {"sound": {"name": "default", "critical": 1, "volume": 1.0},
                                        "interruption-level": "critical"}
                    else:
                        data.update({"ttl": 0, "priority": "high", "channel": "alarm_stream"})
                if extra:
                    data.update(extra)
                mine = [b for b in buttons if phone.get("own_app") or not is_phone_action(b["action"])]
                if mine:
                    data["actions"] = mine
                if phone.get("own_app"):
                    icon = icon_for(kind, self._data.get("icons"), tag, title, message)
                    if icon:
                        data["icon"] = icon
                    # The Church Drive app keeps the number of the last notice it saw, and asks for what it missed.
                    data["cd_seq"] = seq
                try:
                    # Through Google's push service when the app has registered for it; otherwise over the app's own connection.
                    if phone.get("own_app") and self.fcm is not None and await self.fcm.async_send(
                        phone["service"], {"title": title, "message": text, "data": data}
                    ):
                        phones += 1
                        covered.add(phone["service"])
                        continue
                    await self.hass.services.async_call(
                        "notify", phone["service"], {"title": title, "message": text, "data": data},
                        blocking=True, context=context,
                    )
                    phones += 1
                    if phone.get("own_app"):
                        covered.add(phone["service"])
                    else:
                        elsewhere = True
                except Exception as err:  # noqa: BLE001 - one phone failing mustn't stop the rest
                    _LOGGER.warning("Couldn't notify %s on %s: %s", p["name"], phone["name"], err)
                    if phone.get("own_app"):
                        missed = dict(data)
            # The app wasn't connected and nothing else carried it: keep it for when the app next connects.
            if missed is not None and not elsewhere:
                self.notice_log.record(p["entity_id"], seq, title, text, missed)
            sent.append(p["first"])
        return {"people": sent, "phones": phones}


def _count(state: Any) -> int | None:
    if state is None:
        return None
    try:
        return int(state.state)
    except (TypeError, ValueError):
        return None

