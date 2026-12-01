"""The heated airer end to end, against a pretend Home Assistant (real asyncio, a fake clock, fake plug and notifications)."""
import asyncio
import importlib
import pathlib
import sys
import types
import unittest
from datetime import datetime, timedelta, timezone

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
    helpers.event = mod("homeassistant.helpers.event", async_track_time_interval=lambda *a, **k: (lambda: None))
    helpers.storage = mod("homeassistant.helpers.storage", Store=Store)
    pkg = types.ModuleType("church_drive")
    pkg.__path__ = [str(ROOT)]
    sys.modules["church_drive"] = pkg
    return importlib.import_module("church_drive.heated_airer")


ha = _install_stubs()
UTC = timezone.utc
OFFPEAK = "binary_sensor.octopus_energy_electricity_24l_1160_off_peak"
RATE = "sensor.octopus_energy_electricity_24l_1160_current_rate"


class FakePeople:
    def __init__(self):
        self.sent = []

    async def async_notify(self, kind, only, title, message, tag=""):
        self.sent.append((kind, title, message, tag))


class Hass:
    def __init__(self):
        self.fired = []
        self.calls = []
        self.s = {}
        self.fail = False
        self.states = types.SimpleNamespace(get=lambda e: self.s.get(e), async_all=lambda d=None: [v for k, v in self.s.items() if d is None or k.startswith(d + ".")])
        self.services = types.SimpleNamespace(async_call=self._call)
        self.bus = types.SimpleNamespace(async_fire=lambda t, d=None: self.fired.append(t))

    def put(self, entity, state, **attrs):
        self.s[entity] = types.SimpleNamespace(entity_id=entity, state=state, attributes=attrs)

    async def _call(self, domain, service, data, blocking=False):
        if self.fail:
            raise RuntimeError("no")
        self.calls.append((domain, service, data["entity_id"]))
        if domain == "switch":
            self.put(data["entity_id"], "on" if service == "turn_on" else "off")


class Clock:
    def __init__(self, local):
        self.local = local  # a timezone-aware datetime

    def now(self):
        return self.local.timestamp()

    def at(self):
        return self.local

    def advance(self, **kw):
        self.local += timedelta(**kw)


def make(start=datetime(2026, 11, 30, 20, 0, tzinfo=UTC)):
    hass, people, clock = Hass(), FakePeople(), Clock(start)
    hass.put(ha.SWITCH, "off")
    hass.put(ha.POWER, "0")
    a = ha.HeatedAirer(hass, lambda: people, clock=clock.now, local_now=clock.at)
    return a, hass, people, clock


def run(c):
    return asyncio.run(c)


def cheap(hass, on, clock, end_h=5):
    """The cheap window 00:30 to 05:30 the next night."""
    d = clock.local.date()
    if on:
        end = datetime(d.year, d.month, d.day, end_h, 30, tzinfo=UTC)
        if end <= clock.local:
            end += timedelta(days=1)
        hass.put(OFFPEAK, "on", current_start=None, current_end=end.isoformat(), next_start=None, next_end=None)
    else:
        n = datetime(d.year, d.month, d.day, tzinfo=UTC) + timedelta(days=1)
        hass.put(OFFPEAK, "off", current_start=None, current_end=None, next_start=(n + timedelta(minutes=30)).isoformat(), next_end=(n + timedelta(hours=5, minutes=30)).isoformat())
    hass.put(RATE, "0.2657" if not on else "0.0499")


class Manual(unittest.TestCase):
    def test_start_runs_for_the_chosen_time_then_stops_and_cools_down(self):
        a, hass, people, clock = make()
        cheap(hass, True, clock)
        self.assertEqual(run(a.async_start_run(120))["ok"], True)
        self.assertEqual(hass.calls[-1], ("switch", "turn_on", ha.SWITCH))
        self.assertEqual(a.status()["state"], "on")
        clock.advance(minutes=119)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")
        clock.advance(minutes=2)
        run(a.async_tick())
        self.assertEqual(hass.calls[-1], ("switch", "turn_off", ha.SWITCH))
        self.assertEqual(a.status()["state"], "cooling")
        self.assertEqual(a.status()["cooldown"]["left"] // 60, 30)

    def test_a_short_run_does_not_need_to_cool_down(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        clock.advance(minutes=3)
        run(a.async_stop_run())
        self.assertEqual(a.status()["state"], "off")
        self.assertTrue(run(a.async_start_run(60))["ok"])

    def test_an_hour_does_not_need_to_cool_down_but_ninety_minutes_does(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        clock.advance(minutes=60)
        run(a.async_stop_run())
        self.assertEqual(a.status()["state"], "off")
        run(a.async_start_run(120))
        clock.advance(minutes=45)  # 60 + 45 in under two hours
        run(a.async_stop_run())
        self.assertEqual(a.status()["state"], "cooling")

    def test_an_administrator_can_clear_a_cooldown(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        clock.advance(minutes=100)
        run(a.async_stop_run())
        self.assertEqual(a.status()["state"], "cooling")
        run(a.async_reset_cooldown())
        self.assertEqual(a.status()["state"], "off")
        self.assertTrue(run(a.async_start_run(60))["ok"])

    def test_it_cannot_start_again_for_thirty_minutes_after_a_long_run(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        clock.advance(minutes=100)
        run(a.async_stop_run())
        r = run(a.async_start_run(60))
        self.assertEqual((r["ok"], r["reason"]), (False, "cooldown"))
        clock.advance(minutes=31)
        self.assertTrue(run(a.async_start_run(60))["ok"])

    def test_the_normal_rate_asks_first(self):
        a, hass, _, clock = make()
        cheap(hass, False, clock)
        r = run(a.async_start_run(120))
        self.assertEqual((r["ok"], r["reason"]), (False, "normal_rate"))
        self.assertEqual(r["rate_p"], 26.57)
        self.assertNotIn(("switch", "turn_on", ha.SWITCH), hass.calls)
        self.assertTrue(run(a.async_start_run(120, normal_ok=True))["ok"])
        # a normal-rate run is not cut by the cheap rate
        clock.advance(minutes=90)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")

    def test_wait_for_cheap_starts_when_the_cheap_rate_does(self):
        a, hass, _, clock = make()
        cheap(hass, False, clock)
        self.assertTrue(run(a.async_start_run(60, wait_cheap=True))["waiting"])
        run(a.async_tick())
        self.assertNotIn(("switch", "turn_on", ha.SWITCH), hass.calls)
        clock.local = datetime(2026, 12, 1, 0, 31, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")

    def test_the_cheap_rate_ending_stops_a_run_that_began_in_it(self):
        a, hass, _, clock = make(datetime(2026, 12, 1, 4, 0, tzinfo=UTC))
        cheap(hass, True, clock)
        run(a.async_start_run(180))
        r = a.status()["run"]
        self.assertEqual(r["why"], "cheap")
        self.assertEqual(r["remaining"], int(1.5 * 3600))
        clock.advance(minutes=91)
        cheap(hass, False, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "cooling")  # it ran 91 minutes

    def test_without_the_link_it_runs_its_time(self):
        a, hass, _, clock = make(datetime(2026, 12, 1, 4, 0, tzinfo=UTC))
        cheap(hass, True, clock)
        run(a.async_set_settings({"cheap": False}))
        run(a.async_start_run(180))
        clock.advance(minutes=100)
        cheap(hass, False, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")

    def test_switching_the_plug_off_by_hand_ends_the_run(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(60))
        hass.put(ha.SWITCH, "off")
        clock.advance(seconds=10)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "off")
        self.assertIsNone(a.status()["run"])


class Protection(unittest.TestCase):
    def test_overpower_switches_it_off_and_tells_admins(self):
        a, hass, people, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        hass.put(ha.POWER, "1700")
        run(a.async_tick())
        clock.advance(seconds=11)
        run(a.async_tick())
        self.assertEqual(hass.calls[-1], ("switch", "turn_off", ha.SWITCH))
        self.assertEqual(people.sent[-1][0], "airer_alert")
        self.assertIn("1700 W", people.sent[-1][2])
        self.assertEqual(a.status()["trip"]["kind"], "overpower")

    def test_a_short_spike_is_ignored(self):
        a, hass, people, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        hass.put(ha.POWER, "1700")
        run(a.async_tick())
        clock.advance(seconds=5)
        hass.put(ha.POWER, "900")
        run(a.async_tick())
        clock.advance(seconds=30)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")
        self.assertEqual(people.sent, [])

    def test_on_but_not_heating_is_told_once(self):
        a, hass, people, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(180))
        hass.put(ha.POWER, "3")
        for _ in range(30):
            clock.advance(seconds=20)
            run(a.async_tick())
        alerts = [p for p in people.sent if p[0] == "airer_alert"]
        self.assertEqual(len(alerts), 1)
        self.assertIn("isn't heating", alerts[0][1])
        self.assertEqual(a.status()["state"], "on")

    def test_a_plug_left_on_with_no_run_gets_the_longest_run(self):
        a, hass, _, clock = make()
        hass.put(ha.SWITCH, "on")
        run(a.async_tick())
        r = a.status()["run"]
        self.assertEqual((r["by"], r["minutes"]), ("outside", 180))
        clock.advance(hours=3, minutes=1)
        run(a.async_tick())
        self.assertEqual(hass.calls[-1], ("switch", "turn_off", ha.SWITCH))

    def test_a_run_survives_a_restart_and_still_ends(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(60))
        saved = dict(ha.Store.saved)

        async def restart():
            b = ha.HeatedAirer(hass, lambda: FakePeople(), clock=clock.now, local_now=clock.at)
            b._store.async_load = lambda: _val(saved)
            await b.async_load()
            return b

        async def _val(v):
            return v

        b = run(restart())
        clock.advance(minutes=61)
        run(b.async_tick())
        self.assertEqual(hass.calls[-1], ("switch", "turn_off", ha.SWITCH))

    def test_the_end_time_is_saved_before_the_plug_goes_on(self):
        """If Home Assistant dies the instant the plug is switched on, the run (and its end time) is already on disk."""
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        seen = []
        real = hass._call

        async def spy(domain, service, data, blocking=False):
            if service == "turn_on":
                seen.append((ha.Store.saved or {}).get("run"))
            return await real(domain, service, data, blocking)

        hass.services.async_call = spy
        run(a.async_start_run(60))
        self.assertEqual(len(seen), 1)
        self.assertIsNotNone(seen[0])
        self.assertAlmostEqual(seen[0]["end"] - seen[0]["start"], 3600, delta=1)

    def test_a_failed_switch_on_leaves_no_run_behind(self):
        a, hass, _, clock = make()
        cheap(hass, True, clock)
        hass.fail = True
        with self.assertRaises(RuntimeError):
            run(a.async_start_run(60))
        self.assertIsNone(ha.Store.saved.get("run"))
        self.assertEqual(a.status()["state"], "off")

    def test_losing_the_plug_while_on_tells_you_and_it_is_off_on_return(self):
        a, hass, people, clock = make()
        cheap(hass, True, clock)
        run(a.async_start_run(120))
        hass.put(ha.SWITCH, "unavailable")
        run(a.async_tick())
        self.assertIn("lost contact", people.sent[-1][1])
        hass.put(ha.SWITCH, "on")
        clock.advance(seconds=30)
        run(a.async_tick())
        self.assertEqual(hass.calls[-1], ("switch", "turn_off", ha.SWITCH))
        self.assertEqual(a.status()["state"], "off")  # it had run for under a minute and a half


class Daily(unittest.TestCase):
    def setup(self):
        a, hass, people, clock = make(datetime(2026, 11, 30, 20, 59, tzinfo=UTC))
        cheap(hass, False, clock)
        run(a.async_set_settings({"daily": True, "time": "00:30", "ask": "21:00", "minutes": 120}))
        return a, hass, people, clock

    def test_the_question_is_sent_at_the_ask_time_and_once(self):
        a, hass, people, clock = self.setup()
        run(a.async_tick())
        self.assertEqual(people.sent, [])
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_tick())
        asks = [p for p in people.sent if p[0] == "airer_confirm"]
        self.assertEqual(len(asks), 1)
        self.assertEqual(a.status()["ask"]["minutes"], [60, 120, 180])

    def test_answering_says_when_it_will_start_and_how_long(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(120))
        sent = [p for p in people.sent if p[0] == "airer_scheduled"]
        self.assertEqual(len(sent), 1)
        self.assertIn("start at 00:30", sent[0][2])
        self.assertIn("run for 2 h", sent[0][2])
        self.assertIn("until 02:30", sent[0][2])

    def test_a_run_that_would_pass_the_cheap_end_says_so(self):
        a, hass, people, clock = self.setup()
        run(a.async_set_settings({"time": "05:00"}))
        clock.local = datetime(2026, 11, 30, 21, 1, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        run(a.async_answer(180))
        text = [p for p in people.sent if p[0] == "airer_scheduled"][-1][2]
        self.assertIn("stopping at 05:30 when the cheap rate ends", text)

    def test_an_answer_can_be_changed_until_the_start(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(60))
        run(a.async_answer(180))
        self.assertEqual(a.status()["next"]["answered"], 180)
        self.assertEqual(len([p for p in people.sent if p[0] == "airer_scheduled"]), 2)
        clock.local = datetime(2026, 12, 1, 0, 31, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["run"]["minutes"], 180)

    def test_a_skip_can_be_taken_back(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(0))
        run(a.async_answer(120))
        clock.local = datetime(2026, 12, 1, 0, 31, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")

    def test_tonight_can_be_settled_before_the_question_is_asked(self):
        a, hass, people, clock = self.setup()
        clock.local = datetime(2026, 11, 30, 18, 0, tzinfo=UTC)
        run(a.async_answer(0))
        self.assertEqual(a.status()["next"]["answered"], 0)
        clock.local = datetime(2026, 11, 30, 21, 5, tzinfo=UTC)
        run(a.async_tick())
        self.assertEqual([p for p in people.sent if p[0] == "airer_confirm"], [])

    def test_skipping_is_confirmed_too(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(0))
        sent = [p for p in people.sent if p[0] == "airer_scheduled"]
        self.assertIn("won't start at 00:30", sent[0][2])

    def test_answered_it_starts_at_the_set_time_for_that_long(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(180))
        clock.local = datetime(2026, 12, 1, 0, 29, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "off")
        clock.advance(minutes=2)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")
        self.assertEqual(a.status()["run"]["minutes"], 180)

    def test_no_answer_skips_it(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        clock.local = datetime(2026, 12, 1, 0, 40, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "off")
        self.assertNotIn(("switch", "turn_on", ha.SWITCH), hass.calls)

    def test_skip_does_not_start(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(0))
        clock.local = datetime(2026, 12, 1, 0, 40, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "off")

    def test_a_late_answer_still_starts_it(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        clock.local = datetime(2026, 12, 1, 0, 50, tzinfo=UTC)
        cheap(hass, True, clock)
        run(a.async_tick())
        run(a.async_answer(60))
        self.assertEqual(a.status()["state"], "on")

    def test_a_start_inside_a_cooldown_waits_for_it_to_end(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(60))
        clock.local = datetime(2026, 12, 1, 0, 10, tzinfo=UTC)
        cheap(hass, False, clock)
        a._state["last_end"] = clock.now() - 60  # a run ended a minute ago
        clock.local = datetime(2026, 12, 1, 0, 31, tzinfo=UTC)
        cheap(hass, True, clock)
        a._state["last_end"] = clock.now() - 60
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "cooling")
        clock.advance(minutes=30)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "on")

    def test_a_schedule_outside_the_cheap_rate_with_the_link_does_not_start(self):
        a, hass, people, clock = self.setup()
        clock.advance(minutes=2)
        run(a.async_tick())
        run(a.async_answer(60))
        clock.local = datetime(2026, 12, 1, 0, 31, tzinfo=UTC)
        cheap(hass, False, clock)
        run(a.async_tick())
        self.assertEqual(a.status()["state"], "off")
        self.assertEqual(people.sent[-1][0], "airer_alert")

    def test_next_start_is_described(self):
        a, hass, people, clock = self.setup()
        n = a.status()["next"]
        self.assertEqual((n["time"], n["day"], n["minutes"]), ("00:30", "tonight", 120))


class Settings(unittest.TestCase):
    def test_settings_are_kept(self):
        a, *_ = make()
        run(a.async_set_settings({"limit": 1800, "minutes": 60}))
        self.assertEqual(ha.Store.saved["settings"]["limit"], 1800)
        self.assertEqual(a.status()["settings"]["minutes"], 60)


if __name__ == "__main__":
    unittest.main()
