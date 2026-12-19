import importlib.util
import pathlib
import unittest
from datetime import date

base = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"


def load(name):
    spec = importlib.util.spec_from_file_location(name, base / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


bl = load("bins_logic")
bo = load("bolsover_logic")
TODAY = date(2026, 12, 11)  # a Friday


class Naming(unittest.TestCase):
    def test_each_bin_is_known_by_its_name_or_its_colour(self):
        self.assertEqual(bl.bin_key("Black bin"), "general")
        self.assertEqual(bl.bin_key("General waste"), "general")
        self.assertEqual(bl.bin_key("Burgundy"), "recycling")
        self.assertEqual(bl.bin_key("Garden waste"), "garden")
        self.assertEqual(bl.bin_key("Green"), "garden")
        self.assertEqual(bl.bin_key("Food caddy"), "food")
        self.assertEqual(bl.bin_key("brown"), "food")
        self.assertEqual(bl.bin_key("recycling"), "recycling")

    def test_nonsense_is_no_bin(self):
        self.assertIsNone(bl.bin_key(""))
        self.assertIsNone(bl.bin_key(None))
        self.assertIsNone(bl.bin_key("Christmas tree"))

    def test_the_four_bins_have_the_councils_colours(self):
        self.assertEqual([(b["name"], b["colour"]) for b in bl.BINS], [("General", "Black"), ("Recycling", "Burgundy"), ("Garden", "Green"), ("Food caddy", "Brown")])


class Cleaning(unittest.TestCase):
    def test_dates_are_checked_sorted_and_a_day_written_twice_is_joined(self):
        got = bl.clean({"collections": [
            {"date": "2026-12-24", "bins": ["food"]},
            {"date": "2026-12-17", "bins": ["Black", "recycling"]},
            {"date": "2026-12-17", "bins": ["garden", "black"]},
            {"date": "not a date", "bins": ["general"]},
            {"date": "2026-12-31", "bins": ["spaceship"]},
        ]}, TODAY)
        self.assertEqual(got, [{"date": "2026-12-17", "bins": ["general", "recycling", "garden"]}, {"date": "2026-12-24", "bins": ["food"]}])

    def test_long_past_dates_are_dropped(self):
        got = bl.clean([{"date": "2026-11-01", "bins": ["general"]}, {"date": "2026-12-01", "bins": ["general"]}], TODAY)
        self.assertEqual([c["date"] for c in got], ["2026-12-01"])

    def test_junk_is_an_empty_schedule(self):
        self.assertEqual(bl.clean(None), [])
        self.assertEqual(bl.clean({"collections": "no"}), [])

    def test_a_single_bin_given_as_text_is_read(self):
        self.assertEqual(bl.clean([{"date": "2026-12-17", "bins": "black"}]), [{"date": "2026-12-17", "bins": ["general"]}])


class Reminder(unittest.TestCase):
    SCHEDULE = [{"date": "2026-12-17", "bins": ["general", "recycling"]}, {"date": "2026-12-24", "bins": ["garden"]}]

    def test_the_evening_before_names_the_types(self):
        self.assertEqual(bl.reminder(self.SCHEDULE, date(2026, 12, 16)), ("Collection tomorrow", "General Waste (Black) and Recycling Bin (Burgundy) go out tomorrow."))

    def test_one_bin_reads_as_one(self):
        self.assertEqual(bl.reminder(self.SCHEDULE, date(2026, 12, 23))[1], "Garden Waste (Green) goes out tomorrow.")

    def test_nothing_when_no_bins_go_out_tomorrow(self):
        self.assertIsNone(bl.reminder(self.SCHEDULE, date(2026, 12, 18)))

    def test_it_goes_once_a_day(self):
        self.assertIsNone(bl.due_reminder(self.SCHEDULE, date(2026, 12, 16), "2026-12-16"))
        self.assertIsNotNone(bl.due_reminder(self.SCHEDULE, date(2026, 12, 16), "2026-12-09"))

    def test_the_hour_is_sane(self):
        self.assertEqual(bl.hour_ok(20), 20)
        self.assertEqual(bl.hour_ok(99), 19)
        self.assertEqual(bl.hour_ok("x"), 19)

    def test_upcoming_starts_today(self):
        self.assertEqual([c["date"] for c in bl.upcoming(self.SCHEDULE, date(2026, 12, 17))], ["2026-12-17", "2026-12-24"])
        self.assertEqual([c["date"] for c in bl.upcoming(self.SCHEDULE, date(2026, 12, 18))], ["2026-12-24"])


class Bolsover(unittest.TestCase):
    def test_the_weeks_alternate_from_the_councils_week_one(self):
        self.assertEqual(bo.week_parity(date(2024, 1, 8)), "1")
        self.assertEqual(bo.week_parity(date(2024, 1, 15)), "2")
        self.assertEqual(bo.week_parity(date(2024, 1, 22)), "1")
        # Across a year end the weeks keep alternating.
        self.assertNotEqual(bo.week_parity(date(2025, 12, 29)), bo.week_parity(date(2026, 1, 5)))

    def test_the_route_is_a_weekday(self):
        self.assertEqual(bo.weekday_of("Thursday A"), 3)
        self.assertEqual(bo.weekday_of("Mo"), 0)
        self.assertIsNone(bo.weekday_of("Sunday"))
        self.assertIsNone(bo.weekday_of(None))

    def test_black_and_burgundy_take_turns_on_the_routes_day(self):
        # 2026-12-17 is a Thursday; its week's Monday is 2026-12-14, 153 weeks after the epoch (odd, so "2").
        self.assertEqual(bo.week_parity(date(2026, 12, 17)), "2")
        got = bo.collections_from({"Route": "Thursday B", "WeekBlack": "2", "WeekBandG": "1"}, TODAY, weeks=4)
        self.assertEqual(got, [
            {"date": "2026-12-17", "bins": ["general", "food"]},
            {"date": "2026-12-24", "bins": ["recycling", "food"]},  # garden is on its winter break; the food caddy goes out every week
            {"date": "2026-12-31", "bins": ["general", "food"]},
            {"date": "2027-01-07", "bins": ["recycling", "food"]},
        ])

    def test_this_is_the_councils_own_answer_for_a_south_thursday(self):
        # What the council's page showed on 2026-12-11 for a Thursday route "ThS": 17/12 black and brown, 31/12 black and brown, 07/01 burgundy and brown.
        got = bo.collections_from({"Route": "ThS", "WeekBlack": "2", "WeekBandG": "1"}, TODAY, weeks=4)
        self.assertEqual([(c["date"], c["bins"]) for c in got], [
            ("2026-12-17", ["general", "food"]), ("2026-12-24", ["recycling", "food"]), ("2026-12-31", ["general", "food"]), ("2027-01-07", ["recycling", "food"]),
        ])

    def test_the_garden_bin_comes_back_the_week_the_council_says(self):
        self.assertEqual(bo.garden_restart(2027, north=False), date(2027, 3, 15))  # "week commencing 15th March 2027"
        self.assertEqual(bo.garden_restart(2027, north=True), date(2027, 3, 22))  # "week commencing 22nd March 2027"
        # Burgundy days that spring are 18 March and 1 April (black is the week between).
        south = bo.collections_from({"Route": "ThS", "WeekBlack": "2", "WeekBandG": "1"}, date(2027, 3, 8), weeks=5)
        self.assertEqual([(c["date"], "garden" in c["bins"]) for c in south if "recycling" in c["bins"]], [("2027-03-18", True), ("2027-04-01", True)])
        # The north restarts a week later: the 18th (week of the 15th) still has no garden bin, 1 April does.
        north = bo.collections_from({"Route": "ThN", "WeekBlack": "2", "WeekBandG": "1"}, date(2027, 3, 8), weeks=5)
        self.assertEqual([(c["date"], "garden" in c["bins"]) for c in north if "recycling" in c["bins"]], [("2027-03-18", False), ("2027-04-01", True)])

    def test_the_garden_bin_runs_through_the_summer(self):
        summer = bo.collections_from({"Route": "ThS", "WeekBlack": "2", "WeekBandG": "1"}, date(2027, 6, 1), weeks=4)
        self.assertTrue(all("garden" in c["bins"] for c in summer if "recycling" in c["bins"]))

    def test_north_and_south_are_told_by_the_routes_last_letter(self):
        self.assertTrue(bo.is_north("ThN"))
        self.assertFalse(bo.is_north("ThS"))
        self.assertFalse(bo.is_north(None))

    def test_the_lookup_wants_twelve_digits(self):
        self.assertEqual(bo.lookup_key("10013065085"), "010013065085")
        self.assertEqual(bo.lookup_key("100030064601"), "100030064601")

    def test_it_starts_today_when_today_is_the_day(self):
        got = bo.collections_from({"Route": "Friday", "WeekBlack": "2", "WeekBandG": "1"}, TODAY, weeks=2)
        self.assertEqual(got[0]["date"], "2026-12-11")

    def test_a_bad_answer_is_refused(self):
        for row in (None, {}, {"Route": "Thursday", "WeekBlack": "3", "WeekBandG": "1"}, {"Route": "Someday", "WeekBlack": "1", "WeekBandG": "2"}):
            with self.assertRaises(ValueError):
                bo.collections_from(row, TODAY)

    def test_the_row_is_found_in_the_answer(self):
        row = {"Route": "Thursday", "WeekBlack": "1", "WeekBandG": "2"}
        self.assertEqual(bo.row_of({"integration": {"transformed": {"rows_data": {"0": row}}}}), row)
        self.assertIsNone(bo.row_of({"integration": {}}))

    def test_an_address_number_is_digits(self):
        self.assertEqual(bo.uprn_ok(" 100 031 2345 "), "1000312345")
        self.assertEqual(bo.uprn_ok("1000312345"), "1000312345")
        self.assertEqual(bo.uprn_ok("abc"), "")
        self.assertEqual(bo.uprn_ok(""), "")
        self.assertEqual(bo.uprn_ok("1" * 13), "")

    def test_later_dates_are_added_and_hand_edits_kept(self):
        have = [{"date": "2026-12-17", "bins": ["general", "food"]}]
        fresh = [{"date": "2026-12-17", "bins": ["general"]}, {"date": "2026-12-24", "bins": ["recycling"]}]
        self.assertEqual(bo.extend(have, fresh, TODAY), have + [fresh[1]])

    def test_it_asks_for_more_when_running_out(self):
        self.assertTrue(bo.needs_more([{"date": "2027-01-01", "bins": ["general"]}], TODAY))
        self.assertFalse(bo.needs_more([{"date": "2027-06-01", "bins": ["general"]}], TODAY))
        self.assertTrue(bo.needs_more([], TODAY))


class Nudges(unittest.TestCase):
    def test_bank_holidays_land_on_weekdays(self):
        self.assertEqual([str(d) for d, n in bl.bank_holidays(2026) if n in ("Christmas Day", "Boxing Day")], ["2026-12-25", "2026-12-28"])
        self.assertEqual([str(d) for d, n in bl.bank_holidays(2027) if n in ("Christmas Day", "Boxing Day")], ["2027-12-27", "2027-12-28"])
        self.assertEqual(str(bl.easter(2027)), "2027-03-28")
        for year in (2026, 2027, 2028):
            self.assertTrue(all(d.weekday() < 5 for d, _ in bl.bank_holidays(year)))

    def test_the_holiday_nudge_goes_a_week_before_and_once(self):
        self.assertIsNone(bl.holiday_nudge(date(2026, 12, 10), ""))
        found = bl.holiday_nudge(date(2026, 12, 18), "")
        self.assertEqual(found[2], "2026-12-25")
        self.assertIn("Christmas Day and Boxing Day are coming up", found[1])
        self.assertIsNone(bl.holiday_nudge(date(2026, 12, 19), "2026-12-25"))
        self.assertEqual(bl.holiday_nudge(date(2027, 3, 22), "")[2], "2027-03-26")

    def test_it_asks_for_dates_when_under_two_weeks_are_left_then_weekly(self):
        low = [{"date": "2026-12-20", "bins": ["food"]}]
        self.assertIn("10 more days", bl.low_nudge(low, TODAY, "")[1])
        self.assertIsNone(bl.low_nudge(low, TODAY, "2026-12-08"))
        self.assertIsNotNone(bl.low_nudge(low, TODAY, "2026-12-04"))
        self.assertIsNone(bl.low_nudge([{"date": "2027-02-01", "bins": ["food"]}], TODAY, ""))
        self.assertIsNone(bl.low_nudge([], TODAY, ""))


if __name__ == "__main__":
    unittest.main()


class BinsClassMethods(unittest.TestCase):
    def test_no_method_is_defined_twice(self):
        # A second `schedule` once replaced the one the app reads, and the Bins card sat on "Loading the bin days".
        import ast
        import pathlib
        tree = ast.parse((pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive" / "bins.py").read_text())
        cls = next(n for n in tree.body if isinstance(n, ast.ClassDef) and n.name == "Bins")
        names = [n.name for n in cls.body if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef))]
        self.assertEqual([n for n in set(names) if names.count(n) > 1], [])
