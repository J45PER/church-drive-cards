"""The calendar service run against stand-ins for Home Assistant and the providers (no network, no Home Assistant needed)."""

import asyncio
import importlib
import pathlib
import sys
import types
import unittest
from datetime import datetime, timedelta, timezone
from unittest.mock import MagicMock
from zoneinfo import ZoneInfo

_DIR = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"


def _ensure(name, **attrs):
    """Make sure a module is there and has these names, filling in only what is missing (another test may have put in its own stand-in)."""
    mod = sys.modules.get(name)
    if mod is None:
        try:
            mod = importlib.import_module(name)
        except ImportError:
            mod = types.ModuleType(name)
            sys.modules[name] = mod
    for key, value in attrs.items():
        if not hasattr(mod, key):
            setattr(mod, key, value)
    return mod


def _stub_home_assistant():
    """Just enough of Home Assistant (and aiohttp, voluptuous) for the module to import."""
    m = MagicMock
    _ensure("aiohttp", web=m())
    _ensure("voluptuous", Required=m(), Optional=m(), All=m(), Any=m(), Match=m(), Length=m(), Coerce=m(), Range=m())
    ha = _ensure("homeassistant")
    comps = _ensure("homeassistant.components")
    ws = _ensure("homeassistant.components.websocket_api", websocket_command=lambda schema: (lambda f: f), async_response=lambda f: f)
    comps.websocket_api = getattr(comps, "websocket_api", ws)
    _ensure("homeassistant.components.http", HomeAssistantView=type("HomeAssistantView", (), {}))
    _ensure("homeassistant.core", callback=lambda f: f, HomeAssistant=object)
    helpers = _ensure("homeassistant.helpers")
    _ensure("homeassistant.helpers.aiohttp_client", async_get_clientsession=m())
    _ensure("homeassistant.helpers.event", async_track_time_interval=m())
    _ensure("homeassistant.helpers.network", NoURLAvailableError=type("NoURLAvailableError", (Exception,), {}), get_url=m())
    _ensure("homeassistant.helpers.storage", Store=m())
    cv = _ensure("homeassistant.helpers.config_validation", string=m(), entity_id=m())
    helpers.config_validation = getattr(helpers, "config_validation", cv)
    util = _ensure("homeassistant.util", slugify=m())
    dt = _ensure("homeassistant.util.dt")
    util.dt = getattr(util, "dt", dt)


_stub_home_assistant()
LONDON = ZoneInfo("Europe/London")
_pkg = types.ModuleType("cd_service_pkg")
_pkg.__path__ = [str(_DIR)]
sys.modules["cd_service_pkg"] = _pkg
S = importlib.import_module("cd_service_pkg.calendar_service")
# What the service reads from Home Assistant, fixed here so the tests do not depend on a stand-in someone else made.
S.dt_util = types.SimpleNamespace(
    get_default_time_zone=lambda: LONDON, utcnow=lambda: datetime(2026, 12, 18, 9, 0, tzinfo=timezone.utc), as_local=lambda d: d
)
S.slugify = lambda text: "".join(c if c.isalnum() else "_" for c in str(text).lower())
S.get_url = lambda hass, **kw: "https://ha.example"
S.async_get_clientsession = lambda hass: hass.session


class FakeStore:
    def __init__(self, *a, **k):
        self.saved = None

    async def async_load(self):
        return self.saved

    async def async_save(self, data):
        self.saved = data


class Resp:
    def __init__(self, status, data):
        self.status, self._d = status, data

    async def json(self, content_type=None):
        return self._d

    async def __aenter__(self):
        return self

    async def __aexit__(self, *a):
        return False


class Web:
    """Answers by what is asked for (method, then a part of the address)."""

    def __init__(self):
        self.routes, self.calls = [], []

    def on(self, method, part, data, status=200):
        self.routes.append((method, part, status, data))

    def request(self, method, url, **kw):
        self.calls.append((method, url, kw))
        for m, part, status, data in self.routes:
            if m == method and part in url:
                return Resp(status, data)
        return Resp(404, {"error": {"message": f"no route {method} {url}"}})


def run(coro):
    loop = asyncio.new_event_loop()
    try:
        return loop.run_until_complete(coro)
    finally:
        loop.close()


def make(web):
    hass = MagicMock()
    hass.session = web
    hass.data = {}
    hass.config.path = lambda name: "/nonexistent/" + name
    hass.async_create_task = lambda coro: coro.close()
    svc = S.Calendars(hass)
    svc._store = FakeStore()
    svc._config = {"google": {"client_id": "cid", "client_secret": "sec"}, "microsoft": {"client_id": "mid"}}
    svc._accounts = {"person.jamie": [{"id": "a1", "provider": "google", "email": "j@x.com", "broken": False,
                                       "tokens": {"access": "tok", "refresh": "ref", "expires": 9e12}}]}
    return hass, svc


def google_web():
    web = Web()
    web.on("GET", "calendarList", {"items": [{"id": "primary", "summary": "Jamie", "accessRole": "owner"}, {"id": "hol", "summary": "Holidays", "accessRole": "reader"}]})
    web.on("GET", "calendars/primary/events", {"items": [
        {"id": "e1", "summary": "Pay school trip money", "start": {"dateTime": "2026-12-18T12:00:00Z"}, "end": {"dateTime": "2026-12-18T13:00:00Z"}, "reminders": {"useDefault": False, "overrides": [{"method": "popup", "minutes": 60}]}},
        {"id": "e2", "summary": "Dentist", "start": {"dateTime": "2026-12-19T15:30:00Z"}, "end": {"dateTime": "2026-12-19T16:00:00Z"}},
    ]})
    web.on("GET", "calendars/hol/events", {"items": []})
    return web


class Sync(unittest.TestCase):
    def test_sync_gives_calendars_events_and_states(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        cals = svc.calendars("person.jamie")["accounts"][0]["calendars"]
        self.assertEqual([c["id"] for c in cals], ["g:primary", "g:hol"])
        self.assertEqual(cals[0]["colour"], "#B5DB63")
        self.assertNotEqual(cals[1]["colour"], cals[0]["colour"])  # a second calendar gets its own colour
        evs = {e["id"]: e for e in svc.events("person.jamie")["events"]}
        self.assertEqual(evs["g:e1"]["state"], "task")  # "Pay ..." is a clear to-do
        self.assertEqual(evs["g:e1"]["due"], "2026-12-18 12:00")
        self.assertEqual(evs["g:e2"]["state"], "none")

    def test_hidden_calendar_hides_its_events(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        run(svc.async_set_pref("person.jamie", "g:primary", False, None))
        self.assertEqual(svc.events("person.jamie")["events"], [])

    def test_a_bad_colour_is_refused(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        with self.assertRaises(ValueError):
            run(svc.async_set_pref("person.jamie", "g:primary", None, "#123456"))
        run(svc.async_set_pref("person.jamie", "g:primary", None, "#8AB4F8"))
        self.assertEqual(svc.calendars("person.jamie")["accounts"][0]["calendars"][0]["colour"], "#8AB4F8")

    def test_a_no_tasks_calendar_never_offers_or_marks_tasks(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        self.assertTrue(svc.calendars("person.jamie")["accounts"][0]["calendars"][0]["tasks"])
        run(svc.async_set_pref("person.jamie", "g:primary", None, None, False))
        self.assertFalse(svc.calendars("person.jamie")["accounts"][0]["calendars"][0]["tasks"])
        evs = {e["id"]: e for e in svc.events("person.jamie")["events"]}
        self.assertEqual(evs["g:e1"]["state"], "none")  # "Pay ..." would be a task, but the calendar is set to no tasks
        self.assertFalse(evs["g:e1"]["tasks"])
        with self.assertRaises(ValueError):
            run(svc.async_set_mark("person.jamie", "g:e1", "task"))
        run(svc.async_set_pref("person.jamie", "g:primary", None, None, True))
        self.assertEqual({e["id"]: e for e in svc.events("person.jamie")["events"]}["g:e1"]["state"], "task")

    def test_there_are_thirty_calendar_colours(self):
        from_logic = S.SWATCHES
        self.assertEqual(len(set(from_logic)), 30)

    def test_events_are_not_shared_between_people(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        self.assertEqual(svc.events("person.someone_else")["events"], [])

    def test_window(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        got = svc.events("person.jamie", "2026-12-19", "2026-12-20")["events"]
        self.assertEqual([e["id"] for e in got], ["g:e2"])

    def test_signed_out_account_is_flagged_and_keeps_old_events(self):
        web = google_web()
        hass, svc = make(web)
        run(svc.async_sync("person.jamie"))
        web.routes.clear()
        web.on("GET", "calendarList", {"error": {"message": "Invalid Credentials"}}, status=401)
        run(svc.async_sync("person.jamie"))
        self.assertTrue(svc.calendars("person.jamie")["accounts"][0]["broken"])
        self.assertEqual(len(svc.events("person.jamie")["events"]), 2)


class Marks(unittest.TestCase):
    def synced(self):
        web = google_web()
        hass, svc = make(web)
        run(svc.async_sync("person.jamie"))
        return web, hass, svc

    def test_done_writes_the_tick_and_back(self):
        web, hass, svc = self.synced()
        web.on("PATCH", "events/e1", {})
        got = run(svc.async_set_mark("person.jamie", "g:e1", "done"))
        self.assertTrue(got["written"])
        patch = [c for c in web.calls if c[0] == "PATCH"][-1]
        self.assertEqual(patch[2]["json"], {"summary": "✓ Pay school trip money"})
        self.assertEqual(got["event"]["state"], "done")
        run(svc.async_set_mark("person.jamie", "g:e1", "task"))
        patch = [c for c in web.calls if c[0] == "PATCH"][-1]
        self.assertEqual(patch[2]["json"], {"summary": "Pay school trip money"})

    def test_read_only_calendar_keeps_the_tick_in_clive(self):
        web, hass, svc = self.synced()
        svc._events["person.jamie"][0]["cal"] = "g:hol"
        got = run(svc.async_set_mark("person.jamie", "g:e1", "done"))
        self.assertFalse(got["written"])
        self.assertEqual(got["event"]["state"], "done")
        self.assertFalse([c for c in web.calls if c[0] == "PATCH"])

    def test_not_a_task_is_learned(self):
        web, hass, svc = self.synced()
        run(svc.async_set_mark("person.jamie", "g:e1", "not"))
        run(svc.async_set_mark("person.jamie", "g:e1", None))
        self.assertGreaterEqual(svc._model["person.jamie"]["not"].get("pay", 0), 1)

    def test_unknown_event_and_state(self):
        web, hass, svc = self.synced()
        with self.assertRaises(ValueError):
            run(svc.async_set_mark("person.jamie", "g:nope", "task"))
        with self.assertRaises(ValueError):
            run(svc.async_set_mark("person.jamie", "g:e1", "weird"))


class Adding(unittest.TestCase):
    def test_add_event_as_task(self):
        web = google_web()
        hass, svc = make(web)
        run(svc.async_sync("person.jamie"))
        web.on("POST", "/events", {"id": "n1", "summary": "Book MOT", "start": {"dateTime": "2026-12-20T09:00:00Z"}, "end": {"dateTime": "2026-12-20T10:00:00Z"}})
        ev = run(svc.async_add("person.jamie", "g:primary", "Book MOT", "2026-12-20T09:00:00", "2026-12-20T10:00:00", False, 15, True))
        self.assertEqual((ev["id"], ev["state"]), ("g:n1", "task"))
        post = [c for c in web.calls if c[0] == "POST"][-1]
        self.assertEqual(post[2]["json"]["reminders"]["overrides"], [{"method": "popup", "minutes": 15}])
        self.assertEqual(post[2]["json"]["start"]["timeZone"], "Europe/London")

    def test_read_only_and_empty_title_are_refused(self):
        web = google_web()
        hass, svc = make(web)
        run(svc.async_sync("person.jamie"))
        with self.assertRaises(ValueError):
            run(svc.async_add("person.jamie", "g:hol", "x", "2026-12-20", "2026-12-21", True, None, False))
        with self.assertRaises(ValueError):
            run(svc.async_add("person.jamie", "g:primary", "  ", "2026-12-20", "2026-12-21", True, None, False))


class Reminders(unittest.TestCase):
    def test_each_event_is_notified_once_to_its_owner(self):
        web = google_web()
        hass, svc = make(web)
        run(svc.async_sync("person.jamie"))
        sent = []

        class People:
            async def async_notify(self, kind, only, title, message, **kw):
                sent.append((kind, only, title, message, kw))

        hass.data[S.DOMAIN] = {"people": People()}
        # e1 starts 12:00Z with a 60 minute reminder: due 11:00Z = 11:00 London (winter).
        import time

        at = datetime(2026, 12, 18, 11, 0, 30, tzinfo=timezone.utc).timestamp()
        real = S.time.time
        S.time.time = lambda: at
        try:
            svc._last_check = at - 60
            run(svc._on_minute())
            run(svc._on_minute())  # a second look finds nothing new
        finally:
            S.time.time = real
        self.assertEqual(len(sent), 1)
        kind, only, title, message, kw = sent[0]
        self.assertEqual((kind, only, title), ("calendar_event", ["person.jamie"], "Pay school trip money"))
        self.assertIn("12:00", message)

    def test_a_done_task_is_not_reminded(self):
        web = google_web()
        hass, svc = make(web)
        run(svc.async_sync("person.jamie"))
        web.on("PATCH", "events/e1", {})
        run(svc.async_set_mark("person.jamie", "g:e1", "done"))
        sent = []

        class People:
            async def async_notify(self, *a, **k):
                sent.append(a)

        hass.data[S.DOMAIN] = {"people": People()}
        at = datetime(2026, 12, 18, 11, 0, 30, tzinfo=timezone.utc).timestamp()
        real = S.time.time
        S.time.time = lambda: at
        try:
            svc._last_check = at - 60
            run(svc._on_minute())
        finally:
            S.time.time = real
        self.assertEqual(sent, [])


class SignIn(unittest.TestCase):
    def test_google_state_is_single_use(self):
        web = Web()
        hass, svc = make(web)
        url = svc.google_start("person.jamie")["url"]
        state = url.split("state=")[1].split("&")[0]
        web.on("POST", "oauth2.googleapis.com/token", {"access_token": "a", "refresh_token": "r", "expires_in": 3600})
        web.on("GET", "userinfo", {"email": "new@x.com"})
        ok, _ = run(svc.async_google_callback(state, "code"))
        self.assertTrue(ok)
        self.assertTrue(any(a["email"] == "new@x.com" for a in svc._accounts["person.jamie"]))
        ok2, _ = run(svc.async_google_callback(state, "code"))
        self.assertFalse(ok2)

    def test_unknown_state_is_refused(self):
        hass, svc = make(Web())
        ok, _ = run(svc.async_google_callback("forged", "code"))
        self.assertFalse(ok)

    def test_not_set_up_means_no_sign_in(self):
        hass, svc = make(Web())
        svc._config = {}
        self.assertEqual({k: v for k, v in svc.setup("p", False).items() if k in ("google", "microsoft")}, {"google": False, "microsoft": False})
        with self.assertRaises(ValueError):
            svc.google_start("p")

    def test_outlook_device_flow(self):
        web = Web()
        hass, svc = make(web)
        web.on("POST", "devicecode", {"device_code": "dc", "user_code": "ABCD1234", "verification_uri": "https://microsoft.com/devicelogin", "interval": 5, "expires_in": 900})
        got = run(svc.ms_start("person.jamie"))
        self.assertEqual(got["code"], "ABCD1234")
        web.routes.clear()
        web.on("POST", "/token", {"error": "authorization_pending"}, status=400)
        self.assertEqual(run(svc.ms_poll("person.jamie")), {"state": "wait"})
        web.routes.clear()
        web.on("POST", "/token", {"access_token": "a", "refresh_token": "r", "expires_in": 3600})
        web.on("GET", "/me", {"mail": "me@outlook.com"})
        self.assertEqual(run(svc.ms_poll("person.jamie")), {"state": "done", "email": "me@outlook.com"})
        self.assertEqual(run(svc.ms_poll("person.jamie")), {"state": "none"})

    def test_remove_account_drops_its_calendars_and_events(self):
        hass, svc = make(google_web())
        run(svc.async_sync("person.jamie"))
        run(svc.async_remove_account("person.jamie", "a1"))
        self.assertEqual(svc.calendars("person.jamie")["accounts"], [])
        self.assertEqual(svc.events("person.jamie")["events"], [])


class AppLink(unittest.TestCase):
    def test_google_page_returns_to_the_tasks_app_link_the_manifest_listens_for(self):
        manifest = (_DIR.parent.parent / "companion/android/todo/src/main/AndroidManifest.xml").read_text()
        scheme, host = S.APP_LINK.split("://")
        self.assertIn(f'android:scheme="{scheme}" android:host="{host}"', manifest)


if __name__ == "__main__":
    unittest.main()
