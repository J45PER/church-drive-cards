import importlib.util
import pathlib
import unittest
from datetime import datetime

spec = importlib.util.spec_from_file_location("clive_calendar_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "clive_calendar_logic.py")
cc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cc)

MINE, SHARED = "todo.jamie", "todo.priorities_everyone"


def task(uid="1", summary="Pay water bill", due="2026-12-19 10:00:00", todo=MINE, done=False, skip=False):
    return {"todo": todo, "uid": uid, "summary": summary, "due": due, "done": done, "skip": skip}


class Wanted(unittest.TestCase):
    def test_a_task_needs_a_time_and_a_reminder(self):
        out = cc.wanted_tasks([task("1"), task("2"), task("3", due="")], {f"{MINE}|1": 15}, SHARED)
        self.assertEqual(list(out), ["t|todo.jamie|1"])
        ev = out["t|todo.jamie|1"]
        self.assertEqual((ev["start"], ev["end"], ev["remind"], ev["tone"]), ("2026-12-19T10:00:00", "2026-12-19T10:30:00", 15, "mine"))

    def test_an_old_style_tick_is_read_and_rewritten_once(self):
        self.assertEqual(cc._unticked("✓ Pay water bill"), "Pay water bill")
        self.assertEqual(cc._unticked("✅ Pay water bill"), "Pay water bill")
        self.assertTrue(cc._wrong_tick("✓ Pay water bill", True))  # a done task must wear the new tick
        self.assertFalse(cc._wrong_tick("✅ Pay water bill", True))
        self.assertTrue(cc._wrong_tick("✓ Pay water bill", False))  # an open one wears none

    def test_shared_tasks_wear_the_shared_tone_and_list_tasks_are_skipped(self):
        out = cc.wanted_tasks([task("1", todo=SHARED), task("2", skip=True)], {f"{SHARED}|1": 0, f"{MINE}|2": 0}, SHARED)
        self.assertEqual({k: v["tone"] for k, v in out.items()}, {"t|todo.priorities_everyone|1": "shared"})

    def test_a_ticked_task_gets_the_tick(self):
        ev = cc.wanted_tasks([task("1", done=True)], {f"{MINE}|1": 0}, SHARED)["t|todo.jamie|1"]
        self.assertEqual(ev["title"], "✅ Pay water bill")
        self.assertTrue(ev["done"])

    def test_a_date_alone_is_an_all_day_event_without_a_lead(self):
        ev = cc.wanted_tasks([task("1", due="2026-12-19")], {f"{MINE}|1": 30}, SHARED)["t|todo.jamie|1"]
        self.assertTrue(ev["all_day"])
        self.assertEqual((ev["start"], ev["end"], ev["remind"]), ("2026-12-19", "2026-12-20", None))

    def test_steps_need_a_time_of_their_own(self):
        lists = [
            {"id": "L1", "kind": "steps", "name": "Christmas", "items": [{"id": "a", "text": "Wrap presents", "at": "2026-12-19 14:00", "status": "open"}, {"id": "b", "text": "Buy tape", "status": "open"}]},
            {"id": "L2", "kind": "shopping", "name": "Tesco", "items": [{"id": "c", "text": "Milk", "at": "2026-12-19 09:00"}]},
            {"id": "L3", "kind": "project", "name": "Loft", "items": [{"id": "d", "text": "Clear boxes", "at": "2026-12-20 09:30", "status": "bought"}]},
        ]
        out = cc.wanted_steps(lists)
        self.assertEqual(sorted(out), ["s|L1|a", "s|L3|d"])
        self.assertEqual(out["s|L1|a"]["title"], "Wrap presents (Christmas)")
        self.assertEqual(out["s|L1|a"]["tone"], "steps")
        self.assertEqual(out["s|L3|d"]["title"], "✅ Clear boxes (Loft)")


class Plan(unittest.TestCase):
    def wanted(self, **kw):
        return cc.wanted_tasks([task(**kw)], {f"{MINE}|{kw.get('uid', '1')}": 0}, SHARED)

    def test_new_task_is_created_and_then_left_alone(self):
        w = self.wanted()
        first = cc.plan(w, {}, [])
        self.assertEqual(first["create"], ["t|todo.jamie|1"])
        mapping = {"t|todo.jamie|1": {**first["mapping"]["t|todo.jamie|1"], "id": "E1"}}
        again = cc.plan(w, mapping, [{"id": "E1", "title": "Pay water bill", "start": "2026-12-19T10:00:00"}])
        self.assertEqual((again["create"], again["update"], again["delete"]), ([], [], []))

    def test_entries_left_in_the_calendar_are_adopted_and_copies_removed(self):
        # The account was removed and added again: nothing is remembered, but the calendar still holds the old entries (and a copy from a later sync).
        w = self.wanted()
        old = {"id": "OLD", "title": "Pay water bill", "start": "2026-12-19T10:00:00"}
        copy = {"id": "COPY", "title": "Pay water bill", "start": "2026-12-19T10:00:00"}
        first = cc.plan(w, {}, [old])
        self.assertEqual((first["create"], first["mapping"]["t|todo.jamie|1"]["id"]), ([], "OLD"))
        mapping = {"t|todo.jamie|1": {**first["mapping"]["t|todo.jamie|1"], "id": "COPY"}}
        again = cc.plan(w, mapping, [old, copy])
        self.assertEqual((again["create"], again["delete"]), ([], ["OLD"]))

    def test_a_task_done_before_it_was_written_is_still_created(self):
        self.assertEqual(cc.plan(self.wanted(done=True), {}, [])["create"], ["t|todo.jamie|1"])

    def test_an_edited_task_updates_its_event(self):
        mapping = {"t|todo.jamie|1": {**cc.plan(self.wanted(), {}, [])["mapping"]["t|todo.jamie|1"], "id": "E1"}}
        moved = cc.plan(self.wanted(due="2026-12-20 11:00:00"), mapping, [{"id": "E1", "title": "Pay water bill", "start": "2026-12-19T10:00:00"}])
        self.assertEqual(moved["update"], [("t|todo.jamie|1", "E1")])

    def test_a_removed_task_deletes_its_event(self):
        mapping = {"t|todo.jamie|1": {"id": "E1", "sig": "x", "tone": "mine"}}
        gone = cc.plan({}, mapping, [{"id": "E1", "title": "Pay water bill", "start": "x"}])
        self.assertEqual(gone["delete"], ["E1"])
        self.assertEqual(gone["mapping"], {})

    def test_an_event_deleted_by_hand_stays_deleted_until_the_task_changes(self):
        w = self.wanted()
        mapping = {"t|todo.jamie|1": {**cc.plan(w, {}, [])["mapping"]["t|todo.jamie|1"], "id": "E1"}}
        kept = cc.plan(w, mapping, [])
        self.assertEqual(kept["create"], [])
        self.assertTrue(kept["mapping"]["t|todo.jamie|1"]["gone"])
        again = cc.plan(w, kept["mapping"], [])
        self.assertEqual(again["create"], [])
        changed = cc.plan(self.wanted(due="2026-12-20 11:00:00"), kept["mapping"], [])
        self.assertEqual(changed["create"], ["t|todo.jamie|1"])

    def test_a_changed_event_id_is_adopted_by_title_and_start(self):
        w = self.wanted()
        mapping = {"t|todo.jamie|1": {**cc.plan(w, {}, [])["mapping"]["t|todo.jamie|1"], "id": "OLD"}}
        out = cc.plan(w, mapping, [{"id": "NEW", "title": "Pay water bill", "start": "2026-12-19T10:00:00+00:00"}])
        self.assertEqual(out["create"], [])
        self.assertEqual(out["mapping"]["t|todo.jamie|1"]["id"], "NEW")

    def test_ticking_changes_the_event_title(self):
        mapping = {"t|todo.jamie|1": {**cc.plan(self.wanted(), {}, [])["mapping"]["t|todo.jamie|1"], "id": "E1"}}
        ticked = cc.plan(self.wanted(done=True), mapping, [{"id": "E1", "title": "Pay water bill", "start": "2026-12-19T10:00:00"}])
        self.assertEqual(ticked["update"], [("t|todo.jamie|1", "E1")])

    def test_task_of_gives_the_list_and_item_of_a_task_event(self):
        m = {"t|todo.mine|u1": {"id": "E1"}, "r|todo.shared|u2|2026-12-24T09:00": {"id": "E2"}, "c|todo.clean|u3": {"id": "E3"}, "s|l1|i1": {"id": "E4"}, "b|2026-12-24|garden": {"id": "E5"}}
        self.assertEqual(cc.task_of(m, "E1"), {"list": "todo.mine", "uid": "u1"})
        self.assertEqual(cc.task_of(m, "E2"), {"list": "todo.shared", "uid": "u2"})
        self.assertEqual(cc.task_of(m, "E3"), {"list": "todo.clean", "uid": "u3"})
        self.assertIsNone(cc.task_of(m, "E4"))
        self.assertIsNone(cc.task_of(m, "E5"))
        self.assertIsNone(cc.task_of(m, "nope"))

    def test_tone_of(self):
        self.assertEqual(cc.tone_of({"a": {"id": "E1", "tone": "shared"}}, "E1"), "shared")
        self.assertIsNone(cc.tone_of({"a": {"id": "E1", "tone": "shared"}}, "E2"))


if __name__ == "__main__":
    unittest.main()


class CleaningAndBins(unittest.TestCase):
    def test_cleaning_for_the_person_or_everyone(self):
        from datetime import date
        tasks = [
            {"todo": "todo.cleaning", "uid": "1", "summary": "Bedding", "due": "2026-12-27T10:00:00+00:00", "done": False, "description": "Every 2 weeks: Sun 10:00 · for Jamie"},
            {"todo": "todo.cleaning", "uid": "2", "summary": "Hoover", "due": "2026-12-28T09:00:00", "done": False, "description": "Every week · for everyone"},
            {"todo": "todo.cleaning", "uid": "3", "summary": "Oven", "due": "2026-12-29T09:00:00", "done": False, "description": "Once · for Hayley"},
            {"todo": "todo.cleaning", "uid": "4", "summary": "Quiet", "due": "2026-12-30T09:00:00", "done": False, "description": "Once · no reminders"},
            {"todo": "todo.cleaning", "uid": "5", "summary": "Nodate", "due": "", "done": False, "description": ""},
        ]
        got = cc.wanted_cleaning(tasks, "Jamie")
        self.assertEqual(sorted(k.split("|")[2] for k in got), ["1", "2", "4"])
        self.assertEqual(got["c|todo.cleaning|1"]["remind"], 0)
        self.assertIsNone(got["c|todo.cleaning|4"]["remind"])
        self.assertEqual(got["c|todo.cleaning|1"]["tone"], "cleaning")

    def test_bins_all_day_one_event_per_bin_with_evening_reminder(self):
        from datetime import date
        labels = {"general": "General Waste", "garden": "Garden Waste"}
        got = cc.wanted_bins([{"date": "2026-12-24", "bins": ["general", "garden", "x"]}, {"date": "2026-11-01", "bins": ["general"]}, {"date": "2026-12-25", "bins": []}], labels, 19, date(2026, 12, 19))
        self.assertEqual(sorted(got), ["b|2026-12-24|garden", "b|2026-12-24|general"])
        ev = got["b|2026-12-24|general"]
        self.assertTrue(ev["all_day"])
        self.assertEqual(ev["remind"], 300)
        self.assertEqual(ev["title"], "Bins: General Waste")
        self.assertEqual(ev["bins"], ["general"])
        plan = cc.plan(got, {}, [])
        self.assertEqual(cc.bins_of({"k": {**plan["mapping"]["b|2026-12-24|garden"], "id": "e1"}}, "e1"), ["garden"])


class Repeats(unittest.TestCase):
    NOW = datetime(2026, 12, 19, 12, 0)

    def test_every_two_weeks_follows_the_due_and_moves_with_it(self):
        rep = cc.parse_repeat("Every 2 weeks: Sun 10:00 · for Jamie")
        got = cc.occurrences(rep, datetime(2026, 12, 27, 10, 0), datetime(2027, 3, 1))
        self.assertEqual([d.strftime("%m-%d") for d in got[:4]], ["12-27", "01-10", "01-24", "02-07"])
        moved = cc.occurrences(rep, datetime(2026, 12, 29, 10, 0), datetime(2027, 3, 1))
        self.assertEqual(moved[0].day, 29)
        self.assertEqual([d.weekday() for d in moved[1:3]], [6, 6])  # the slot is still Sunday after the odd one

    def test_other_repeats(self):
        due = datetime(2026, 12, 19, 9, 0)
        end = datetime(2027, 3, 14)
        self.assertEqual(len(cc.occurrences(cc.parse_repeat("Every day 09:00"), due, datetime(2026, 12, 23))), 4)
        m = cc.occurrences(cc.parse_repeat("Monthly on the last day 10:00"), datetime(2026, 12, 31, 10, 0), end)
        self.assertEqual([d.strftime("%m-%d") for d in m], ["12-31", "01-31", "02-28"])
        self.assertEqual(len(cc.occurrences(cc.parse_repeat("Yearly on 12 Mar 09:00"), datetime(2026, 12, 19, 9, 0), datetime(2028, 6, 1))), 3)
        for none in ("Once · for Jamie", "Every 30 days after done 09:00", "", "just a note"):
            self.assertIsNone(cc.parse_repeat(none))

    def test_a_repeating_task_is_written_for_twelve_weeks_ahead(self):
        task = {"todo": "todo.cleaning", "uid": "1", "summary": "Bedding", "due": "2026-12-27T10:00:00", "done": False, "description": "Every 2 weeks: Sun 10:00 · for Jamie"}
        got = cc.wanted_cleaning([task], "Jamie", now=self.NOW)
        self.assertEqual(len(got), 6)  # 27 Dec then every 2 weeks to 12 weeks from now (7 Mar)
        self.assertTrue(all(k.startswith("r|") for k in got))

    def test_finished_tasks_stay_for_twelve_weeks_and_a_ticked_time_stays_after_it_moves_on(self):
        old = {"todo": "todo.jamie", "uid": "1", "summary": "Old", "due": "2026-08-01T10:00:00", "done": True}
        recent = {"todo": "todo.jamie", "uid": "2", "summary": "Recent", "due": "2026-12-10T10:00:00", "done": True}
        got = cc.wanted_tasks([old, recent], {}, "todo.shared", now=self.NOW)
        self.assertEqual(list(got), ["t|todo.jamie|2"])
        self.assertTrue(got["t|todo.jamie|2"]["title"].startswith(cc.TICK))
        mapping = {"r|todo.cleaning|1|2026-12-13T10:00": {"id": "e1", "rec": "todo.cleaning|1", "tone": "cleaning", "ev": {"title": "Bedding", "start": "2026-12-13T10:00:00", "end": "2026-12-13T10:30:00", "all_day": False, "remind": 0, "tone": "cleaning"}}}
        kept = cc.kept_past(mapping, {}, {"todo.cleaning|1"}, self.NOW)
        self.assertTrue(kept["r|todo.cleaning|1|2026-12-13T10:00"]["done"])
        self.assertEqual(cc.kept_past(mapping, {}, set(), self.NOW), {})  # its task is gone
