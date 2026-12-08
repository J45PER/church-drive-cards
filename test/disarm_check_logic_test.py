import asyncio
import importlib
import importlib.util
import pathlib
import sys
import types
import unittest
from datetime import datetime, timezone

ROOT = pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive"
INIT = (ROOT / "__init__.py").read_text()
APP = (ROOT / "notice_actions.py").read_text()


def _fake(name, **attrs):
    m = types.ModuleType(name)
    m.__dict__.update(attrs)
    sys.modules[name] = m
    return m


def _load():
    """The disarm check with stand-ins for the few Home Assistant pieces it imports (Home Assistant isn't installed here)."""
    dt = _fake("homeassistant.util.dt", parse_datetime=lambda t: datetime.fromisoformat(str(t).replace("Z", "+00:00")))
    util = _fake("homeassistant.util", dt=dt)
    _fake("homeassistant", util=util)
    _fake("homeassistant.const", EVENT_STATE_CHANGED="state_changed")
    _fake("homeassistant.core", Event=object, HomeAssistant=object, callback=lambda f: f)
    pkg = types.ModuleType("cd_pkg")
    pkg.__path__ = [str(ROOT)]
    sys.modules["cd_pkg"] = pkg
    return importlib.import_module("cd_pkg.disarm_check"), importlib.import_module("cd_pkg.disarm_check_logic")


dc, logic = _load()
PEOPLE = [
    {"entity_id": "person.ian", "first": "Ian", "name": "Ian Smith", "admin": False},
    {"entity_id": "person.jamie", "first": "Jamie", "name": "Jamie", "admin": True},
]


class LogicTest(unittest.TestCase):
    def test_only_on_to_off_is_checked(self):
        self.assertTrue(logic.should_check("armed_away", "disarmed"))
        self.assertTrue(logic.should_check("pending", "disarmed"))
        self.assertFalse(logic.should_check("unavailable", "disarmed"))  # a restart, not someone
        self.assertFalse(logic.should_check("unknown", "disarmed"))
        self.assertFalse(logic.should_check("disarmed", "armed_away"))
        self.assertFalse(logic.should_check(None, "disarmed"))

    def test_away_is_anything_but_home(self):
        self.assertTrue(logic.is_away("not_home"))
        self.assertTrue(logic.is_away("Nottinghamshire Police HQ"))
        self.assertTrue(logic.is_away("unknown"))
        self.assertFalse(logic.is_away("home"))
        self.assertFalse(logic.is_away(None))

    def test_who_a_login_comes_first_then_the_apps_note_then_ring(self):
        self.assertEqual(logic.pick_person("person.jamie", "Ian Smith", "", 1000, PEOPLE), "person.jamie")
        self.assertEqual(logic.pick_person("", "", "Ian|950", 1000, PEOPLE), "person.ian")
        self.assertEqual(logic.pick_person("", "Ian Smith", "Jamie|100", 1000, PEOPLE), "person.ian")  # the note is stale
        self.assertEqual(logic.pick_person("", "jamie Bloggs", "", 1000, PEOPLE), "person.jamie")

    def test_nobody_can_be_told_when_there_is_no_name(self):
        self.assertEqual(logic.pick_person("", "", "", 1000, PEOPLE), "")
        self.assertEqual(logic.pick_person("", "someone", "", 1000, PEOPLE), "")
        self.assertEqual(logic.pick_person("", "Stranger", "", 1000, PEOPLE), "")

    def test_ring_has_caught_up_when_its_time_is_not_before_the_change(self):
        parse = lambda t: 1000.0 if t == "now" else None
        self.assertTrue(logic.ring_knows({"lastDisarmedTime": "now"}, 1000.0, parse))
        self.assertFalse(logic.ring_knows({"lastDisarmedTime": "now"}, 2000.0, parse))
        self.assertFalse(logic.ring_knows({}, 1000.0, parse))

    def test_a_button_counts_only_soon_after_the_question(self):
        self.assertTrue(logic.answer_valid(1000, 1000 + logic.ANSWER_WINDOW_S))
        self.assertFalse(logic.answer_valid(1000, 1001 + logic.ANSWER_WINDOW_S))
        self.assertFalse(logic.answer_valid(None, 1000))

    def test_words(self):
        self.assertIn("Was it you", logic.ask_text())
        self.assertEqual(logic.rearmed_text("Ian"), "Ian said turning the alarm off wasn't them, so it was set to away.")


class _State:
    def __init__(self, state, attributes=None, user_id=None):
        self.state = state
        self.attributes = attributes or {}
        self.last_changed = datetime(2026, 12, 8, 16, 9, 44, tzinfo=timezone.utc)
        self.context = types.SimpleNamespace(user_id=user_id)


class _States:
    def __init__(self, values):
        self.values = values

    def get(self, entity_id):
        return self.values.get(entity_id)


class _Services:
    def __init__(self):
        self.calls = []

    async def async_call(self, domain, service, data, blocking=False):
        self.calls.append((domain, service, data))


class _Hass:
    def __init__(self, values):
        self.states = _States(values)
        self.services = _Services()


class _People:
    def __init__(self, hass, catches_up=False):
        self.hass = hass
        self.catches_up = catches_up
        self.located, self.sent = [], []

    def people(self):
        return PEOPLE

    def person_for_user(self, user_id):
        return {"ian-login": "person.ian"}.get(user_id, "")

    async def async_locate(self, person_id):
        self.located.append(person_id)
        if self.catches_up:
            self.hass.states.values[person_id] = _State("home")
        return 1

    async def async_notify(self, kind, only, title, message, **kw):
        self.sent.append({"kind": kind, "only": only, "title": title, "message": message, **kw})
        return {}


def run(coro):
    return asyncio.run(coro)


def make(person_state="not_home", catches_up=False, alarm="disarmed", user_id="ian-login", attrs=None):
    hass = _Hass({
        "person.ian": _State(person_state), "person.jamie": _State("home"),
        dc.ALARM: _State(alarm, attrs or {}),
    })
    people = _People(hass, catches_up)
    return hass, people, dc.DisarmCheck(hass, people, ask_after=0)


class BehaviourTest(unittest.TestCase):
    def test_an_away_person_is_pinged_then_asked_with_two_buttons(self):
        hass, people, check = make()
        run(check._check(_State("disarmed", user_id="ian-login")))
        self.assertEqual(people.located, ["person.ian"])
        self.assertEqual(len(people.sent), 1)
        sent = people.sent[0]
        self.assertEqual((sent["kind"], sent["only"]), (None, ["person.ian"]))
        self.assertEqual([a["action"] for a in sent["extra"]["actions"]], ["CD_disarm_ok", "CD_rearm"])
        self.assertEqual(sent["tag"], logic.TAG)

    def test_a_person_at_home_is_not_asked_or_pinged(self):
        hass, people, check = make(person_state="home")
        run(check._check(_State("disarmed", user_id="ian-login")))
        self.assertEqual((people.located, people.sent), ([], []))

    def test_a_phone_that_catches_up_during_the_wait_is_not_asked(self):
        hass, people, check = make(catches_up=True)
        run(check._check(_State("disarmed", user_id="ian-login")))
        self.assertEqual(people.located, ["person.ian"])
        self.assertEqual(people.sent, [])

    def test_an_alarm_set_again_during_the_wait_is_not_asked_about(self):
        hass, people, check = make(alarm="armed_away")
        run(check._check(_State("disarmed", user_id="ian-login")))
        self.assertEqual(people.sent, [])

    def test_a_keypad_name_from_ring_finds_the_person(self):
        attrs = {"lastDisarmedBy": "Ian Smith", "lastDisarmedTime": "2026-12-08T16:09:45+00:00"}
        hass, people, check = make(user_id=None, attrs=attrs)
        run(check._check(_State("disarmed")))
        self.assertEqual(people.located, ["person.ian"])
        self.assertEqual(len(people.sent), 1)

    def test_nobody_is_asked_when_it_cannot_be_told_who(self):
        logic_wait, logic.RING_WAIT_S = logic.RING_WAIT_S, 0
        try:
            hass, people, check = make(user_id=None)
            run(check._check(_State("disarmed")))
        finally:
            logic.RING_WAIT_S = logic_wait
        self.assertEqual((people.located, people.sent), ([], []))

    def test_no_sets_the_alarm_to_away_and_tells_the_administrators(self):
        hass, people, check = make()
        run(check._check(_State("disarmed", user_id="ian-login")))
        people.sent.clear()
        run(check.async_answer("rearm"))
        self.assertEqual(hass.services.calls, [("alarm_control_panel", "alarm_arm_away", {"entity_id": dc.ALARM})])
        self.assertEqual(len(people.sent), 1)
        self.assertEqual(people.sent[0]["only"], ["person.jamie"])
        self.assertIn("Ian said", people.sent[0]["message"])

    def test_yes_does_nothing_more_and_a_second_press_is_ignored(self):
        hass, people, check = make()
        run(check._check(_State("disarmed", user_id="ian-login")))
        people.sent.clear()
        run(check.async_answer("disarm_ok"))
        run(check.async_answer("rearm"))  # the question is spent
        self.assertEqual((hass.services.calls, people.sent), ([], []))

    def test_a_button_with_no_question_asked_does_nothing(self):
        hass, people, check = make()
        run(check.async_answer("rearm"))
        self.assertEqual(hass.services.calls, [])

    def test_an_alarm_already_set_by_someone_is_left_alone(self):
        hass, people, check = make()
        run(check._check(_State("disarmed", user_id="ian-login")))
        hass.states.values[dc.ALARM] = _State("armed_away")
        run(check.async_answer("rearm"))
        self.assertEqual(hass.services.calls, [])


class WiringTest(unittest.TestCase):
    def test_it_is_started_and_its_buttons_are_answered(self):
        self.assertIn("DisarmCheck(hass, people)", INIT)
        self.assertIn("NoticeActions(hass, approvals, airer, disarm_check)", INIT)
        self.assertIn('name in ("rearm", "disarm_ok")', APP)

    def test_the_buttons_are_house_verbs_and_only_ever_arm(self):
        text = (ROOT / "notice_actions_logic.py").read_text()
        self.assertIn('"rearm", "disarm_ok"', text)
        self.assertNotIn("alarm_disarm", (ROOT / "disarm_check.py").read_text())


if __name__ == "__main__":
    unittest.main()
