import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "lux_history_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "lux_history_logic.py"
)
lh = importlib.util.module_from_spec(spec)
spec.loader.exec_module(lh)

NOW = 100 * 3600.0
H = 3600.0


class Levels(unittest.TestCase):
    def test_a_reading_carries_on_until_the_next(self):
        out = lh.bucket_levels([(NOW - 30 * H, "40"), (NOW - 10 * H, "200")], NOW)
        self.assertEqual(len(out), 48)
        self.assertEqual(out[0], 40.0)
        self.assertEqual(out[47], 200.0)
        self.assertEqual(out[27], 40.0)  # 10.5 hours before now: still the earlier reading

    def test_the_brightest_reading_in_a_bucket_wins(self):
        out = lh.bucket_levels([(NOW - 30 * H, "5"), (NOW - 0.4 * H, "90"), (NOW - 0.2 * H, "20")], NOW)
        self.assertEqual(out[47], 90.0)

    def test_nothing_before_the_first_reading(self):
        out = lh.bucket_levels([(NOW - 2 * H, "10")], NOW)
        self.assertIsNone(out[0])
        self.assertEqual(out[47], 10.0)

    def test_unknown_and_unavailable_are_gaps(self):
        out = lh.bucket_levels([(NOW - 30 * H, "50"), (NOW - 3 * H, "unavailable")], NOW)
        self.assertEqual(out[0], 50.0)
        self.assertIsNone(out[47])

    def test_no_readings_at_all(self):
        self.assertEqual(lh.bucket_levels([], NOW), [None] * 48)


class Spans(unittest.TestCase):
    def test_on_then_off(self):
        spans = lh.on_spans([(NOW - 6 * H, "on"), (NOW - 3 * H, "off")], NOW)
        self.assertEqual(spans, [[0.75, 0.875]])

    def test_still_on_runs_to_now(self):
        self.assertEqual(lh.on_spans([(NOW - 12 * H, "on")], NOW), [[0.5, 1.0]])

    def test_on_before_the_window_starts_at_zero(self):
        self.assertEqual(lh.on_spans([(NOW - 30 * H, "on"), (NOW - 20 * H, "off")], NOW), [[0.0, 0.1667]])

    def test_unavailable_counts_as_off(self):
        self.assertEqual(lh.on_spans([(NOW - 6 * H, "on"), (NOW - 3 * H, "unavailable")], NOW), [[0.75, 0.875]])

    def test_overlapping_lights_join_up(self):
        self.assertEqual(lh.merge_spans([[0.5, 0.7], [0.6, 0.8], [0.9, 1.0]]), [[0.5, 0.8], [0.9, 1.0]])

    def test_a_light_that_keeps_coming_on_makes_one_stretch(self):
        self.assertEqual(lh.merge_spans([[0.50, 0.501], [0.504, 0.505], [0.52, 0.521]]), [[0.5, 0.505], [0.52, 0.521]])


if __name__ == "__main__":
    unittest.main()
