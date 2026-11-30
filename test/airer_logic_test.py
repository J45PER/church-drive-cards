import importlib.util
import pathlib
import unittest
from datetime import datetime, timedelta

spec = importlib.util.spec_from_file_location(
    "airer_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "airer_logic.py"
)
al = importlib.util.module_from_spec(spec)
spec.loader.exec_module(al)


class Settings(unittest.TestCase):
    def test_defaults(self):
        s = al.clean_settings(None)
        self.assertEqual((s["minutes"], s["daily"], s["time"], s["ask"], s["limit"]), (120, False, "00:30", "21:00", 1500))

    def test_the_duration_is_one_of_the_three(self):
        self.assertEqual(al.clean_settings({"minutes": 180})["minutes"], 180)
        self.assertEqual(al.clean_settings({"minutes": 90})["minutes"], 120)
        self.assertEqual(al.clean_settings({"minutes": 240}, {"minutes": 60})["minutes"], 60)

    def test_limit_in_hundreds_between_500_and_2500(self):
        self.assertEqual(al.clean_settings({"limit": 1234})["limit"], 1200)
        self.assertEqual(al.clean_settings({"limit": 99999})["limit"], 2500)
        self.assertEqual(al.clean_settings({"limit": 10})["limit"], 500)
        self.assertEqual(al.clean_settings({"limit": "x"}, {"limit": 900})["limit"], 900)

    def test_times_must_be_clock_times(self):
        self.assertEqual(al.clean_settings({"time": "7:05"})["time"], "07:05")
        self.assertEqual(al.clean_settings({"time": "25:00"})["time"], "00:30")
        self.assertEqual(al.clean_settings({"ask": "nonsense"}, {"ask": "20:15"})["ask"], "20:15")


class Rest(unittest.TestCase):
    def test_cooldown_is_thirty_minutes_from_the_end(self):
        self.assertEqual(al.cooldown_left(1000, None), 0)
        self.assertEqual(al.cooldown_left(1000 + 600, 1000), 1200)
        self.assertEqual(al.cooldown_left(1000 + 1800, 1000), 0)
        self.assertEqual(al.cooldown_left(1000 + 5000, 1000), 0)


class LongEnough(unittest.TestCase):
    def test_a_short_test_needs_no_rest(self):
        self.assertFalse(al.needs_cooldown([[1000, 1060]], 1060))
        self.assertFalse(al.needs_cooldown([[0, 89 * 60]], 89 * 60))

    def test_ninety_minutes_in_two_hours_needs_a_rest(self):
        self.assertTrue(al.needs_cooldown([[0, 90 * 60]], 90 * 60))
        self.assertTrue(al.needs_cooldown([[0, 3 * 3600]], 3 * 3600))

    def test_several_runs_in_the_window_add_up(self):
        self.assertTrue(al.needs_cooldown([[0, 50 * 60], [55 * 60, 100 * 60]], 100 * 60))
        self.assertFalse(al.needs_cooldown([[0, 30 * 60], [60 * 60, 90 * 60]], 90 * 60))

    def test_old_runs_fall_out_of_the_window(self):
        self.assertFalse(al.needs_cooldown([[0, 80 * 60]], 80 * 60 + 3 * 3600))
        self.assertEqual(al.heated_seconds([[0, 3600]], 3600 + 7200 - 1800), 1800)


class Ends(unittest.TestCase):
    def test_a_run_ends_when_its_time_is_up(self):
        self.assertEqual(al.run_end(0, 120, True, None), (7200, "done"))

    def test_the_cheap_rate_ending_cuts_it_short(self):
        self.assertEqual(al.run_end(0, 180, True, 3600), (3600, "cheap"))
        self.assertEqual(al.run_end(0, 60, True, 7200), (3600, "done"))

    def test_without_the_link_the_cheap_end_is_ignored(self):
        self.assertEqual(al.run_end(0, 180, False, 3600), (10800, "done"))

    def test_never_longer_than_three_hours(self):
        end, why = al.run_end(0, 240, False, None)
        self.assertEqual((end, why), (10800, "limit"))


class Schedule(unittest.TestCase):
    def test_next_start_is_tonight_or_tomorrow(self):
        now = datetime(2026, 11, 30, 18, 0)
        self.assertEqual(al.next_occurrence(now, "00:30"), datetime(2026, 12, 1, 0, 30))
        self.assertEqual(al.next_occurrence(now, "23:00"), datetime(2026, 11, 30, 23, 0))
        self.assertEqual(al.next_occurrence(datetime(2026, 12, 1, 0, 40), "00:30"), datetime(2026, 12, 2, 0, 30))

    def test_the_question_is_asked_the_evening_before(self):
        start = datetime(2026, 12, 1, 0, 30)
        self.assertEqual(al.ask_time_for(start, "21:00"), datetime(2026, 11, 30, 21, 0))
        # an ask time after the start's clock time means the day before; one before it means the same day
        self.assertEqual(al.ask_time_for(datetime(2026, 12, 1, 23, 0), "21:00"), datetime(2026, 12, 1, 21, 0))

    def test_question_due_once_between_ask_and_start(self):
        start = datetime(2026, 12, 1, 0, 30)
        self.assertFalse(al.question_due(datetime(2026, 11, 30, 20, 59), start, "21:00", None))
        self.assertTrue(al.question_due(datetime(2026, 11, 30, 21, 0), start, "21:00", None))
        self.assertTrue(al.question_due(start - timedelta(minutes=1), start, "21:00", None))
        self.assertFalse(al.question_due(datetime(2026, 11, 30, 22, 0), start, "21:00", start.isoformat()))
        self.assertFalse(al.question_due(start, start, "21:00", None))


class Protection(unittest.TestCase):
    def test_overpower_needs_ten_seconds_over_the_limit(self):
        trip, since = al.check_overpower(100, 1600, 1500, None)
        self.assertEqual((trip, since), (False, 100))
        self.assertEqual(al.check_overpower(109, 1600, 1500, since), (False, 100))
        self.assertEqual(al.check_overpower(110, 1600, 1500, since), (True, 100))

    def test_a_dip_below_the_limit_starts_the_count_again(self):
        self.assertEqual(al.check_overpower(105, 1400, 1500, 100), (False, None))
        self.assertEqual(al.check_overpower(100, None, 1500, 50), (False, None))

    def test_not_heating_after_five_quiet_minutes(self):
        self.assertEqual(al.check_not_heating(130, 0, 5, None), (False, 130))
        self.assertEqual(al.check_not_heating(429, 0, 5, 130), (False, 130))
        self.assertEqual(al.check_not_heating(430, 0, 5, 130), (True, 130))

    def test_not_judged_while_warming_up_or_when_it_draws(self):
        self.assertEqual(al.check_not_heating(60, 0, 0, None), (False, None))
        self.assertEqual(al.check_not_heating(500, 0, 300, 100), (False, None))


class Words(unittest.TestCase):
    def test_durations(self):
        self.assertEqual(al.words_duration(4320), "1 h 12 min")
        self.assertEqual(al.words_duration(1440), "24 min")
        self.assertEqual(al.words_duration(7200), "2 h")
        self.assertEqual(al.words_duration(40), "40 s")


if __name__ == "__main__":
    unittest.main()
