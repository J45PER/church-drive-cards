import importlib.util
import pathlib
import unittest

SPEC = importlib.util.spec_from_file_location("devices_logic", pathlib.Path(__file__).parent.parent / "custom_components/church_drive/devices_logic.py")
rules = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(rules)
R = rules.Reading


class Devices(unittest.TestCase):
    def test_version_drops_the_esphome_note(self):
        self.assertEqual(rules.version_of("1.0.0 (ESPHome 2026.12.2)"), "1.0.0")
        self.assertIsNone(rules.version_of(None))

    def test_health_is_what_the_device_reports(self):
        readings = [
            R("sensor", "Wi-Fi signal", "signal_strength", True, "sensor.p_wi_fi_signal", "-61.4", {}),
            R("sensor", "IP address", None, True, "sensor.p_ip", "192.168.1.51", {}),
            R("sensor", "Uptime", "duration", True, "sensor.p_uptime", "93600.5", {}),
            R("sensor", "Chip temperature", "temperature", True, "sensor.p_chip", "51", {}),
            R("button", "Restart", None, False, "button.p_restart", "unknown", {}),
        ]
        found = rules.health(readings)
        self.assertEqual((found["signal"], found["ip"], found["uptime"]), (-61, "192.168.1.51", 93600))
        self.assertEqual(found["restart"], "button.p_restart")
        self.assertIsNone(found["temperature"])  # the chip's is not the room's
        self.assertIsNone(found["update"])

    def test_missing_readings_are_none_and_gone_is_offline(self):
        self.assertIsNone(rules.health([])["signal"])
        self.assertFalse(rules.online([R("sensor", "Uptime", None, True, "sensor.u", "unavailable", {})]))
        self.assertTrue(rules.online([R("button", "Restart", None, False, "button.r", "unknown", {})]))


if __name__ == "__main__":
    unittest.main()
