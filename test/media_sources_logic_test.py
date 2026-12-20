import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "custom_components", "church_drive"))

import media_sources_logic as m  # noqa: E402

TV = ["5", "Apple TV", "BBC iPlayer", "HDMI 1", "HDMI 3", "Live TV", "Netflix", "Web Browser"]


class MediaSourcesTest(unittest.TestCase):
    def test_inputs_found_by_name(self):
        inputs, apps = m.split(TV)
        self.assertEqual(inputs, ["HDMI 1", "HDMI 3", "Live TV"])
        self.assertIn("Apple TV", apps)
        self.assertNotIn("HDMI 1", apps)

    def test_apps_with_tv_in_the_name_stay_apps(self):
        inputs, _ = m.split(["Tubi: Free Movies & TV", "LG Movies & TV", "Pluto TV", "TV", "Antenna TV"])
        self.assertEqual(inputs, ["TV", "Antenna TV"])

    def test_moving_a_renamed_input_up_and_back(self):
        moved = m.move({}, "media_player.living_room_tv", "Apple TV", "input")
        inputs, apps = m.split(TV, moved["media_player.living_room_tv"])
        self.assertIn("Apple TV", inputs)
        self.assertNotIn("Apple TV", apps)
        back = m.move(moved, "media_player.living_room_tv", "Apple TV", "app")
        self.assertNotIn("Apple TV", m.split(TV, back["media_player.living_room_tv"])[0])

    def test_a_hdmi_source_can_be_moved_to_apps(self):
        moved = m.move({}, "media_player.living_room_tv", "HDMI 3", "app")
        inputs, apps = m.split(TV, moved["media_player.living_room_tv"])
        self.assertNotIn("HDMI 3", inputs)
        self.assertIn("HDMI 3", apps)

    def test_order_is_the_tvs_own(self):
        self.assertEqual(m.split(["Netflix", "HDMI 3", "HDMI 1"])[0], ["HDMI 3", "HDMI 1"])

    def test_bad_input_is_ignored(self):
        self.assertEqual(m.move({}, "light.kitchen", "HDMI 1", "input"), {})
        self.assertEqual(m.move({}, "media_player.tv", "HDMI 1", "sideways"), {})
        self.assertEqual(m.clean("nope"), {})
        self.assertEqual(m.clean({"media_player.tv": {"inputs": ["A"], "apps": ["A", "B"]}}), {"media_player.tv": {"inputs": ["A"], "apps": ["B"]}})


if __name__ == "__main__":
    unittest.main()
