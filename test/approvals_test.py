"""Approval requests end to end, against a pretend Home Assistant (real asyncio, fake people, services and bus)."""
import asyncio
import importlib
import pathlib
import sys
import types
import unittest

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"


def _install_stubs():
    def mod(name, **attrs):
        m = types.ModuleType(name)
        m.__dict__.update(attrs)
        sys.modules[name] = m
        return m

    class Store:
        saved = None

        def __init__(self, *a, **k):
            pass

        async def async_load(self):
            return None

        async def async_save(self, data):
            Store.saved = data

    mod("homeassistant")
    mod("homeassistant.core", HomeAssistant=object, callback=lambda f: f, Event=object)
    helpers = mod("homeassistant.helpers")
    helpers.event = mod("homeassistant.helpers.event", async_track_state_change_event=lambda *a, **k: None,
                        async_track_time_interval=lambda *a, **k: (lambda: None))
    helpers.storage = mod("homeassistant.helpers.storage", Store=Store)
    pkg = types.ModuleType("church_drive")
    pkg.__path__ = [str(ROOT)]
    sys.modules["church_drive"] = pkg
    return importlib.import_module("church_drive.approvals")


ap = _install_stubs()

PEOPLE = [
    {"entity_id": "person.jamie", "first": "Jamie", "name": "Jamie", "user_id": "u-jamie", "admin": True, "home": "home"},
    {"entity_id": "person.ian", "first": "Ian", "name": "Ian", "user_id": "u-ian", "admin": False, "home": "not_home"},
]


class FakePeople:
    def __init__(self):
        self.sent = []
        self.list = [dict(p) for p in PEOPLE]

    def people(self):
        return self.list

    async def async_notify(self, kind, only, title, message, tag=""):
        self.sent.append((kind, only, title, message, tag))


class Hass:
    def __init__(self):
        self.calls = []
        self.fired = []
        self.states = types.SimpleNamespace(get=lambda e: types.SimpleNamespace(name="Upstairs heating"))
        self.services = types.SimpleNamespace(async_call=self._call)
        self.bus = types.SimpleNamespace(async_fire=lambda t, d=None: self.fired.append(t), async_listen=lambda *a, **k: (lambda: None))
        self.fail = False

    async def _call(self, domain, service, data, blocking=False):
        if self.fail:
            raise RuntimeError("no")
        self.calls.append((domain, service, data))


def make():
    hass, people = Hass(), FakePeople()
    a = ap.Approvals(hass, lambda: people)
    return a, hass, people


def run(c):
    return asyncio.run(c)


class Flow(unittest.TestCase):
    def test_gate_follows_who_is_home(self):
        a, _, people = make()
        self.assertTrue(a.gate("u-ian", ["climate.upstairs"]))
        self.assertFalse(a.gate("u-jamie", ["climate.upstairs"]))
        people.list[0]["home"] = "not_home"  # no admin home
        self.assertFalse(a.gate("u-ian", ["climate.upstairs"]))

    def test_request_tells_the_admins_and_approval_makes_the_change(self):
        async def go():
            a, hass, people = make()
            req = await a.async_request("u-ian", "climate", "set_temperature", {"entity_id": "climate.upstairs", "temperature": 23})
            self.assertEqual(req["text"], "Upstairs heating to 23°")
            self.assertEqual(people.sent[0][0], "approval_request")
            self.assertEqual(people.sent[0][4], f"church-drive-approval-{req['id']}")
            self.assertEqual(len(a.listing("u-jamie")["requests"]), 1)  # the admin sees it
            self.assertEqual(len(a.listing("u-ian")["requests"]), 1)  # so does the person
            out = await a.async_answer("u-jamie", req["id"], True)
            self.assertEqual(out["status"], "approved")
            self.assertEqual(hass.calls, [("climate", "set_temperature", {"entity_id": ["climate.upstairs"], "temperature": 23})])
            self.assertEqual(people.sent[-1][:3], ("approval_result", ["person.ian"], "Approved"))
            self.assertEqual(a.listing("u-jamie")["requests"], [])
        run(go())

    def test_denial_changes_nothing_and_tells_the_person(self):
        async def go():
            a, hass, people = make()
            req = await a.async_request("u-ian", "climate", "set_temperature", {"entity_id": "climate.upstairs", "temperature": 23})
            out = await a.async_answer("u-jamie", req["id"], False)
            self.assertEqual(out["status"], "denied")
            self.assertEqual(hass.calls, [])
            self.assertEqual(people.sent[-1][2], "Denied")
        run(go())

    def test_only_an_admin_can_answer_and_only_the_asker_can_cancel(self):
        async def go():
            a, _, _ = make()
            req = await a.async_request("u-ian", "climate", "set_temperature", {"entity_id": "climate.upstairs", "temperature": 23})
            with self.assertRaises(PermissionError):
                await a.async_answer("u-ian", req["id"], True)
            with self.assertRaises(ValueError):
                await a.async_cancel("u-jamie", req["id"])
            out = await a.async_cancel("u-ian", req["id"])
            self.assertEqual(out["status"], "cancelled")
            with self.assertRaises(ValueError):
                await a.async_answer("u-jamie", req["id"], True)  # no longer waiting
        run(go())

    def test_no_request_when_none_is_needed(self):
        async def go():
            a, _, _ = make()
            with self.assertRaises(ValueError):
                await a.async_request("u-jamie", "climate", "set_temperature", {"entity_id": "climate.upstairs", "temperature": 23})
            with self.assertRaises(ValueError):
                await a.async_request("u-ian", "light", "turn_on", {"entity_id": "light.garden"})
        run(go())

    def test_an_approved_change_that_fails_is_reported(self):
        async def go():
            a, hass, people = make()
            req = await a.async_request("u-ian", "climate", "set_temperature", {"entity_id": "climate.upstairs", "temperature": 23})
            hass.fail = True
            out = await a.async_answer("u-jamie", req["id"], True)
            self.assertEqual(out["status"], "failed")
            self.assertEqual(people.sent[-1][2], "Not done")
        run(go())

    def test_unanswered_requests_expire_and_the_person_is_told(self):
        async def go():
            a, _, people = make()
            req = await a.async_request("u-ian", "climate", "set_temperature", {"entity_id": "climate.upstairs", "temperature": 23})
            a._requests[0]["expires"] = 0  # the time has run out
            await a._async_expire()
            self.assertEqual(a.listing("u-jamie")["requests"], [])
            self.assertEqual(a.listing("u-ian")["requests"][0]["status"], "expired")
            self.assertEqual(people.sent[-1][2], "Request expired")
            with self.assertRaises(ValueError):
                await a.async_answer("u-jamie", req["id"], True)
        run(go())

    def test_settings_change_and_are_kept(self):
        async def go():
            a, _, _ = make()
            out = await a.async_set_settings({"kinds": {"lights": True}, "minutes": 15})
            self.assertTrue(out["kinds"]["lights"])
            self.assertEqual(out["minutes"], 15)
            self.assertTrue(a.gate("u-ian", ["light.garden"]))
            self.assertEqual(ap.Store.saved["settings"]["minutes"], 15)
        run(go())

    def test_a_change_is_described_for_putting_back(self):
        old = types.SimpleNamespace(state="heat", attributes={"temperature": 19.0, "preset_mode": "none"})
        new = types.SimpleNamespace(state="heat", attributes={"temperature": 23.0, "preset_mode": "none"})
        domain, service, data, back = ap._change("climate.upstairs", old, new)
        self.assertEqual((service, data, back), ("set_temperature", {"temperature": 23.0}, ("climate", "set_temperature", {"temperature": 19.0})))
        fan_old = types.SimpleNamespace(state="on", attributes={"preset_mode": "auto"})
        fan_new = types.SimpleNamespace(state="on", attributes={"preset_mode": "turbo"})
        _, service, data, back = ap._change("fan.purifier", fan_old, fan_new)
        self.assertEqual((service, back[1], back[2]), ("set_preset_mode", "set_preset_mode", {"preset_mode": "auto"}))
        self.assertIsNone(ap._change("light.garden", old, new))


if __name__ == "__main__":
    unittest.main()
