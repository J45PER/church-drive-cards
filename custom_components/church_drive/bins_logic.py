"""Bin collections: the rules, with no Home Assistant in them (the house side is bins.py).

A schedule is a list of collections, each a date and the bins that go out that day. Four kinds of bin, each with the colour the council
gives it: General (black), Recycling (burgundy), Garden (green) and Food caddy (brown). A photo of the council's calendar is read by an AI
Task; what it says is cleaned here (dates checked, bins named the same way, a day written twice joined), and the person checks it before it
is kept. The evening before a collection the house tells everyone which bins go out.
"""

from __future__ import annotations

import re
from datetime import date, timedelta
from typing import Any

# The bins in the order they are listed everywhere. `colour` is the council's colour, `hex` the tint the apps draw it in.
BINS: list[dict[str, str]] = [
    {"key": "general", "name": "General", "label": "General Waste", "colour": "Black", "hex": "#37474F"},
    {"key": "recycling", "name": "Recycling", "label": "Recycling Bin", "colour": "Burgundy", "hex": "#8E2C48"},
    {"key": "garden", "name": "Garden", "label": "Garden Waste", "colour": "Green", "hex": "#43A047"},
    {"key": "food", "name": "Food caddy", "label": "Food Caddy", "colour": "Brown", "hex": "#8D6E63"},
]
KEYS = [b["key"] for b in BINS]

# What a calendar might call each bin (lower case words, any of which names it).
WORDS: dict[str, tuple[str, ...]] = {
    "general": ("general", "black", "refuse", "rubbish", "residual", "landfill", "grey", "gray"),
    "recycling": ("recycling", "recycle", "burgundy", "maroon", "red", "blue", "mixed", "dry"),
    "garden": ("garden", "green", "organic", "greenwaste", "green waste"),
    "food": ("food", "caddy", "brown", "kitchen"),
}

KEEP_DAYS = 14  # collections this long past are dropped
DEFAULT_HOUR = 19  # the evening reminder, 7pm
MAX_COLLECTIONS = 400  # a year of four bins is about 150


def bin_key(word: Any) -> str | None:
    """The kind of bin a word names ("Black bin", "burgundy", "Food caddy"), or None."""
    text = re.sub(r"[^a-z ]", " ", str(word or "").lower())
    if not text.strip():
        return None
    if text.strip() in KEYS:
        return text.strip()
    # The most specific first: "food caddy" and "garden waste" before the plain colours.
    for key in ("food", "garden", "recycling", "general"):
        if any(re.search(rf"\b{re.escape(w)}\b", text) for w in WORDS[key]):
            return key
    return None


def parse_date(value: Any) -> date | None:
    try:
        return date.fromisoformat(str(value or "")[:10])
    except ValueError:
        return None


def clean(data: Any, today: date | None = None) -> list[dict[str, Any]]:
    """What the model (or the app) sent as a schedule, as sorted collections {date, bins}: real dates only, known bins only, a date that
    appears twice joined into one, and dates long past dropped."""
    rows = (data or {}).get("collections") if isinstance(data, dict) else data
    by_day: dict[str, set[str]] = {}
    for row in rows or []:
        if not isinstance(row, dict):
            continue
        day = parse_date(row.get("date"))
        if day is None or (today is not None and day < today - timedelta(days=KEEP_DAYS)):
            continue
        bins = {k for k in (bin_key(b) for b in (row.get("bins") if isinstance(row.get("bins"), list) else [row.get("bins")])) if k}
        if bins:
            by_day.setdefault(day.isoformat(), set()).update(bins)
    return [{"date": d, "bins": [k for k in KEYS if k in by_day[d]]} for d in sorted(by_day)][:MAX_COLLECTIONS]


def upcoming(collections: list[dict[str, Any]], today: date, limit: int = 6) -> list[dict[str, Any]]:
    """The next collections, today's included."""
    return [c for c in collections if (parse_date(c.get("date")) or date.min) >= today][:limit]


def bins_on(collections: list[dict[str, Any]], day: date) -> list[str]:
    for c in collections:
        if parse_date(c.get("date")) == day:
            return list(c.get("bins") or [])
    return []


def names(keys: list[str]) -> str:
    """"General Waste (Black)", "General Waste (Black) and Food Caddy (Brown)": what goes out, by type with the colour beside it."""
    labels = [f"{b['label']} ({b['colour']})" for b in BINS if b["key"] in keys]
    return ", ".join(labels[:-1]) + (" and " if len(labels) > 1 else "") + labels[-1] if labels else ""


def reminder(collections: list[dict[str, Any]], today: date) -> tuple[str, str] | None:
    """The evening-before notice (title, message) when bins go out tomorrow, else None."""
    keys = bins_on(collections, today + timedelta(days=1))
    if not keys:
        return None
    many = len(keys) > 1
    return "Collection tomorrow", f"{names(keys)} {'go' if many else 'goes'} out tomorrow."


def due_reminder(collections: list[dict[str, Any]], today: date, last: str) -> tuple[str, str] | None:
    """As [reminder], but only once a day: nothing if it has already been sent for today."""
    return None if last == today.isoformat() else reminder(collections, today)


def hour_ok(value: Any) -> int:
    """The hour the reminder goes at (0 to 23); 7pm when it is missing or silly."""
    try:
        hour = int(value)
    except (TypeError, ValueError):
        return DEFAULT_HOUR
    return hour if 0 <= hour <= 23 else DEFAULT_HOUR


def prompt(today: date) -> str:
    """The instructions for reading a photo of a council collection calendar."""
    colours = "; ".join(f"{b['name']} bin is {b['colour'].lower()} (key \"{b['key']}\")" for b in BINS)
    return (
        "This is a photo of a UK council bin collection calendar or leaflet. Read every collection date on it and which bins go out that day. "
        f"The bins are: {colours}. Use only those four keys in `bins`. Today is {today.isoformat()}: write each date as YYYY-MM-DD, "
        "choosing the year so the dates are the ones coming up (a calendar for January to March read in December is next year). "
        "If a date is shown with a symbol or colour for each bin, use the colour key on the page. If a date is crossed out or marked as moved, "
        "use the new date. Leave out anything you cannot read. Do not invent dates."
    )


STRUCTURE = {
    "collections": {
        "description": "Each collection day with the bins that go out, in date order",
        "required": True,
        "selector": {
            "object": {
                "multiple": True,
                "fields": {
                    "date": {"required": True, "selector": {"text": {}}},
                    "bins": {"required": True, "selector": {"select": {"options": KEYS, "multiple": True}}},
                },
            }
        },
    }
}


# ---- nudges: dates running low, and bank holidays (when the council moves collections) ---------------------------------------

LOW_DAYS = 14  # fewer days of dates than this left: ask for more
LOW_REPEAT_DAYS = 7  # and ask again each week until they are added
HOLIDAY_LEAD_DAYS = 7  # a bank holiday's nudge goes this long before it


def easter(year: int) -> date:
    """Easter Sunday (the usual anonymous Gregorian calculation)."""
    a, b, c = year % 19, year // 100, year % 100
    d, e = b // 4, b % 4
    g = (8 * b + 13) // 25
    h = (19 * a + b - d - g + 15) % 30
    i, k = c // 4, c % 4
    el = (32 + 2 * e + 2 * i - h - k) % 7
    m = (a + 11 * h + 19 * el) // 433
    month = (h + el - 7 * m + 114) // 31
    return date(year, month, ((h + el - 7 * m + 114) % 31) + 1)


def _monday(year: int, month: int, last: bool) -> date:
    if last:
        day = date(year + (month == 12), month % 12 + 1, 1) - timedelta(days=1)
        return day - timedelta(days=day.weekday())
    first = date(year, month, 1)
    return first + timedelta(days=(7 - first.weekday()) % 7)


def _next_weekday(day: date) -> date:
    while day.weekday() >= 5:
        day += timedelta(days=1)
    return day


def bank_holidays(year: int) -> list[tuple[date, str]]:
    """England and Wales bank holidays in a year, with the weekend ones moved to the weekday they are taken."""
    e = easter(year)
    xmas = _next_weekday(date(year, 12, 25))
    boxing = _next_weekday(date(year, 12, 26))
    if boxing == xmas:
        boxing = _next_weekday(xmas + timedelta(days=1))
    found = [
        (_next_weekday(date(year, 1, 1)), "New Year's Day"),
        (e - timedelta(days=2), "Good Friday"),
        (e + timedelta(days=1), "Easter Monday"),
        (_monday(year, 5, False), "the early May bank holiday"),
        (_monday(year, 5, True), "the spring bank holiday"),
        (_monday(year, 8, True), "the summer bank holiday"),
        (xmas, "Christmas Day"),
        (boxing, "Boxing Day"),
    ]
    return sorted(found)


def holiday_nudge(today: date, last: str) -> tuple[str, str, str] | None:
    """(title, message, holiday date) the week before a bank holiday, once per holiday: collections can move, so check the council's calendar.
    `last` is the holiday date already nudged for. Christmas Day and Boxing Day are one nudge, for the first."""
    for year in (today.year, today.year + 1):
        for day, name in bank_holidays(year):
            if name == "Boxing Day":
                continue
            if day < today:
                continue
            if (day - today).days > HOLIDAY_LEAD_DAYS:
                return None
            if last == day.isoformat():
                return None
            what = "Christmas Day and Boxing Day are" if name == "Christmas Day" else f"{name[0].upper()}{name[1:]} is"
            return (
                "Check the bin calendar",
                f"{what} coming up and collections can move. "
                "Check the council's holiday calendar and take a photo of it in Bins so the dates are right.",
                day.isoformat(),
            )
    return None


def low_nudge(collections: list[dict[str, Any]], today: date, last: str) -> tuple[str, str] | None:
    """(title, message) when the schedule has less than two weeks of dates left, at most once a week. Nothing when no schedule was ever set."""
    days = [d for d in (parse_date(c.get("date")) for c in collections) if d is not None]
    if not days or (max(days) - today).days >= LOW_DAYS:
        return None
    sent = parse_date(last)
    if sent is not None and (today - sent).days < LOW_REPEAT_DAYS:
        return None
    left = (max(days) - today).days
    return (
        "Bin dates running low",
        "The bin schedule has run out of dates." if left < 0 else f"The bin schedule only has {left + 1} more day{'s' if left else ''} of dates. Open Bins to add more.",
    )
