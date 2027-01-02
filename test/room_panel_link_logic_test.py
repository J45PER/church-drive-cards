import importlib.util
import json
import pathlib
import unittest

PATH = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "room_panel_link_logic.py"
spec = importlib.util.spec_from_file_location("room_panel_link_logic", PATH)
link = importlib.util.module_from_spec(spec)
spec.loader.exec_module(link)

RECORD = {
    "name": "Office panel",
    "items": [
        {"type": "slider", "name": "Main lights", "lights": ["light.ceiling", "light.tall"]},
        {"type": "fan", "entity": "fan.x"},
        {"type": "slider", "name": "Desk", "lights": ["light.desk"]},
        {"type": "airer"},
    ],
    "screen": {"brightness": 80, "idle_s": 60},
}
HOUSE = {
    "light.ceiling": ("on", {"brightness": 128}),
    "light.tall": ("off", {}),
    "light.desk": ("off", {}),
    "sensor.in": ("16.84", {}),
    "climate.up": ("heat", {"temperature": 18.0, "hvac_action": "heating"}),
    "weather.home": ("cloudy", {"temperature": 8.4}),
    "switch.airer": ("on", {}),
}
ENTITIES = ("sensor.in", "climate.up", "weather.home", "switch.airer")


class Codes(unittest.TestCase):
    def test_six_digits_only(self):
        self.assertEqual(link.valid_code("482 913"), "482913")
        self.assertEqual(link.valid_code("p48 291"), "P48291")
        for bad in ("48291", "4829134", "48a913", None, "４８２９１３", "S48291", "P4829", "PP8291"):
            self.assertIsNone(link.valid_code(bad))

    def test_exactly_one_panel_must_show_it(self):
        self.assertEqual(link.match("123456", {"a": "123456", "b": "654321", "c": ""}), "a")
        self.assertIsNone(link.match("123456", {"a": "123456", "b": "123456"}))
        self.assertIsNone(link.match("000000", {"a": "123456"}))

    def test_wrong_guesses_lock(self):
        guesses = link.Guesses()
        for _ in range(link.MAX_WRONG - 1):
            guesses.missed(100)
        self.assertFalse(guesses.locked(100))
        guesses.missed(100)
        self.assertTrue(guesses.locked(100 + link.LOCK_SECONDS - 1))
        self.assertFalse(guesses.locked(100 + link.LOCK_SECONDS))


class Sent(unittest.TestCase):
    def test_config_leaves_out_cards_the_panel_cannot_draw(self):
        sent = link.config(RECORD, "#00674F", ["Bright"])
        self.assertEqual(sent["cards"], [{"k": "s", "n": "Main lights"}, {"k": "s", "n": "Desk"}, {"k": "a", "n": "Airer"}])
        self.assertEqual((sent["colour"], sent["scenes"], sent["screen"]), ("#00674F", ["Bright"], {"b": 80, "idle": 60, "night": True, "from": "22:00", "to": "07:00"}))
        self.assertNotIn("light.", link.compact(sent))

    def test_state(self):
        self.assertEqual(link.state(RECORD, HOUSE.get, *ENTITIES),
                         {"l": [50, 0, 1], "on": True, "in": "16.8", "set": "18", "heat": "heating", "out": "8", "sky": "cloudy"})

    def test_state_with_nothing_available(self):
        got = link.state(RECORD, {}.get, *ENTITIES)
        self.assertEqual(got, {"l": [0, 0, 0], "on": False, "in": "", "set": "", "heat": "idle", "out": "", "sky": ""})
        json.loads(link.compact(got))

    def test_watched(self):
        self.assertEqual(link.watched(RECORD, *ENTITIES), ["light.ceiling", "light.tall", "light.desk", "sensor.in", "climate.up", "weather.home", "switch.airer"])


class Extras(unittest.TestCase):
    def test_screen_change(self):
        self.assertEqual(link.screen_change("b:70"), {"brightness": 70.0})
        self.assertEqual(link.screen_change("idle:300"), {"idle_s": 300})
        self.assertEqual(link.screen_change("night:0"), {"night_dim": False})
        self.assertEqual(link.screen_change("from:21:00"), {"night_from": "21:00"})
        self.assertEqual(link.screen_change("b:x"), {})

    def test_notes(self):
        got = link.notes(RECORD, HOUSE.get, "Office", "sensor.in", "climate.up", "switch.airer", True, "11:10")
        self.assertEqual([(n["i"], n["a"]) for n in got], [("airer", "Stop"), ("lights", "Turn off"), ("cold", "")])
        self.assertEqual(link.notes({**RECORD, "alerts": {"airer": False, "lights": False, "cold": False}}, HOUSE.get, "Office", "sensor.in", "climate.up", "switch.airer", True, ""), [])

    def test_airer_on_the_normal_rate(self):
        status = {"settings": {"cheap": True, "minutes": 60}, "cheap": {"known": True, "on": False, "start": "c", "rate_p": 24.6}, "next": {"answered": 60, "time": "00:30"}}
        got = link.air(status, False, str)
        self.assertEqual((got["line"], got["tonight"], got["dear"], got["cheap_at"], got["rate"], got["mins"]), ("Starts at 00:30", True, True, "c", "25p", 60))


class Tapped(unittest.TestCase):
    def act(self, **data):
        return link.actions(RECORD, data, ["Bright"], "switch.airer")

    def test_slider(self):
        self.assertEqual(self.act(action="level", card="0", value="40"), [("light", "turn_on", {"entity_id": ["light.ceiling", "light.tall"], "brightness_pct": 40})])
        self.assertEqual(self.act(action="level", card="1", value="0"), [("light", "turn_off", {"entity_id": ["light.desk"]})])

    def test_nonsense_does_nothing(self):
        for data in ({"action": "level", "card": "2", "value": "40"}, {"action": "level", "card": "9", "value": "1"}, {"action": "level", "card": "x", "value": "1"},
                     {"action": "scene", "value": "Nope"}, {"action": "unlock"}, {}):
            self.assertEqual(self.act(**data), [], data)

    def test_buttons(self):
        every = ["light.ceiling", "light.tall", "light.desk"]
        self.assertEqual(self.act(action="toggle_all", value="off"), [("light", "turn_off", {"entity_id": every})])
        self.assertEqual(self.act(action="scene", value="Bright"), [("church_drive", "apply_scene", {"entity_id": every, "scene": "Bright"})])
        self.assertEqual(self.act(action="airer_stop"), [("switch", "turn_off", {"entity_id": "switch.airer"})])


class Newer(unittest.TestCase):
    ITEMS = [{"type": "slider", "name": "Desk", "lights": ["light.desk"]}, {"type": "climate", "entity": "climate.up"}, {"type": "device", "entity": "abc12345"}]
    LOOKS = {"climate.up": {"name": "Upstairs"}, "abc12345": {"name": "Hue Bridge", "icon": "hue"}}

    def record(self, speaks):
        return {**RECORD, "items": self.ITEMS, "speaks": speaks}

    def test_older_software_is_only_sent_what_it_can_draw(self):
        self.assertEqual([c["k"] for c in link.config(self.record(0), "#000000", [], self.LOOKS)["cards"]], ["s"])
        sent = link.config(self.record(2), "#000000", [], self.LOOKS)["cards"]
        self.assertEqual(sent[1:], [{"k": "h", "n": "Upstairs"}, {"k": "d", "n": "Hue Bridge", "i": "hue"}])

    def test_thermostat_and_device_figures(self):
        house = {"climate.up": ("heat", {"current_temperature": 17.7, "temperature": 17, "hvac_action": "idle", "preset_mode": "none"})}
        out = link.state(self.record(2), house.get, "", "", "", "", {"abc12345": {"d": "6.7", "on": True}})
        self.assertEqual(out["x"], [None, {"line": "17.7° now · Idle", "set": "17", "mode": "heat"}, {"d": "6.7", "on": True}])
        self.assertEqual(out["l"], [0, 0, 0])

    def test_thermostat_buttons(self):
        def act(value, card="1"):
            return link.actions(self.record(2), {"action": "heat", "card": card, "value": value}, [], "switch.airer")

        self.assertEqual(act("set:17.5"), [("climate", "set_temperature", {"entity_id": "climate.up", "temperature": 17.5})])
        self.assertEqual(act("eco")[1], ("climate", "set_preset_mode", {"entity_id": "climate.up", "preset_mode": "eco"}))
        self.assertEqual(act("off"), [("climate", "set_hvac_mode", {"entity_id": "climate.up", "hvac_mode": "off"})])
        self.assertEqual(act("set:90"), [])
        self.assertEqual(act("off", "0"), [])

class SceneOn(unittest.TestCase):
    def test_the_latest_scene_on_the_rooms_lights(self):
        groups = {"light.office": ["light.a", "light.b"], "light.lounge": ["light.z"]}
        active = {"light.a": "relax", "light.office": "bright", "light.lounge": "rest"}
        when = {"light.a": 10.0, "light.office": 20.0, "light.lounge": 30.0}
        self.assertEqual(link.last_scene(["light.a", "light.b"], groups, active, when), ("bright", 20.0))
        self.assertIsNone(link.last_scene(["light.c"], groups, active, when))


if __name__ == "__main__":
    unittest.main()
