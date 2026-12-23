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
import re
from datetime import date, datetime, timedelta
from typing import Any

TICK = "✅ "
TICKS = (TICK, "✓ ")  # the second is what earlier versions wrote
KEEP = timedelta(weeks=12)  # how long finished tasks stay on the calendar, and how far ahead a repeating task is written
MAX_REPEATS = 80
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


_DAYS = ("mon", "tue", "wed", "thu", "fri", "sat", "sun")
_MONTHS = ("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
_T = r"(\d{1,2}):(\d{2})"


def _hm(h: str, m: str) -> tuple[int, int]:
    return int(h) % 24, int(m) % 60


def parse_repeat(description: Any) -> dict[str, Any] | None:
    """The repeat in a task's words ("Every 2 weeks: Sun 10:00 · for Jamie"), as {"kind", ...}; None for no repeat, "Once" and "after done" (which has no
    fixed dates ahead). Same words as the repeating-tasks automation reads."""
    rep = str(description or "").split(" · ")[0].strip().lower()
    if not rep or rep == "once" or "after done" in rep:
        return None
    m = re.fullmatch(rf"every (?:(\d+) )?days? {_T}", rep)
    if m:
        return {"kind": "days", "n": max(int(m.group(1) or 1), 1), "at": _hm(m.group(2), m.group(3))}
    wk = re.fullmatch(r"every (\d+) weeks: (.+)", rep)
    body = wk.group(2) if wk else rep
    slots = []
    for part in body.split(","):
        g = re.fullmatch(rf"(mon|tue|wed|thu|fri|sat|sun)[a-z]* {_T}", part.strip())
        if not g:
            slots = []
            break
        slots.append((_DAYS.index(g.group(1)), _hm(g.group(2), g.group(3))))
    if slots:
        return {"kind": "weekly", "n": max(int(wk.group(1)), 1) if wk else 1, "slots": sorted(slots)}
    m = re.fullmatch(rf"(?:monthly|every (\d+) months) on the (?:(\d{{1,2}})(?:st|nd|rd|th)|(last) day) {_T}", rep)
    if m:
        return {"kind": "monthly", "n": max(int(m.group(1) or 1), 1), "dom": "last" if m.group(3) else min(max(int(m.group(2)), 1), 31), "at": _hm(m.group(4), m.group(5))}
    m = re.fullmatch(rf"yearly on (\d{{1,2}}) ({'|'.join(_MONTHS)})[a-z]* {_T}", rep)
    if m:
        return {"kind": "yearly", "dom": int(m.group(1)), "mon": _MONTHS.index(m.group(2)) + 1, "at": _hm(m.group(3), m.group(4))}
    return None


def _last_day(y: int, m: int) -> int:
    return ((date(y + m // 12, m % 12 + 1, 1)) - timedelta(days=1)).day


def occurrences(rep: dict[str, Any], due: datetime, until: datetime) -> list[datetime]:
    """The due moment itself, then each later time the repeat gives, up to [until]. They follow the current due, so moving it moves them all."""
    out = [due]
    a, kind = due.date(), rep["kind"]
    found: list[datetime] = []
    if kind == "days":
        h, mi = rep["at"]
        for k in range(1, MAX_REPEATS + 1):
            found.append(datetime.combine(a + timedelta(days=k * rep["n"]), datetime.min.time()).replace(hour=h, minute=mi))
    elif kind == "weekly":
        monday = a - timedelta(days=a.weekday())
        for w in range(0, MAX_REPEATS + 1):
            for day, (h, mi) in rep["slots"]:
                dd = monday + timedelta(days=w * 7 * rep["n"] + day)
                found.append(datetime.combine(dd, datetime.min.time()).replace(hour=h, minute=mi))
    elif kind == "monthly":
        h, mi = rep["at"]
        for i in range(0, MAX_REPEATS + 1):
            mm = a.month - 1 + i * rep["n"]
            y, m = a.year + mm // 12, mm % 12 + 1
            last = _last_day(y, m)
            dd = date(y, m, last if rep["dom"] == "last" else min(rep["dom"], last))
            found.append(datetime.combine(dd, datetime.min.time()).replace(hour=h, minute=mi))
    elif kind == "yearly":
        h, mi = rep["at"]
        for y in range(a.year, a.year + 4):
            found.append(datetime(y, rep["mon"], min(rep["dom"], _last_day(y, rep["mon"])), h, mi))
    for dt in sorted(found):
        if dt > due and dt <= until:
            out.append(dt)
    return out[: MAX_REPEATS + 1]


def task_key(todo: str, uid: str) -> str:
    return f"t|{todo}|{uid}"


def step_key(list_id: str, item_id: str) -> str:
    return f"s|{list_id}|{item_id}"


def wanted_tasks(tasks: list[dict[str, Any]], leads: dict[str, int], shared_todo: str, make_key: Any = task_key, now: datetime | None = None) -> dict[str, dict[str, Any]]:
    """The events for to-do tasks: {"todo", "uid", "summary", "due", "done", "skip", "description"}. [leads] is {"todo|uid": minutes}. A task with no due, or
    marked [skip] (the task a steps list or shopping list keeps for itself) is not written, nor is an open one with no lead; a finished one is written
    without a reminder. With [now] (naive, local): nothing older than 12 weeks, and a repeating task is written for each time ahead (12 weeks) too."""
    out: dict[str, dict[str, Any]] = {}
    for t in tasks:
        due = parse_due(t.get("due"))
        lead = leads.get(f"{t['todo']}|{t['uid']}")
        done = bool(t.get("done"))
        if due is None or t.get("skip") or not str(t.get("summary", "")).strip() or (lead is None and not done):
            continue
        if now is not None and due[0] < now - KEEP:
            continue
        tone = SHARED if t["todo"] == shared_todo else MINE
        rep = parse_repeat(t.get("description")) if now is not None and due[1] else None
        if rep:
            for at in occurrences(rep, due[0], now + KEEP):
                key = f"r|{t['todo']}|{t['uid']}|{at.strftime('%Y-%m-%dT%H:%M')}"
                ev = _event(t["summary"], (at, True), lead, done and at == due[0], tone)
                ev["rec"] = f"{t['todo']}|{t['uid']}"
                out[key] = ev
            continue
        out[make_key(t["todo"], t["uid"])] = _event(t["summary"], due, lead, done, tone)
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


def wanted_cleaning(tasks: list[dict[str, Any]], first: str, now: datetime | None = None) -> dict[str, dict[str, Any]]:
    """The events for cleaning tasks ({"todo", "uid", "summary", "due", "done", "description"}) that are for [first] or for everyone: each at its time,
    reminded when it starts (not at all when it says "no reminders"). With [now]: nothing older than 12 weeks, and a repeating one is written for each time
    in the next 12 weeks too."""
    out: dict[str, dict[str, Any]] = {}
    for t in tasks:
        due = parse_due(t.get("due"))
        who = _who_of(t.get("description"))
        mine = who is None or who.lower() in ("for everyone", "no reminders") or who.lower() == f"for {first}".lower()
        if due is None or not mine or not str(t.get("summary", "")).strip():
            continue
        if now is not None and due[0] < now - KEEP:
            continue
        remind = None if who and who.lower() == "no reminders" else 0
        done = bool(t.get("done"))
        rep = parse_repeat(t.get("description")) if now is not None and due[1] else None
        if rep:
            for at in occurrences(rep, due[0], now + KEEP):
                ev = _event(t["summary"], (at, True), remind, done and at == due[0], CLEANING)
                ev["rec"] = f"{t['todo']}|{t['uid']}"
                out[f"r|{t['todo']}|{t['uid']}|{at.strftime('%Y-%m-%dT%H:%M')}"] = ev
            continue
        out[f"c|{t['todo']}|{t['uid']}"] = _event(t["summary"], due, remind, done, CLEANING)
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
    if ev.get("rec"):
        # A time of a repeating task: kept (to show it done) after the task moves on to its next time.
        out["rec"] = ev["rec"]
        out["ev"] = {k: ev.get(k) for k in ("title", "start", "end", "all_day", "remind", "tone")}
    return out


def kept_past(mapping: dict[str, dict[str, Any]], wanted: dict[str, dict[str, Any]], live: set[str], now: datetime) -> dict[str, dict[str, Any]]:
    """The times of repeating tasks already written, now past but within 12 weeks, whose task is still there ([live] holds "todo|uid"), as done events.
    The task moved on to its next time when it was ticked, so they are not generated any more but must not vanish from the calendar."""
    out: dict[str, dict[str, Any]] = {}
    for key, m in mapping.items():
        ev = m.get("ev")
        if key in wanted or not ev or m.get("rec") not in live or not m.get("id"):
            continue
        start = parse_due(ev.get("start"))
        if start is None or start[0] >= now or start[0] < now - KEEP:
            continue
        title = str(ev.get("title", ""))
        out[key] = {**ev, "title": title if title.startswith(TICK) else TICK + _unticked(title), "done": True, "rec": m["rec"]}
    return out


def _wrong_tick(title: str, done: bool) -> bool:
    """A done task wears the current tick; an open one wears none (an old-style tick counts as wrong, so it is rewritten once)."""
    return not title.startswith(TICK) if done else title.startswith(TICKS)


def _unticked(title: str) -> str:
    for tick in TICKS:
        if title.startswith(tick):
            return title[len(tick):]
    return title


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
            # Nothing is remembered for it: an entry already in the calendar with the same title and start (left when the account was removed and added
            # again, or by an older sync) is taken over rather than written a second time.
            twin = next((e for e in existing if e["id"] not in claimed and _unticked(str(e.get("title", ""))) == _unticked(ev["title"]) and str(e.get("start", ""))[:16] == ev["start"][:16]), None)
            if twin is not None:
                claimed.add(twin["id"])
                out[key] = _entry(twin["id"], sig, ev)
                if _unticked(str(twin.get("title", ""))) != _unticked(ev["title"]) or _wrong_tick(str(twin.get("title", "")), ev["done"]):
                    update.append((key, twin["id"]))
                continue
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
        if was.get("sig") != sig or _unticked(str(ids[eid].get("title", ""))) != _unticked(ev["title"]) or _wrong_tick(str(ids[eid].get("title", "")), ev["done"]):
            update.append((key, eid))
    delete = [m["id"] for key, m in mapping.items() if key not in wanted and m.get("id") in ids]
    # Copies nobody remembers (same title and start as a task that is kept, but not the one that is) are duplicates: removed.
    kept = {(_unticked(str(ids[m["id"]].get("title", ""))), str(ids[m["id"]].get("start", ""))[:16]) for m in out.values() if m.get("id") in ids}
    taken = {m["id"] for m in out.values() if m.get("id")}
    delete += [e["id"] for e in existing if e["id"] not in taken and e["id"] not in delete and (_unticked(str(e.get("title", ""))), str(e.get("start", ""))[:16]) in kept]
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


def task_of(mapping: dict[str, dict[str, Any]], event_id: str) -> dict[str, str] | None:
    """The to-do task an event of the Clive calendar was written from, {"list": to-do entity, "uid": item}, so the apps can tick it or open it.
    Keys are "t|list|uid" (a task), "c|list|uid" (a cleaning task) and "r|list|uid|time" (one time of a repeating task); steps and bins have no task."""
    for key, m in mapping.items():
        if m.get("id") != event_id:
            continue
        parts = key.split("|")
        if parts[0] in ("t", "c", "r") and len(parts) >= 3 and parts[1] and parts[2]:
            return {"list": parts[1], "uid": parts[2]}
        return None
    return None
