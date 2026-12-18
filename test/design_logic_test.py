import hashlib
import importlib.util
import json
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("design_logic", base / "design_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


class Manifest(unittest.TestCase):
    A, B = b'{"icons":1}', b'{"cards":2}'

    def test_shape(self):
        out = m.manifest({"icons.json": self.A, "cards.json": self.B, "rules.json": self.A, "entities.json": self.A, "logos.json": self.A, "backgrounds.json": self.A})
        self.assertEqual(out["format"], 1)
        self.assertEqual(out["files"]["icons"], {"url": "/church_drive/clive/icons.json", "bytes": len(self.A), "sha256": hashlib.sha256(self.A).hexdigest()})
        self.assertEqual(len(out["revision"]), 12)

    def test_revision_follows_the_bytes_only(self):
        one = m.manifest({"icons.json": self.A, "cards.json": self.B, "rules.json": self.A, "entities.json": self.A, "logos.json": self.A, "backgrounds.json": self.A})["revision"]
        self.assertEqual(one, m.manifest({"backgrounds.json": self.A, "logos.json": self.A, "rules.json": self.A, "entities.json": self.A, "cards.json": self.B, "icons.json": self.A})["revision"])
        self.assertNotEqual(one, m.manifest({"icons.json": self.A + b" ", "cards.json": self.B, "rules.json": self.A, "entities.json": self.A, "logos.json": self.A, "backgrounds.json": self.A})["revision"])
        self.assertNotEqual(one, m.manifest({"icons.json": self.B, "cards.json": self.A, "rules.json": self.A, "entities.json": self.A, "logos.json": self.A, "backgrounds.json": self.A})["revision"])

    def test_rules_ride_along_inline_when_readable(self):
        out = m.manifest({"rules.json": b'{"format": 1}'})
        self.assertEqual(out["inline"], {"rules": {"format": 1}})
        self.assertEqual(m.manifest({"rules.json": b"not json"})["inline"], {})

    def test_a_half_readable_design_has_no_revision(self):
        out = m.manifest({"icons.json": self.A, "cards.json": None, "rules.json": self.A, "entities.json": self.A, "logos.json": self.A, "backgrounds.json": self.A})
        self.assertIsNone(out["revision"])
        self.assertEqual(list(out["files"]), ["icons", "rules", "entities", "logos", "backgrounds"])
        self.assertEqual(m.manifest({}), {"format": 1, "revision": None, "files": {}, "inline": {}})

    def test_the_shipped_files_make_a_complete_manifest(self):
        clive = base / "frontend" / "clive"
        out = m.manifest({n: (clive / n).read_bytes() for n in m.FILES})
        self.assertIsNotNone(out["revision"])
        for name in m.FILES:
            json.loads((clive / name).read_text())


if __name__ == "__main__":
    unittest.main()
