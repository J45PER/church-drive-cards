import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "sensor_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "sensor_logic.py"
)
sl = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sl)

CLOAK = {"sensor": "binary_sensor.cloakroom_presence", "lights": ["light.cloakroom"], "name": "Cloakroom"}


class Clean(unittest.TestCase):
    def test_a_plain_one_has_the_cloakrooms_defaults(self):
        item = sl.clean_sensor(CLOAK)
        self.assertEqual((item["on_action"], item["off_action"], item["off_delay"]), ("on", "off", 60))
        self.assertTrue(item["enabled"])
        self.assertEqual(len(item["id"]), 8)

    def test_it_needs_a_sensor_and_a_light(self):
        with self.assertRaises(ValueError):
            sl.clean_sensor({"sensor": "light.x", "lights": ["light.a"]})
        with self.assertRaises(ValueError):
            sl.clean_sensor({"sensor": "binary_sensor.a", "lights": ["switch.a"]})

    def test_a_scene_needs_its_name(self):
        with self.assertRaises(ValueError):
            sl.clean_sensor({**CLOAK, "on_action": "scene"})
        self.assertEqual(sl.clean_sensor({**CLOAK, "on_action": "scene", "scene": "relax"})["scene"], "relax")

    def test_numbers_are_kept_in_range(self):
        item = sl.clean_sensor({**CLOAK, "off_delay": 0, "dim_pct": 500, "dark_lux": "40"})
        self.assertEqual((item["off_delay"], item["dim_pct"], item["dark_lux"]), (1, 100, 40))
        self.assertEqual(sl.clean_sensor({**CLOAK, "off_delay": 7200})["off_delay"], 3600)
        self.assertEqual(sl.clean_sensor({**CLOAK, "off_delay": 1})["off_delay"], 1)

    def test_a_change_keeps_what_wasnt_sent_and_the_id(self):
        old = sl.clean_sensor({**CLOAK, "off_delay": 120})
        new = sl.clean_sensor({"only_dark": True}, old)
        self.assertEqual((new["id"], new["off_delay"], new["only_dark"], new["lights"]), (old["id"], 120, True, ["light.cloakroom"]))

    def test_a_bad_stored_one_is_dropped_alone(self):
        good = sl.clean_sensor(CLOAK)
        kept = sl.clean_sensors([good, {"sensor": "nope"}, "junk"])
        self.assertEqual(list(kept), [good["id"]])


class Window(unittest.TestCase):
    def test_no_window_is_always(self):
        self.assertTrue(sl.in_window(3 * 60, None))

    def test_a_window_past_midnight(self):
        w = {"start": "22:00", "end": "06:00"}
        for minutes, expected in ((23 * 60, True), (2 * 60, True), (6 * 60, False), (12 * 60, False), (22 * 60, True)):
            self.assertEqual(sl.in_window(minutes, w), expected, minutes)

    def test_a_window_in_a_day(self):
        w = {"start": "08:00", "end": "18:00"}
        self.assertTrue(sl.in_window(9 * 60, w))
        self.assertFalse(sl.in_window(19 * 60, w))

    def test_bad_windows_are_ignored(self):
        self.assertIsNone(sl.clean_window({"start": "25:00", "end": "06:00"}))
        self.assertIsNone(sl.clean_window({"start": "06:00", "end": "06:00"}))


class Dark(unittest.TestCase):
    def test_the_light_level_decides_when_there_is_a_reading(self):
        item = sl.clean_sensor({**CLOAK, "only_dark": True, "lux_sensor": "sensor.l", "dark_lux": 30})
        self.assertTrue(sl.is_dark(item, 10, sun_down=False))
        self.assertFalse(sl.is_dark(item, 200, sun_down=True))

    def test_the_sun_decides_without_a_reading(self):
        item = sl.clean_sensor({**CLOAK, "only_dark": True})
        self.assertTrue(sl.is_dark(item, None, sun_down=True))
        self.assertFalse(sl.is_dark(item, 5, sun_down=False))

    def test_someone_there_acts_only_when_allowed(self):
        item = sl.clean_sensor({**CLOAK, "only_dark": True, "window": {"start": "22:00", "end": "06:00"}})
        self.assertTrue(sl.should_act_on_presence(item, 23 * 60, None, True))
        self.assertFalse(sl.should_act_on_presence(item, 23 * 60, None, False))
        self.assertFalse(sl.should_act_on_presence(item, 12 * 60, None, True))
        self.assertFalse(sl.should_act_on_presence({**item, "enabled": False}, 23 * 60, None, True))
        self.assertFalse(sl.should_act_on_presence({**item, "on_action": "none"}, 23 * 60, None, True))


class Slots(unittest.TestCase):
    SLOTS = [
        {"start": "07:00", "end": "18:00", "on_action": "on", "pct": 100},
        {"start": "18:00", "end": "23:00", "on_action": "scene", "scene": "relax"},
        {"start": "23:00", "end": "07:00", "on_action": "on", "pct": 10},
    ]

    def test_a_slot_needs_its_times_and_a_scene_needs_its_name(self):
        item = sl.clean_sensor({**CLOAK, "slots": [*self.SLOTS, {"start": "09:00", "end": "09:00"}, {"start": "08:00", "end": "09:00", "on_action": "scene"}, "junk"]})
        self.assertEqual(len(item["slots"]), 3)
        self.assertEqual(item["slots"][1]["scene"], "relax")
        self.assertEqual(item["slots"][0]["pct"], 100)

    def test_no_more_than_six_are_kept(self):
        many = [{"start": f"{h:02d}:00", "end": f"{h:02d}:30", "on_action": "on"} for h in range(10)]
        self.assertEqual(len(sl.clean_sensor({**CLOAK, "slots": many})["slots"]), 6)

    def test_the_slot_that_covers_the_time_decides(self):
        item = sl.clean_sensor({**CLOAK, "slots": self.SLOTS})
        self.assertEqual(sl.pick_look(item, 12 * 60), {"on_action": "on", "scene": "", "pct": 100})
        self.assertEqual(sl.pick_look(item, 20 * 60)["scene"], "relax")
        self.assertEqual(sl.pick_look(item, 2 * 60)["pct"], 10)

    def test_a_time_no_slot_covers_uses_the_sensors_own_look(self):
        item = sl.clean_sensor({**CLOAK, "pct": 40, "slots": [{"start": "18:00", "end": "23:00", "on_action": "scene", "scene": "relax"}]})
        self.assertEqual(sl.pick_look(item, 9 * 60), {"on_action": "on", "scene": "", "pct": 40})

    def test_a_slot_that_does_nothing_stops_the_light_coming_on(self):
        item = sl.clean_sensor({**CLOAK, "slots": [{"start": "09:00", "end": "17:00", "on_action": "none"}]})
        self.assertFalse(sl.should_act_on_presence(item, 12 * 60, None, False))
        self.assertTrue(sl.should_act_on_presence(item, 20 * 60, None, False))

    def test_the_summary_counts_the_slots(self):
        item = sl.clean_sensor({**CLOAK, "slots": self.SLOTS})
        self.assertIn("3 time slots", sl.summary(item))
        self.assertIn("1 time slot", sl.summary(sl.clean_sensor({**CLOAK, "slots": self.SLOTS[:1]})))


class Words(unittest.TestCase):
    def test_the_summary(self):
        item = sl.clean_sensor(CLOAK)
        self.assertEqual(sl.summary(item), "Light follows presence · off after 1 min")
        dark = sl.clean_sensor({**CLOAK, "only_dark": True, "off_action": "dim", "off_delay": 90})
        self.assertEqual(sl.summary(dark), "Light follows presence · dims to 20% after 1 min 30 s · when it's dark")
        self.assertTrue(sl.summary({**item, "enabled": False}).startswith("Off · "))



class Snapshot(unittest.TestCase):
    # The Garden zone is the patio light strip and the Outside spotlight.
    MEMBERS = {"light.garden": ["light.patio_light_strip", "light.outside"], "light.patio_ambience": ["light.patio_light_strip"]}

    def test_a_zone_is_replaced_by_its_own_lights(self):
        self.assertEqual(sl.expand_lights(["light.garden"], self.MEMBERS), ["light.patio_light_strip", "light.outside"])
        self.assertEqual(sl.expand_lights(["light.entrance"], self.MEMBERS), ["light.entrance"])

    def test_no_repeats_and_no_loop(self):
        got = sl.expand_lights(["light.a", "light.b"], {"light.a": ["light.x", "light.b"], "light.b": ["light.a"]})
        self.assertEqual(len(got), len(set(got)))

    def test_what_is_kept_of_a_light(self):
        self.assertEqual(sl.light_snapshot("off", {"brightness": 200}), {"state": "off"})
        self.assertEqual(sl.light_snapshot("on", {"brightness": 204, "color_mode": "xy", "xy_color": (0.2, 0.1)}), {"state": "on", "brightness": 204, "xy_color": [0.2, 0.1]})
        self.assertEqual(sl.light_snapshot("on", {"brightness": 90, "color_mode": "color_temp", "color_temp_kelvin": 2700}), {"state": "on", "brightness": 90, "color_temp_kelvin": 2700})
        self.assertEqual(sl.light_snapshot("on", {}), {"state": "on"})

    def test_a_light_that_was_off_is_switched_off_and_one_that_was_on_gets_its_look_back(self):
        calls = sl.restore_calls({"light.outside": {"state": "off"}, "light.patio_light_strip": {"state": "on", "brightness": 204, "xy_color": [0.2, 0.1]}})
        self.assertEqual(calls[0], ("light", "turn_off", {"entity_id": "light.outside"}))
        self.assertEqual(calls[1], ("light", "turn_on", {"entity_id": "light.patio_light_strip", "brightness": 204, "xy_color": [0.2, 0.1]}))


class DarkHold(unittest.TestCase):
    def test_a_hold_runs_its_length_from_a_real_dark_reading(self):
        self.assertEqual(sl.hold_until(1000.0, 1000.0, sl.LIT_HOLD_ON_S), 1000.0 + sl.LIT_HOLD_ON_S)
        self.assertEqual(sl.hold_until(1100.0, 1000.0, sl.LIT_HOLD_OFF_S), 1100.0 + sl.LIT_HOLD_OFF_S)

    def test_a_hold_never_outlasts_the_last_real_dark_reading_for_long(self):
        ceiling = 1000.0 + sl.LIT_HOLD_ON_S + sl.LIT_HOLD_OFF_S
        # Motion every few minutes in daylight used to keep renewing the hold for ever: it now stops at the ceiling.
        t, hold = 1000.0, 0.0
        for _ in range(200):
            t += 60.0
            hold = sl.hold_until(t, 1000.0, sl.LIT_HOLD_OFF_S)
        self.assertLessEqual(hold, ceiling)
        self.assertLess(hold, t)  # long expired

    def test_with_no_real_dark_reading_there_is_no_hold(self):
        self.assertLess(sl.hold_until(5000.0, None, sl.LIT_HOLD_OFF_S), 5000.0)


if __name__ == "__main__":
    unittest.main()


class HybridSlots(unittest.TestCase):
    def test_a_time_slot_can_play_a_theme(self):
        item = sl.clean_sensor({**CLOAK, "slots": [{"start": "23:00", "end": "02:00", "on_action": "hybrid", "scene": "h123"}, {"start": "02:00", "end": "06:00", "on_action": "hybrid"}]})
        self.assertEqual(len(item["slots"]), 1)
        self.assertEqual(sl.pick_look(item, 23 * 60 + 30), {"on_action": "hybrid", "scene": "h123", "pct": 0})
        self.assertIn("theme", sl.summary({**item, "on_action": "hybrid", "scene": "h1"}))


class OffIfOn(unittest.TestCase):
    def test_a_light_already_on_is_left_on_unless_the_action_says_otherwise(self):
        self.assertFalse(sl.clean_sensor(CLOAK)["off_if_on"])
        self.assertTrue(sl.clean_sensor({**CLOAK, "off_if_on": True})["off_if_on"])
        item = sl.clean_sensor(CLOAK)
        self.assertTrue(sl.clean_sensor({"off_delay": 30}, item)["off_if_on"] is False)


class Groups(unittest.TestCase):
    def test_the_dim_warning_is_on_unless_switched_off(self):
        self.assertTrue(sl.clean_sensor(CLOAK)["dim_warning"])
        item = sl.clean_sensor({**CLOAK, "dim_warning": False})
        self.assertFalse(item["dim_warning"])
        self.assertFalse(sl.clean_sensor({"off_delay": 30}, item)["dim_warning"])

    def test_the_actions_own_light_does_not_make_the_room_bright(self):
        item = sl.clean_sensor({**CLOAK, "only_dark": True, "lux_sensor": "sensor.lux", "lux_sensors": ["sensor.lux"]})
        # The lamp has just gone off but its sensor still reads 140 lux: held, it is dark; not held, it is bright.
        self.assertTrue(sl.should_act_on_presence(item, 600, sl.lux_for_decision(140.0, True), True))
        self.assertFalse(sl.should_act_on_presence(item, 600, sl.lux_for_decision(140.0, False), True))
        self.assertEqual(sl.lux_for_decision(None, False), None)

    def test_a_group_keeps_the_first_sensor_and_the_others_once(self):
        item = sl.clean_sensor({**CLOAK, "sensors": ["binary_sensor.b", "binary_sensor.cloakroom_presence", "binary_sensor.b", "light.x", ""]})
        self.assertEqual(item["sensors"], ["binary_sensor.cloakroom_presence", "binary_sensor.b"])
        self.assertEqual(sl.clean_sensor(CLOAK)["sensors"], ["binary_sensor.cloakroom_presence"])

    def test_the_light_readings_of_a_group_are_kept(self):
        item = sl.clean_sensor({**CLOAK, "lux_sensor": "sensor.a", "lux_sensors": ["sensor.b", "sensor.a", "switch.c"]})
        self.assertEqual(item["lux_sensors"], ["sensor.a", "sensor.b"])
        self.assertEqual(item["lux_sensor"], "sensor.a")
        self.assertTrue(sl.is_dark({**item, "dark_lux": 30}, 10.0, False))
        self.assertFalse(sl.is_dark({**item, "dark_lux": 30}, 80.0, True))
        self.assertTrue(sl.is_dark(sl.clean_sensor(CLOAK), None, True))


class RestoreAfter(unittest.TestCase):
    def test_a_light_can_go_back_to_how_it_was(self):
        item = sl.clean_sensor({**CLOAK, "off_action": "restore", "off_delay": 30})
        self.assertEqual(item["off_action"], "restore")
        self.assertIn("goes back to how it was after 30 s", sl.summary(item))
        self.assertEqual(sl.clean_sensor({**CLOAK, "off_action": "nonsense"})["off_action"], "off")
