import importlib.util
import itertools
import pathlib
import unittest
from datetime import datetime

spec = importlib.util.spec_from_file_location(
    "shopping_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "shopping_logic.py"
)
sl = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sl)
ids = (f"{n:06x}" for n in itertools.count(1))
nid = lambda: next(ids)


def mk(*texts):
    items, _ = sl.add_items([], list(texts), nid)
    return items


class Shopping(unittest.TestCase):
    def test_clean_item(self):
        self.assertEqual(sl.clean_item("- buy some milk."), "Milk")
        self.assertEqual(sl.clean_item("Pick up the dry cleaning"), "The dry cleaning")
        self.assertEqual(sl.clean_item("  hand   soap "), "Hand soap")
        self.assertEqual(sl.clean_item("•  Get bread"), "Bread")

    def test_add_dedupes_and_reopens(self):
        items = mk("Milk", "Eggs")
        items, n = sl.add_items(items, ["buy milk", "Bread"], nid)
        self.assertEqual((n, [i["text"] for i in items]), (1, ["Milk", "Eggs", "Bread"]))
        items = sl.set_status(items, items[0]["id"], sl.BOUGHT)
        items, n = sl.add_items(items, ["milk"], nid)
        self.assertEqual((n, items[0]["status"]), (1, sl.OPEN))

    def test_done_only_when_nothing_open(self):
        items = mk("Milk", "Eggs")
        self.assertFalse(sl.is_done([]))
        self.assertFalse(sl.is_done(items))
        items = sl.set_status(items, items[0]["id"], sl.BOUGHT)
        self.assertFalse(sl.is_done(items))
        items = sl.set_status(items, items[1]["id"], sl.UNAVAILABLE)
        self.assertTrue(sl.is_done(items))
        self.assertEqual(sl.missed_from(items), ["Eggs"])
        with self.assertRaises(ValueError):
            sl.set_status(items, items[0]["id"], "lost")
        with self.assertRaises(KeyError):
            sl.set_status(items, "nope", sl.BOUGHT)

    def test_task_text_and_marker(self):
        items = mk("Milk", "Eggs")
        self.assertEqual(sl.task_summary("Weekly", items), "Shopping: Weekly (0 of 2)")
        self.assertEqual(sl.task_summary("", []), "Shopping")
        d = sl.task_description("abc123def456", items)
        self.assertIn("• Milk", d)
        self.assertEqual(sl.parse_marker(d), "abc123def456")
        self.assertIsNone(sl.parse_marker("Buy milk"))

    def test_missed_memory(self):
        m = sl.merge_missed([], ["Eggs"], "Weekly", "2026-10-11")
        m = sl.merge_missed(m, ["eggs", "Flour"], "Weekly", "2026-10-12")
        self.assertEqual([x["text"] for x in m], ["Eggs", "Flour"])
        self.assertEqual([x["text"] for x in sl.drop_missed(m, ["EGGS"])], ["Flour"])

    def test_picking_and_dates(self):
        a = {"id": "a", "people": ["Jamie"], "date": "", "created": "1", "items": [], "done": False}
        b = {"id": "b", "people": ["Jamie", "Hayley"], "date": "2026-10-14", "created": "2", "items": [], "done": False}
        c = {"id": "c", "people": ["Hayley"], "date": "2026-10-12", "created": "3", "items": [], "done": False}
        d = {"id": "d", "people": ["Jamie"], "date": "2026-10-11", "created": "4", "items": [], "done": True}
        ls = [a, b, c, d]
        self.assertEqual([l["id"] for l in sl.for_person(ls, "Jamie")], ["b", "a"])
        self.assertEqual(sl.pick_list(ls, "Hayley")["id"], "c")
        self.assertIsNone(sl.pick_list(ls, "Diane"))
        self.assertEqual([l["id"] for l in sl.due_today(ls, "2026-10-14")], ["b"])
        self.assertEqual(sl.valid_date("2026-10-14T09:00"), "2026-10-14")
        self.assertEqual(sl.valid_date("tomorrow"), "")

    def test_shop_zones_and_arrival(self):
        self.assertTrue(sl.is_shop_zone("Tesco Extra", set(), "zone.tesco"))
        self.assertTrue(sl.is_shop_zone("Town", {"zone.town"}, "zone.town"))
        self.assertFalse(sl.is_shop_zone("School", set(), "zone.school"))
        l = {"name": "Weekly", "items": mk("Milk", "Eggs")}
        self.assertIn("Weekly (2 to get)", sl.arrival_message("Tesco", [l], [])[1])
        self.assertIn("Eggs", sl.arrival_message("Tesco", [], [{"text": "Eggs"}])[1])
        self.assertIsNone(sl.arrival_message("Tesco", [], []))


class ScannedNames(unittest.TestCase):
    def test_number_in_a_scanned_name_is_not_a_quantity(self):
        nid = itertools.count(1).__next__
        items, _ = sl.add_items([], [{"text": "Weebox Lick-e-lix Yoghurt Treats 5", "literal": True, "pack": 5}], lambda: str(nid()))
        self.assertEqual((items[0]["text"], items[0]["qty"], items[0]["pack"]), ("Weebox Lick-e-lix Yoghurt Treats 5", 1, 5))
        typed, _ = sl.add_items([], ["Weebox Lick-e-lix Yoghurt Treats 5"], lambda: str(nid()))
        self.assertEqual(typed[0]["qty"], 5)


class Projects(unittest.TestCase):
    def test_a_project_is_a_checklist_that_is_not_a_task(self):
        self.assertEqual(sl.kind_of({"kind": "project"}), "project")
        self.assertEqual(sl.kind_of({"kind": "other"}), "shopping")
        items, _ = sl.add_items([], ["Get a ladder."], nid, "project")
        self.assertEqual(items[0]["text"], "Get a ladder")
        with self.assertRaises(ValueError):
            sl.set_status(items, items[0]["id"], "unavailable", "project")
        self.assertEqual(sl.set_status(items, items[0]["id"], "bought", "project")[0]["status"], "bought")

    def test_a_project_has_no_reminder_on_its_date(self):
        project = {"id": "p", "people": ["Jamie"], "date": "2026-12-01", "done": False, "kind": "project", "items": []}
        steps = {**project, "id": "s", "kind": "steps"}
        self.assertEqual([l["id"] for l in sl.due_today([project, steps], "2026-12-01")], ["s"])

    def test_a_project_never_takes_shared_shopping(self):
        project = {"id": "p", "people": ["Jamie"], "date": "", "created": "1", "done": False, "kind": "project", "items": []}
        self.assertIsNone(sl.pick_list([project], "Jamie"))


class Rename(unittest.TestCase):
    def test_a_step_can_be_renamed_and_keeps_its_status(self):
        items, _ = sl.add_items([], ["Buy a ladder", "Paint"], nid, "project")
        items = sl.set_status(items, items[0]["id"], "bought", "project")
        out = sl.rename_item(items, items[0]["id"], "  get the ladder. ", "project")
        self.assertEqual((out[0]["text"], out[0]["status"], out[1]["text"]), ("Get the ladder", "bought", "Paint"))

    def test_a_rename_cannot_be_empty_or_clash_or_miss(self):
        items, _ = sl.add_items([], ["One", "Two"], nid, "project")
        with self.assertRaises(ValueError):
            sl.rename_item(items, items[0]["id"], " . ", "project")
        with self.assertRaises(ValueError):
            sl.rename_item(items, items[0]["id"], "two", "project")
        with self.assertRaises(KeyError):
            sl.rename_item(items, "nope", "Three", "project")


class ShoppingMainList(unittest.TestCase):
    def test_what_was_typed_gives_a_name_a_quantity_and_a_note(self):
        self.assertEqual(sl.parse_item("milk 2"), ("Milk", 2, ""))
        self.assertEqual(sl.parse_item("2x milk"), ("Milk", 2, ""))
        self.assertEqual(sl.parse_item("milk x2"), ("Milk", 2, ""))
        self.assertEqual(sl.parse_item("Milk (semi-skimmed)"), ("Milk", 1, "semi-skimmed"))
        self.assertEqual(sl.parse_item("bread - seeded"), ("Bread", 1, "seeded"))
        self.assertEqual(sl.parse_item("buy eggs"), ("Eggs", 1, ""))
        # A step is left as written.
        self.assertEqual(sl.parse_item("Call 2 plumbers", sl.STEPS), ("Call 2 plumbers", 1, ""))

    def test_items_are_sorted_into_aisles(self):
        for text, cat in [("Bananas", "Fruit and veg"), ("Cheddar", "Dairy"), ("Sourdough loaf", "Bakery"), ("Kitchen roll", "Household"),
                          ("Tea bags", "Drinks"), ("Smoked salmon", "Meat and fish"), ("Lightbulbs", "Unsorted")]:
            self.assertEqual(sl.guess_category(text), cat, text)

    def test_an_added_item_carries_its_quantity_note_and_aisle(self):
        items, _ = sl.add_items([], ["milk 2", {"text": "Wine", "cat": "Drinks", "note": "red"}], nid)
        self.assertEqual((items[0]["text"], items[0]["qty"], items[0]["cat"]), ("Milk", 2, "Dairy"))
        self.assertEqual((items[1]["qty"], items[1]["note"], items[1]["cat"]), (1, "red", "Drinks"))
        # Steps stay plain.
        steps, _ = sl.add_items([], ["Call 2 plumbers"], nid, sl.STEPS)
        self.assertNotIn("qty", steps[0])

    def test_asking_again_changes_the_quantity_and_reopens(self):
        items, _ = sl.add_items([], ["milk"], nid)
        items = sl.set_status(items, items[0]["id"], sl.BOUGHT)
        items, n = sl.add_items(items, ["milk 3"], nid)
        self.assertEqual((n, items[0]["status"], items[0]["qty"]), (1, sl.OPEN, 3))

    def test_quantity_note_and_aisle_can_be_changed(self):
        items, _ = sl.add_items([], ["milk"], nid)
        items = sl.set_fields(items, items[0]["id"], qty=4, note="oat", cat="Drinks")
        self.assertEqual((items[0]["qty"], items[0]["note"], items[0]["cat"]), (4, "oat", "Drinks"))
        with self.assertRaises(ValueError):
            sl.set_fields(items, items[0]["id"], cat="Nonsense")
        with self.assertRaises(KeyError):
            sl.set_fields(items, "nope", qty=1)

    def test_pack_size_is_kept_apart_from_how_many_to_buy(self):
        items, _ = sl.add_items([], ["pepsi max"], nid)
        items = sl.set_fields(items, items[0]["id"], qty=2, pack=8)
        self.assertEqual((items[0]["qty"], items[0]["pack"]), (2, 8))
        self.assertEqual(sl.with_defaults(items[0])["pack"], 8)
        items = sl.set_fields(items, items[0]["id"], pack=1)
        self.assertNotIn("pack", items[0])
        self.assertEqual(sl.set_fields(items, items[0]["id"], pack=500)[0]["pack"], 99)

    def test_older_items_get_the_new_fields(self):
        self.assertEqual(sl.with_defaults({"id": "a", "text": "Eggs", "status": "open"}), {"id": "a", "text": "Eggs", "status": "open", "qty": 1, "pack": 1, "note": "", "cat": "Dairy"})

    def test_what_is_bought_is_remembered_and_suggested_when_due(self):
        h = {}
        for day in ("2026-10-24", "2026-10-31", "2026-11-07", "2026-11-14"):
            h = sl.record_bought(h, "Bread", "Bakery", day)
        h = sl.record_bought(h, "Caviar", "Other", "2026-11-14")
        # Bought weekly: not due 3 days after, due 7 days after; once is not a habit.
        self.assertEqual(sl.suggestions(h, "2026-11-17", [], {}), [])
        got = sl.suggestions(h, "2026-11-21", [], {})
        self.assertEqual([(g["text"], g["cat"], g["reason"]) for g in got], [("Bread", "Bakery", "most weeks")])
        # Not suggested when it is already on the list, or after it was dismissed.
        self.assertEqual(sl.suggestions(h, "2026-11-21", ["bread"], {}), [])
        self.assertEqual(sl.suggestions(h, "2026-11-21", [], {"bread": sl.dismissed_until("2026-11-21")}), [])
        self.assertEqual(len(sl.suggestions(h, "2026-12-30", [], {"bread": "2026-12-01"})), 1)

    def test_reasons_read_like_a_person_would_say_them(self):
        self.assertEqual(sl.reason_for(7), "most weeks")
        self.assertEqual(sl.reason_for(21), "every 3 weeks")
        self.assertEqual(sl.reason_for(3), "every 3 days")

    def test_bought_items_leave_the_main_list_after_a_day(self):
        items = [
            {"id": "a", "text": "Old", "status": "bought", "bought_at": "2026-11-20T09:00:00+00:00"},
            {"id": "b", "text": "New", "status": "bought", "bought_at": "2026-11-21T09:00:00+00:00"},
            {"id": "c", "text": "Open", "status": "open"},
        ]
        kept = sl.clear_old_bought(items, "2026-11-21T12:00:00+00:00")
        self.assertEqual([i["id"] for i in kept], ["b", "c"])


class ShoppingUsualShop(unittest.TestCase):
    def shops(self, *days, place="Tesco Extra", time="10:07"):
        h = []
        for d in days:
            h = sl.record_shop(h, d, time, place, 53.0, -1.2)
        return h

    def test_times_round_to_the_half_hour(self):
        self.assertEqual([sl.round_time(t) for t in ("10:07", "10:20", "23:50", "09:45")], ["10:00", "10:30", "00:00", "10:00"])

    def test_one_visit_a_day_and_a_dozen_kept(self):
        h = self.shops("2026-11-07", "2026-11-07")
        self.assertEqual(len(h), 1)
        many = self.shops(*[f"2026-{m:02d}-{d:02d}" for m, d in [(1, 3), (1, 10), (1, 17), (1, 24), (1, 31), (2, 7), (2, 14), (2, 21), (2, 28), (3, 7), (3, 14), (3, 21), (3, 28), (4, 4)]])
        self.assertEqual(len(many), sl.MAX_HABITS)

    def test_the_usual_shop_needs_three_visits_on_the_same_day_at_the_same_place(self):
        # 7, 14 and 21 Nov 2026 are Saturdays.
        self.assertIsNone(sl.usual_shop(self.shops("2026-11-07", "2026-11-14")))
        usual = sl.usual_shop(self.shops("2026-11-07", "2026-11-14", "2026-11-21"))
        self.assertEqual((usual["dow"], usual["time"], usual["place"]), (5, "10:00", "Tesco Extra"))
        mixed = self.shops("2026-11-07", "2026-11-14") + sl.record_shop([], "2026-11-21", "10:00", "Aldi")
        self.assertIsNone(sl.usual_shop(mixed))

    def test_the_offer_comes_the_evening_before_and_goes_with_a_trip_or_a_no(self):
        usual = sl.usual_shop(self.shops("2026-11-07", "2026-11-14", "2026-11-21"))
        # Next Saturday is 28 Nov 2026.
        self.assertIsNone(sl.offer_for(usual, datetime(2026, 11, 27, 17, 59), set(), 5))
        o = sl.offer_for(usual, datetime(2026, 11, 27, 18, 0), set(), 5)
        self.assertEqual((o["name"], o["date"], o["time"], o["place"], o["day"]), ("Weekly grocery shop", "2026-11-28", "10:00", "Tesco Extra", "Saturday"))
        self.assertIsNotNone(sl.offer_for(usual, datetime(2026, 11, 28, 9, 0), set(), 5))
        # Once the time has passed the next one is a week away, so nothing yet.
        self.assertIsNone(sl.offer_for(usual, datetime(2026, 11, 28, 10, 30), set(), 5))
        self.assertIsNone(sl.offer_for(usual, datetime(2026, 11, 27, 19, 0), {"2026-11-28"}, 5))
        self.assertIsNone(sl.offer_for(usual, datetime(2026, 11, 27, 19, 0), set(), 5, "2026-11-28"))
        self.assertIsNone(sl.offer_for(usual, datetime(2026, 11, 27, 19, 0), set(), 0))
        self.assertIsNone(sl.offer_for(None, datetime(2026, 11, 27, 19, 0), set(), 5))


class ShoppingModeTest(unittest.TestCase):
    def three_milk(self):
        items, _ = sl.add_items([], [{"text": "Oat milk", "qty": 3}, "Eggs"], iter("abcd").__next__)
        return sl.set_fields(items, "a", got=2)

    def test_got_is_kept_within_what_is_needed_and_clears_at_none(self):
        items = self.three_milk()
        self.assertEqual(items[0]["got"], 2)
        self.assertEqual(sl.set_fields(items, "a", got=9)[0]["got"], 3)
        self.assertNotIn("got", sl.set_fields(items, "a", got=0)[0])
        self.assertEqual(sl.set_fields(items, "a", qty=1)[0]["got"], 1, "fewer needed than were in the trolley")

    def test_confirming_two_of_three_buys_two_and_carries_one(self):
        out, rest = sl.split_item(self.three_milk(), "a", iter("xyz").__next__)
        milk = next(i for i in out if i["id"] == "a")
        self.assertEqual((milk["status"], milk["qty"], milk["orig"], milk["twin"]), ("bought", 2, 3, "x"))
        self.assertEqual((rest["status"], rest["qty"], rest["twin_of"]), ("unavailable", 1, "a"))
        self.assertNotIn("got", milk)

    def test_all_in_the_trolley_or_none_does_not_split(self):
        full = sl.set_fields(self.three_milk(), "a", got=3)
        out, rest = sl.split_item(full, "a", iter("xyz").__next__)
        self.assertIsNone(rest)
        self.assertEqual(next(i for i in out if i["id"] == "a")["status"], "bought")
        out, rest = sl.split_item(sl.set_fields(self.three_milk(), "a", got=0), "a", iter("xyz").__next__)
        self.assertIsNone(rest)
        self.assertEqual(next(i for i in out if i["id"] == "a")["status"], "open")

    def test_taking_it_back_out_brings_all_three_back_and_drops_the_carried_one(self):
        out, _ = sl.split_item(self.three_milk(), "a", iter("xyz").__next__)
        back = sl.set_status(out, "a", "open")
        milk = next(i for i in back if i["id"] == "a")
        self.assertEqual((milk["status"], milk["qty"]), ("open", 3))
        self.assertNotIn("orig", milk)
        self.assertEqual([i["id"] for i in back], ["a", "b"], "the carried part is gone")

    def test_finding_the_missing_one_joins_it_to_the_bought_ones(self):
        out, _ = sl.split_item(self.three_milk(), "a", iter("xyz").__next__)
        found = sl.set_status(out, "x", "bought")
        milk = next(i for i in found if i["id"] == "a")
        self.assertEqual((milk["status"], milk["qty"]), ("bought", 3))
        self.assertEqual([i["id"] for i in found], ["a", "b"])

    def test_a_missed_amount_is_not_added_to_what_is_asked_for_next_time(self):
        missed = sl.merge_missed([], [{"text": "Oat milk", "qty": 1}], "Shopping", "2026-12-07")
        self.assertEqual(missed[0]["qty"] if "qty" in missed[0] else 1, 1)
        missed = sl.merge_missed([], [{"text": "Oat milk", "qty": 2}], "Shopping", "2026-12-07")
        self.assertEqual(missed[0]["qty"], 2)
        self.assertEqual(sl.merge_missed(missed, [{"text": "oat milk", "qty": 1}], "Shopping", "2026-12-08")[0]["qty"], 2, "the larger is kept")
        three, _ = sl.add_items([], [{"text": "Oat milk", "qty": 3}], iter("a").__next__)
        self.assertEqual(sl.carry_over(three, missed)[0]["qty"], 3, "3 wanted and 2 missed is 3, not 5")
        one, _ = sl.add_items([], ["Oat milk"], iter("a").__next__)
        self.assertEqual(sl.carry_over(one, missed)[0]["qty"], 2, "asked for plainly, the missed 2 comes back")

    def test_finish_removes_only_the_open_items_not_wanted(self):
        items, _ = sl.add_items([], ["Eggs", "Bread", "Milk"], iter("abc").__next__)
        items = sl.set_status(items, "c", "bought")
        left = sl.finish_open(items, ["a", "c"])
        self.assertEqual([i["id"] for i in left], ["b", "c"], "a bought item is never removed")



class StepReminderTest(unittest.TestCase):
    PLACE = {"name": "Ashfield School", "lat": 53.1, "lon": -1.2}

    def steps(self, ordered=True):
        items, _ = sl.add_items([], [{"text": "Buy a card", "place": {"name": "Shop", "lat": 53.0, "lon": -1.0}},
                                     {"text": "Drop it at school", "place": self.PLACE, "at": "2026-12-13 08:30"},
                                     "Post it"], lambda c=itertools.count(): str(next(c)), sl.STEPS)
        return {"items": items, "ordered": ordered, "per_step": True, "places": []}

    def test_a_step_keeps_a_checked_place_and_time(self):
        lst = self.steps()
        self.assertEqual(lst["items"][1]["place"]["name"], "Ashfield School")
        self.assertEqual(lst["items"][1]["at"], "2026-12-13 08:30")
        self.assertNotIn("place", lst["items"][2])
        self.assertEqual(sl.valid_at("2026-12-13 8:05"), "2026-12-13 08:05")
        self.assertEqual(sl.valid_at("soon"), "")
        self.assertEqual(sl.valid_at("2026-13-45 08:00"), "")

    def test_in_order_only_the_current_step_reminds(self):
        lst = self.steps()
        self.assertEqual([p["name"] for p in sl.step_places(lst)], ["Shop"])
        self.assertEqual(sl.steps_due_at(lst, "2026-12-13 08:30"), [])
        lst["items"][0]["status"] = sl.BOUGHT
        self.assertEqual([p["name"] for p in sl.step_places(lst)], ["Ashfield School"])
        self.assertEqual(len(sl.steps_due_at(lst, "2026-12-13 08:30")), 1)

    def test_any_order_every_open_step_reminds(self):
        lst = self.steps(ordered=False)
        self.assertEqual(len(sl.step_places(lst)), 2)
        self.assertEqual(len(sl.steps_due_at(lst, "2026-12-13 08:30")), 1)

    def test_a_list_without_a_place_per_step_uses_its_own_places(self):
        lst = {**self.steps(), "per_step": False, "places": [self.PLACE]}
        self.assertEqual(sl.step_places(lst), [self.PLACE])

    def test_a_later_step_that_is_overdue_is_found_only_while_blocked(self):
        lst = self.steps()
        self.assertEqual([i["text"] for i in sl.overdue_steps(lst, "2026-12-13 08:31")], ["Drop it at school"])
        self.assertEqual(sl.overdue_steps(lst, "2026-12-13 08:30"), [])
        lst["items"][0]["status"] = sl.BOUGHT
        self.assertEqual(sl.overdue_steps(lst, "2026-12-13 09:00"), [])
        self.assertEqual(sl.overdue_steps(self.steps(ordered=False), "2026-12-13 09:00"), [])

    def test_a_reminder_can_be_changed_and_cleared(self):
        lst = self.steps()
        items = sl.set_reminder(lst["items"], "2", self.PLACE, "2026-12-14 10:00")
        self.assertEqual(items[2]["at"], "2026-12-14 10:00")
        items = sl.set_reminder(items, "2", None, "")
        self.assertNotIn("place", items[2])
        self.assertNotIn("at", items[2])
        with self.assertRaises(KeyError):
            sl.set_reminder(items, "nope", None, "")

if __name__ == "__main__":
    unittest.main()


class LeavingTheShop(unittest.TestCase):
    now = {"person": "Diane", "place": "Shopping: Asda Forest Town", "since": "2026-12-07T10:00:00+00:00"}

    def test_leaving_the_shop_clears_it(self):
        self.assertTrue(sl.has_left_shop(self.now, "Diane", "Shopping: Asda Forest Town", "not_home"))
        self.assertTrue(sl.has_left_shop(self.now, "Diane", "Shopping: Asda Forest Town", "home"))

    def test_someone_else_leaving_does_not(self):
        self.assertFalse(sl.has_left_shop(self.now, "Hayley", "Shopping: Asda Forest Town", "not_home"))
        self.assertFalse(sl.has_left_shop(self.now, None, "Shopping: Asda Forest Town", "not_home"))

    def test_leaving_somewhere_else_does_not(self):
        self.assertFalse(sl.has_left_shop(self.now, "Diane", "Church Drive", "not_home"))

    def test_moving_to_another_zone_does_not(self):
        self.assertFalse(sl.has_left_shop(self.now, "Diane", "Shopping: Asda Forest Town", "Shopping: Lidl Shirebrook"))

    def test_nobody_in_a_shop(self):
        self.assertFalse(sl.has_left_shop({}, "Diane", "Shopping: Asda Forest Town", "not_home"))
        self.assertFalse(sl.has_left_shop(None, "Diane", "Shopping: Asda Forest Town", "not_home"))


class PlaceTests(unittest.TestCase):
    LIDL = {"name": "Lidl Protaras", "address": "Protaras, Cyprus", "lat": 35.0123456789, "lon": 34.0567891234}

    def test_clean_place_rounds_and_names(self):
        p = sl.clean_place(self.LIDL)
        self.assertEqual((p["lat"], p["lon"]), (35.012346, 34.056789))
        self.assertEqual(sl.clean_place({"lat": 1, "lon": 2})["name"], "Shop")

    def test_clean_place_rejects_bad(self):
        for bad in (None, "zone.home", {"lat": "x", "lon": 1}, {"lat": 91, "lon": 0}, {"lat": 0, "lon": 0}, {"lat": 5}):
            self.assertIsNone(sl.clean_place(bad))

    def test_clean_places_dedupes_and_limits(self):
        many = [{"lat": 50 + i * 0.01, "lon": 1} for i in range(9)]
        self.assertEqual(len(sl.clean_places(many)), sl.MAX_PLACES)
        self.assertEqual(len(sl.clean_places([self.LIDL, dict(self.LIDL)])), 1)

    def test_valid_time(self):
        self.assertEqual(sl.valid_time("9:05"), "09:05")
        self.assertEqual(sl.valid_time("23:59"), "23:59")
        for bad in ("24:00", "9", "", None, "ab:cd"):
            self.assertEqual(sl.valid_time(bad), "")

    def test_near_place(self):
        p = sl.clean_place(self.LIDL)
        self.assertEqual(sl.near_place([p], 35.0124, 34.0568)["name"], "Lidl Protaras")
        self.assertIsNone(sl.near_place([p], 35.02, 34.06))
        self.assertIsNone(sl.near_place([p], None, None))
        self.assertAlmostEqual(sl.distance_m(51.5, 0, 51.5, 0), 0)

    def test_maps_url(self):
        self.assertEqual(sl.maps_url({"lat": 35.1, "lon": 34.2}), "https://www.google.com/maps/dir/?api=1&destination=35.1,34.2")


class Steps(unittest.TestCase):
    def mk_steps(self, *texts):
        items, _ = sl.add_items([], list(texts), nid, sl.STEPS)
        return items

    def test_a_step_keeps_its_words(self):
        self.assertEqual(sl.clean_item("Get a ladder", sl.STEPS), "Get a ladder")
        self.assertEqual(sl.clean_item("- check the Hub.", sl.STEPS), "Check the Hub")
        self.assertEqual(sl.clean_item("Get bread"), "Bread")

    def test_a_steps_task_says_steps_and_carries_the_marker_and_word(self):
        items = self.mk_steps("Check the Hub", "Forward the port")
        self.assertEqual(sl.task_summary("Ring Talk", items, sl.STEPS), "Steps: Ring Talk (0 of 2)")
        self.assertEqual(sl.task_summary("", [], sl.STEPS), "Steps")
        d = sl.task_description("abc123def456", items, sl.STEPS)
        self.assertEqual(d.split("\n")[-1], "church-drive-shopping:abc123def456 steps")
        self.assertIn("• Check the Hub", d)
        self.assertEqual(sl.parse_marker(d), "abc123def456")
        # A shopping task is unchanged.
        self.assertEqual(sl.task_description("abc123def456", items).split("\n")[-1], "church-drive-shopping:abc123def456")

    def test_a_step_is_never_unavailable(self):
        items = self.mk_steps("One")
        with self.assertRaises(ValueError):
            sl.set_status(items, items[0]["id"], sl.UNAVAILABLE, sl.STEPS)
        done = sl.set_status(items, items[0]["id"], sl.BOUGHT, sl.STEPS)
        self.assertTrue(sl.is_done(done))

    def test_shared_shopping_never_goes_on_a_steps_list(self):
        steps = {"id": "s", "people": ["Jamie"], "date": "", "created": "1", "done": False, "kind": "steps", "items": self.mk_steps("One")}
        shop = {"id": "p", "people": ["Jamie"], "date": "", "created": "2", "done": False, "items": mk("Milk")}
        self.assertEqual(sl.pick_list([steps, shop], "Jamie")["id"], "p")
        self.assertIsNone(sl.pick_list([steps], "Jamie"))

    def test_arriving_somewhere_with_steps_says_steps(self):
        steps = {"id": "s", "name": "Ring Talk", "kind": "steps", "items": self.mk_steps("One", "Two")}
        title, message = sl.arrival_message("Home", [steps], [])
        self.assertEqual(title, "At Home: steps to do")
        self.assertIn("Ring Talk (2 to do)", message)


class AisleOverrideTest(unittest.TestCase):
    def test_aisles_cleaned_and_catch_all_last(self):
        self.assertEqual(sl.aisle_list(None), sl.DEFAULT_AISLES)
        self.assertEqual(sl.aisle_list(["  Garden ", "garden", "Other", "Unsorted", "Pet  shop", ""]), ["Garden", "Pet shop"])
        self.assertEqual(sl.aisle_names(["Garden"]), ["Garden", "Unsorted"])
        self.assertEqual(sl.canon_aisle("other"), "Unsorted")
        self.assertEqual(sl.canon_aisle("pet shop", ["Pet shop", "Unsorted"]), "Pet shop")
        self.assertIsNone(sl.canon_aisle("Nope"))

    def test_product_key_ignores_size_and_case(self):
        self.assertEqual(sl.product_key("Heinz Tomato Ketchup 460g"), sl.product_key("heinz tomato ketchup 700 g"))
        self.assertNotEqual(sl.product_key("Heinz Tomato Ketchup"), sl.product_key("Heinz Tomato Soup"))

    def test_remembered_aisle_wins_by_name_and_by_barcode(self):
        mem = sl.remember_aisle({}, "Heinz Tomato Ketchup 460g", "5000157024671", "Snacks")
        self.assertEqual(sl.guess_category("Heinz Tomato Ketchup 460g"), "Fruit and veg")  # the words alone get it wrong
        self.assertEqual(sl.guess_category("heinz tomato ketchup 700g", None, mem), "Snacks")
        self.assertEqual(sl.guess_category("Something renamed", None, mem, "5000157024671"), "Snacks")
        self.assertEqual(sl.guess_category("Something renamed", None, mem, "999"), "Unsorted")

    def test_gone_aisle_is_never_used(self):
        mem = sl.remember_aisle({}, "Fairy Dishwasher Tablets 60", None, "Household")
        names = sl.aisle_names(["Garden"])
        self.assertIsNone(sl.recall_aisle(mem, "Fairy Dishwasher Tablets 60", None, names))
        self.assertEqual(sl.guess_category("milk", names), "Unsorted")

    def test_add_items_uses_memory_and_new_aisles(self):
        names = sl.aisle_names(["Garden", "Cupboard"])
        mem = sl.remember_aisle({}, "Compost", None, "Garden")
        items, _ = sl.add_items([], ["Compost 50l", {"text": "Pegs", "cat": "garden"}, {"text": "Rice", "cat": "Nowhere"}], nid, sl.SHOPPING, names, mem)
        self.assertEqual([i["cat"] for i in items], ["Garden", "Garden", "Cupboard"])

    def test_set_fields_checks_aisle_and_marks_pack_asked(self):
        items = mk("Milk")
        names = sl.aisle_names(["Garden"])
        out = sl.set_fields(items, items[0]["id"], cat="garden", names=names)
        self.assertEqual(out[0]["cat"], "Garden")
        with self.assertRaises(ValueError):
            sl.set_fields(items, items[0]["id"], cat="Dairy", names=names)
        out = sl.set_fields(items, items[0]["id"], pack=1)
        self.assertEqual(out[0]["psize"], "known")
        self.assertNotIn("pack", out[0])

    def test_old_other_shows_as_unsorted(self):
        item = sl.with_defaults({"id": "a", "text": "Caviar", "status": "open", "cat": "Other"})
        self.assertEqual(item["cat"], "Unsorted")
        item = sl.with_defaults({"id": "a", "text": "Milk", "status": "open", "cat": "Gone"}, sl.SHOPPING, sl.aisle_names(["Garden"]))
        self.assertEqual(item["cat"], "Unsorted")


class LabelsTest(unittest.TestCase):
    def test_a_label_is_kept_only_when_it_is_one_of_the_three(self):
        items, _ = sl.add_items([], [{"text": "Eggs", "label": "missed"}, {"text": "Apples", "label": "last"}, {"text": "Fish", "label": "nonsense"}, "Tea"], nid)
        self.assertEqual([i.get("label") for i in items], ["missed", "last", None, None])

    def test_editing_an_item_makes_it_ordinary_but_a_tick_in_the_trolley_does_not(self):
        items, _ = sl.add_items([], [{"text": "Eggs", "label": "frequent"}], nid)
        self.assertEqual(sl.set_fields(items, items[0]["id"], got=1)[0].get("label"), "frequent")
        self.assertNotIn("label", sl.set_fields(items, items[0]["id"], qty=2)[0])
        self.assertNotIn("label", sl.rename_item(items, items[0]["id"], "Free range eggs")[0])

    def test_finish_clears_the_basket_and_the_labels_and_gives_the_last_shop(self):
        items, _ = sl.add_items([], [{"text": "Eggs", "label": "frequent", "qty": 2}, {"text": "Milk", "label": "last"}, "Tea"], nid)
        items = sl.set_status(items, items[0]["id"], sl.BOUGHT)
        kept, bought = sl.finish_trip(items)
        self.assertEqual([i["text"] for i in kept], ["Milk", "Tea"])
        self.assertTrue(all("label" not in i for i in kept))
        self.assertEqual([(b["text"], b["qty"]) for b in bought], [("Eggs", 2)])

    def test_frequent_items_are_added_up_to_six_and_never_twice(self):
        due = [{"text": f"Thing {n}", "cat": "Dairy"} for n in range(9)]
        items, added = sl.with_frequent(mk("Thing 0"), due, nid)
        self.assertEqual(added, 6)
        self.assertEqual(len([i for i in items if i.get("label") == "frequent"]), 6)
        self.assertEqual(len([i for i in items if i["text"] == "Thing 0"]), 1)
        again, more = sl.with_frequent(items, due, nid)
        self.assertEqual(more, 0)
        self.assertEqual(again, items)


class ScanTest(unittest.TestCase):
    def test_apply_product_renames_sets_barcode_and_pack_and_clears_label(self):
        items, _ = sl.add_items([], [{"text": "Yoghurt", "label": "last"}, "Milk"], nid)
        yid = items[0]["id"]
        out = sl.apply_product(items, yid, "Ehrmann Yoghurt Treats 5", "5000000000000", 5)
        y = next(i for i in out if i["id"] == yid)
        self.assertEqual((y["text"], y["ean"], y["pack"], y["psize"]), ("Ehrmann Yoghurt Treats 5", "5000000000000", 5, "known"))
        self.assertNotIn("label", y)
        self.assertEqual(len(out), 2)

    def test_apply_product_single_keeps_pack_and_uses_known_aisle(self):
        items, _ = sl.add_items([], ["Yoghurt"], nid)
        out = sl.apply_product(items, items[0]["id"], "Yoghurt Pot", "1234567890128", 1, aisle="Dairy")
        self.assertNotIn("pack", out[0])
        self.assertEqual(out[0]["cat"], "Dairy")

    def test_apply_product_refuses_a_clash_and_an_unknown_item(self):
        items, _ = sl.add_items([], ["Yoghurt", "Ehrmann Light"], nid)
        with self.assertRaises(ValueError):
            sl.apply_product(items, items[0]["id"], "Ehrmann Light", "1234567890128")
        with self.assertRaises(KeyError):
            sl.apply_product(items, "nope", "X", "1234567890128")

    def test_link_ean_leaves_the_name_alone(self):
        items, _ = sl.add_items([], [{"text": "Yoghurt", "photo": "snap-20261212100000-ab12cd34.jpg"}], nid)
        self.assertEqual(items[0]["photo"], "snap-20261212100000-ab12cd34.jpg")
        out = sl.link_ean(items, items[0]["id"], "1234567890128")
        self.assertEqual((out[0]["text"], out[0]["ean"], out[0]["photo"]), ("Yoghurt", "1234567890128", "snap-20261212100000-ab12cd34.jpg"))


class SubstituteTest(unittest.TestCase):
    def test_a_substitute_is_bought_and_says_what_it_replaced(self):
        items = mk("Milk")
        out = sl.add_substitute(items, "Ehrmann Light 4 pack", 2, "Yoghurt Treats 5", nid, "5000000000000", now="t")
        sub = next(i for i in out if i["text"] == "Ehrmann Light 4 pack")
        self.assertEqual((sub["status"], sub["qty"], sub["instead"], sub["ean"], sub["bought_at"]), ("bought", 2, "Yoghurt Treats 5", "5000000000000", "t"))
        self.assertEqual(len(out), 2)

    def test_a_substitute_already_in_the_trolley_gains_the_quantity(self):
        out = sl.add_substitute(mk("Milk"), "Oat milk", 1, "Milk", nid)
        out = sl.add_substitute(out, "Oat milk", 2, "Milk", nid)
        self.assertEqual([(i["text"], i["qty"]) for i in out if i["text"] == "Oat milk"], [("Oat milk", 3)])

    def test_an_empty_substitute_is_refused(self):
        with self.assertRaises(ValueError):
            sl.add_substitute(mk("Milk"), "  ", 1, "Milk", nid)

    def test_swaps_are_remembered_and_offered_only_for_missed_items(self):
        swaps = sl.remember_swap({}, "Yoghurt Treats 5", "Ehrmann Light 4 pack", "5000000000000", "2026-12-12")
        self.assertEqual(sl.remember_swap(swaps, "Milk", "milk", None, "2026-12-12"), swaps)  # the same thing is no swap
        missed = [{"text": "Yoghurt Treats 5", "qty": 2}, {"text": "Bread"}]
        self.assertEqual(sl.swap_offers(swaps, missed), [{"original": "Yoghurt Treats 5", "text": "Ehrmann Light 4 pack", "qty": 2, "ean": "5000000000000"}])
        self.assertEqual(sl.swap_offers(swaps, [{"text": "Bread"}]), [])

    def test_the_newest_swap_wins_and_the_oldest_go_when_full(self):
        swaps = sl.remember_swap({}, "A", "B", None, "2026-01-01")
        swaps = sl.remember_swap(swaps, "A", "C", None, "2026-02-01")
        self.assertEqual(swaps["a"]["text"], "C")
        full = {}
        for n in range(5):
            full = sl.remember_swap(full, f"Item{n}", f"Other{n}", None, f"2026-01-0{n + 1}", limit=3)
        self.assertEqual(sorted(full), ["item2", "item3", "item4"])
