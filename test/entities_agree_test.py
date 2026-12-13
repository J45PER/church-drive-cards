"""The entity ids built into the apps and the served design/clive/entities.json must say the same (docs/DATA-DRIVEN-APPS.md, phase 4).

Each use in the apps names its role and the id it was built with: `LiveEntities.id("vacuum", "vacuum.gregg")`. The served file lists every role once. This fails when a role is used
with two different built-in ids, when the file lacks a role the apps use (or has one no app uses), or when the file's id differs from the one built in."""

import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
ANDROID = ROOT / "companion" / "android"
USE = re.compile(r'LiveEntities\.id\("([a-z_]+)", "([a-z_]+\.[a-z0-9_]+)"\)')


def built_in():
    found: dict[str, set[str]] = {}
    for path in ANDROID.rglob("*.kt"):
        if "/build/" in str(path) or "/src/test/" in str(path):
            continue
        for role, default in USE.findall(path.read_text()):
            found.setdefault(role, set()).add(default)
    return found


class EntitiesAgree(unittest.TestCase):
    def test_every_role_has_one_built_in_id_and_the_file_has_it(self):
        served = json.loads((ROOT / "design/clive/entities.json").read_text())["ids"]
        used = built_in()
        self.assertEqual({r: d for r, d in used.items() if len(d) > 1}, {}, "a role is used with different built-in ids")
        self.assertEqual(sorted(used), sorted(served), "roles the apps use and roles the file lists differ")
        for role, defaults in used.items():
            self.assertEqual(defaults, {served[role]}, role)

    def test_the_served_copy_is_the_design_file(self):
        want = json.dumps(json.loads((ROOT / "design/clive/entities.json").read_text()), indent=1) + "\n"
        self.assertEqual((ROOT / "custom_components/church_drive/frontend/clive/entities.json").read_text(), want)

    def test_every_id_is_a_well_formed_entity_id(self):
        for role, entity in json.loads((ROOT / "design/clive/entities.json").read_text())["ids"].items():
            self.assertRegex(entity, r"^[a-z_]+\.[a-z0-9_]+$", role)


if __name__ == "__main__":
    unittest.main()
