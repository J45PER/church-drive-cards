"""Who is home by location and Wi-Fi, and how long (custom_components/church_drive/presence_logic.py)."""

import importlib.util
import pathlib
import unittest
from datetime import datetime, timedelta, timezone

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("presence_logic", base / "presence_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)

NOW = datetime(2026, 12, 20, 12, 0, tzinfo=timezone.utc)


class Decide(unittest.TestCase):
    def test_home_needs_the_wifi_too(self):
        self.assertEqual(m.decide("home", True), ("home", ""))
        self.assertEqual(m.decide("home", False), ("unknown", "not_on_wifi"))

    def test_without_a_wifi_report_the_location_stands(self):
        self.assertEqual(m.decide("home", None), ("home", ""))

    def test_an_old_wifi_report_is_not_believed(self):
        self.assertEqual(m.decide("home", False, NOW - timedelta(hours=13), NOW), ("home", ""))
        self.assertEqual(m.decide("home", False, NOW - timedelta(hours=1), NOW), ("unknown", "not_on_wifi"))

    def test_away_and_places_are_the_locations_word(self):
        for s in ("not_home", "Work", "unknown"):
            self.assertEqual(m.decide(s, True), (s, ""))
            self.assertEqual(m.decide(s, False), (s, ""))


class Silent(unittest.TestCase):
    def test_a_phone_that_will_not_answer_is_not_trusted_to_be_home(self):
        self.assertEqual(m.decide("home", True, stale=True), ("unknown", "no_location"))
        self.assertEqual(m.decide("not_home", None, stale=True), ("not_home", ""))


class Since(unittest.TestCase):
    def test_the_remembered_time_survives_a_restart(self):
        rec = {"status": "home", "since": "2026-12-20T07:30:00+00:00"}
        restart = NOW - timedelta(minutes=2)
        self.assertEqual(m.since(rec, "home", restart, NOW)["since"], "2026-12-20T07:30:00+00:00")

    def test_a_new_status_begins_when_it_changed(self):
        rec = {"status": "home", "since": "2026-12-20T07:30:00+00:00"}
        out = m.since(rec, "not_home", NOW - timedelta(minutes=5), NOW)
        self.assertEqual(out, {"status": "not_home", "since": (NOW - timedelta(minutes=5)).isoformat()})

    def test_the_seconds_after_a_restart_do_not_reset_the_time(self):
        rec = {"status": "home", "since": "2026-12-19T23:30:00+00:00"}
        restart = NOW - timedelta(minutes=2)
        # While the phones are still being read the person is unknown for a moment: the remembered time is kept, and home again is still home since 23:30.
        self.assertTrue(m.is_transient("unknown", ""))
        self.assertTrue(m.is_transient("unavailable", ""))
        self.assertFalse(m.is_transient("unknown", "not_on_wifi"))
        self.assertFalse(m.is_transient("not_home", ""))
        kept = m.since(rec, "unknown", restart, NOW, transient=True)
        self.assertEqual(kept["since"], "2026-12-19T23:30:00+00:00")
        self.assertEqual(m.since(kept, "home", restart, NOW)["since"], "2026-12-19T23:30:00+00:00")

    def test_a_transient_status_with_nothing_remembered_starts_the_clock(self):
        self.assertEqual(m.since(None, "unknown", NOW, NOW, transient=True)["since"], NOW.isoformat())

    def test_nothing_remembered_uses_home_assistants_time(self):
        self.assertEqual(m.since(None, "home", NOW, NOW)["since"], NOW.isoformat())
        self.assertEqual(m.since(None, "home", None, NOW)["since"], NOW.isoformat())


if __name__ == "__main__":
    unittest.main()
