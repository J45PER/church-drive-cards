"""The served rules (design/clive/rules.json) and the apps' compiled-in rules must say the same (docs/DATA-DRIVEN-APPS.md, phase 2).

Until the apps read the served file, the Kotlin constants and lists are the only copy; after, the built-in copy is the asset below. Either way this fails
when one side changes without the other."""

import json
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
UI = ROOT / "companion" / "android" / "core" / "src" / "main" / "java" / "com" / "churchdrive" / "app" / "ui"
RULES = json.loads((ROOT / "design" / "clive" / "rules.json").read_text())


def kt(name):
    return (UI / name).read_text()


class Served(unittest.TestCase):
    def test_served_and_built_in_copies_match_the_design_file(self):
        want = json.dumps(RULES, indent=1) + "\n"
        self.assertEqual((ROOT / "custom_components/church_drive/frontend/clive/rules.json").read_text(), want)
        self.assertEqual((ROOT / "companion/android/core/src/main/assets/clive-rules.json").read_text(), want)

    def test_every_kind_rule_has_a_domain_and_an_icon(self):
        for k in RULES["device_icons"]["kinds"]:
            self.assertTrue(k["domain"] and k["icon"], k)


class KotlinAgrees(unittest.TestCase):
    def test_health_numbers(self):
        src, h = kt("DeviceHealthData.kt"), RULES["device_health"]
        num = lambda n: int(re.search(rf"const val {n} = (\d+)", src).group(1))
        self.assertEqual((num("BATTERY_LOW"), num("BATTERY_CRITICAL")), (h["battery"]["low"], h["battery"]["critical"]))
        self.assertEqual((num("FILTER_LOW"), num("FILTER_CRITICAL")), (h["filter"]["low"], h["filter"]["critical"]))
        self.assertIn(f'HIDE_FROM_HEALTH_LABEL = "{h["hide_label"]}"', src)
        self.assertIn(f'CONFIRMED_OFF_LABEL = "{h["confirmed_off_label"]}"', src)

    def test_ramp(self):
        src, r = kt("HealthRamp.kt"), RULES["device_health"]["ramp"]
        self.assertIn(f"RED_AT_SHARE = {r['red_at_share']}f", src)
        self.assertIn(f"(80 - percent) / 65f", src)  # fine_from 80, worst_at 15 -> span 65
        self.assertEqual((r["fine_from_percent"], r["fine_from_percent"] - r["worst_at_percent"]), (80, 65))
        self.assertIn(f"HealthLevel.Warn -> {r['warn_severity']}f", src)
        self.assertIn(f"{r['saturation']:.2f}f, {r['lightness']}f", src)

    def test_car_platforms(self):
        src = (UI / "EnergyKit.kt").read_text()
        cars = re.search(r"val CAR_PLATFORMS = setOf\(([^)]*)\)", src).group(1)
        self.assertEqual(re.findall(r'"([^"]+)"', cars), RULES["device_health"]["car_platforms"])

    def test_icons(self):
        src, d = kt("DeviceIcons.kt"), RULES["device_icons"]
        for m in d["models"]:
            self.assertIn(f'"{m["model_has"]}" to "{m["icon"]}"', src)
        icons_in_kt = re.findall(r'"((?:cd|mdi):[a-z0-9-]+)"', src)
        wanted = [k["icon"] for k in d["kinds"]] + [d["filter_icon"], d["plain_light_icon"], d["battery_icon"]]
        self.assertEqual(sorted(set(icons_in_kt)), sorted(set(wanted)))
        # the order of kinds is the order the code tries them
        order = [i for i in re.findall(r'-> "((?:cd|mdi):[a-z0-9-]+)"', src)]
        self.assertEqual(order, [k["icon"] for k in d["kinds"]])


if __name__ == "__main__":
    unittest.main()
