"""Tests for the Google / Outlook calendar clients, with a fake web session (nothing goes on the network)."""

import asyncio
import importlib
import pathlib
import sys
import types
import unittest
from urllib.parse import parse_qs, urlparse

_DIR = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
_pkg = types.ModuleType("cd_calendar_pkg")
_pkg.__path__ = [str(_DIR)]
sys.modules["cd_calendar_pkg"] = _pkg
P = importlib.import_module("cd_calendar_pkg.calendar_providers")


class FakeResponse:
    def __init__(self, status, data):
        self.status, self._data = status, data

    async def json(self, content_type=None):
        if self._data is None:
            raise ValueError("empty")
        return self._data

    async def __aenter__(self):
        return self

    async def __aexit__(self, *a):
        return False


class FakeSession:
    def __init__(self, *answers):
        self.answers, self.calls = list(answers), []

    def request(self, method, url, **kw):
        self.calls.append((method, url, kw))
        status, data = self.answers.pop(0)
        return FakeResponse(status, data)


def run(coro):
    return asyncio.new_event_loop().run_until_complete(coro)


class Tokens(unittest.TestCase):
    def test_keeps_old_refresh_when_not_repeated(self):
        t = P.tokens_from({"access_token": "a", "expires_in": 100}, now=1000, old_refresh="r0")
        self.assertEqual(t, {"access": "a", "refresh": "r0", "expires": 1100})

    def test_new_refresh_wins(self):
        self.assertEqual(P.tokens_from({"access_token": "a", "refresh_token": "r1"}, 0, "r0")["refresh"], "r1")

    def test_no_access_token_is_an_error(self):
        with self.assertRaises(P.ProviderError):
            P.tokens_from({"error": "bad"})

    def test_fresh(self):
        t = {"access": "a", "expires": 1000}
        self.assertTrue(P.token_fresh(t, 900))
        self.assertFalse(P.token_fresh(t, 960))  # inside the early margin
        self.assertFalse(P.token_fresh(None, 0))


class SignIn(unittest.TestCase):
    def test_google_url_asks_for_offline_calendar_access(self):
        q = parse_qs(urlparse(P.google_sign_in_url("cid", "https://ha/cb", "st")).query)
        self.assertEqual(q["access_type"], ["offline"])
        self.assertEqual(q["prompt"], ["consent"])
        self.assertEqual(q["state"], ["st"])
        self.assertIn("https://www.googleapis.com/auth/calendar", q["scope"][0])

    def test_device_code(self):
        d = P.device_sign_in({"device_code": "dc", "user_code": "ABCD", "verification_uri": "https://microsoft.com/devicelogin", "interval": 1})
        self.assertEqual((d["code"], d["device"], d["interval"]), ("ABCD", "dc", 2))
        with self.assertRaises(P.ProviderError):
            P.device_sign_in({})

    def test_poll_states(self):
        self.assertEqual(P.device_poll_state({"access_token": "x"}), "done")
        self.assertEqual(P.device_poll_state({"error": "authorization_pending"}), "wait")
        self.assertEqual(P.device_poll_state({"error": "expired_token"}), "failed")

    def test_poll_pending_is_a_wait_not_an_error(self):
        c = P.CalendarClient(FakeSession((400, {"error": "authorization_pending"})))
        self.assertEqual(run(c.ms_poll("cid", "dc")), ("wait", None))

    def test_poll_done_gives_tokens(self):
        c = P.CalendarClient(FakeSession((200, {"access_token": "a", "refresh_token": "r", "expires_in": 10})))
        state, tok = run(c.ms_poll("cid", "dc", now=0))
        self.assertEqual((state, tok["refresh"]), ("done", "r"))

    def test_google_renew_keeps_refresh(self):
        s = FakeSession((200, {"access_token": "new", "expires_in": 3600}))
        t = run(P.CalendarClient(s).google_renew("c", "s", {"refresh": "keep"}, now=0))
        self.assertEqual((t["access"], t["refresh"]), ("new", "keep"))
        self.assertEqual(s.calls[0][2]["data"]["grant_type"], "refresh_token")


class Reading(unittest.TestCase):
    def test_google_calendars_and_events_across_pages(self):
        s = FakeSession(
            (200, {"items": [{"id": "me@x.com", "summary": "Me", "accessRole": "owner", "backgroundColor": "#123456", "defaultReminders": [{"method": "popup", "minutes": 30}]},
                             {"id": "hol", "summary": "Holidays", "accessRole": "reader"}]}),
            (200, {"items": [{"id": "e1", "summary": "Pay school trip", "start": {"dateTime": "2026-12-18T12:00:00Z"}, "end": {"dateTime": "2026-12-18T13:00:00Z"}, "reminders": {"useDefault": True}}], "nextPageToken": "p2"}),
            (200, {"items": [{"id": "e2", "status": "cancelled"}]}),
        )
        c = P.CalendarClient(s)
        cals = run(c.google_calendars("tok"))
        self.assertEqual([x["id"] for x in cals], ["g:me@x.com", "g:hol"])
        self.assertEqual([x["writable"] for x in cals], [True, False])
        evs = run(c.google_events("tok", cals[0], "a", "b"))
        self.assertEqual(len(evs), 1)
        self.assertEqual((evs[0]["id"], evs[0]["remind"]), ("g:e1", 30))
        self.assertEqual(s.calls[1][2]["headers"]["Authorization"], "Bearer tok")
        self.assertIn("me%40x.com", s.calls[1][1])
        self.assertEqual(s.calls[2][2]["params"]["pageToken"], "p2")

    def test_microsoft_events_follow_next_link(self):
        item = {"id": "m1", "subject": "Dentist", "start": {"dateTime": "2026-12-18T09:00:00.0000000"}, "end": {"dateTime": "2026-12-18T10:00:00.0000000"}, "isReminderOn": True, "reminderMinutesBeforeStart": 15}
        s = FakeSession((200, {"value": [item], "@odata.nextLink": "https://graph.microsoft.com/next"}), (200, {"value": []}))
        evs = run(P.CalendarClient(s).ms_events("tok", {"id": "m:cal1"}, "a", "b"))
        self.assertEqual((evs[0]["id"], evs[0]["remind"]), ("m:m1", 15))
        self.assertEqual(s.calls[1][1], "https://graph.microsoft.com/next")
        self.assertEqual(s.calls[0][2]["headers"]["Prefer"], 'outlook.timezone="UTC"')

    def test_error_carries_status_and_message(self):
        c = P.CalendarClient(FakeSession((401, {"error": {"code": 401, "message": "Invalid Credentials"}})))
        with self.assertRaises(P.ProviderError) as cm:
            run(c.google_calendars("bad"))
        self.assertEqual((cm.exception.status, str(cm.exception)), (401, "Invalid Credentials"))

    def test_network_failure_is_a_provider_error(self):
        class Boom:
            def request(self, *a, **k):
                raise OSError("down")

        with self.assertRaises(P.ProviderError):
            run(P.CalendarClient(Boom()).google_account("t"))


class Writing(unittest.TestCase):
    def test_tick_patch(self):
        self.assertEqual(P.title_patch("google", "Pay", True), {"summary": "✅ Pay"})
        self.assertEqual(P.title_patch("microsoft", "✅ Pay", False), {"subject": "Pay"})
        self.assertEqual(P.title_patch("google", "✅ Pay", True), {"summary": "✅ Pay"})

    def test_set_title_sends_a_patch(self):
        s = FakeSession((200, {}), (204, None))
        c = P.CalendarClient(s)
        run(c.google_set_title("t", "g:cal", "g:ev", "Pay", True))
        run(c.ms_set_title("t", "m:ev", "Pay", True))
        self.assertEqual([x[0] for x in s.calls], ["PATCH", "PATCH"])
        self.assertEqual(s.calls[0][2]["json"], {"summary": "✅ Pay"})
        self.assertEqual(s.calls[1][2]["json"], {"subject": "✅ Pay"})

    def test_create_bodies(self):
        g = P.google_create_body("Tea", "2026-12-18T10:00:00", "2026-12-18T11:00:00", False, "Europe/London", 10)
        self.assertEqual(g["start"], {"dateTime": "2026-12-18T10:00:00", "timeZone": "Europe/London"})
        self.assertEqual(g["reminders"]["overrides"], [{"method": "popup", "minutes": 10}])
        g2 = P.google_create_body("Trip", "2026-12-18", "2026-12-19", True, "Europe/London")
        self.assertEqual(g2["start"], {"date": "2026-12-18"})
        self.assertNotIn("reminders", g2)
        gp = P.google_create_body("Tea", "2026-12-18T10:00:00", "2026-12-18T11:00:00", False, "Europe/London", None, ["sam@x.com"], True)
        self.assertEqual((gp["attendees"], gp["reminders"]), ([{"email": "sam@x.com"}], {"useDefault": False, "overrides": []}))
        mp = P.ms_create_body("Tea", "2026-12-18T10:00:00", "2026-12-18T11:00:00", False, "Europe/London", None, ["sam@x.com"], True)
        self.assertEqual((mp["attendees"], mp["isReminderOn"]), ([{"emailAddress": {"address": "sam@x.com"}, "type": "required"}], False))
        self.assertNotIn("attendees", P.ms_create_body("Tea", "2026-12-18T10:00:00", "2026-12-18T11:00:00", False, "UTC"))
        m = P.ms_create_body("Tea", "2026-12-18T10:00:00", "2026-12-18T11:00:00", False, "Europe/London", 5)
        self.assertEqual((m["isReminderOn"], m["reminderMinutesBeforeStart"], m["isAllDay"]), (True, 5, False))
        m2 = P.ms_create_body("Trip", "2026-12-18", "2026-12-19", True, "Europe/London")
        self.assertEqual(m2["start"]["dateTime"], "2026-12-18T00:00:00")

    def test_add_returns_our_event(self):
        s = FakeSession((200, {"id": "n1", "summary": "Tea", "start": {"dateTime": "2026-12-18T10:00:00Z"}, "end": {"dateTime": "2026-12-18T11:00:00Z"}}))
        ev = run(P.CalendarClient(s).google_add("t", "g:cal", {"summary": "Tea"}))
        self.assertEqual(ev["id"], "g:n1")


    def test_outlook_redirect_sign_in_uses_pkce_and_no_secret(self):
        # RFC 7636 appendix B example
        self.assertEqual(P.pkce_challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"), "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
        url = P.ms_sign_in_url("cid", "https://h.example/api/church_drive/calendar/microsoft/callback", "st", "verifier")
        q = parse_qs(urlparse(url).query)
        self.assertEqual((q["client_id"], q["state"], q["code_challenge_method"], q["response_type"]), (["cid"], ["st"], ["S256"], ["code"]))
        self.assertIn("Calendars.ReadWrite", q["scope"][0])
        form = P.ms_code_form("cid", "https://h.example/cb", "the-code", "verifier")
        self.assertEqual((form["grant_type"], form["code_verifier"], "client_secret" in form), ("authorization_code", "verifier", False))


if __name__ == "__main__":
    unittest.main()
