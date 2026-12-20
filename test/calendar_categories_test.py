import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "calendar_categories", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "calendar_categories.py"
)
cc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cc)


class Guess(unittest.TestCase):
    def test_there_are_26_categories_and_event_is_the_fallback(self):
        self.assertEqual(len(cc.CATEGORIES), 26)
        self.assertEqual(len(set(cc.KEYS)), 26)
        self.assertEqual(cc.DEFAULT, "event")
        self.assertEqual(cc.guess("Quarterly zzz"), (cc.DEFAULT, ""))

    def test_keywords(self):
        for title, want in [
            ("Pay day", "payday"), ("Mum's birthday", "birthday"), ("Dentist", "medical"), ("Visiting Gran", "visit"), ("Parents' evening", "school"),
            ("Bin day", "bins"), ("MOT", "car"), ("Gym session", "exercise"), ("Food shop at Tesco", "shopping"), ("Parcel arriving", "delivery"),
            ("Boiler service", "repairs"), ("Choir concert", "music"), ("Film night", "film"), ("Dinner at the pub", "meal"), ("Team meeting", "meeting"),
            ("Call with Sam", "call"), ("Council tax", "bills"), ("Flights to Malaga", "travel"), ("Our anniversary", "anniversary"),
            ("Mow the lawn", "garden"), ("Allotment", "garden"), ("Coffee with Sheila", "catchup"), ("Cuppa with Ian", "catchup"), ("Catch-up with Jo", "catchup"),
        ]:
            self.assertEqual(cc.guess(title)[0], want, title)

    def test_the_more_specific_category_wins(self):
        self.assertEqual(cc.guess("Vet appointment")[0], "pet")
        self.assertEqual(cc.guess("Dentist appointment")[0], "medical")
        self.assertEqual(cc.guess("Mum's birthday dinner")[0], "birthday")
        self.assertEqual(cc.guess("Dog walk")[0], "pet")
        self.assertEqual(cc.guess("School run")[0], "school")
        self.assertEqual(cc.guess("Garden waste bin")[0], "bins")
        self.assertEqual(cc.guess("Fix the garden fence")[0], "repairs")
        self.assertEqual(cc.guess("Coffee morning at the church")[0], "catchup")

    def test_a_tick_in_front_is_ignored(self):
        self.assertEqual(cc.guess("✓ Dentist")[0], "medical")

    def test_the_reason_is_given(self):
        cat, why = cc.guess("Dentist")
        self.assertEqual(cat, "medical")
        self.assertIn("Dentist", why)


class Learning(unittest.TestCase):
    def test_a_title_set_once_is_always_that(self):
        m = cc.learn(None, "Dinner at Gran's", "visit")
        self.assertEqual(cc.guess("Dinner at Gran's", m)[0], "visit")
        self.assertEqual(cc.guess("dinner at gran's", m)[0], "visit")
        self.assertEqual(cc.guess("Dinner at the pub", m)[0], "meal")

    def test_a_new_word_is_learned_but_keywords_are_not_taught(self):
        m = cc.learn(None, "Bella jabs", "pet")  # "jabs" is a medical keyword: not learned; "bella" is new
        self.assertNotIn("jabs", m["words"])
        self.assertEqual(cc.guess("Bella", m)[0], "pet")
        self.assertEqual(cc.guess("Bella dentist", m)[0], "medical")  # one lesson does not beat a keyword

    def test_one_change_does_not_drag_a_birthday_away(self):
        m = cc.learn(None, "Dinner at Gran's", "visit")
        self.assertEqual(cc.guess("Gran's birthday", m)[0], "birthday")

    def test_two_lessons_overrule_a_keyword(self):
        m = cc.learn(cc.learn(None, "Bella dentist", "pet"), "Bella dentist chat", "pet")
        self.assertEqual(cc.guess("Bella dentist", m)[0], "pet")

    def test_clearing_forgets_the_title(self):
        m = cc.learn(None, "Dinner at Gran's", "visit")
        m = cc.learn(m, "Dinner at Gran's", None)
        self.assertEqual(cc.guess("Dinner at Gran's", m)[0], "meal")

    def test_a_bad_model_is_tidied(self):
        m = cc.clean_model({"titles": {"x": "nonsense", "ok": "meal"}, "words": {"gran": {"visit": 3, "zzz": 2}, "BAD!": {"visit": 1}}})
        self.assertEqual(m, {"titles": {"ok": "meal"}, "words": {"gran": {"visit": 3}}})
        self.assertEqual(cc.clean_model("rubbish"), {"titles": {}, "words": {}})


class Marks(unittest.TestCase):
    def test_chosen_guessed_and_unplaced(self):
        ev = {"id": "g:1", "title": "Dentist"}
        self.assertEqual(cc.category_of(ev, {"g:1": "meal"}, None)[:2], ("meal", "you"))
        self.assertEqual(cc.category_of(ev, {}, None)[:2], ("medical", "clive"))
        cat, by, why = cc.category_of({"id": "g:2", "title": "Zzz"}, {}, None)
        self.assertEqual((cat, by), ("event", "none"))
        self.assertIn("Event", why)

    def test_set_and_clear(self):
        m = cc.set_mark({}, "a", "meal")
        self.assertEqual(m, {"a": "meal"})
        self.assertEqual(cc.set_mark(m, "a", None), {})
        self.assertEqual(cc.set_mark(m, "a", "nonsense"), {})

    def test_every_category_has_a_house_icon_name(self):
        for item in cc.listing():
            self.assertTrue(item["icon"].startswith("cd:"))


if __name__ == "__main__":
    unittest.main()
