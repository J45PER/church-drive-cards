import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "alarm_actor_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "alarm_actor_logic.py"
)
al = importlib.util.module_from_spec(spec)
spec.loader.exec_module(al)

ALARM = "alarm_control_panel.church_drive_alarm"


class AlarmActorLogicTest(unittest.TestCase):
    def test_a_login_s_request_is_credited_to_the_next_change(self):
        calls = {}
        al.remember(calls, "alarm_disarm", {"entity_id": ALARM}, "user-jamie", 1000.0)
        self.assertEqual(al.credit(calls, ALARM, 1006.0), "user-jamie")

    def test_each_request_is_credited_once(self):
        calls = {}
        al.remember(calls, "alarm_arm_away", {"entity_id": ALARM}, "user-jamie", 1000.0)
        al.credit(calls, ALARM, 1005.0)
        self.assertIsNone(al.credit(calls, ALARM, 1010.0), "a later keypad change is not Jamie's")

    def test_an_old_request_is_not_credited(self):
        calls = {}
        al.remember(calls, "alarm_disarm", {"entity_id": ALARM}, "user-jamie", 1000.0)
        self.assertIsNone(al.credit(calls, ALARM, 1000.0 + al.WINDOW_SECONDS + 1))

    def test_requests_with_no_login_or_other_services_are_ignored(self):
        calls = {}
        al.remember(calls, "alarm_disarm", {"entity_id": ALARM}, None, 1000.0)
        al.remember(calls, "alarm_trigger", {"entity_id": ALARM}, "user-jamie", 1000.0)
        self.assertEqual(calls, {})

    def test_a_list_of_alarms_is_each_remembered(self):
        calls = {}
        al.remember(calls, "alarm_disarm", {"entity_id": [ALARM, "alarm_control_panel.other"]}, "u", 5.0)
        self.assertEqual(sorted(calls), [ALARM, "alarm_control_panel.other"])
        self.assertEqual(al.entities_of(None), [])

    def test_the_alarm_coming_back_from_unavailable_to_the_same_state_is_not_a_change(self):
        # 18 Dec: Jamie disarmed it from the app; Ring dropped out and came back disarmed, and the sensor was overwritten with "unknown".
        kept = {"alarm": ALARM, "alarm_state": "disarmed"}
        self.assertTrue(al.is_reconnect("unavailable", "disarmed", kept, ALARM))
        self.assertTrue(al.is_reconnect("unknown", "disarmed", kept, ALARM))

    def test_a_real_change_is_never_a_reconnect(self):
        kept = {"alarm": ALARM, "alarm_state": "disarmed"}
        self.assertFalse(al.is_reconnect("armed_away", "disarmed", kept, ALARM))
        self.assertFalse(al.is_reconnect("unavailable", "armed_away", kept, ALARM))  # it came back different: someone changed it meanwhile
        self.assertFalse(al.is_reconnect("unavailable", "disarmed", None, ALARM))  # nothing remembered yet
        self.assertFalse(al.is_reconnect("unavailable", "disarmed", {"alarm": "alarm_control_panel.other", "alarm_state": "disarmed"}, ALARM))


if __name__ == "__main__":
    unittest.main()
