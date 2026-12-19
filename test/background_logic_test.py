"""Tests for background_logic.py (the Background setting's rules) and the shipped design file."""

import importlib.util
import json
import pathlib
import unittest

_DIR = pathlib.Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location("background_logic", _DIR / "custom_components" / "church_drive" / "background_logic.py")
B = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(B)


class Clean(unittest.TestCase):
    def test_nothing_gives_the_defaults(self):
        self.assertEqual(B.clean(None), B.DEFAULT)
        self.assertEqual(B.clean({}), B.DEFAULT)

    def test_bad_fields_take_their_defaults_and_numbers_are_kept_in_range(self):
        out = B.clean({"design": "nope", "source": "user", "sample": "teal", "colour": 999, "strength": "x"})
        self.assertEqual(out["design"], "none")
        self.assertEqual(out["source"], "user")
        self.assertEqual(out["colour"], 40)
        self.assertEqual(out["strength"], B.DEFAULT["strength"])

    def test_off_is_a_design_and_a_source(self):
        self.assertIn("none", B.DESIGNS)
        self.assertIn("none", B.SOURCES)


class Changed(unittest.TestCase):
    def test_a_patch_changes_only_what_it_names(self):
        out = B.changed(B.DEFAULT, {"design": "quilt", "colour": 30})
        self.assertEqual((out["design"], out["colour"], out["source"], out["strength"]), ("quilt", 30, "page", 16))

    def test_a_wrong_value_is_refused(self):
        for patch in ({"design": "swirly"}, {"source": "moon"}, {"sample": "beige"}, {"colour": 5}, {"strength": 90}, {"level": 11}, {"level": 0}, {"colour": "abc"}, {"walkthrough_seen": "yes"}):
            with self.assertRaises(ValueError):
                B.changed(B.DEFAULT, patch)

    def test_the_walkthrough_is_not_seen_until_it_is_done_or_skipped(self):
        self.assertFalse(B.clean({})["walkthrough_seen"])
        self.assertFalse(B.clean({"walkthrough_seen": "true"})["walkthrough_seen"])
        done = B.changed(B.DEFAULT, {"walkthrough_seen": True})
        self.assertTrue(done["walkthrough_seen"])
        self.assertTrue(B.changed(done, {"design": "tide"})["walkthrough_seen"])


class Avatar(unittest.TestCase):
    def test_nobody_has_an_avatar_until_they_choose_one(self):
        self.assertEqual("none", B.clean({})["avatar"])
        self.assertEqual("none", B.clean({"avatar": "dragon"})["avatar"])

    def test_a_premade_avatar_or_the_upload_can_be_chosen_and_changing_the_design_keeps_it(self):
        picked = B.changed(B.DEFAULT, {"avatar": "tux"})
        self.assertEqual("tux", picked["avatar"])
        self.assertEqual("tux", B.changed(picked, {"design": "tide"})["avatar"])
        self.assertEqual("upload", B.changed(picked, {"avatar": "upload"})["avatar"])
        with self.assertRaises(ValueError):
            B.changed(B.DEFAULT, {"avatar": "dragon"})

    def test_the_avatar_file_has_every_premade_avatar_with_its_shapes(self):
        data = json.loads((_DIR / "design" / "clive" / "avatars.json").read_text())
        ids = [a["id"] for a in data["avatars"]]
        self.assertEqual(ids, list(B.AVATARS[2:]))
        self.assertEqual(16, len(ids))
        self.assertEqual({"Cats": 4, "Home": 6, "Gaming": 2, "Fun": 4}, {g: sum(1 for a in data["avatars"] if a["group"] == g) for g in ("Cats", "Home", "Gaming", "Fun")})
        for a in data["avatars"]:
            self.assertTrue(a["shapes"], a["id"])
            for shape in a["shapes"]:
                self.assertTrue(shape["d"].startswith("M"), a["id"])


class Designs(unittest.TestCase):
    def test_the_design_file_has_every_design_in_both_shapes(self):
        data = json.loads((_DIR / "design" / "clive" / "backgrounds.json").read_text())
        ids = [d["id"] for d in data["designs"]]
        self.assertEqual(["none", *ids], list(B.DESIGNS))
        for d in data["designs"]:
            for shape in ("phone", "wide"):
                self.assertTrue(d[shape]["shapes"], f"{d['id']} {shape}")
                for path, opacity in d[shape]["shapes"]:
                    self.assertTrue(path.startswith("M") and path.endswith("Z"), d["id"])
                    self.assertTrue(0 < opacity <= 1, d["id"])


if __name__ == "__main__":
    unittest.main()
