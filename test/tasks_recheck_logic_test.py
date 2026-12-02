import importlib.util
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("tasks_recheck_logic", ROOT / "tasks_recheck_logic.py")
tl = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tl)


class Gap(unittest.TestCase):
    def test_the_first_pull_runs(self):
        self.assertTrue(tl.should_run(None, 1000.0))

    def test_a_second_pull_inside_the_gap_does_nothing(self):
        self.assertFalse(tl.should_run(1000.0, 1000.0 + tl.RECHECK_GAP_S - 0.1))
        self.assertFalse(tl.should_run(1000.0, 1000.0))

    def test_a_pull_after_the_gap_runs_again(self):
        self.assertTrue(tl.should_run(1000.0, 1000.0 + tl.RECHECK_GAP_S))
        self.assertTrue(tl.should_run(1000.0, 5000.0))

    def test_a_clock_that_went_backwards_does_not_block_it_for_ever(self):
        self.assertTrue(tl.should_run(5000.0, 1000.0))

    def test_the_wait_before_the_sweep_is_short_but_not_nothing(self):
        self.assertTrue(0 < tl.SETTLE_S <= 5)


class Wiring(unittest.TestCase):
    """The integration can't be imported without Home Assistant, so the wiring is checked in its source."""

    source = (ROOT / "__init__.py").read_text(encoding="utf-8")
    const = (ROOT / "const.py").read_text(encoding="utf-8")
    health = (ROOT / "health.py").read_text(encoding="utf-8")

    def test_the_command_and_event_are_named_once_in_const(self):
        self.assertIn('WS_TASKS_RECHECK = "church_drive/tasks/recheck"', self.const)
        self.assertIn('EVENT_TASKS_RECHECK = "church_drive_tasks_recheck"', self.const)

    def test_the_command_is_registered(self):
        loop = self.source[self.source.index("for command in ("):]
        loop = loop[: loop.index("):")]
        self.assertIn("ws_tasks_recheck", loop)

    def test_the_command_rechecks_health_then_fires_the_event_after_a_pause(self):
        body = self.source[self.source.index("async def ws_tasks_recheck"):]
        body = body[: body.index("\n\n\n")]
        order = [body.index(x) for x in ("tasks_recheck_should_run", "health.recheck()", "asyncio.sleep", "EVENT_TASKS_RECHECK")]
        self.assertEqual(order, sorted(order))
        # It answers before the pause, so the app is not kept waiting.
        self.assertLess(body.index("send_result(msg[\"id\"], {\"ok\": True, \"skipped\": False})"), body.index("asyncio.sleep"))

    def test_the_health_recheck_is_the_minute_check(self):
        m = re.search(r"def recheck\(self\) -> None:.*?self\._tick\(\)", self.health, re.S)
        self.assertIsNotNone(m)


if __name__ == "__main__":
    unittest.main()
