"""The `church_drive/compat` reply (custom_components/church_drive/compat_logic.py)."""

import importlib.util
import json
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("compat_logic", base / "compat_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


class CompatReplyTest(unittest.TestCase):
    def test_the_reply_has_the_versions(self):
        self.assertEqual(m.reply("1.0.0", '{"min_apps": "1.0.0"}'), {"format": 1, "integration": "1.0.0", "min_apps": "1.0.0"})

    def test_anything_unreadable_means_no_minimum(self):
        for bad in (None, "", "nope", "[]", '{"min_apps": "x"}', '{}', '{"min_apps": 5}'):
            self.assertIsNone(m.reply("1.0.0", bad)["min_apps"], bad)

    def test_the_os_version_is_passed_on_only_when_it_looks_like_one(self):
        self.assertEqual(m.reply("1.0.0", "{}", "18.4")["os"], "18.4")
        self.assertNotIn("os", m.reply("1.0.0", "{}"))
        for bad in (None, "", 18.4, "x" * 40, "18 4", "<b>"):
            self.assertNotIn("os", m.reply("1.0.0", "{}", bad), bad)

    def test_a_bad_integration_version_is_left_out(self):
        self.assertIsNone(m.reply("dev", "{}")["integration"])

    def test_the_committed_file_is_valid(self):
        got = m.reply("1.0.0", (base / "compat.json").read_text())
        self.assertIsNotNone(got["min_apps"])
        self.assertIn("min_apps", json.loads((base / "compat.json").read_text()))
