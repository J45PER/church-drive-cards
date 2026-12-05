import importlib.util
import pathlib
import unittest

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("confirmed_off_logic", ROOT / "confirmed_off_logic.py")
cl = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cl)


class Names(unittest.TestCase):
    def test_the_device_comes_out_of_the_task(self):
        self.assertEqual(cl.device_name("Check My Boy Hugo (not responding)"), "My Boy Hugo")

    def test_other_tasks_are_not_device_tasks(self):
        self.assertIsNone(cl.device_name("Replace battery: Hue Dial"))
        self.assertIsNone(cl.device_name("Check  (not responding)"))
        self.assertIsNone(cl.device_name(""))

    def test_keys_ignore_case_and_spacing(self):
        self.assertEqual(cl.key_for("My  Boy HUGO"), cl.key_for("my boy hugo"))


class Back(unittest.TestCase):
    def test_still_off_is_not_back(self):
        self.assertFalse(cl.is_back([(False, 0.0)], 1000.0))
        self.assertFalse(cl.is_back([], 1000.0))

    def test_back_only_after_two_minutes(self):
        self.assertFalse(cl.is_back([(True, 900.0)], 900.0 + cl.BACK_FOR_S))
        self.assertTrue(cl.is_back([(True, 900.0)], 900.0 + cl.BACK_FOR_S + 1))

    def test_one_entity_back_is_enough(self):
        self.assertTrue(cl.is_back([(False, 0.0), (True, 100.0)], 1000.0))


if __name__ == "__main__":
    unittest.main()
