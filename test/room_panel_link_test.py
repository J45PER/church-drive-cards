import asyncio
import importlib.util
import json
import pathlib
import sys
import types
import unittest
from unittest import mock

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"


def load():
    """room_panel_link.py with just enough of Home Assistant for it to import."""
    names = ("homeassistant", "homeassistant.core", "homeassistant.helpers", "homeassistant.helpers.event", "homeassistant.helpers.dispatcher", "homeassistant.helpers.aiohttp_client", "homeassistant.util", "homeassistant.util.dt", "rl_pkg", "rl_pkg.apply", "rl_pkg.const", "rl_pkg.select")
    stubs = {name: types.ModuleType(name) for name in names}
    stubs["homeassistant.core"].HomeAssistant = stubs["homeassistant.core"].Event = object
    stubs["homeassistant.core"].callback = lambda f: f
    for name in ("async_track_state_change_event", "async_track_time_interval", "async_call_later"):
        setattr(stubs["homeassistant.helpers.event"], name, lambda *a: (lambda: None))
    stubs["homeassistant.util"].dt = stubs["homeassistant.util.dt"]
    for name in ("area_registry", "device_registry", "entity_registry"):
        setattr(stubs["homeassistant.helpers"], name, mock.MagicMock())
    stubs["homeassistant.helpers.aiohttp_client"].async_get_clientsession = mock.MagicMock()
    stubs["homeassistant.helpers.dispatcher"].async_dispatcher_connect = lambda *a: (lambda: None)
    stubs["rl_pkg.apply"].members = lambda hass, entity: [entity]
    stubs["rl_pkg.const"].DOMAIN, stubs["rl_pkg.const"].SIGNAL_ACTIVE = "church_drive", "church_drive_active"
    stubs["rl_pkg.select"].SETTLE_SECONDS = 15
    stubs["rl_pkg.select"].matches = stubs["rl_pkg.select"].colour_still_on = lambda *a: True
    stubs["rl_pkg"].__path__ = [str(ROOT)]
    with mock.patch.dict(sys.modules, stubs):
        for name in ("room_panel_logic", "room_panel_link_logic", "room_panel_link"):
            spec = importlib.util.spec_from_file_location(f"rl_pkg.{name}", ROOT / f"{name}.py")
            module = importlib.util.module_from_spec(spec)
            sys.modules[spec.name] = module
            spec.loader.exec_module(module)
    return module


rl = load()
logic = sys.modules.get("rl_pkg.room_panel_logic")
NS = types.SimpleNamespace


class Panels:
    def __init__(self):
        self.panels = {}
        self.boost = None

    async def async_set_boost(self, boost):
        self.boost = boost

    async def async_set(self, panel_id, settings):
        if set(settings) == {"node"}:
            self.panels[panel_id].update(settings)
            return
        self.panels[panel_id] = {"name": settings["name"], "area": settings["area"], "colour": "Emerald", "device": settings["device"], "node": settings["node"],
                                 "items": [{"type": "slider", "name": "Lights", "lights": ["light.a"]}], "screen": {"brightness": 80, "idle_s": 60}}

    def room_scenes(self, area):
        return ["bright"]

    def listing(self):
        return {"colours": [{"name": "Emerald", "hex": "#00674F"}]}


class Link(unittest.TestCase):
    def setUp(self):
        self.calls = []

        async def call(domain, service, data, **kwargs):
            self.calls.append((domain, service, data))

        states = {"sensor.code": NS(state="482913", attributes={}), "light.a": NS(state="on", attributes={"brightness": 255})}
        entry = NS(domain="esphome", data={"device_name": "clive-panel"})
        hass = NS(data={}, states=NS(get=states.get, async_all=lambda domain: []), services=NS(async_call=call, has_service=lambda d, s: True), config_entries=NS(async_get_entry=lambda i: entry, flow=NS(async_progress_by_handler=lambda d: self.flows, async_configure=self.configure)))
        self.flows, self.added, self.states = [], [], states
        rl.dr.async_get.return_value = NS(devices={"d1": NS(id="d1", manufacturer="church_drive", model="clive_panel", config_entries={"e1"})})
        rl.er.async_get.return_value = NS(entities={"c": NS(device_id="d1", platform="esphome", original_name="Pairing code", entity_id="sensor.code")})
        rl.ar.async_get.return_value = NS(async_get_area=lambda a: NS(name="Office") if a == "office" else None)
        self.panels = Panels()
        self.link = rl.RoomPanelLink(hass, self.panels, NS(find=lambda key: (key, {"name": key.title()}), all=dict))

    async def configure(self, flow_id, data):
        self.added.append(flow_id)
        self.states["sensor.code"] = NS(state="482913", attributes={})

    def run_(self, coroutine):
        return asyncio.run(coroutine)

    def test_pairs_the_panel_showing_the_code_and_sends_it_everything(self):
        self.assertEqual(self.run_(self.link.async_pair("482 913", "", "office")), "clive_panel")
        self.assertEqual(self.panels.panels["clive_panel"]["name"], "Office panel")
        self.assertEqual([c[:2] for c in self.calls], [("esphome", "clive_panel_configure"), ("esphome", "clive_panel_state")])
        self.assertEqual(json.loads(self.calls[0][2]["payload"])["scenes"], ["Bright"])
        self.assertEqual(json.loads(self.calls[1][2]["payload"])["l"], [100])

    def test_the_scene_that_is_on_is_sent(self):
        self.run_(self.link.async_pair("482913", "", "office"))
        self.assertEqual(json.loads(self.calls[-1][2]["payload"])["scene"], "")
        self.link._library.all = lambda: {"bright": {"name": "Bright", "kind": "white"}}
        self.link._hass.data["church_drive"] = {"active": {"light.a": "bright"}, "applied_wall": {"light.a": 1.0}}
        self.run_(self.link.async_push_state("clive_panel"))
        self.assertEqual(json.loads(self.calls[-1][2]["payload"])["scene"], "Bright")

    def test_a_panel_renamed_by_new_software_is_still_reached(self):
        self.run_(self.link.async_pair("482913", "", "office"))
        self.calls.clear()
        self.link._hass.config_entries.async_get_entry("e1").data["device_name"] = "clive-panel-aed7f8"
        self.run_(self.link.async_push_state("clive_panel"))
        self.assertEqual([c[:2] for c in self.calls], [("esphome", "clive_panel_aed7f8_state")])
        self.assertEqual(self.panels.panels["clive_panel"]["node"], "clive-panel-aed7f8")

    def test_a_wrong_code_or_room_pairs_nothing(self):
        for code, area in (("111111", "office"), ("482913", "attic"), ("12", "office")):
            with self.assertRaises(ValueError):
                self.run_(self.link.async_pair(code, "", area))
        self.assertEqual((self.panels.panels, self.calls), ({}, []))

    def test_a_discovered_panel_is_added_before_looking_for_its_code(self):
        del self.states["sensor.code"]
        self.flows = [{"flow_id": "f1", "context": {"source": "zeroconf", "title_placeholders": {"name": "Clive Panel a1b2c3 (clive-panel-a1b2c3)"}}},
                      {"flow_id": "f2", "context": {"source": "zeroconf", "title_placeholders": {"name": "kettle"}}}]
        self.run_(self.link.async_pair("482913", "", "office"))
        self.assertEqual(self.added, ["f1"])

    def test_a_panel_removed_while_off_is_told_to_unpair(self):
        self.run_(self.link._tapped(NS(data={"device_id": "d1", "action": "hello", "value": "paired"}, context=None)))
        self.assertEqual([c[:2] for c in self.calls], [("esphome", "clive_panel_unpair")])

    def test_waiting_for_a_panel_never_locks_pairing(self):
        del self.states["sensor.code"]
        for _ in range(8):
            with self.assertRaises(ValueError) as refused:
                self.run_(self.link.async_pair("482913", "", "office"))
            self.assertEqual(refused.exception.code, "no_panel")

    def test_taps_are_only_taken_from_a_paired_panel(self):
        self.run_(self.link.async_pair("482913", "Desk", "office"))
        self.calls.clear()
        self.run_(self.link._tapped(NS(data={"device_id": "other", "action": "level", "card": "0", "value": "20"}, context=None)))
        self.assertEqual(self.calls, [])
        self.run_(self.link._tapped(NS(data={"device_id": "d1", "action": "level", "card": "0", "value": "20"}, context=None)))
        self.assertEqual(self.calls, [("light", "turn_on", {"entity_id": ["light.a"], "brightness_pct": 20})])


if __name__ == "__main__":
    unittest.main()
