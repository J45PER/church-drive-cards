"""Setting up a satellite for anyone (custom_components/church_drive/satellite_setup_logic.py)."""

import asyncio
import importlib.util
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("satellite_setup_logic", base / "satellite_setup_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)

KEY = "A" * 43 + "="


class Rules(unittest.TestCase):
    def test_only_a_satellites_own_local_name_is_a_host(self):
        for ok in ("clive-round.local", "rnd1-000123-4.local", "a.local"):
            self.assertTrue(m.valid_host(ok), ok)
        for bad in ("", "clive-round", "clive-round.local:6053", "192.168.0.5", "evil.com", "a.b.local", "http://x.local", "-a.local", "A.local", "x.local/", None, 5, "a" * 50 + ".local"):
            self.assertFalse(m.valid_host(bad), bad)

    def test_a_key_is_32_bytes_of_base64(self):
        self.assertTrue(m.valid_key(KEY))
        for bad in ("", "short", "A" * 44, "A" * 43 + "x", "!" * 43 + "=", None):
            self.assertFalse(m.valid_key(bad), bad)

    def test_names_are_trimmed_and_limited(self):
        self.assertEqual(m.clean_name("  Hall  "), "Hall")
        for bad in ("", "   ", "x" * 61, "a\nb", None, 3):
            self.assertIsNone(m.clean_name(bad), bad)

    def test_only_an_esphome_design_select_can_be_placed(self):
        self.assertTrue(m.is_satellite_entity("select.clive_round_design", "esphome"))
        self.assertFalse(m.is_satellite_entity("select.clive_round_design", "hue"))
        self.assertFalse(m.is_satellite_entity("light.kitchen", "esphome"))
        self.assertFalse(m.is_satellite_entity("select.clive_round_volume", "esphome"))
        self.assertFalse(m.is_satellite_entity(None, "esphome"))


class Flow:
    """A fake ESPHome flow: answers from a script, and remembers what it was sent."""

    def __init__(self, steps):
        self.steps, self.sent = list(steps), []

    async def init(self):
        return self.steps.pop(0)

    async def configure(self, flow_id, data):
        self.sent.append((flow_id, data))
        return self.steps.pop(0)


def run(flow, key=KEY):
    return asyncio.run(m.add_to_house(flow.init, flow.configure, "clive-round.local", key))


FORM = {"type": "form", "flow_id": "f1", "step_id": "user"}
AUTH = {"type": "form", "flow_id": "f1", "step_id": "authenticate"}
DONE = {"type": "create_entry"}


class AddToHouse(unittest.TestCase):
    def test_host_then_key_then_done(self):
        flow = Flow([FORM, AUTH, DONE])
        self.assertEqual(run(flow), {"error": None, "already_there": False})
        self.assertEqual(flow.sent, [("f1", {"host": "clive-round.local", "port": 6053}), ("f1", {"noise_psk": KEY})])

    def test_no_key_needed(self):
        flow = Flow([FORM, DONE])
        self.assertIsNone(run(flow, None)["error"])
        self.assertEqual(len(flow.sent), 1)

    def test_already_added_is_fine(self):
        self.assertEqual(run(Flow([FORM, {"type": "abort", "reason": "already_configured"}])), {"error": None, "already_there": True})

    def test_other_aborts_are_said(self):
        self.assertIn("no devices found", run(Flow([FORM, {"type": "abort", "reason": "no_devices_found"}]))["error"])

    def test_a_wrong_key_is_said_once(self):
        wrong = {"type": "form", "flow_id": "f1", "step_id": "authenticate", "errors": {"base": "invalid_psk"}}
        self.assertIn("key is wrong", run(Flow([FORM, AUTH, wrong]))["error"])

    def test_a_key_is_asked_for_when_there_is_none(self):
        self.assertIn("encryption key", run(Flow([FORM, AUTH]), None)["error"])

    def test_not_yet_on_the_network_says_wait(self):
        again = {"type": "form", "flow_id": "f1", "step_id": "user", "errors": {"base": "resolve_error"}}
        self.assertIn("Wait a minute", run(Flow([FORM, again]))["error"])

    def test_a_flow_that_never_ends_stops(self):
        self.assertIn("didn't finish", run(Flow([FORM, AUTH, AUTH, AUTH, AUTH, AUTH, AUTH, AUTH]))["error"])

    def test_a_crash_is_a_sentence(self):
        class Boom(Flow):
            async def init(self):
                raise RuntimeError("secret detail")

        out = run(Boom([]))
        self.assertIn("RuntimeError", out["error"])
        self.assertNotIn("secret detail", out["error"])


if __name__ == "__main__":
    unittest.main()
