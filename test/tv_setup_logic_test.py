"""Tests for tv_setup_logic.py (what each TV is set up as)."""

import importlib.util
import pathlib
import unittest

_DIR = pathlib.Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location("tv_setup_logic", _DIR / "custom_components" / "church_drive" / "tv_setup_logic.py")
T = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(T)


class Clean(unittest.TestCase):
    def test_nothing_gives_an_empty_setup(self):
        self.assertEqual(T.clean(None), {"streamer": "", "inputs": {}, "apps": []})

    def test_inputs_are_trimmed_and_every_field_is_present(self):
        out = T.clean({"inputs": {"HDMI1": {"name": "  Xbox ", "icon": "xbox"}}})
        self.assertEqual(out["inputs"]["HDMI1"], {"name": "Xbox", "icon": "xbox", "device": "", "hidden": False})

    def test_apps_are_unique_and_capped(self):
        out = T.clean({"apps": ["youtube", "youtube", "", 5, "netflix"] + [f"a{i}" for i in range(20)]})
        self.assertEqual(out["apps"][:2], ["youtube", "netflix"])
        self.assertEqual(len(out["apps"]), T.MAX_APPS)

    def test_junk_is_ignored(self):
        self.assertEqual(T.clean({"inputs": [1], "apps": "x", "streamer": 4}), {"streamer": "", "inputs": {}, "apps": []})


class Changed(unittest.TestCase):
    def test_a_field_left_out_keeps_its_value(self):
        before = {"streamer": "media_player.g", "inputs": {"HDMI1": {"name": "Xbox"}}, "apps": ["youtube"]}
        after = T.changed(before, {"apps": ["netflix"]})
        self.assertEqual(after["streamer"], "media_player.g")
        self.assertEqual(after["inputs"]["HDMI1"]["name"], "Xbox")
        self.assertEqual(after["apps"], ["netflix"])

    def test_inputs_merge_one_by_one(self):
        before = {"inputs": {"HDMI1": {"name": "Xbox"}, "HDMI2": {"name": "Google TV"}}}
        after = T.changed(before, {"inputs": {"HDMI2": {"name": "Streamer", "hidden": True}}})
        self.assertEqual(after["inputs"]["HDMI1"]["name"], "Xbox")
        self.assertEqual(after["inputs"]["HDMI2"], {"name": "Streamer", "icon": "", "device": "", "hidden": True})

    def test_the_streamer_can_be_cleared(self):
        self.assertEqual(T.changed({"streamer": "media_player.g"}, {"streamer": ""})["streamer"], "")


if __name__ == "__main__":
    unittest.main()
