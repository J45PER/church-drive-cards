"""The apps' built-in `cd:` drawings (CdIcons.kt, CdCommon.kt) are the fallback for the served icons (design/clive/house-icons.json, served as icons.json).
They must say the same, so an app that cannot reach the house draws what the house would. The 12 below were different when the apps began reading the served
icons (Jamie, 2026-12-13: the served drawings are the truth); the built-in ones are left as they were until the apps are next regenerated."""

import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
UI = ROOT / "companion" / "android" / "core" / "src" / "main" / "java" / "com" / "churchdrive" / "app" / "ui"
SERVED_DIFFERENT = {
    "mic-off", "update", "chevron-left", "calendar-clock", "battery-0", "battery-50", "battery-100", "battery-charging", "battery-low", "battery-unknown", "fan-off", "more",
}


def compiled():
    src = (UI / "CdIcons.kt").read_text() + (UI / "CdCommon.kt").read_text()
    parts = re.split(r'^\s+"([a-z0-9-]+)" to listOf\(', src, flags=re.M)
    return {parts[i]: [(d, float(s), float(a)) for d, s, a in re.findall(r'Shape\("([^"]+)", ([0-9.]+)f, ([0-9.]+)f\)', parts[i + 1])] for i in range(1, len(parts), 2)}


GROUP = re.compile(r"<g transform='translate\(100 100\) scale\(([0-9.]+)\) translate\(-100 -100\)'(?: opacity='([0-9.]+)')?>")
PATH = re.compile(r"<path(?: fill-rule='evenodd')? d='([^']+)'/>")


def served(markup):
    out, rest = [], markup
    while rest:
        sc, al = 1.0, 1.0
        g = GROUP.match(rest)
        if g:
            sc, al, rest = float(g.group(1)), float(g.group(2) or 1), rest[g.end():]
        m = PATH.match(rest)
        if not m:
            return None
        out.append((m.group(1), sc, al))
        rest = rest[m.end():]
        if rest.startswith("</g>"):
            rest = rest[4:]
    return out


class IconsAgree(unittest.TestCase):
    def test_every_built_in_icon_is_served_and_the_same(self):
        icons = json.loads((ROOT / "custom_components/church_drive/frontend/clive/icons.json").read_text())["icons"]
        missing, different = [], []
        for name, shapes in compiled().items():
            entry = icons.get("cd:" + name)
            if entry is None:
                missing.append(name)
                continue
            got = served(entry["p"])
            same = got is not None and len(got) == len(shapes) and all(a[0] == b[0] and abs(a[1] - b[1]) < 1e-3 and abs(a[2] - b[2]) < 1e-3 for a, b in zip(got, shapes))
            if not same and name not in SERVED_DIFFERENT:
                different.append(name)
        self.assertEqual(missing, [], "built-in icons the house does not serve: add them to design/clive/house-icons.json")
        self.assertEqual(different, [], "built-in icons drawn differently from the served ones")


if __name__ == "__main__":
    unittest.main()
