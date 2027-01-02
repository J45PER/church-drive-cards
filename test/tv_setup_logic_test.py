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
        self.assertEqual(T.clean(None), {"streamer": "", "inputs": {}, "apps": [], "seen": {"sources": [], "labels": {}}})

    def test_inputs_are_trimmed_and_every_field_is_present(self):
        out = T.clean({"inputs": {"HDMI1": {"name": "  Xbox ", "icon": "xbox"}}})
        self.assertEqual(out["inputs"]["HDMI1"], {"name": "Xbox", "icon": "xbox", "device": "", "hidden": False})

    def test_apps_are_unique_and_capped(self):
        out = T.clean({"apps": ["youtube", "youtube", "", 5, "netflix"] + [f"a{i}" for i in range(20)]})
        self.assertEqual(out["apps"][:2], ["youtube", "netflix"])
        self.assertEqual(len(out["apps"]), T.MAX_APPS)

    def test_junk_is_ignored(self):
        self.assertEqual(T.clean({"inputs": [1], "apps": "x", "streamer": 4}), {"streamer": "", "inputs": {}, "apps": [], "seen": {"sources": [], "labels": {}}})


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

class Remember(unittest.TestCase):
    def test_a_tv_that_is_on_is_kept_with_its_own_names(self):
        out = T.remember(None, ["AV", "HDMI1", "TV", "AV"], {"HDMI1": " XBOX "})
        self.assertEqual(out["seen"], {"sources": ["AV", "HDMI1", "TV"], "labels": {"HDMI1": "XBOX"}})

    def test_a_tv_that_lists_nothing_changes_nothing(self):
        before = T.remember(None, ["HDMI1"], {})
        self.assertEqual(T.remember(before, [], {}), before)
        self.assertEqual(T.remember(before, None, None), before)

    def test_what_a_person_set_up_is_kept(self):
        setup = T.changed(None, {"inputs": {"HDMI1": {"name": "Xbox", "device": "Xbox"}}})
        out = T.remember(setup, ["HDMI1", "HDMI2"], {})
        self.assertEqual(out["inputs"], setup["inputs"])

    def test_setting_a_tv_up_keeps_what_was_seen(self):
        seen = T.remember(None, ["HDMI1"], {"HDMI1": "XBOX"})
        self.assertEqual(T.changed(seen, {"streamer": "none"})["seen"], seen["seen"])

    def test_seen_is_capped(self):
        out = T.remember(None, [f"S{i}" for i in range(100)], {})
        self.assertEqual(len(out["seen"]["sources"]), T.MAX_SEEN)


if __name__ == "__main__":
    unittest.main()
