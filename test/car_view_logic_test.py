import importlib.util
import pathlib
import unittest

PATH = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive" / "car_view_logic.py"
spec = importlib.util.spec_from_file_location("car_view_logic", PATH)
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


class CarViewTest(unittest.TestCase):
    def test_items_are_known_ones_in_the_cards_order(self):
        self.assertEqual(m.clean_items(["fuel", "nope", "range", "fuel"]), ["range", "fuel"])
        self.assertEqual(m.clean_items(None), [])

    def test_a_person_is_found_by_their_user(self):
        people = [{"entity_id": "person.a", "user_id": "u1"}, {"entity_id": "person.b", "user_id": None}]
        self.assertEqual(m.person_for_user(people, "u1"), "person.a")
        self.assertIsNone(m.person_for_user(people, None))
        self.assertIsNone(m.person_for_user(people, "u2"))

    def test_one_cars_choice_leaves_the_others(self):
        before = {"person.a": {"x": {"collapsed": ["range"], "expanded": []}}}
        after = m.set_view(before, "person.a", "y", ["status"], ["trip"])
        self.assertEqual(after["person.a"]["x"], before["person.a"]["x"])
        self.assertEqual(after["person.a"]["y"], {"collapsed": ["status"], "expanded": ["trip"]})
        self.assertNotIn("y", before["person.a"])


if __name__ == "__main__":
    unittest.main()
