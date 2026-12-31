import importlib
import pathlib
import sys
import types
import unittest
from datetime import datetime, timezone

_pkg = types.ModuleType("cd_pkg")
_pkg.__path__ = [str(pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive")]
sys.modules.setdefault("cd_pkg", _pkg)
c = importlib.import_module("cd_pkg.clock_logic")
up = importlib.import_module("cd_pkg.upcoming_logic")

NOW = datetime(2026, 12, 11, 20, 30, tzinfo=timezone.utc)  # a Friday evening


class Parsing(unittest.TestCase):
    def test_timers_in_the_ways_people_say_them(self):
        self.assertEqual(c.parse("set a timer for 10 minutes", NOW), {"op": "timer", "seconds": 600, "name": ""})
        self.assertEqual(c.parse("Set a pasta timer for 1 hour 30 minutes", NOW)["seconds"], 5400)
        self.assertEqual(c.parse("set a 20 minute timer", NOW)["seconds"], 1200)
        self.assertEqual(c.parse("set a timer for half an hour", NOW)["seconds"], 1800)
        self.assertEqual(c.parse("start a timer for 90 seconds called eggs", NOW), {"op": "timer", "seconds": 90, "name": "eggs"})

    def test_a_lead_in_and_a_trailing_remark_are_ignored(self):
        said = "Now to set a 1 hour 35 minute timer instead you should be able to do that on this device"
        self.assertEqual(c.parse(said, NOW), {"op": "timer", "seconds": 5700, "name": ""})
        self.assertEqual(c.parse("okay now set a timer for 10 minutes instead", NOW)["seconds"], 600)
        self.assertEqual(c.parse("I'd like to set an alarm for 7am", NOW)["op"], "alarm")
        self.assertIsNone(c.parse("now what is the weather", NOW))

    def test_a_typed_timer_needs_no_verb(self):
        self.assertEqual(c.parse("One minute timer", NOW), {"op": "timer", "seconds": 60, "name": ""})
        self.assertEqual(c.parse("1 min Timer", NOW), {"op": "timer", "seconds": 60, "name": ""})
        self.assertEqual(c.parse("10 minute pasta timer", NOW), {"op": "timer", "seconds": 600, "name": "pasta"})
        self.assertEqual(c.parse("timer 5 minutes", NOW), {"op": "timer", "seconds": 300, "name": ""})
        self.assertIsNone(c.parse("5 minute heating timer", NOW))

    def test_a_recogniser_writes_a_hyphen_and_may_leave_out_the_verb(self):
        self.assertEqual(c.parse("set a 2-minute timer", NOW), {"op": "timer", "seconds": 120, "name": ""})
        self.assertEqual(c.parse("Set a 10-minute timer.", NOW)["seconds"], 600)
        self.assertEqual(c.parse("timer for two minutes", NOW)["seconds"], 120)
        self.assertEqual(c.parse("a timer for 5 minutes", NOW)["seconds"], 300)

    def test_two_sentences_run_together_by_the_recogniser(self):
        self.assertEqual(c.parse("Minute timer. Set a one minute timer.", NOW), {"op": "timer", "seconds": 60, "name": ""})
        self.assertIsNone(c.parse("Hello there. How are you?", NOW))

    def test_a_heating_or_fan_timer_is_left_to_clive_himself(self):
        self.assertIsNone(c.parse("set the heating timer for 10 minutes", NOW))
        self.assertIsNone(c.parse("what is the weather", NOW))

    def test_alarms_with_days_and_with_am_pm(self):
        r = c.parse("set an alarm for 7am on weekdays", NOW)
        self.assertEqual((r["op"], r["hour"], r["ap"], r["days"]), ("alarm", 7, "am", [0, 1, 2, 3, 4]))
        self.assertEqual(c.parse("wake me up at 6.45", NOW)["time"], "06:45")
        self.assertEqual(c.parse("set an alarm for 7", NOW)["hour"], 7)

    def test_cancelling(self):
        self.assertEqual(c.parse("cancel the timer", NOW), {"op": "cancel", "what": "timer", "name": "", "all": False})
        self.assertTrue(c.parse("cancel all alarms", NOW)["all"])
        self.assertEqual(c.parse("cancel the pasta timer", NOW)["name"], "pasta")


class Items(unittest.TestCase):
    def test_a_seven_with_no_am_or_pm_is_the_next_seven(self):
        item = c.make_alarm(c.parse("set an alarm for 7", NOW), NOW, "Jamie", "Jamie's phone", "phone")
        self.assertEqual(item["time"], "07:00")
        self.assertEqual(c.next_ring(item, NOW), datetime(2026, 12, 12, 7, 0, tzinfo=timezone.utc))

    def test_an_alarm_on_days_rings_on_the_next_such_day(self):
        item = c.make_alarm(c.parse("set an alarm for 7am on weekdays", NOW), NOW, "Jamie", "Jamie's phone", "phone")
        self.assertEqual(c.next_ring(item, NOW), datetime(2026, 12, 14, 7, 0, tzinfo=timezone.utc))  # Saturday and Sunday are skipped

    def test_a_timer_ends_when_it_says_and_then_has_gone(self):
        item = c.make_timer({"seconds": 600, "name": "pasta"}, NOW, "Jamie", "Jamie's phone", "phone")
        self.assertEqual(c.title_of(item), "Pasta timer")
        self.assertEqual(c.next_ring(item, NOW), datetime(2026, 12, 11, 20, 40, tzinfo=timezone.utc))
        self.assertIsNone(c.next_ring(item, datetime(2026, 12, 11, 21, 0, tzinfo=timezone.utc)))

    def test_what_is_said_back(self):
        item = c.make_timer({"seconds": 5400, "name": ""}, NOW, "J", "w", "phone")
        self.assertEqual(c.sentence({}, item, NOW), "Timer set for 1 hour 30 minutes.")

    def test_who_sees_what(self):
        mine = {"id": "1", "owner": "Jamie"}
        hers = {"id": "2", "owner": "Hayley"}
        sat = {"id": "3", "owner": ""}
        self.assertEqual([i["id"] for i in c.visible([mine, hers, sat], "Jamie", False)], ["1", "3"])
        self.assertEqual([i["id"] for i in c.visible([mine, hers, sat], "Jamie", True)], ["1", "2", "3"])
        self.assertEqual([i["id"] for i in c.visible([mine, hers, sat], "", False)], ["3"])


class InUpcoming(unittest.TestCase):
    def test_timers_and_alarms_are_listed_with_where_they_are_and_whether_they_are_yours(self):
        timer = {**c.make_timer({"seconds": 600, "name": "pasta"}, NOW, "Jamie", "Jamie's phone", "phone"), "title": "Pasta timer", "mine": True}
        alarm = {**c.make_alarm(c.parse("set an alarm for 7am", NOW), NOW, "", "Kitchen satellite", "sat:assist_satellite.kitchen"), "title": "Alarm", "mine": False}
        items = up.build(NOW, 2, routines=[], names={}, blinds={}, words=lambda e: ("Open", "Close"), purifier=None, tests=[], overnight=None, tasks=[], clock=[timer, alarm])
        by_kind = {i["kind"]: i for i in items}
        self.assertEqual((by_kind["timer"]["where"], by_kind["timer"]["mine"], by_kind["timer"]["ends"], by_kind["timer"]["duration"]), ("Jamie's phone", True, "2026-12-11T20:40:00", 600))
        self.assertEqual((by_kind["wake"]["where"], by_kind["wake"]["mine"], by_kind["wake"]["time"]), ("Kitchen satellite", False, "07:00"))


if __name__ == "__main__":
    unittest.main()


class PhoneMade(unittest.TestCase):
    def test_a_timer_a_phone_made_is_kept_as_its_own_and_armed(self):
        item = c.clean_phone_item({"id": "ab12", "kind": "timer", "name": "pasta", "ends": "2026-12-11T20:40:00", "duration": 600}, "Jamie", NOW)
        self.assertEqual((item["owner"], item["where"], item["device"], item["armed"], item["duration"]), ("Jamie", "Jamie's phone", "phone", True, 600))

    def test_an_alarm_needs_a_real_time_and_a_timer_a_real_end(self):
        self.assertEqual(c.clean_phone_item({"id": "x", "kind": "alarm", "time": "07:00", "days": [0, 9]}, "J", NOW)["days"], [0])
        self.assertIsNone(c.clean_phone_item({"id": "x", "kind": "alarm", "time": "25:00"}, "J", NOW))
        self.assertIsNone(c.clean_phone_item({"id": "x", "kind": "timer", "ends": "soon"}, "J", NOW))
        self.assertIsNone(c.clean_phone_item({"id": "", "kind": "timer", "ends": "2026-12-11T20:40:00"}, "J", NOW))
