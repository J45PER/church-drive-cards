import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "room_panel_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "room_panel_logic.py"
)
rp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rp)


def slider(name="Lights", lights=("light.a",)):
    return {"type": "slider", "name": name, "lights": list(lights)}


class Cards(unittest.TestCase):
    def test_a_slider_takes_one_row_and_a_card_two(self):
        items = [slider(), slider("Desk"), {"type": "airer"}]
        self.assertEqual(rp.pages(items), [items])

    def test_a_fifth_row_starts_a_new_page_and_a_card_is_not_split(self):
        items = [slider(), slider(), slider(), {"type": "airer"}]
        self.assertEqual(rp.pages(items), [items[:3], items[3:]])
        self.assertEqual(rp.pages([]), [[]])

    def test_nonsense_is_dropped(self):
        got = rp.clean_items([{"type": "slider", "lights": ["light.a", "switch.b", 3, "light.a"]}, {"type": "fan"},
                              {"type": "fan", "entity": "light.a"}, {"type": "airer"}, {"type": "airer"}, {"type": "x"}, None])
        self.assertEqual(got, [slider(), {"type": "airer"}])

    def test_not_a_list_keeps_what_there_was(self):
        self.assertEqual(rp.clean_items(None, [slider()]), [slider()])
        self.assertEqual(rp.clean_items([], [slider()]), [])


class Screen(unittest.TestCase):
    def test_values_are_held_to_what_the_panel_offers(self):
        s = rp.clean_screen({"brightness": 500, "idle_s": 45, "night_from": "9:05", "night_to": "99:00"})
        self.assertEqual((s["brightness"], s["idle_s"], s["night_from"], s["night_to"]), (100, 60, "09:05", "07:00"))
        self.assertEqual(rp.clean_screen({"brightness": float("nan")})["brightness"], 80)


class Colours(unittest.TestCase):
    def test_the_list_starts_with_the_built_in_ones(self):
        self.assertEqual(rp.colour_list([])[0], {"name": "Emerald", "hex": "#00674F", "builtin": True})

    def test_a_new_colour_is_named_and_saved(self):
        got = rp.add_colour([], " Honey ", "#c9922e")
        self.assertEqual(got, [{"name": "Honey", "hex": "#C9922E"}])
        self.assertEqual(rp.hex_of("Honey", got), "#C9922E")
        self.assertEqual(rp.hex_of("Gone", got), "#00674F")

    def test_bad_names_and_colours_are_refused(self):
        for name, value in (("", "#000000"), ("emerald", "#000000"), ("Ok", "red")):
            with self.assertRaises(ValueError):
                rp.add_colour([], name, value)


class Scenes(unittest.TestCase):
    def test_nine_at_most_and_never_none(self):
        self.assertEqual(rp.clean_scenes([]), rp.DEFAULT_SCENES)
        self.assertEqual(rp.clean_scenes(["relax", "relax", "No!", "bright"]), ["relax", "bright"])
        self.assertEqual(len(rp.clean_scenes([f"s{i}" for i in range(20)])), 9)
        self.assertEqual(rp.clean_scenes(None, ["relax"]), ["relax"])


class Rooms(unittest.TestCase):
    def light(self, entity, members=None):
        return {"entity": entity, "name": entity.split(".")[1].title(), "members": members}

    def test_zones_become_sliders_and_the_whole_room_group_does_not(self):
        lights = [self.light("light.a"), self.light("light.b"), self.light("light.main", ["light.a"]),
                  self.light("light.room", ["light.a", "light.b"])]
        self.assertEqual(rp.suggest_items(lights, False), [slider("Main", ["light.main"])])

    def test_a_room_without_zones_has_one_slider_and_the_airer(self):
        lights = [self.light("light.a"), self.light("light.b")]
        self.assertEqual(rp.suggest_items(lights, True), [slider("Lights", ["light.a", "light.b"]), {"type": "airer"}])
        self.assertEqual(rp.suggest_items([], False), [])


class Records(unittest.TestCase):
    def test_a_change_keeps_the_other_fields(self):
        first = rp.clean_panel({"name": "Office panel", "area": "office", "items": [slider()]})
        second = rp.clean_panel({"colour": "Teal", "screen": {"brightness": 40}}, first)
        self.assertEqual((second["name"], second["area"], second["colour"], second["items"]), ("Office panel", "office", "Teal", [slider()]))
        self.assertEqual(second["screen"]["brightness"], 40)
        self.assertTrue(second["ask_normal_rate"])


class Health(unittest.TestCase):
    def test_which_devices_get_a_line(self):
        kind = rp.device_kind
        self.assertEqual(kind({"ping"}, "1.1.1.1", ""), "ping")
        self.assertEqual(kind({"upnp"}, "Office Eero", "eero Pro 6"), "router")
        self.assertEqual(kind({"hue"}, "Hue Bridge", "Hue Bridge"), "hub")
        self.assertEqual(kind({"overkiz"}, "Somfy Hub", "TaHoma Switch Sc"), "hub")
        self.assertIsNone(kind({"hassio"}, "Govee to MQTT Bridge", "Home Assistant App"))
        self.assertIsNone(kind({"hue"}, "Desk Left", "Hue color lamp"))

    def test_speed(self):
        self.assertEqual(rp.speed_text("512.4", "51.8"), "512↓ 52↑ Mbps")
        self.assertEqual(rp.speed_text("unknown", None), "")

    def test_a_device_card_keeps_its_device_and_software(self):
        record = rp.clean_panel({"items": [{"type": "device", "entity": "0abe493941d2"}], "speaks": 2})
        self.assertEqual(record["items"], [{"type": "device", "entity": "0abe493941d2"}])
        self.assertEqual(rp.clean_panel({}, record)["speaks"], 2)
        self.assertEqual(rp.clean_panel({"speaks": 0}, record).get("speaks"), None)

if __name__ == "__main__":
    unittest.main()
