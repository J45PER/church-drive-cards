import importlib.util
import json
import pathlib
import sys
import types
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
# the module imports Home Assistant only for typing and the Store; stand in for them so the pure logic can be tested without Home Assistant
ha = types.ModuleType("homeassistant"); core = types.ModuleType("homeassistant.core"); helpers = types.ModuleType("homeassistant.helpers"); storage = types.ModuleType("homeassistant.helpers.storage")
core.HomeAssistant = object; storage.Store = object
for name, mod in (("homeassistant", ha), ("homeassistant.core", core), ("homeassistant.helpers", helpers), ("homeassistant.helpers.storage", storage)):
    sys.modules.setdefault(name, mod)
spec = importlib.util.spec_from_file_location("icon_overrides", base / "icon_overrides.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)

GOOD = "<path fill-rule='evenodd' d='M25,25 L175,25 L175,175 L25,175 Z'/>"
SHIPPED = json.dumps({"app": "1", "pending": ["hue:x", "cd:font"], "names": {"hue:x": "X"}, "count": 1, "icons": {"cd:home": {"n": "House", "s": "House", "p": "<path d='M0 0'/>"}}}).encode()


class Overrides(unittest.TestCase):
    def test_only_one_filled_path_of_path_characters_is_accepted(self):
        self.assertIsNone(m.check_path(GOOD))
        for bad in ("", None, 5, "<script>alert(1)</script>", "<path d='M0 0'/>", "<path fill-rule='evenodd' d='M0 0'/><path d='M1 1'/>", "<path fill-rule='evenodd' d='M0 0\" onload=\"x'/>", GOOD.replace("Z", "Z" * 50000)):
            self.assertIsNotNone(m.check_path(bad), bad if bad is None or len(str(bad)) < 80 else "long")

    def test_nothing_replaced_leaves_the_file_byte_for_byte_so_the_revision_does_not_move(self):
        self.assertEqual(m.merge(SHIPPED, {}), SHIPPED)

    def test_a_replacement_is_laid_over_and_marked(self):
        doc = json.loads(m.merge(SHIPPED, {"cd:home": {"p": GOOD, "at": "2026-12-14T10:00:00+00:00"}}))
        self.assertEqual(doc["icons"]["cd:home"]["p"], GOOD); self.assertEqual(doc["icons"]["cd:home"]["n"], "House")
        self.assertEqual(doc["overrides"], {"cd:home": {"at": "2026-12-14T10:00:00+00:00"}})

    def test_replacing_an_icon_still_to_draw_draws_it(self):
        doc = json.loads(m.merge(SHIPPED, {"hue:x": {"p": GOOD, "at": "t"}}))
        self.assertEqual(doc["icons"]["hue:x"]["n"], "X"); self.assertNotIn("hue:x", doc["pending"]); self.assertIn("cd:font", doc["pending"]); self.assertEqual(doc["count"], 2)

    def test_a_bad_stored_drawing_is_ignored_not_served(self):
        doc = json.loads(m.merge(SHIPPED, {"cd:home": {"p": "<script/>", "at": "t"}}))
        self.assertEqual(doc["icons"]["cd:home"]["p"], "<path d='M0 0'/>")

    def test_known_codes_are_the_drawn_and_the_still_to_draw(self):
        self.assertEqual(m.known_codes(json.loads(SHIPPED)), {"cd:home", "hue:x", "cd:font"})


if __name__ == "__main__":
    unittest.main()
