import asyncio
import importlib.util
import pathlib
import sys
import types
import unittest
from unittest import mock

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"


class Store:
    saved: dict = {}

    def __init__(self, hass, version, key):
        self.key = key

    def __class_getitem__(cls, item):
        return cls

    async def async_load(self):
        return Store.saved.get(self.key)

    async def async_save(self, data):
        Store.saved[self.key] = data


def load():
    """room_panels.py with just enough of Home Assistant for it to import."""
    stubs = {name: types.ModuleType(name) for name in ("homeassistant", "homeassistant.core", "homeassistant.helpers", "homeassistant.helpers.storage", "rp_pkg")}
    stubs["homeassistant.core"].HomeAssistant = object
    stubs["homeassistant.helpers.storage"].Store = Store
    for name in ("area_registry", "device_registry", "entity_registry"):
        setattr(stubs["homeassistant.helpers"], name, mock.MagicMock())
    stubs["rp_pkg"].__path__ = [str(ROOT)]
    with mock.patch.dict(sys.modules, stubs):
        for name in ("room_panel_logic", "room_panels"):
            spec = importlib.util.spec_from_file_location(f"rp_pkg.{name}", ROOT / f"{name}.py")
            module = importlib.util.module_from_spec(spec)
            sys.modules[spec.name] = module
            spec.loader.exec_module(module)
    return module


rp = load()


class Panels(unittest.TestCase):
    def setUp(self):
        Store.saved = {}
        self.panels = rp.RoomPanels(mock.MagicMock())
        self.panels.room = lambda area: {"suggested": [{"type": "slider", "name": area, "lights": []}]}

    def run_(self, coro):
        return asyncio.run(coro)

    def test_a_new_or_moved_panel_starts_with_its_rooms_cards(self):
        self.run_(self.panels.async_set("office", {"area": "office"}))
        self.assertEqual(self.panels.panels["office"]["items"][0]["name"], "office")
        self.run_(self.panels.async_set("office", {"items": []}))
        self.run_(self.panels.async_set("office", {"colour": "Teal"}))
        self.assertEqual(self.panels.panels["office"]["items"], [])
        self.run_(self.panels.async_set("office", {"area": "bedroom"}))
        self.assertEqual(self.panels.panels["office"]["items"][0]["name"], "bedroom")

    def test_deleting_a_colour_puts_its_panels_back_to_the_first(self):
        self.run_(self.panels.async_add_colour("Honey", "#C9922E"))
        self.run_(self.panels.async_set("office", {"colour": "Honey"}))
        self.assertEqual(self.panels.listing()["panels"][0]["colour_hex"], "#C9922E")
        self.run_(self.panels.async_delete_colour("Honey"))
        self.assertEqual(self.panels.panels["office"]["colour"], "Emerald")
        with self.assertRaises(ValueError):
            self.run_(self.panels.async_delete_colour("Emerald"))

    def test_what_is_saved_is_read_back(self):
        self.run_(self.panels.async_add_colour("Honey", "#C9922E"))
        self.run_(self.panels.async_set("office", {"name": "Office panel", "colour": "Honey"}))
        again = rp.RoomPanels(mock.MagicMock())
        self.run_(again.async_load())
        self.assertEqual((again.panels, again.colours), (self.panels.panels, self.panels.colours))


if __name__ == "__main__":
    unittest.main()
