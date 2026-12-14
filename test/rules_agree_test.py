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
        src, h = kt("LiveRules.kt"), RULES["device_health"]
        num = lambda n: int(re.search(rf"var {n} = (\d+)", src).group(1))
        self.assertEqual((num("batteryLow"), num("batteryCritical")), (h["battery"]["low"], h["battery"]["critical"]))
        self.assertEqual((num("filterLow"), num("filterCritical")), (h["filter"]["low"], h["filter"]["critical"]))
        self.assertIn(f'hideLabel = "{h["hide_label"]}"', src)
        self.assertIn(f'confirmedOffLabel = "{h["confirmed_off_label"]}"', src)
        self.assertIn(f'leftOutPlatforms: Set<String> = setOf({", ".join(chr(34) + p + chr(34) for p in h["left_out_platforms"])})', src)

    def test_ramp(self):
        src, r = kt("LiveRules.kt"), RULES["device_health"]["ramp"]
        for name, key in (("redAtShare", "red_at_share"), ("warnSeverity", "warn_severity"), ("saturation", "saturation"), ("lightness", "lightness")):
            m = re.search(rf"var {name} = ([0-9.]+)f", src)
            self.assertEqual(float(m.group(1)), r[key], name)
        self.assertEqual(int(re.search(r"var fineFromPercent = (\d+)", src).group(1)), r["fine_from_percent"])
        self.assertEqual(int(re.search(r"var worstAtPercent = (\d+)", src).group(1)), r["worst_at_percent"])

    def test_score(self):
        src, sc = kt("LiveRules.kt"), RULES["device_health"]["score"]
        for name, key in (("scoreCapAboveLowest", "cap_above_lowest"), ("scoreStaleCap", "stale_cap")):
            self.assertEqual(int(re.search(rf"var {name} = (\d+)", src).group(1)), sc[key], name)
        for name, key in (("heardFullHours", "full"), ("heardHalfHours", "half"), ("heardZeroHours", "zero")):
            self.assertEqual(int(re.search(rf"var {name} = (\d+)", src).group(1)), sc["heard_hours"][key], name)
        for name, key in (("noReadingsFine", "fine"), ("noReadingsWarn", "warn"), ("noReadingsBad", "bad")):
            self.assertEqual(int(re.search(rf"var {name} = (\d+)", src).group(1)), sc["no_readings"][key], name)
        for name, key in (("dbmNothing", "dbm_nothing"), ("dbmFull", "dbm_full"), ("linkQualityMax", "linkquality_max")):
            self.assertEqual(int(re.search(rf"var {name} = (-?\d+)", src).group(1)), sc["signal"][key], name)
        weights = re.search(r"var scoreWeights: Map<String, Int> = mapOf\(([^)]*)\)", src).group(1)
        self.assertEqual({k: int(v) for k, v in re.findall(r'"(\w+)" to (\d+)', weights)}, sc["weights"])

    def test_entity_icon_prefixes(self):
        src = kt("LiveRules.kt")
        listed = re.search(r"var entityIconPrefixes: List<String> = listOf\(([^)]*)\)", src).group(1)
        self.assertEqual(re.findall(r'"([^"]+)"', listed), RULES["device_icons"]["entity_icon_prefixes"])

    def test_car_platforms(self):
        cars = re.search(r"var carPlatforms: Set<String> = setOf\(([^)]*)\)", kt("LiveRules.kt")).group(1)
        self.assertEqual(re.findall(r'"([^"]+)"', cars), RULES["device_health"]["car_platforms"])

    def test_icons(self):
        src, d = kt("LiveRules.kt"), RULES["device_icons"]
        for m in d["models"]:
            self.assertIn(f'"{m["model_has"]}" to "{m["icon"]}"', src)
        for key, name in (("filter_icon", "filterIcon"), ("plain_light_icon", "plainLightIcon"), ("battery_icon", "batteryIcon")):
            self.assertIn(f'var {name} = "{d[key]}"', src)
        block = src[src.index("DEFAULT_KINDS = listOf("):]
        rows = re.findall(r'KindRule\("(\w+)", (setOf\(([^)]*)\)|emptySet\(\)), "([^"]+)"', block)
        got = [(dom, re.findall(r'"([^"]+)"', cl), icon) for dom, _, cl, icon in rows]
        want = [(k["domain"], k.get("classes", []), k["icon"]) for k in d["kinds"]]
        self.assertEqual(got, want)


if __name__ == "__main__":
    unittest.main()
