import importlib.util
import pathlib
import unittest
from datetime import datetime, timedelta, timezone

spec = importlib.util.spec_from_file_location(
    "calendar_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "calendar_logic.py"
)
cl = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cl)

UTC = timezone.utc


def ev(id="g:1", title="Dentist", start="2026-12-18T09:00:00+00:00", end="2026-12-18T10:00:00+00:00", all_day=False, remind=None, cal="gp"):
    return {"id": id, "cal": cal, "title": title, "start": start, "end": end, "all_day": all_day, "remind": remind}


class Google(unittest.TestCase):
    def test_timed_event_with_its_own_reminder(self):
        item = {"id": "abc", "summary": "Pay school trip money", "start": {"dateTime": "2026-12-18T12:00:00Z"},
                "end": {"dateTime": "2026-12-18T12:15:00Z"}, "reminders": {"useDefault": False, "overrides": [{"method": "popup", "minutes": 30}, {"method": "email", "minutes": 5}]}}
        e = cl.from_google(item, "gf")
        self.assertEqual(e["id"], "g:abc")
        self.assertEqual(e["title"], "Pay school trip money")
        self.assertFalse(e["all_day"])
        self.assertEqual(e["remind"], 30)  # the popup one; the e-mail reminder is not ours

    def test_people_are_the_other_attendees(self):
        item = {"id": "a", "summary": "Parents evening", "start": {"dateTime": "2026-12-18T12:00:00Z"}, "end": {"dateTime": "2026-12-18T13:00:00Z"},
                "attendees": [{"email": "me@x.com", "self": True}, {"email": "sam@x.com"}, {"email": "room@x.com", "resource": True}]}
        self.assertEqual(cl.from_google(item, "c")["people"], ["sam@x.com"])

    def test_default_reminders_come_from_the_calendar(self):
        item = {"id": "a", "summary": "x", "start": {"dateTime": "2026-12-18T12:00:00+00:00"}, "end": {"dateTime": "2026-12-18T13:00:00+00:00"}, "reminders": {"useDefault": True}}
        self.assertEqual(cl.from_google(item, "c", [{"method": "popup", "minutes": 10}])["remind"], 10)
        self.assertIsNone(cl.from_google(item, "c", [])["remind"])

    def test_all_day_and_cancelled(self):
        item = {"id": "a", "summary": "Last day of term", "start": {"date": "2026-12-18"}, "end": {"date": "2026-12-19"}}
        e = cl.from_google(item, "c")
        self.assertTrue(e["all_day"])
        self.assertEqual(e["start"], "2026-12-18")
        self.assertIsNone(cl.from_google({**item, "status": "cancelled"}, "c"))
        self.assertIsNone(cl.from_google({"id": "a", "start": {}}, "c"))
        self.assertEqual(cl.from_google({**item, "summary": ""}, "c")["title"], "(No title)")


class Microsoft(unittest.TestCase):
    def test_timed_event(self):
        item = {"id": "AAA", "subject": "Team catch-up", "start": {"dateTime": "2026-12-18T14:30:00.0000000", "timeZone": "UTC"},
                "end": {"dateTime": "2026-12-18T15:15:00.0000000", "timeZone": "UTC"}, "isAllDay": False, "isReminderOn": True, "reminderMinutesBeforeStart": 15}
        e = cl.from_microsoft(item, "ow")
        self.assertEqual(e["id"], "m:AAA")
        self.assertEqual(e["start"], "2026-12-18T14:30:00+00:00")
        self.assertEqual(e["remind"], 15)

    def test_people_are_the_attendees(self):
        item = {"id": "A", "subject": "Catch-up", "start": {"dateTime": "2026-12-18T14:30:00.0000000"}, "end": {"dateTime": "2026-12-18T15:00:00.0000000"},
                "attendees": [{"emailAddress": {"address": "sam@x.com", "name": "Sam"}, "type": "required"}, {"emailAddress": {}}]}
        self.assertEqual(cl.from_microsoft(item, "c")["people"], ["sam@x.com"])

    def test_reminder_off_and_all_day_and_cancelled(self):
        item = {"id": "A", "subject": "Birthday", "start": {"dateTime": "2026-12-22T00:00:00.0000000"}, "end": {"dateTime": "2026-12-23T00:00:00.0000000"}, "isAllDay": True, "isReminderOn": False, "reminderMinutesBeforeStart": 1080}
        e = cl.from_microsoft(item, "c")
        self.assertTrue(e["all_day"])
        self.assertEqual(e["start"], "2026-12-22")
        self.assertIsNone(e["remind"])
        self.assertIsNone(cl.from_microsoft({**item, "isCancelled": True}, "c"))


class Detect(unittest.TestCase):
    def test_clear_to_dos(self):
        for title in ("Pay school trip money", "Book Christmas food slot", "Return Amazon parcel", "Renew car tax", "Collect turkey", "✅ Pay window cleaner"):
            self.assertTrue(cl.detect(title)[0], title)

    def test_meetings_stay_events(self):
        for title in ("Dentist", "Team catch-up", "Football", "Carols at church", "Dinner at Mum's"):
            self.assertFalse(cl.detect(title)[0], title)

    def test_why(self):
        self.assertEqual(cl.detect("Pay school trip money")[1], "Starts with “Pay”")
        self.assertEqual(cl.detect("Renew car tax", all_day=True)[1], "Starts with “Renew”, all day")
        self.assertIn("Deadline", cl.detect("Tax deadline")[1])

    def test_learning_not_a_task(self):
        model = {}
        model = cl.learn(model, "Check in with Nan", "not")
        self.assertTrue(cl.detect("Check dentist letter", model)[0])  # one answer is not enough
        model = cl.learn(model, "Check the boiler booking", "not")
        self.assertFalse(cl.detect("Check something else", model)[0])  # twice: "check" stops being a to-do for this person

    def test_learning_that_something_is_a_task(self):
        model = {}
        self.assertFalse(cl.detect("Nan's present", model)[0])
        model = cl.learn(cl.learn(model, "Nan's present", "task"), "Nan's cake", "done")
        self.assertTrue(cl.detect("Nan's visit", model)[0])
        self.assertIn("Nan's", cl.detect("Nan's visit", model)[1])

    def test_a_clean_model_ignores_junk(self):
        self.assertEqual(cl.clean_model("x"), {"yes": {}, "not": {}})
        self.assertEqual(cl.clean_model({"yes": {"pay": 3, "BAD WORD": 2, "x": -1}, "not": {"call": "2"}}), {"yes": {"pay": 3}, "not": {}})


class State(unittest.TestCase):
    def test_marks_win_over_detection(self):
        e = ev(title="Pay school trip money")
        self.assertEqual(cl.state_of(e, {}, {}), ("task", "Starts with “Pay”"))
        self.assertEqual(cl.state_of(e, {"g:1": "not"}, {}), ("not", ""))
        self.assertEqual(cl.state_of(e, {"g:1": "done"}, {}), ("done", ""))
        self.assertEqual(cl.state_of(ev(title="Dentist"), {"g:1": "task"}, {}), ("task", ""))
        self.assertEqual(cl.state_of(ev(title="Dentist"), {}, {}), ("none", ""))

    def test_set_mark(self):
        m = cl.set_mark({}, "g:1", "task")
        self.assertEqual(m, {"g:1": "task"})
        self.assertEqual(cl.set_mark(m, "g:1", "done"), {"g:1": "done"})
        self.assertEqual(cl.set_mark(m, "g:1", None), {})
        self.assertEqual(cl.set_mark({"x": "junk"}, "g:1", "bogus"), {})

    def test_the_tick(self):
        self.assertEqual(cl.ticked_title("Pay window cleaner"), "✅ Pay window cleaner")
        self.assertEqual(cl.ticked_title("✅ Pay window cleaner"), "✅ Pay window cleaner")
        self.assertEqual(cl.unticked_title("✅ Pay window cleaner"), "Pay window cleaner")
        self.assertEqual(cl.unticked_title("Pay window cleaner"), "Pay window cleaner")


class When(unittest.TestCase):
    def test_due_text(self):
        self.assertEqual(cl.due_text(ev(start="2026-12-18T12:00:00+00:00")), "2026-12-18 12:00")
        self.assertEqual(cl.due_text(ev(start="2026-12-21", all_day=True)), "2026-12-21")
        london = timezone(timedelta(hours=1))
        self.assertEqual(cl.due_text(ev(start="2026-06-18T12:00:00+00:00"), london), "2026-06-18 13:00")

    def test_reminder_uses_the_calendars_own(self):
        e = ev(start="2026-12-18T12:00:00+00:00", remind=30)
        self.assertEqual(cl.reminder_at(e), datetime(2026, 12, 18, 11, 30, tzinfo=UTC))

    def test_reminder_defaults(self):
        self.assertEqual(cl.reminder_at(ev(start="2026-12-18T12:00:00+00:00")), datetime(2026, 12, 18, 11, 30, tzinfo=UTC))
        self.assertEqual(cl.reminder_at(ev(start="2026-12-21", all_day=True)), datetime(2026, 12, 21, 8, 0, tzinfo=UTC))
        self.assertEqual(cl.reminder_at(ev(start="2026-12-21", all_day=True, remind=0)), datetime(2026, 12, 21, 0, 0, tzinfo=UTC))
        self.assertIsNone(cl.reminder_at({"start": "junk"}))

    def test_reminders_due_once(self):
        a = ev("g:a", start="2026-12-18T12:00:00+00:00", remind=30)  # 11:30
        b = ev("g:b", start="2026-12-18T12:00:00+00:00", remind=10)  # 11:50
        t = lambda h, m: datetime(2026, 12, 18, h, m, tzinfo=UTC)
        self.assertEqual([e["id"] for e in cl.reminders_due([b, a], t(11, 0), t(11, 40))], ["g:a"])
        self.assertEqual([e["id"] for e in cl.reminders_due([b, a], t(11, 30), t(11, 55))], ["g:b"])  # 11:30 itself was in the last window
        self.assertEqual(cl.reminders_due([a, b], t(11, 55), t(12, 30)), [])


class Prefs(unittest.TestCase):
    def test_colours(self):
        self.assertEqual(cl.clean_colour("#81c995"), "#81C995")
        self.assertEqual(cl.clean_colour("#B5DB63"), "#B5DB63")
        self.assertIsNone(cl.clean_colour("#123456"))
        self.assertIsNone(cl.clean_colour("red"))

    def test_prefs_and_visible(self):
        prefs = cl.clean_prefs({"gp": {"on": False, "colour": "#8AB4F8"}, "gf": {"colour": "bogus"}, 5: {}, "x": "no"})
        self.assertEqual(prefs, {"gp": {"on": False, "colour": "#8AB4F8", "tasks": True, "notify": True}, "gf": {"on": True, "colour": "#B5DB63", "tasks": True, "notify": True}})
        events = [ev("g:1", cal="gp"), ev("g:2", cal="gf"), ev("g:3", cal="unknown")]
        self.assertEqual([e["id"] for e in cl.visible(events, prefs)], ["g:2", "g:3"])

    def test_settings_follow_a_calendar_whose_id_changed(self):
        prefs = cl.clean_prefs({"m:old": {"on": False, "colour": "#8AB4F8", "tasks": False, "name": "Family Calendar", "account": "a1"}, "m:keep": {"name": "Calendar", "account": "a1"}})
        self.assertEqual(prefs["m:old"]["name"], "Family Calendar")
        # The new id of the same calendar takes its settings; one that is still listed is never taken.
        self.assertTrue(cl.adopt_pref(prefs, "m:new", "Family Calendar", "a1", {"m:new", "m:keep"}))
        self.assertNotIn("m:old", prefs)
        self.assertEqual((prefs["m:new"]["on"], prefs["m:new"]["colour"], prefs["m:new"]["tasks"]), (False, "#8AB4F8", False))
        self.assertFalse(cl.adopt_pref(prefs, "m:other", "Calendar", "a1", {"m:other", "m:keep"}))  # m:keep is still listed
        self.assertFalse(cl.adopt_pref(prefs, "m:x", "Nothing", "a1", {"m:x"}))
        self.assertFalse(cl.adopt_pref(prefs, "m:new", "Family Calendar", "a1", {"m:new"}))  # already has settings
        self.assertTrue(cl.adopt_pref({"m:o": {"name": "Family Calendar", "account": "a2"}}, "m:n", "Family Calendar", "a1", {"m:n"}))  # the account was signed in again
        # Two signed-in accounts each have a "Calendar": one never takes the other's settings (they used to swap at every sync).
        both = {"m:a": {"name": "Calendar", "account": "a1", "colour": "#111111"}}
        self.assertFalse(cl.adopt_pref(both, "m:b", "Calendar", "a2", {"m:b"}, {"a1", "a2"}))
        self.assertIn("m:a", both)
        self.assertTrue(cl.adopt_pref(both, "m:b", "Calendar", "a2", {"m:b"}, {"a2"}))  # its account was removed: the settings follow
        two = {"m:o": {"name": "Calendar", "account": "a2"}, "m:p": {"name": "Calendar", "account": "a3"}}
        self.assertFalse(cl.adopt_pref(two, "m:n", "Calendar", "a1", {"m:n"}))  # two could be it: leave both

    def test_for_app(self):
        prefs = cl.clean_prefs({"gp": {"on": True, "colour": "#8AB4F8"}})
        e = ev("g:7", title="Pay window cleaner", start="2026-12-29", all_day=True, cal="gp")
        out = cl.for_app(e, {}, {}, prefs)
        self.assertEqual((out["state"], out["due"], out["colour"], out["title"]), ("task", "2026-12-29", "#8AB4F8", "Pay window cleaner"))
        done = cl.for_app(e, {"g:7": "done"}, {}, prefs)
        self.assertEqual((done["state"], done["title"]), ("done", "✅ Pay window cleaner"))
        plain = cl.for_app(ev(title="Dentist"), {}, {}, {})
        self.assertEqual((plain["state"], plain["due"], plain["colour"]), ("none", "", "#B5DB63"))


class Config(unittest.TestCase):
    def test_providers_need_their_keys(self):
        self.assertEqual(cl.clean_config(None), {})
        self.assertEqual(cl.clean_config({"google": {"client_id": "a"}}), {})
        got = cl.clean_config({"google": {"client_id": " a ", "client_secret": "b"}, "microsoft": {"client_id": "c"}})
        self.assertEqual(got, {"google": {"client_id": "a", "client_secret": "b"}, "microsoft": {"client_id": "c"}})

    def test_ticked_title_is_done(self):
        self.assertEqual(cl.state_of(ev("g:a", title="✅ Pay school trip"), {}, {})[0], "done")
        self.assertEqual(cl.state_of(ev("g:a", title="✅ Pay school trip"), {"g:a": "not"}, {})[0], "not")

    def test_notice_text(self):
        now = datetime(2026, 12, 18, 9, 0, tzinfo=UTC)
        self.assertEqual(cl.notice_text(ev("g:a", title="Dentist", start="2026-12-18T15:30:00+00:00"), UTC, now), ("Dentist", "Today at 15:30"))
        self.assertEqual(cl.notice_text(ev("g:a", title="✅ Pay", start="2026-12-19", all_day=True), UTC, now), ("Pay", "Tomorrow"))
        self.assertEqual(cl.notice_text(ev("g:a", title="Trip", start="2026-12-22", all_day=True), UTC, now), ("Trip", "Tuesday 22 December"))


if __name__ == "__main__":
    unittest.main()


class LongIds(unittest.TestCase):
    def test_outlook_ids_that_share_a_long_start_are_kept_apart(self):
        # Outlook ids are 150 characters and differ only at the end: cutting them short made every calendar one entry, so settings were lost on restart.
        base = "m:AQMk" + "A" * 140
        raw = {base + "1": {"on": False, "colour": "#30818C"}, base + "2": {"on": True, "colour": "#FDD663"}}
        out = cl.clean_prefs(raw)
        self.assertEqual(set(out), set(raw))
        self.assertFalse(out[base + "1"]["on"])
