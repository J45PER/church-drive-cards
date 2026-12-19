"""The planned-update flag rules (custom_components/church_drive/update_plan_logic.py)."""

import importlib.util
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("update_plan_logic", base / "update_plan_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


class UpdatePlanTest(unittest.TestCase):
    def test_a_plan_lapses_after_its_minutes(self):
        plan = m.new_plan("1.8.0", 5, 1000.0)
        self.assertEqual(plan, {"version": "1.8.0", "until": 1300.0})
        self.assertIsNotNone(m.live(plan, 1299.0))
        self.assertIsNone(m.live(plan, 1300.0))

    def test_minutes_are_kept_between_one_and_sixty_and_default_to_twenty(self):
        self.assertEqual(m.new_plan("", None, 0)["until"], 1200)
        self.assertEqual(m.new_plan("", 0, 0)["until"], 60)
        self.assertEqual(m.new_plan("", 500, 0)["until"], 3600)
        self.assertEqual(m.new_plan("", "x", 0)["until"], 1200)

    def test_a_version_that_does_not_look_like_one_is_left_out(self):
        for bad in (None, 5, "<b>", "x" * 40, "a b"):
            self.assertEqual(m.new_plan(bad, 5, 0)["version"], "", bad)

    def test_anything_unreadable_is_no_plan(self):
        for bad in (None, "x", [], {}, {"until": "soon"}):
            self.assertIsNone(m.live(bad, 0), bad)

    def test_quiet_hours_are_2330_to_0800(self):
        self.assertTrue(m.is_quiet(23, 30))
        self.assertTrue(m.is_quiet(0, 0))
        self.assertTrue(m.is_quiet(7, 59))
        self.assertFalse(m.is_quiet(8, 0))
        self.assertFalse(m.is_quiet(23, 29))
        self.assertFalse(m.is_quiet(12, 0))

    def test_the_wording_is_the_signed_off_wording(self):
        self.assertEqual(m.TITLE, "Clive update")
        self.assertEqual(m.starting_text(), "Home Assistant is updating the Clive Integration")
        self.assertEqual(m.restarting_text(), "Home Assistant is restarting, back soon")
        self.assertEqual(m.back_text("1.9.0"), "Home Assistant back online, Clive Integration version 1.9.0")
        self.assertEqual(m.overnight_text(["1.8.0", "1.9.0"]), "Clive Integration in Home Assistant updated to 1.9.0 while notices were held.")

    def test_held_versions_are_cleaned(self):
        self.assertEqual(m.clean_held(["1.9.0", "<b>", 5]), ["1.9.0"])
        self.assertEqual(m.clean_held(None), [])

    def test_a_run_skipped_in_the_app_does_not_hold_an_update(self):
        # No answer skips it (the question may not even have been asked yet), so an unanswered next run is not due.
        self.assertFalse(m.airer_busy({"state": "off", "next": {"skipped": False, "answered": None}, "waiting": None}))
        # A run already waiting for its start time is due.
        self.assertTrue(m.airer_busy({"state": "off", "next": {"skipped": False, "answered": None}, "waiting": {"minutes": 120}}))
        self.assertTrue(m.airer_busy({"state": "on", "next": None}))
        self.assertTrue(m.airer_busy({"state": "off", "next": {"skipped": False, "answered": 120}}))
        # "Skip" in the app is an answer of 0 minutes; no answer to the question is `skipped`.
        self.assertFalse(m.airer_busy({"state": "off", "next": {"skipped": False, "answered": 0}}))
        self.assertFalse(m.airer_busy({"state": "off", "next": {"skipped": True, "answered": None}}))
        self.assertFalse(m.airer_busy({"state": "off", "next": None}))

    def test_update_now_waits_only_when_it_should(self):
        self.assertEqual(m.update_blocked(12, 0, True), "")
        self.assertEqual(m.update_blocked(23, 45, False), "")
        self.assertIn("airer", m.update_blocked(23, 45, True))
        self.assertIn("airer", m.update_blocked(3, 0, True))
        self.assertEqual(m.update_blocked(3, 0, True, force=True), "")
        self.assertIn("19:00", m.update_blocked(18, 59, False, not_before="19:00"))
        self.assertEqual(m.update_blocked(19, 0, False, not_before="19:00"), "")
        self.assertEqual(m.update_blocked(10, 0, False, not_before="soon"), "")


if __name__ == "__main__":
    unittest.main()


class Weekend(unittest.TestCase):
    def test_friday_evening_to_monday_morning_is_quiet(self):

        self.assertFalse(m.is_quiet(17, 59, 4))
        self.assertTrue(m.is_quiet(18, 0, 4))
        self.assertTrue(m.is_quiet(12, 0, 5))
        self.assertTrue(m.is_quiet(12, 0, 6))
        self.assertTrue(m.is_quiet(7, 59, 0))
        self.assertFalse(m.is_quiet(8, 0, 0))
        self.assertFalse(m.is_quiet(12, 0, 2))

    def test_the_summary_waits_for_monday_morning(self):
        from datetime import datetime

        self.assertEqual(m.quiet_ends(datetime(2026, 12, 19, 12, 0)), datetime(2026, 12, 21, 8, 0))  # Saturday
        self.assertEqual(m.quiet_ends(datetime(2026, 12, 18, 19, 0)), datetime(2026, 12, 21, 8, 0))  # Friday evening
        self.assertEqual(m.quiet_ends(datetime(2026, 12, 16, 23, 45)), datetime(2026, 12, 17, 8, 0))  # a weekday night

    def test_the_airer_only_blocks_at_night(self):

        self.assertEqual(m.update_blocked(12, 0, True), "")
        self.assertNotEqual(m.update_blocked(2, 0, True), "")


class SilentPlan(unittest.TestCase):
    def test_a_silent_plan_keeps_its_flag_and_a_normal_one_has_none(self):
        quiet = m.new_plan("1.8.0", 5, 1000.0, True)
        self.assertTrue(m.live(quiet, 1100.0)["silent"])
        self.assertNotIn("silent", m.new_plan("1.8.0", 5, 1000.0))
        self.assertNotIn("silent", m.live(m.new_plan("1.8.0", 5, 1000.0), 1100.0))
