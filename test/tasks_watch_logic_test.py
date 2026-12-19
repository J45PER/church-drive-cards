"""When a change should sweep the automatic to-do tasks at once (custom_components/church_drive/tasks_watch_logic.py)."""

import importlib.util
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("tasks_watch_logic", base / "tasks_watch_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


class ShouldSweep(unittest.TestCase):
    def test_a_battery_crossing_the_low_line_either_way_sweeps(self):
        self.assertTrue(m.should_sweep("sensor.front_door_battery_plus_3", "26.0", "92.0"))
        self.assertTrue(m.should_sweep("sensor.front_door_battery_plus", "31", "28"))

    def test_a_battery_that_only_drifts_does_not(self):
        self.assertFalse(m.should_sweep("sensor.front_door_battery_plus_3", "92.0", "91.0"))
        self.assertFalse(m.should_sweep("sensor.front_door_battery_plus_3", "unavailable", "92.0"))

    def test_the_threshold_is_the_one_given(self):
        self.assertFalse(m.should_sweep("sensor.x_battery_plus", "40", "45", 30))
        self.assertTrue(m.should_sweep("sensor.x_battery_plus", "40", "45", 42))

    def test_an_update_appearing_or_clearing_sweeps(self):
        self.assertTrue(m.should_sweep("update.custom_brand_icons_update", "on", "off"))
        self.assertTrue(m.should_sweep("update.custom_brand_icons_update", "off", "on"))
        self.assertFalse(m.should_sweep("update.custom_brand_icons_update", "unavailable", "off"))

    def test_a_low_flag_flipping_sweeps(self):
        self.assertTrue(m.should_sweep("binary_sensor.door_battery_plus_low", "off", "on"))

    def test_anything_else_does_not(self):
        self.assertFalse(m.should_sweep("sensor.temperature", "20", "10"))
        self.assertFalse(m.should_sweep("sensor.x_battery_plus", "20", "20"))
