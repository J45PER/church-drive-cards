import importlib.util
import pathlib
import unittest
from datetime import datetime, timedelta, timezone

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("house_check_logic", ROOT / "house_check_logic.py")
hc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(hc)

NOW = datetime(2026, 12, 3, 15, 0, tzinfo=timezone.utc)
MOMENT = NOW - timedelta(hours=8)


class Verdict(unittest.TestCase):
    def test_a_match_is_ok(self):
        self.assertEqual(hc.verdict("on", True, MOMENT, MOMENT, NOW), hc.OK)

    def test_an_unavailable_device_is_skipped(self):
        self.assertEqual(hc.verdict("unavailable", False, MOMENT, MOMENT, NOW), hc.SKIP)

    def test_untouched_since_the_moment_is_fixed(self):
        self.assertEqual(hc.verdict("on", False, MOMENT, MOMENT - timedelta(hours=2), NOW), hc.FIX)

    def test_the_schedules_own_change_a_moment_after_is_not_a_hand_change(self):
        self.assertEqual(hc.verdict("on", False, NOW - timedelta(minutes=30), NOW - timedelta(minutes=29), NOW), hc.FIX)

    def test_a_recent_change_after_the_moment_is_left_alone(self):
        self.assertEqual(hc.verdict("on", False, MOMENT, NOW - timedelta(hours=1), NOW), hc.HAND)

    def test_an_old_change_after_the_moment_is_fixed(self):
        self.assertEqual(hc.verdict("on", False, MOMENT, NOW - timedelta(hours=4), NOW), hc.FIX)


class States(unittest.TestCase):
    def test_on_off(self):
        self.assertTrue(hc.state_matches("light", "off", "off"))
        self.assertFalse(hc.state_matches("switch", "on", "off"))

    def test_covers(self):
        self.assertTrue(hc.state_matches("cover", "open", "opening"))
        self.assertTrue(hc.state_matches("cover", "close", "closed"))
        self.assertFalse(hc.state_matches("cover", "close", "open"))

    def test_what_the_state_cannot_say_is_none(self):
        self.assertIsNone(hc.state_matches("light", "scene", "on"))
        self.assertIsNone(hc.state_matches("fan", "set", "on"))


class Moments(unittest.TestCase):
    def test_the_latest_in_the_last_day(self):
        a, b = NOW - timedelta(hours=20), NOW - timedelta(hours=3)
        self.assertEqual(hc.last_moment([a, b, NOW + timedelta(hours=1), NOW - timedelta(days=3)], NOW), b)
        self.assertIsNone(hc.last_moment([NOW - timedelta(days=2)], NOW))

    def test_a_room_that_emptied_long_enough_ago(self):
        self.assertEqual(hc.room_is_empty(["off"], [NOW - timedelta(minutes=10)], 60, NOW), NOW - timedelta(minutes=10))

    def test_not_while_somebody_is_in_or_the_delay_is_running(self):
        self.assertIsNone(hc.room_is_empty(["on"], [NOW - timedelta(hours=1)], 60, NOW))
        self.assertIsNone(hc.room_is_empty(["off", "unavailable"], [NOW] * 2, 60, NOW))
        self.assertIsNone(hc.room_is_empty(["off"], [NOW - timedelta(seconds=90)], 60, NOW))


class Words(unittest.TestCase):
    def test_summary(self):
        self.assertEqual(hc.summary_line(0, 0, 0), "Nothing to check")
        self.assertEqual(hc.summary_line(0, 31, 0), "All 31 as they should be")
        self.assertEqual(hc.summary_line(2, 31, 1), "Fixed 2, left 1 you changed of 31 checked")

    def test_a_saved_result_is_cleaned(self):
        self.assertIsNone(hc.clean_result({"checked": 3}))
        r = hc.clean_result({"at": "x", "checked": "4", "fixed": ["a"]})
        self.assertEqual((r["checked"], r["fixed"], r["left"]), (4, ["a"], []))


class Wiring(unittest.TestCase):
    src = (ROOT / "__init__.py").read_text(encoding="utf-8")
    check = (ROOT / "house_check.py").read_text(encoding="utf-8")

    def test_commands_are_registered_and_the_run_is_admin_only(self):
        loop = self.src[self.src.index("for command in ("):]
        loop = loop[: loop.index("):")]
        self.assertIn("ws_house_check_run", loop)
        body = self.src[self.src.index("async def ws_house_check_run") - 120:]
        self.assertIn("require_admin", body[:200])

    def test_it_runs_on_the_hour_after_the_routines(self):
        self.assertIn("minute=0, second=30", self.check)


if __name__ == "__main__":
    unittest.main()
