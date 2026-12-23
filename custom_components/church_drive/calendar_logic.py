"""The plain rules behind the Calendar in Clive Tasks (no Home Assistant in here, so they can be tested alone).

What a person's Google or Outlook calendars hold becomes one list of events. Some of them are really things to do ("Pay school
trip money"): Clive finds the clear ones, the person can mark any event as a task, or say it is not one, and Clive learns from
both. A task has a due time (the event's date and time) and a reminder (the calendar's own, where it has one). Ticking a task
off puts a tick in front of the title in the real calendar.

Events are kept as plain dicts: {"id", "cal", "title", "start", "end", "all_day", "remind"}. `start` and `end` are ISO times with
an offset, or dates ("2026-12-18") for an all-day event; `remind` is the minutes before the start the calendar itself reminds
at, or None. A person's marks are {event id: "task" | "done" | "not"}; what Clive has learned is {"yes": {word: n}, "not": {word: n}}.
"""

from __future__ import annotations

import re
from datetime import date, datetime, timedelta, timezone
from typing import Any

try:
    from . import calendar_categories as categories
except ImportError:  # loaded on its own (the tests do): take the file beside it
    import importlib.util as _iu
    import pathlib as _pl
    import sys as _sys

    _spec = _iu.spec_from_file_location("calendar_categories", _pl.Path(__file__).with_name("calendar_categories.py"))
    categories = _iu.module_from_spec(_spec)
    _sys.modules.setdefault("calendar_categories", categories)
    _spec.loader.exec_module(categories)

TICK = "✅ "
OLD_TICK = "✓ "  # what earlier versions wrote: still read as a tick
TICKS = (TICK, OLD_TICK)
STATES = ("task", "done", "not")
# The ten tones a calendar can wear (the app's tone palette, light end).
# The ten calendar colours, each with a lighter and a darker shade (30 in all).
# Eight look-alikes of the task colours (My list indigo, Shared cyan, Shopping coral, Cleaning blue) were swapped for others on 2026-12-19, so a calendar is never
# mistaken for a kind of task. A calendar already wearing one of the old ones keeps it (RETIRED_SWATCHES are accepted, no longer offered).
SWATCHES = ("#81C995", "#8AB4F8", "#A1887F", "#C58AF9", "#FDD663", "#FFAB70", "#E6B8D0", "#F48FB1", "#9AA0A6", "#AED581", "#BAE1C5", "#BFD6FB", "#DCC6A0", "#DFBFFC", "#FEE8A9", "#FFD1B0", "#D7B07A", "#F06292", "#C7CBCE", "#C5E1A5", "#507D5C", "#56709A", "#965651", "#7A569A", "#9D853D", "#9E6A45", "#30818C", "#636887", "#5F6367", "#9E6156")
RETIRED_SWATCHES = ("#F28B82", "#4DD0E1", "#9FA8DA", "#FF9C8A", "#F8BFBA", "#9DE5EE", "#CACFEB", "#FFC9BF")
CLIVE_NAME = "Clive"  # the calendar the primary account gets (clive_calendar_logic.py)
DEFAULT_LEAD = 30  # minutes before a timed event with no reminder of its own (Jamie, 2026-12-18); an all-day one is at 08:00
DEFAULT_COLOUR = "#B5DB63"  # lime: the Calendar's own colour, for a calendar that has not been given one

# Words that start a clear to-do. The first word of a title is looked at, then phrases anywhere in it.
TASK_VERBS = frozenset(
    "pay book return renew collect buy order send call email text post submit complete sign register apply cancel claim confirm "
    "organise organize arrange cash chase check fix pick drop file print scan sort reply respond remember renew top".split()
)
TASK_PHRASES = ("deadline", "due today", "due by", "to do", "to-do", "todo", "don't forget", "dont forget", "remember to", "last day to")


# ---- reading a provider's event ------------------------------------------------------------------


def _parse_dt(value: Any, assume_utc: bool = True) -> datetime | None:
    text = str(value or "").strip()
    if not text:
        return None
    # Microsoft sends seven fractional digits; Python takes six.
    text = re.sub(r"(\.\d{6})\d+", r"\1", text)
    if text.endswith("Z"):
        text = text[:-1] + "+00:00"
    try:
        dt = datetime.fromisoformat(text)
    except ValueError:
        return None
    if dt.tzinfo is None and assume_utc:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt


def _plain(text: Any, limit: int = 200) -> str:
    return re.sub(r"\s+", " ", str(text or "")).strip()[:limit]


def from_google(item: dict[str, Any], cal: str, default_reminders: list[dict[str, Any]] | None = None) -> dict[str, Any] | None:
    """A Google Calendar event as ours, or None for one that is cancelled or has no time."""
    if not isinstance(item, dict) or item.get("status") == "cancelled" or not item.get("id"):
        return None
    start, end = item.get("start") or {}, item.get("end") or {}
    all_day = "date" in start and "dateTime" not in start
    if all_day:
        s, e = str(start.get("date")), str(end.get("date") or start.get("date"))
        if not re.match(r"^\d{4}-\d{2}-\d{2}$", s):
            return None
    else:
        sd, ed = _parse_dt(start.get("dateTime")), _parse_dt(end.get("dateTime") or start.get("dateTime"))
        if sd is None or ed is None:
            return None
        s, e = sd.isoformat(), ed.isoformat()
    rem = item.get("reminders") or {}
    minutes: int | None = None
    pool = (default_reminders or []) if rem.get("useDefault") else (rem.get("overrides") or [])
    popups = [int(r.get("minutes")) for r in pool if isinstance(r, dict) and r.get("method") in ("popup", None) and isinstance(r.get("minutes"), (int, float))]
    if popups:
        minutes = min(popups)
    people = [str(a.get("email")) for a in item.get("attendees") or [] if isinstance(a, dict) and a.get("email") and not a.get("self") and not a.get("resource")]
    return {"id": f"g:{item['id']}", "cal": cal, "title": _plain(item.get("summary")) or "(No title)", "start": s, "end": e, "all_day": all_day, "remind": minutes, "people": people, **_series("g:", item.get("recurringEventId"))}


def _series(prefix: str, raw: Any) -> dict[str, str]:
    """The id of the repeating event an occurrence belongs to (so a choice can follow the whole series), or nothing for a one-off."""
    return {"series": f"{prefix}{raw}"} if raw else {}


def from_microsoft(item: dict[str, Any], cal: str) -> dict[str, Any] | None:
    """A Microsoft Graph event as ours (asked for in UTC), or None for one that is cancelled or has no time."""
    if not isinstance(item, dict) or item.get("isCancelled") or not item.get("id"):
        return None
    sd = _parse_dt((item.get("start") or {}).get("dateTime"))
    ed = _parse_dt((item.get("end") or {}).get("dateTime")) or sd
    if sd is None or ed is None:
        return None
    all_day = bool(item.get("isAllDay"))
    s, e = (sd.date().isoformat(), ed.date().isoformat()) if all_day else (sd.isoformat(), ed.isoformat())
    minutes = item.get("reminderMinutesBeforeStart") if item.get("isReminderOn") else None
    minutes = int(minutes) if isinstance(minutes, (int, float)) else None
    people = [str((a.get("emailAddress") or {}).get("address")) for a in item.get("attendees") or [] if isinstance(a, dict) and (a.get("emailAddress") or {}).get("address")]
    return {"id": f"m:{item['id']}", "cal": cal, "title": _plain(item.get("subject")) or "(No title)", "start": s, "end": e, "all_day": all_day, "remind": minutes, "people": people, **_series("m:", item.get("seriesMasterId"))}


# ---- finding tasks ---------------------------------------------------------------------------------


def words_of(title: str) -> list[str]:
    return re.findall(r"[a-z']+", str(title or "").lower())


def lead_word(title: str) -> str:
    """The word a title starts with (ignoring a tick we added), the thing Clive learns from."""
    w = words_of(unticked_title(title))
    return w[0] if w else ""


def clean_model(raw: Any) -> dict[str, dict[str, int]]:
    """What Clive has learned from one person's answers: {"yes": {word: n}, "not": {word: n}} (numbers capped, words limited)."""
    out: dict[str, dict[str, int]] = {"yes": {}, "not": {}}
    if isinstance(raw, dict):
        for kind in out:
            items = raw.get(kind)
            if isinstance(items, dict):
                for word, n in list(items.items())[:400]:
                    if isinstance(word, str) and re.match(r"^[a-z']{1,30}$", word) and isinstance(n, int) and n > 0:
                        out[kind][word] = min(n, 50)
    return out


def learn(model: dict[str, dict[str, int]], title: str, state: str | None) -> dict[str, dict[str, int]]:
    """A person marked an event as a task ("task" or "done") or said it is not one ("not"): remember its first word."""
    model = clean_model(model)
    word = lead_word(title)
    if not word:
        return model
    kind = "not" if state == "not" else "yes" if state in ("task", "done") else None
    if kind:
        model[kind][word] = min(model[kind].get(word, 0) + 1, 50)
    return model


def detect(title: str, model: dict[str, dict[str, int]] | None = None, all_day: bool = False) -> tuple[bool, str]:
    """Does this title look like a thing to do? Returns (yes, why). Starts cautious, then follows what the person has taught."""
    model = clean_model(model)
    word = lead_word(title)
    if word and model["not"].get(word, 0) >= 2 and model["not"].get(word, 0) > model["yes"].get(word, 0):
        return False, ""
    if word and model["yes"].get(word, 0) >= 2 and model["yes"].get(word, 0) >= model["not"].get(word, 0):
        return True, f"You have marked other “{word.capitalize()}” events as tasks"
    low = str(title or "").lower()
    for phrase in TASK_PHRASES:
        if phrase in low:
            return True, f"“{phrase.capitalize()}” in the title"
    if word in TASK_VERBS:
        return True, f"Starts with “{word.capitalize()}”" + (", all day" if all_day else "")
    return False, ""


# ---- task state ------------------------------------------------------------------------------------


def state_of(event: dict[str, Any], marks: dict[str, str] | None, model: dict[str, dict[str, int]] | None) -> tuple[str, str]:
    """What an event is for this person: "task", "done", "not" or "none", and why Clive thinks so (empty if they chose)."""
    mark = mark_of(marks, event)
    if mark in STATES:
        return mark, ""
    if str(event.get("title", "")).startswith(TICKS):
        return "done", ""  # ticked in the calendar itself (here, or by hand)
    yes, why = detect(event.get("title", ""), model, bool(event.get("all_day")))
    return ("task", why) if yes else ("none", "")


def mark_of(marks: dict[str, str] | None, event: dict[str, Any]) -> str | None:
    """What was chosen for this event: for this very occurrence first, else for the repeating series it belongs to."""
    marks = marks or {}
    return marks.get(event.get("id")) or marks.get(event.get("series") or "")


def set_mark(marks: dict[str, str], event_id: str, state: str | None) -> dict[str, str]:
    """A copy of the marks with this event set to a state ("task", "done", "not") or cleared (None). Old marks beyond 2000 drop off."""
    out = {k: v for k, v in (marks or {}).items() if v in STATES}
    if state in STATES:
        out[event_id] = state
    else:
        out.pop(event_id, None)
    if len(out) > 2000:
        for k in list(out)[: len(out) - 2000]:
            out.pop(k, None)
    return out


def ticked_title(title: str) -> str:
    """The title with the tick in front (once)."""
    t = str(title or "")
    return t if t.startswith(TICK) else TICK + unticked_title(t)


def unticked_title(title: str) -> str:
    t = str(title or "")
    for tick in TICKS:
        if t.startswith(tick):
            return t[len(tick):]
    return t


# ---- when ------------------------------------------------------------------------------------------


def start_of(event: dict[str, Any], tz: Any = timezone.utc) -> datetime | None:
    """The start as an aware datetime (an all-day event starts at midnight in [tz])."""
    s = event.get("start")
    if not isinstance(s, str):
        return None
    if event.get("all_day"):
        try:
            d = date.fromisoformat(s[:10])
        except ValueError:
            return None
        return datetime(d.year, d.month, d.day, tzinfo=tz)
    return _parse_dt(s)


def due_text(event: dict[str, Any], tz: Any = timezone.utc) -> str:
    """The date, and the time unless it is all day, as the due time of a task: "2026-12-18" or "2026-12-18 12:00"."""
    dt = start_of(event, tz)
    if dt is None:
        return ""
    local = dt.astimezone(tz)
    return local.strftime("%Y-%m-%d") if event.get("all_day") else local.strftime("%Y-%m-%d %H:%M")


def reminder_at(event: dict[str, Any], tz: Any = timezone.utc, default_minutes: int = DEFAULT_LEAD, all_day_hour: int = 8) -> datetime | None:
    """When to remind: the calendar's own reminder if it has one; else [default_minutes] before a timed event, or [all_day_hour]
    o'clock on the morning of an all-day one."""
    dt = start_of(event, tz)
    if dt is None:
        return None
    minutes = event.get("remind")
    if isinstance(minutes, int) and minutes >= 0:
        return dt - timedelta(minutes=minutes)
    if event.get("all_day"):
        return dt.replace(hour=all_day_hour)
    return dt - timedelta(minutes=default_minutes)


def reminders_due(events: list[dict[str, Any]], after: datetime, upto: datetime, tz: Any = timezone.utc, **kw: Any) -> list[dict[str, Any]]:
    """The events whose reminder time falls after [after] and up to [upto] (each is reminded once), soonest first."""
    due = []
    for ev in events:
        at = reminder_at(ev, tz, **kw)
        if at is not None and after < at <= upto:
            due.append((at, ev))
    return [ev for _, ev in sorted(due, key=lambda p: p[0])]


# ---- what a person sees ---------------------------------------------------------------------------


def clean_colour(value: Any) -> str | None:
    """A calendar's colour: one of the ten swatches, or the Calendar lime."""
    text = str(value or "").strip().upper()
    return text if text in SWATCHES or text in RETIRED_SWATCHES or text == DEFAULT_COLOUR else None


def clean_prefs(raw: Any) -> dict[str, dict[str, Any]]:
    """Which calendars a person shows, the colour each wears and whether its events can be tasks and whether its other events send reminders: {calendar id: {"on": bool, "colour": "#RRGGBB", "tasks": bool, "notify": bool}}."""
    out: dict[str, dict[str, Any]] = {}
    if isinstance(raw, dict):
        for cid, p in list(raw.items())[:60]:
            if isinstance(cid, str) and isinstance(p, dict):
                out[cid[:600]] = {"on": bool(p.get("on", True)), "colour": clean_colour(p.get("colour")) or DEFAULT_COLOUR, "tasks": bool(p.get("tasks", True)), "notify": bool(p.get("notify", True))}
                # Which calendar it was (its name and account), so the settings can follow it if the calendar's id changes.
                for key, size in (("name", 120), ("account", 40)):
                    if isinstance(p.get(key), str) and p[key]:
                        out[cid[:600]][key] = p[key][:size]
    return out


def adopt_pref(prefs: dict[str, dict[str, Any]], cal_id: str, name: str, account: str, listed_ids: set[str], live_accounts: set[str] | None = None) -> bool:
    """A calendar with no settings may be one whose id changed (Outlook's do): when another id of the same account and name has settings
    and is no longer listed, those settings move to the new id. True when they moved. Settings of an account that is still signed in are never taken
    (two accounts each have a "Calendar": they would swap settings at every sync); only those of an account that is gone are."""
    if cal_id in prefs or not name:
        return False
    gone = [(old_id, p) for old_id, p in prefs.items() if old_id != cal_id and old_id not in listed_ids and p.get("name") == name]
    # The same account first; failing that (an account that was signed in again has a new id) a name only one unlisted entry has.
    for old_id, p in gone:
        if p.get("account") == account:
            prefs[cal_id] = prefs.pop(old_id)
            return True
    if live_accounts is not None:
        gone = [(i, p) for i, p in gone if p.get("account") not in live_accounts]
    if len(gone) == 1:
        prefs[cal_id] = prefs.pop(gone[0][0])
        return True
    return False


def visible(events: list[dict[str, Any]], prefs: dict[str, dict[str, Any]]) -> list[dict[str, Any]]:
    """Events from calendars the person has not hidden."""
    return [e for e in events if prefs.get(e.get("cal"), {}).get("on", True)]


def for_app(
    event: dict[str, Any], marks: dict[str, str], model: dict[str, dict[str, int]], prefs: dict[str, dict[str, Any]], tz: Any = timezone.utc,
    cat_marks: dict[str, str] | None = None, cat_model: Any = None,
) -> dict[str, Any]:
    """An event as the app is told about it: its state and why, its due time, its calendar's colour and its category (what an item that is not a task wears)."""
    tasks = prefs.get(event.get("cal"), {}).get("tasks", True)
    state, why = state_of(event, marks, model) if tasks else ("none", "")  # a calendar set to "no tasks" never offers or marks any
    cat, cat_by, cat_why = categories.category_of(event, cat_marks, cat_model)
    return {
        **event,
        "cat": cat,
        "cat_by": cat_by,
        "cat_why": cat_why,
        "tasks": tasks,
        "state": state,
        "why": why,
        "due": due_text(event, tz) if state in ("task", "done") else "",
        "colour": prefs.get(event.get("cal"), {}).get("colour") or DEFAULT_COLOUR,
        "title": ticked_title(event["title"]) if state == "done" else unticked_title(event["title"]),
    }


# ---- the house's settings and the reminder ----------------------------------------------------------


def clean_config(raw: Any) -> dict[str, dict[str, str]]:
    """What the house is set up with, from church_drive_calendar.json: {"google": {client_id, client_secret}, "microsoft": {client_id}}.
    A provider without its keys is left out (the app then offers no sign-in for it)."""
    out: dict[str, dict[str, str]] = {}
    raw = raw if isinstance(raw, dict) else {}
    g = raw.get("google") if isinstance(raw.get("google"), dict) else {}
    if str(g.get("client_id") or "").strip() and str(g.get("client_secret") or "").strip():
        out["google"] = {"client_id": str(g["client_id"]).strip(), "client_secret": str(g["client_secret"]).strip()}
    m = raw.get("microsoft") if isinstance(raw.get("microsoft"), dict) else {}
    if str(m.get("client_id") or "").strip():
        out["microsoft"] = {"client_id": str(m["client_id"]).strip()}
    return out


def notice_text(event: dict[str, Any], tz: Any = timezone.utc, now: datetime | None = None) -> tuple[str, str]:
    """The title and message of an event's push notification: "Dentist" / "Today at 15:30" (or "Today", "Tomorrow at 09:00")."""
    dt = start_of(event, tz)
    title = unticked_title(event.get("title") or "(No title)")
    if dt is None:
        return title, ""
    local = dt.astimezone(tz)
    today = (now or datetime.now(tz)).astimezone(tz).date()
    gap = (local.date() - today).days
    day = "Today" if gap == 0 else "Tomorrow" if gap == 1 else local.strftime("%A %-d %B")
    return title, day if event.get("all_day") else f"{day} at {local.strftime('%H:%M')}"
