"""The Clive calendar: the plain rules for writing dated tasks into a calendar of their own (no Home Assistant in here, so they can be tested alone).

One of a person's calendar accounts is the *primary*. It gets a calendar called "Clive", and the tasks that have a set day and time and a reminder are
written to it, so they show in Outlook or Google too. What is written: a task on the person's own list or the shared list with a due time and a lead
(its reminder), and a step (of a steps list or a project) that has a time of its own. Not written: shopping lists, jobs from the house and anything
without a time. Each task is one event; editing, moving or ticking the task changes its event (a ticked one gets "✓ " in front), and removing the task
removes the event. An event deleted by hand in the calendar is left deleted until its task changes. The calendar's events are never read back as tasks.

A wanted event is {"title", "start", "end", "all_day", "remind", "done", "tone"}: `start` and `end` are local "YYYY-MM-DDTHH:MM:SS" (a date for an
all-day one), `remind` the minutes before the start (or None), `tone` the kind of task for its colour in the app (mine, shared or steps).
"""

from __future__ import annotations

import hashlib
import json
from datetime import date, datetime, timedelta
from typing import Any

TICK = "✓ "
LENGTH = timedelta(minutes=30)  # how long a timed task's event is
MINE, SHARED, STEPS, CLEANING, BINS = "mine", "shared", "steps", "cleaning", "bins"
TONES = (MINE, SHARED, STEPS, CLEANING, BINS)


def parse_due(due: Any) -> tuple[datetime, bool] | None:
    """A task's due moment (naive, local) and whether it has a time. "2026-12-19 14:00:00", "2026-12-19T14:00" or a date alone."""
    text = str(due or "").strip()
    if not text:
        return None
    try:
        if "T" in text or " " in text:
            return datetime.fromisoformat(text.replace(" ", "T")[:19]), True
        return datetime.fromisoformat(text[:10] + "T00:00:00"), False
    except ValueError:
        return None


def _event(title: str, due: tuple[datetime, bool], remind: int | None, done: bool, tone: str, all_day_remind: bool = False) -> dict[str, Any]:
    at, timed = due
    if timed:
        start, end, all_day = at.strftime("%Y-%m-%dT%H:%M:%S"), (at + LENGTH).strftime("%Y-%m-%dT%H:%M:%S"), False
    else:
        start, end, all_day = at.strftime("%Y-%m-%d"), (at.date() + timedelta(days=1)).isoformat(), True
    return {"title": (TICK if done else "") + str(title).strip()[:200], "start": start, "end": end, "all_day": all_day, "remind": remind if (all_day_remind or not all_day) else None, "done": done, "tone": tone}


def task_key(todo: str, uid: str) -> str:
    return f"t|{todo}|{uid}"


def step_key(list_id: str, item_id: str) -> str:
    return f"s|{list_id}|{item_id}"


def wanted_tasks(tasks: list[dict[str, Any]], leads: dict[str, int], shared_todo: str, make_key: Any = task_key) -> dict[str, dict[str, Any]]:
    """The events for to-do tasks: {"todo", "uid", "summary", "due", "done", "skip"}. [leads] is {"todo|uid": minutes}. A task with no lead, no due, or marked
    [skip] (the task a steps list or shopping list keeps for itself) is not written."""
    out: dict[str, dict[str, Any]] = {}
    for t in tasks:
        due = parse_due(t.get("due"))
        lead = leads.get(f"{t['todo']}|{t['uid']}")
        if due is None or lead is None or t.get("skip") or not str(t.get("summary", "")).strip():
            continue
        out[make_key(t["todo"], t["uid"])] = _event(t["summary"], due, lead, bool(t.get("done")), SHARED if t["todo"] == shared_todo else MINE)
    return out


def wanted_steps(lists: list[dict[str, Any]]) -> dict[str, dict[str, Any]]:
    """The events for steps: each step of a steps list or project that has a time of its own ("at": "YYYY-MM-DD HH:MM"). A finished list is left out."""
    out: dict[str, dict[str, Any]] = {}
    for lst in lists:
        if lst.get("kind") not in ("steps", "project") or lst.get("main"):
            continue
        for item in lst.get("items") or []:
            due = parse_due(item.get("at"))
            if due is None or not due[1] or not str(item.get("text", "")).strip():
                continue
            title = str(item["text"]).strip()
            name = str(lst.get("name") or "").strip()
            out[step_key(lst["id"], item["id"])] = _event(f"{title} ({name})" if name else title, due, 0, item.get("status") == "bought", STEPS)
    return out


def _who_of(description: Any) -> str | None:
    """The "for Jamie" / "for everyone" / "no reminders" part of a chore's words ("Every 2 weeks: Sun 10:00 · for Jamie"), or None."""
    for part in str(description or "").split(" · ")[1:]:
        part = part.strip()
        if part.lower().startswith("for ") or part.lower() == "no reminders":
            return part
    return None


def wanted_cleaning(tasks: list[dict[str, Any]], first: str) -> dict[str, dict[str, Any]]:
    """The events for cleaning tasks ({"todo", "uid", "summary", "due", "done", "description"}) that are for [first] or for everyone: each at its time,
    reminded when it starts (not at all when it says "no reminders")."""
    out: dict[str, dict[str, Any]] = {}
    for t in tasks:
        due = parse_due(t.get("due"))
        who = _who_of(t.get("description"))
        mine = who is None or who.lower() in ("for everyone", "no reminders") or who.lower() == f"for {first}".lower()
        if due is None or not mine or not str(t.get("summary", "")).strip():
            continue
        out[f"c|{t['todo']}|{t['uid']}"] = _event(t["summary"], due, None if who and who.lower() == "no reminders" else 0, bool(t.get("done")), CLEANING)
    return out


def wanted_bins(collections: list[dict[str, Any]], labels: dict[str, str], hour: int, today: date) -> dict[str, dict[str, Any]]:
    """One all-day event for each bin that goes out on a day, from a week ago on: "Bins: General Waste", reminded at [hour] the evening before. Two bins
    on one day are two events. [labels] is {bin key: its name}; the event carries its bin key so the app can draw it."""
    out: dict[str, dict[str, Any]] = {}
    for c in collections:
        try:
            day = date.fromisoformat(str(c.get("date"))[:10])
        except ValueError:
            continue
        if day < today - timedelta(days=7):
            continue
        for key in c.get("bins") or []:
            if key not in labels:
                continue
            ev = _event("Bins: " + labels[key], (datetime(day.year, day.month, day.day), False), (24 - int(hour)) * 60, False, BINS, all_day_remind=True)
            ev["bins"] = [key]
            out[f"b|{day.isoformat()}|{key}"] = ev
    return out


def signature(event: dict[str, Any]) -> str:
    keep = {k: event.get(k) for k in ("title", "start", "end", "all_day", "remind")}
    return hashlib.sha1(json.dumps(keep, sort_keys=True).encode()).hexdigest()[:16]


def _entry(event_id: str, sig: str, ev: dict[str, Any]) -> dict[str, Any]:
    out = {"id": event_id, "sig": sig, "tone": ev["tone"]}
    if ev.get("bins"):
        out["bins"] = list(ev["bins"])
    return out


def _unticked(title: str) -> str:
    return title[len(TICK):] if title.startswith(TICK) else title


def plan(wanted: dict[str, dict[str, Any]], mapping: dict[str, dict[str, Any]], existing: list[dict[str, Any]]) -> dict[str, Any]:
    """What to do to the calendar. [mapping] is {key: {"id", "sig", "tone", "gone"?}} from last time; [existing] the events now in the Clive calendar
    ({"id", "title", "start"}). Returns {"create": [key], "update": [(key, event id)], "delete": [event id], "mapping": {key: entry}} where the mapping
    has an empty id for what is to be created. An event the calendar no longer has is adopted again when one with the same title and start exists (Outlook
    changes ids), else it counts as deleted by hand and stays deleted until its task changes."""
    ids = {e["id"]: e for e in existing}
    claimed = {m["id"] for m in mapping.values() if m.get("id") in ids}
    create: list[str] = []
    update: list[tuple[str, str]] = []
    out: dict[str, dict[str, Any]] = {}
    for key, ev in wanted.items():
        sig = signature(ev)
        was = mapping.get(key)
        if was is None:
            if ev["done"]:
                continue  # a task already done before it was ever written is not worth an event
            create.append(key)
            out[key] = _entry("", sig, ev)
            continue
        eid = was.get("id", "")
        if eid not in ids:
            twin = next((e for e in existing if e["id"] not in claimed and _unticked(str(e.get("title", ""))) == _unticked(ev["title"]) and str(e.get("start", ""))[:16] == ev["start"][:16]), None)
            if twin is not None:
                eid = twin["id"]
                claimed.add(eid)
            elif was.get("sig") == sig:
                out[key] = {**_entry("", sig, ev), "gone": True}  # deleted by hand: left alone
                continue
            else:
                create.append(key)
                out[key] = _entry("", sig, ev)
                continue
        out[key] = _entry(eid, sig, ev)
        if was.get("sig") != sig or _unticked(str(ids[eid].get("title", ""))) != _unticked(ev["title"]) or (ids[eid].get("title", "").startswith(TICK)) != ev["done"]:
            update.append((key, eid))
    delete = [m["id"] for key, m in mapping.items() if key not in wanted and m.get("id") in ids]
    return {"create": create, "update": update, "delete": delete, "mapping": out}


def tone_of(mapping: dict[str, dict[str, Any]], event_id: str) -> str | None:
    """The kind of task an event of the Clive calendar is for (mine, shared, steps), for its colour in the app."""
    for m in mapping.values():
        if m.get("id") == event_id and m.get("tone") in TONES:
            return str(m["tone"])
    return None


def bins_of(mapping: dict[str, dict[str, Any]], event_id: str) -> list[str]:
    """The bins a bin-day event of the Clive calendar is for (their keys), else an empty list."""
    for m in mapping.values():
        if m.get("id") == event_id and m.get("bins"):
            return [str(k) for k in m["bins"]]
    return []
