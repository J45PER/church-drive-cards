"""A scene's chosen look (icon, and a white or black icon colour) in the library, against a pretend Home Assistant."""
import asyncio
import importlib
import pathlib
import sys
import types
import unittest

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"


def _install():
    def mod(name, **attrs):
        m = types.ModuleType(name)
        m.__dict__.update(attrs)
        sys.modules[name] = m
        return m

    class Store:
        saved = None

        def __init__(self, *a, **k):
            pass

        def __class_getitem__(cls, item):
            return cls

        async def async_load(self):
            return None

        async def async_save(self, data):
            Store.saved = data

    mod("homeassistant")
    mod("homeassistant.core", HomeAssistant=object, callback=lambda f: f)
    helpers = mod("homeassistant.helpers")
    helpers.storage = mod("homeassistant.helpers.storage", Store=Store)
    pkg = types.ModuleType("church_drive")
    pkg.__path__ = [str(ROOT)]
    sys.modules["church_drive"] = pkg
    return importlib.import_module("church_drive.library"), Store


lib, Store = _install()


def run(c):
    return asyncio.run(c)


class Looks(unittest.TestCase):
    def test_a_look_is_cleaned(self):
        out = lib.clean_looks({"bright": {"icon": " CD:Moon ", "ink": "black"}, "x": {"icon": "no spaces allowed", "ink": "red"}, "y": 5})
        self.assertEqual(out, {"bright": {"icon": "cd:moon", "ink": "black"}})
        self.assertEqual(lib.clean_looks(None), {})

    def test_a_built_in_scene_can_have_its_icon_and_ink_chosen_and_put_back(self):
        async def go():
            library = lib.Library(object())
            await library.async_load()
            look = await library.async_set_look("bright", "cd:sun", "black")
            self.assertEqual(look, {"icon": "cd:sun", "ink": "black"})
            bright = next(s for s in library.as_list() if s["key"] == "bright")
            self.assertEqual((bright["icon"], bright["look_icon"], bright["ink"]), ("cd:sun", "cd:sun", "black"))
            self.assertEqual(Store.saved["looks"], {"bright": {"icon": "cd:sun", "ink": "black"}})
            await library.async_set_look("bright", None, None)  # back to default
            bright = next(s for s in library.as_list() if s["key"] == "bright")
            self.assertNotIn("ink", bright)
            self.assertNotIn("look_icon", bright)
            self.assertEqual(Store.saved["looks"], {})
            with self.assertRaises(ValueError):
                await library.async_set_look("nope", "cd:sun", None)
        run(go())

    def test_a_custom_scene_keeps_its_own_icon_and_ink(self):
        async def go():
            library = lib.Library(object())
            await library.async_load()
            key = await library.async_save_scene({"name": "Late glow", "kind": "colour", "colors": ["#ff8a2b"], "brightness": 25, "icon": "cd:moon", "ink": "white"})
            scene = next(s for s in library.as_list() if s["key"] == key)
            self.assertEqual((scene["icon"], scene["look_icon"], scene["ink"]), ("cd:moon", "cd:moon", "white"))
        run(go())


if __name__ == "__main__":
    unittest.main()
