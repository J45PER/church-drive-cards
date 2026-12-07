import importlib.util
import pathlib
import unittest

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("heating_guard_logic", ROOT / "heating_guard_logic.py")
hg = importlib.util.module_from_spec(spec)
spec.loader.exec_module(hg)
INIT = (ROOT / "__init__.py").read_text()
GUARD = (ROOT / "heating_guard.py").read_text()


class AllowedTest(unittest.TestCase):
    def test_everyone_may_until_blocked(self):
        self.assertTrue(hg.can_turn_off([], "person.ian"))
        self.assertFalse(hg.can_turn_off(["person.ian"], "person.ian"))
        self.assertTrue(hg.can_turn_off(["person.ian"], "person.jamie"))

    def test_an_administrator_is_never_locked_out(self):
        self.assertTrue(hg.can_turn_off(["person.jamie"], "person.jamie", is_admin=True))

    def test_a_login_with_no_person_may(self):
        self.assertTrue(hg.can_turn_off(["person.ian"], ""))

    def test_set_allowed_adds_and_removes_once(self):
        b = hg.set_allowed([], "person.ian", False)
        self.assertEqual(b, ["person.ian"])
        self.assertEqual(hg.set_allowed(b, "person.ian", False), ["person.ian"])
        self.assertEqual(hg.set_allowed(b, "person.ian", True), [])


class StateTest(unittest.TestCase):
    def test_clean_drops_junk(self):
        s = hg.clean_state({"blocked": ["person.ian", "x", 3], "log": [{"ts": 1, "reason": "nope"}, {"ts": 2, "reason": "too_cold"}], "off": {"downstairs": {"since": 5}, "bad": 3}})
        self.assertEqual(s["blocked"], ["person.ian"])
        self.assertEqual(len(s["log"]), 1)
        self.assertEqual(list(s["off"]), ["downstairs"])
        self.assertEqual(hg.clean_state(None), {"blocked": [], "log": [], "off": {}})

    def test_entry_just_checking_changed_nothing(self):
        self.assertFalse(hg.make_entry(1, "downstairs", "just_checking", "down", "Ian")["applied"])
        e = hg.make_entry(1, "downstairs", "too_cold", "down", "Ian", "heat", 18)
        self.assertTrue(e["applied"])
        self.assertEqual(e["target"], 18.0)

    def test_prune_keeps_recent(self):
        old = hg.make_entry(0, "z", "too_hot", "down", "Ian")
        new = hg.make_entry(100 * 86400, "z", "too_hot", "down", "Ian")
        self.assertEqual(hg.prune([old, new], 100 * 86400), [new])


class SourceTest(unittest.TestCase):
    def test_classify(self):
        self.assertEqual(hg.classify("u1", None), "person")
        self.assertEqual(hg.classify(None, "c1"), "automation")
        self.assertEqual(hg.classify(None, None), "outside")

    def test_only_an_outside_off_is_put_back(self):
        self.assertTrue(hg.should_put_back("outside", "off", True, False))
        self.assertFalse(hg.should_put_back("automation", "off", True, False))
        self.assertFalse(hg.should_put_back("outside", "heat", True, False))
        self.assertFalse(hg.should_put_back("outside", "off", False, False))  # a zone on Manual is left alone
        self.assertFalse(hg.should_put_back("outside", "off", True, True))  # somebody turned it off properly meanwhile

    def test_previous_mode(self):
        self.assertEqual(hg.previous_mode("heat", ["off", "heat"]), "heat")
        self.assertEqual(hg.previous_mode("off", ["off", "heat"]), "heat")
        self.assertEqual(hg.previous_mode("auto", ["off", "heat"]), "heat")
        self.assertIsNone(hg.previous_mode("off", ["off"]))


class ReminderTest(unittest.TestCase):
    def test_due_after_a_day_once(self):
        e = {"since": 0.0, "reminded": False}
        self.assertFalse(hg.reminder_due(e, 23 * 3600))
        self.assertTrue(hg.reminder_due(e, 24 * 3600))
        self.assertFalse(hg.reminder_due({"since": 0.0, "reminded": True}, 48 * 3600))

    def test_words(self):
        self.assertEqual(hg.put_back_text("Downstairs", "Clive")[0], "Downstairs was turned off at the Nest")
        self.assertIn("switch it off in the Clive app or Home Assistant", hg.put_back_text("Downstairs", "Clive")[1])
        self.assertEqual(hg.reminder_text("Downstairs", 0, "Clive", "21:10", True)[0], "Downstairs heating is still off")
        self.assertIn("yesterday at 21:10", hg.reminder_text("Downstairs", 0, "Clive", "21:10", True)[1])


class BlockedOffTest(unittest.TestCase):
    def test_only_a_person_with_off_hidden_is_undone(self):
        self.assertTrue(hg.should_block_off("person", ["person.ian"], "person.ian"))
        self.assertFalse(hg.should_block_off("person", ["person.ian"], "person.jamie"))
        self.assertFalse(hg.should_block_off("person", ["person.jamie"], "person.jamie", is_admin=True))
        self.assertFalse(hg.should_block_off("person", ["person.ian"], ""))

    def test_automations_and_the_nest_are_not_a_person(self):
        self.assertFalse(hg.should_block_off("automation", ["person.ian"], "person.ian"))
        self.assertFalse(hg.should_block_off("outside", ["person.ian"], "person.ian"))

    def test_the_words_to_the_person(self):
        title, message = hg.blocked_off_text("Upstairs", "Clive")
        self.assertEqual(title, "Upstairs can't be turned off from your account")
        self.assertIn("Clive turned it back on", message)
        self.assertIn("ask one of them", message)


class WiringTest(unittest.TestCase):
    def test_websocket_commands_are_registered(self):
        for name in ("ws_heating_guard", "ws_heating_guard_set", "ws_heating_guard_reason"):
            self.assertIn(f"{name}, ", INIT)

    def test_set_is_for_administrators_only(self):
        i = INIT.index("async def ws_heating_guard_set")
        self.assertIn("require_admin", INIT[i - 200:i])

    def test_a_blocked_off_is_put_back_and_only_that_person_is_told(self):
        self.assertIn("self._blocked_from_off(ctx.user_id) and self._controlled(zone)", GUARD)
        self.assertIn("_put_back_blocked", GUARD)
        self.assertIn("self._notify(None, [person]", GUARD)
        self.assertIn("people_obj.person_for_user", INIT)

    def test_automations_and_clive_are_not_put_back(self):
        self.assertIn('source == "outside" and self._controlled(zone)', GUARD)


if __name__ == "__main__":
    unittest.main()
