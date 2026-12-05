"""Tests for the live updates a person who is not an administrator may follow (custom_components/church_drive/live_logic.py)."""

import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location("live_logic", pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive" / "live_logic.py")
live = importlib.util.module_from_spec(spec)
spec.loader.exec_module(live)


class MayFollowTest(unittest.TestCase):
    def test_the_events_the_apps_follow_are_allowed(self):
        for name in ("church_drive_assistant_show", "church_drive_shopping_changed", "church_drive_heating_guard_changed", "church_drive_approvals_changed"):
            self.assertTrue(live.may_follow(name), name)

    def test_other_events_are_not(self):
        for name in ("state_changed", "call_service", "church_drive_activity_changed", "church_drive_icons_changed", "church_drive_fcm_token", "church_drive_notice_action"):
            self.assertFalse(live.may_follow(name), name)

    def test_every_allowed_event_is_a_church_drive_one(self):
        self.assertTrue(all(e.startswith("church_drive_") for e in live.LIVE_EVENTS))


class ForPersonTest(unittest.TestCase):
    def test_a_change_goes_to_everyone_following(self):
        self.assertTrue(live.for_person("church_drive_shopping_changed", None, "ian-id"))
        self.assertTrue(live.for_person("church_drive_shopping_changed", "diane-id", "ian-id"))

    def test_clives_picture_only_goes_to_who_asked(self):
        self.assertTrue(live.for_person("church_drive_assistant_show", "ian-id", "ian-id"))
        self.assertFalse(live.for_person("church_drive_assistant_show", "diane-id", "ian-id"))

    def test_clives_picture_with_nobody_behind_it_goes_to_no_one(self):
        self.assertFalse(live.for_person("church_drive_assistant_show", None, "ian-id"))
        self.assertFalse(live.for_person("church_drive_assistant_show", "", ""))

    def test_an_event_that_is_not_followable_goes_to_no_one(self):
        self.assertFalse(live.for_person("church_drive_activity_changed", None, "ian-id"))


class MessageTest(unittest.TestCase):
    def test_reads_like_a_home_assistant_event(self):
        m = live.message("church_drive_assistant_show", {"image_url": "https://x"}, "ian-id", "2026-12-05T18:00:00+00:00")
        self.assertEqual(m["event_type"], "church_drive_assistant_show")
        self.assertEqual(m["data"], {"image_url": "https://x"})
        self.assertEqual(m["context"]["user_id"], "ian-id")
        self.assertEqual(m["time_fired"], "2026-12-05T18:00:00+00:00")


if __name__ == "__main__":
    unittest.main()
