import asyncio
import importlib.util
import pathlib
import sys
import types
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
ha = types.ModuleType("homeassistant"); core = types.ModuleType("homeassistant.core"); helpers = types.ModuleType("homeassistant.helpers"); storage = types.ModuleType("homeassistant.helpers.storage")
core.HomeAssistant = object


class FakeStore:
    def __init__(self, hass, version, key):
        self.saved = None

    async def async_load(self):
        return self.saved

    async def async_save(self, data):
        self.saved = {"groups": dict(data["groups"])}


storage.Store = FakeStore
for name, mod in (("homeassistant", ha), ("homeassistant.core", core), ("homeassistant.helpers", helpers), ("homeassistant.helpers.storage", storage)):
    sys.modules.setdefault(name, mod)
spec = importlib.util.spec_from_file_location("brand_groups", base / "brand_groups.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
m.Store = FakeStore  # another test may have registered its own stand-in first
run = asyncio.run


class Labels(unittest.TestCase):
    def test_a_group_name_is_tidied_and_must_be_plain(self):
        self.assertEqual(m.clean_label("  Smart   plugs "), "Smart plugs")
        self.assertEqual(m.clean_label("Ben & Jerry's"), "Ben & Jerry's")
        self.assertEqual(m.clean_label("Doors, windows & blinds"), "Doors, windows & blinds")
        for bad in ("", "   ", None, 5, "<b>x</b>", "x" * 41, "-start", "a\nb<"):
            self.assertIsNone(m.clean_label(bad), bad)

    def test_only_brand_icon_names_are_accepted(self):
        self.assertTrue(m.valid_name("phu:hue-classic-bulb"))
        for ok in ("phu:ARD", "phu:TF1_Series_Films", "phu:devicesPlug", "phu:Hydro-Québec", "phu:maxxair-fan.delux-open"):
            self.assertTrue(m.valid_name(ok), ok)
        for bad in ("hue-bulb", "mdi:home", "phu:", "phu:Bad Name", "phu:../x", None, 3):
            self.assertFalse(m.valid_name(bad), bad)


class Store(unittest.TestCase):
    def test_moving_an_icon_is_kept_and_putting_it_back_removes_it(self):
        g = m.BrandGroups(object())
        run(g.async_set("phu:hue-a", "Lights"))
        self.assertEqual(g.data, {"phu:hue-a": "Lights"})
        h = m.BrandGroups(object()); h._store = g._store
        run(h.async_load())
        self.assertEqual(h.data, {"phu:hue-a": "Lights"})
        run(g.async_set("phu:hue-a", None))
        self.assertEqual(g.data, {})

    def test_unreadable_saved_entries_are_dropped_on_load(self):
        g = m.BrandGroups(object()); g._store.saved = {"groups": {"phu:ok": "Fine", "bad": "x", "phu:b": "<x>"}}
        run(g.async_load())
        self.assertEqual(g.data, {"phu:ok": "Fine"})

    def test_there_is_a_limit(self):
        g = m.BrandGroups(object()); g.data = {f"phu:a{i}": "G" for i in range(m.MAX_ASSIGNED)}
        with self.assertRaises(ValueError):
            run(g.async_set("phu:new", "G"))
        run(g.async_set("phu:a1", "H"))  # moving one that is already moved is fine

    def test_several_icons_move_with_one_save_and_back_again(self):
        g = m.BrandGroups(object())
        self.assertEqual(run(g.async_set_many(["phu:a", "phu:b", "phu:a"], "Lights")), 2)
        self.assertEqual(g.data, {"phu:a": "Lights", "phu:b": "Lights"})
        run(g.async_set_many(["phu:a"], None))
        self.assertEqual(g.data, {"phu:b": "Lights"})

    def test_many_at_once_still_respect_the_limit(self):
        g = m.BrandGroups(object()); g.data = {f"phu:a{i}": "G" for i in range(m.MAX_ASSIGNED - 1)}
        with self.assertRaises(ValueError):
            run(g.async_set_many(["phu:x", "phu:y"], "G"))
