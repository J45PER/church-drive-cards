import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "light_scenes_logic",
    pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "light_scenes_logic.py",
)
ls = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ls)


class LightScenesLogic(unittest.TestCase):
    def test_a_guessed_light_points_at_the_real_one(self):
        lights = ["light.hayley_s_bedroom_ambiance", "light.kitchen", "light.hayleys_bedroom"]
        got = ls.closest_lights("light.bedroom_ambience", lights)
        self.assertEqual(got[0], "light.hayley_s_bedroom_ambiance")
        self.assertEqual(ls.closest_lights("sensor.qqqqqqqq", lights), [])

    def test_keys_are_cleaned(self):
        self.assertEqual(ls.clean_keys([" aqua ", "aqua", "", 5, "arise", None]), ["aqua", "arise"])
        self.assertEqual(ls.clean_keys("aqua"), [])
        self.assertEqual(len(ls.clean_keys([str(i) for i in range(1000)])), ls.MAX_HIDDEN)

    def test_only_lights_count(self):
        self.assertEqual(ls.clean_entity(" Light.Hayleys_Bedroom "), "light.hayleys_bedroom")
        self.assertEqual(ls.clean_entity("switch.x"), "")
        self.assertEqual(ls.clean_entity("light."), "")
        self.assertEqual(ls.clean_entity(3), "")

    def test_the_store_drops_lights_with_nothing_hidden(self):
        got = ls.clean({"light.a": ["x"], "light.b": [], "sensor.c": ["y"], "light.d": "no"})
        self.assertEqual(got, {"light.a": ["x"]})

    def test_one_light_is_replaced_and_empty_shows_all_again(self):
        cur = {"light.a": ["x", "y"], "light.b": ["z"]}
        self.assertEqual(ls.with_light(cur, "light.a", ["q"]), {"light.a": ["q"], "light.b": ["z"]})
        self.assertEqual(ls.with_light(cur, "light.a", []), {"light.b": ["z"]})
        self.assertEqual(ls.with_light(cur, "switch.a", ["q"]), cur)
        self.assertEqual(cur, {"light.a": ["x", "y"], "light.b": ["z"]})  # not changed in place

    def test_the_scene_card_is_a_done_card_with_the_scene_key(self):
        c = ls.scene_card("cyber_fidelity", "Cyber Fidelity", ["Hayley's Bedroom Ambiance"])
        self.assertEqual(c["kind"], "done")  # so every older app still shows a receipt
        self.assertEqual((c["name"], c["detail"], c["scene_key"]), ("Cyber Fidelity", "Hayley's Bedroom Ambiance", "cyber_fidelity"))
        self.assertNotIn("icon", c)  # an icon would make the app play a light or lock motion instead
        self.assertEqual(ls.scene_card("bright", "Bright", ["A", "B"])["detail"], "A, B")
        self.assertEqual(ls.scene_card("bright", "Bright", ["A", "B", "C"])["detail"], "3 lights")
        self.assertEqual(ls.scene_card("bright", "Bright", [])["detail"], "")


if __name__ == "__main__":
    unittest.main()
