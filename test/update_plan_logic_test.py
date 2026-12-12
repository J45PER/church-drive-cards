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


if __name__ == "__main__":
    unittest.main()
