"""The plain rules behind timers and alarms (no Home Assistant in here, so it can be tested alone).

Someone asks Clive on a device ("set a timer for 10 minutes", "alarm for 7am on weekdays", "cancel the timer"); `parse` turns the words into a
request, the house keeps the timer or alarm, and rings it (a notification on the owner's phone, or an announcement on the satellite or wall
panel it was set on). Each item: {"id", "kind" (timer | alarm), "name", "owner" (first name, or "" for a Clive device), "where" (what to show:
"Jamie's phone", "Kitchen satellite"), "device" ("phone" or the device's id), "ends" (timers: local ISO to the second), "duration" (seconds),
"time" ("HH:MM") and "days" (alarms: weekdays 0 to 6, empty for once), "created"}.
"""

from __future__ import annotations

import re
import uuid
from datetime import datetime, timedelta
from typing import Any

MAX_ITEMS = 60
MAX_SECONDS = 24 * 3600

_WORD_NUMBERS = {
    "a": 1, "an": 1, "one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9, "ten": 10, "eleven": 11,
    "twelve": 12, "fifteen": 15, "twenty": 20, "thirty": 30, "forty": 40, "forty five": 45, "fifty": 50, "sixty": 60, "ninety": 90,
}
_NUM = r"\d+(?:\.\d+)?|" + "|".join(sorted((re.escape(w) for w in _WORD_NUMBERS), key=len, reverse=True))
_UNIT = r"hours?|hrs?|minutes?|mins?|seconds?|secs?"
_PART = rf"(?:(?:{_NUM})\s*(?:{_UNIT})\b|half an hour|a quarter of an hour|quarter of an hour|an hour and a half)"
_DURATION = rf"{_PART}(?:\s*(?:and|,)?\s*{_PART})*"
_NOT_A_TIMER = re.compile(r"\b(?:heating|thermostat|fan|light|lights|blind|blinds|plug|purifier|airer|lamp|charger|hot water)\b", re.IGNORECASE)
_DAYS = {"mon": 0, "tue": 1, "wed": 2, "thu": 3, "fri": 4, "sat": 5, "sun": 6}


def parse_duration(text: str) -> int | None:
    """"10 minutes", "an hour and a half", "1 hour 30 minutes", "90 seconds" as seconds; None if there is no length in it."""
    t = " ".join(str(text or "").lower().replace(",", " ").split())
    total = 0.0
    if "an hour and a half" in t:
        total += 5400
        t = t.replace("an hour and a half", " ")
    for phrase, secs in (("a quarter of an hour", 900), ("quarter of an hour", 900), ("half an hour", 1800)):
        if phrase in t:
            total += secs
            t = t.replace(phrase, " ")
    for num, unit in re.findall(rf"({_NUM})\s*({_UNIT})\b", t):
        n = float(num) if num.replace(".", "", 1).isdigit() else float(_WORD_NUMBERS[num])
        total += n * (3600 if unit.startswith(("h")) else 60 if unit.startswith("m") else 1)
    return int(total) if total > 0 else None


def say_duration(seconds: int) -> str:
    """"10 minutes", "1 hour 30 minutes", "45 seconds"."""
    seconds = max(0, int(seconds))
    h, rest = divmod(seconds, 3600)
    m, s = divmod(rest, 60)
    parts = []
    if h:
        parts.append(f"{h} hour{'s' if h != 1 else ''}")
    if m:
        parts.append(f"{m} minute{'s' if m != 1 else ''}")
    if s and not h:
        parts.append(f"{s} second{'s' if s != 1 else ''}")
    return " ".join(parts) or "0 seconds"


def _clean_name(raw: str) -> str:
    name = re.sub(r"\b(?:a|an|the|my|me|please|new)\b", " ", str(raw or ""), flags=re.IGNORECASE)
    name = " ".join(name.replace("'", "'").split()).strip(" ,.")
    return name[:40]


def _days_of(text: str) -> list[int]:
    t = text.lower()
    if re.search(r"\bweekdays?\b|\bmonday to friday\b", t):
        return [0, 1, 2, 3, 4]
    if re.search(r"\bweekends?\b", t):
        return [5, 6]
    if re.search(r"\bevery ?day\b|\bdaily\b|\beach day\b|\bevery morning\b", t):
        return list(range(7))
    found = sorted({_DAYS[m[:3]] for m in re.findall(r"\b(mon|tues?|wed(?:nes)?|thu(?:rs)?|fri|sat(?:ur)?|sun)(?:day)?s?\b", t)})
    return found


def _times_in(text: str) -> list[tuple[int, int, str]]:
    """Clock times in the words: (hour, minute, "am"/"pm"/"") for "7am", "7:30", "6.45 pm", "half past 7", "7 o'clock"."""
    t = text.lower()
    m = re.search(r"\bhalf past (\d{1,2})\b", t)
    if m:
        return [(int(m[1]) % 24, 30, "")]
    m = re.search(r"\bquarter (past|to) (\d{1,2})\b", t)
    if m:
        h = int(m[2])
        return [(h % 24, 15, "")] if m[1] == "past" else [((h - 1) % 24, 45, "")]
    m = re.search(r"\b(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?(?:\s*o'?clock)?", t)
    if not m:
        return []
    hour, minute, ap = int(m[1]), int(m[2] or 0), (m[3] or "").replace(".", "")
    if hour > 24 or minute > 59:
        return []
    return [(hour, minute, ap)]


def next_time(hour: int, minute: int, ap: str, now: datetime, days: list[int] | None = None) -> datetime | None:
    """The soonest moment that fits: with am or pm said, that one; without, either (so "alarm for 7" at 8pm is 7am, the next 7)."""
    options = []
    if ap == "am":
        options = [hour % 12]
    elif ap == "pm":
        options = [hour % 12 + 12]
    elif hour == 0 or hour > 12:
        options = [hour % 24]
    else:
        options = [hour % 12, hour % 12 + 12]
    best = None
    for h in options:
        for add in range(0, 8):
            day = (now + timedelta(days=add)).date()
            at = now.replace(year=day.year, month=day.month, day=day.day, hour=h, minute=minute, second=0, microsecond=0)
            if at <= now or (days and at.weekday() not in days):
                continue
            if best is None or at < best:
                best = at
            break
    return best


_LEAD_IN = re.compile(r"^(?:(?:now|so|and|then|ok|okay|right|also|actually|next|well|clive|please|i want to|i want you to|i'd like to|i would like to|i need to|let's|lets|to)\s+)+(?=(?:set|start|make|create|put|cancel|stop|delete|remove|clear|wake)\b)")
_TAIL = re.compile(r"\s*(?:,\s*)?\b(?:instead\b.*|this time\b.*|you should be able to\b.*|you can do that\b.*|on this device\b.*|on my phone\b.*)$")


def _trim_chatter(low: str) -> str:
    """"Now to set a 1 hour 35 minute timer instead, you should be able to do that on this device": the request is the middle (a lead-in and a trailing remark are dropped)."""
    low = _LEAD_IN.sub("", low)
    return _TAIL.sub("", low).strip(" ,.")


def parse(text: str, now: datetime) -> dict[str, Any] | None:
    """The request in what was said. A recogniser can run two sentences together ("Minute timer. Set a one minute timer."): the whole is tried, then each sentence from the last."""
    found = _parse_one(text, now)
    if found is not None:
        return found
    parts = [p for p in re.split(r"(?<=[.!?])\s+", str(text or "").strip()) if p.strip()]
    if len(parts) < 2:
        return None
    for part in reversed(parts):
        found = _parse_one(part, now)
        if found is not None:
            return found
    return None


def _parse_one(text: str, now: datetime) -> dict[str, Any] | None:
    """What a timer or alarm request asks for: {"op": "timer", "seconds", "name"}, {"op": "alarm", "time", "days", "name"} or
    {"op": "cancel", "what": "timer" | "alarm", "name", "all"}; None when it is something else (then the usual Clive answers)."""
    said = " ".join(str(text or "").replace("’", "'").split())
    low = re.sub(r"(?<=\w)-(?=\w)", " ", said.lower().rstrip(" .!?"))  # "2-minute" is how a recogniser writes "2 minute"
    if not low or len(low) > 140:
        return None
    low = _trim_chatter(low)
    m = re.match(r"^(?:please\s+|hey\s+|clive\s+|okay\s+|ok\s+|can you\s+|could you\s+|would you\s+)*(?:cancel|stop|delete|remove|clear|turn off|switch off)\s+(?:all\s+(?:of\s+)?)?(?:my\s+|the\s+|that\s+)?(?:(.+?)\s+)?(timer|alarm)s?(?:\s+please)?$", low)
    if m:
        every = bool(re.search(r"\ball\b", low))
        name = _clean_name(m[1] or "")
        return {"op": "cancel", "what": m[2], "name": "" if name in ("", "all") else name, "all": every}
    if _NOT_A_TIMER.search(low) and "timer" in low:
        return None
    m = re.match(rf"^(?:please\s+|hey\s+|clive\s+|okay\s+|ok\s+|can you\s+|could you\s+|would you\s+)*(?:set|start|make|create|put on|put)\s+(?:me\s+)?(?:a\s+|an\s+)?(?:(.*?)\s*)?timer(?:\s+(?:for|of))?\s+({_DURATION})(?:\s+(?:called|named|for)\s+(.+))?(?:\s+please)?$", low)
    if m:
        secs = parse_duration(m[2])
        if secs:
            return {"op": "timer", "seconds": min(secs, MAX_SECONDS), "name": _clean_name(m[1] or m[3] or "")}
    m = re.match(rf"^(?:please\s+|hey\s+|clive\s+|okay\s+|ok\s+|can you\s+|could you\s+|would you\s+)*(?:a\s+)?timer\s+(?:(?:for|of)\s+)?({_DURATION})(?:\s+please)?$", low)
    if m:
        secs = parse_duration(m[1])
        if secs:
            return {"op": "timer", "seconds": min(secs, MAX_SECONDS), "name": ""}
    m = re.match(rf"^(?:please\s+|hey\s+|clive\s+|okay\s+|ok\s+|can you\s+|could you\s+|would you\s+)*(?:(?:set|start|make|create)\s+(?:me\s+)?)?(?:a\s+|an\s+)?({_DURATION})\s+(?:(.*?)\s*)?timer(?:\s+please)?$", low)
    if m:
        secs = parse_duration(m[1])
        if secs:
            return {"op": "timer", "seconds": min(secs, MAX_SECONDS), "name": _clean_name(m[2] or "")}
    m = re.match(rf"^(?:please\s+|hey\s+|clive\s+|okay\s+|ok\s+|can you\s+|could you\s+|would you\s+)*(?:set|start|make|create)\s+(?:me\s+)?(?:an?\s+)?(?:(.*?)\s*)?alarm\s+(?:for|at)\s+(.+)$", low)
    wake = re.match(r"^(?:please\s+|hey\s+|clive\s+|okay\s+|ok\s+|can you\s+|could you\s+|would you\s+)*wake me(?: up)?\s+(?:at|for)\s+(.+)$", low)
    if m or wake:
        rest = m[2] if m else wake[1]
        name = _clean_name(m[1] if m else "")
        t = _times_in(rest)
        if not t:
            return None
        hour, minute, ap = t[0]
        if not 0 <= hour <= 24:
            return None
        days = _days_of(rest)
        return {"op": "alarm", "time": f"{hour % 24:02d}:{minute:02d}", "ap": ap, "hour": hour, "minute": minute, "days": days, "name": name}
    return None


def make_timer(request: dict[str, Any], now: datetime, owner: str, where: str, device: str) -> dict[str, Any]:
    secs = int(request["seconds"])
    return {
        "id": uuid.uuid4().hex[:10], "kind": "timer", "name": request.get("name") or "", "owner": owner, "where": where, "device": device,
        "ends": (now + timedelta(seconds=secs)).replace(tzinfo=None).isoformat(timespec="seconds"), "duration": secs, "time": "", "days": [],
        "created": now.replace(tzinfo=None).isoformat(timespec="seconds"),
    }


def make_alarm(request: dict[str, Any], now: datetime, owner: str, where: str, device: str) -> dict[str, Any] | None:
    days = sorted(set(request.get("days") or []))
    at = next_time(request["hour"], request["minute"], request.get("ap", ""), now, days or None)
    if at is None:
        return None
    return {
        "id": uuid.uuid4().hex[:10], "kind": "alarm", "name": request.get("name") or "", "owner": owner, "where": where, "device": device,
        "ends": "", "duration": 0, "time": at.strftime("%H:%M"), "days": days, "created": now.replace(tzinfo=None).isoformat(timespec="seconds"),
    }


def next_ring(item: dict[str, Any], now: datetime) -> datetime | None:
    """When the item next rings, as a local time with the zone of `now`: a timer's end, an alarm's next time (None for a timer that has gone)."""
    tz = now.tzinfo
    if item["kind"] == "timer":
        try:
            at = datetime.fromisoformat(item["ends"]).replace(tzinfo=tz)
        except ValueError:
            return None
        return at if at > now else None
    try:
        hour, minute = int(item["time"][:2]), int(item["time"][3:5])
    except (ValueError, TypeError):
        return None
    days = item.get("days") or None
    for add in range(0, 8):
        day = (now + timedelta(days=add)).date()
        at = datetime(day.year, day.month, day.day, hour, minute, tzinfo=tz)
        if at > now and (not days or at.weekday() in days):
            return at
    return None


def title_of(item: dict[str, Any]) -> str:
    """What the list calls it: "Pasta timer", "Timer", "Weekday wake-up"-style names are whatever was said; plain ones are just Timer or Alarm."""
    name = item.get("name") or ""
    word = "timer" if item["kind"] == "timer" else "alarm"
    if not name:
        return word.capitalize()
    return name[:1].upper() + name[1:] if word in name.lower() else f"{name[:1].upper() + name[1:]} {word}"


def visible(items: list[dict[str, Any]], who: str, is_admin: bool) -> list[dict[str, Any]]:
    """Administrators see everyone's; anyone else sees their own and the Clive devices' (a satellite or wall panel has no owner)."""
    return [i for i in items if is_admin or (who and i.get("owner") == who) or not i.get("owner")]


def mine(item: dict[str, Any], who: str) -> bool:
    return bool(who) and item.get("owner") == who


def due(items: list[dict[str, Any]], now: datetime) -> list[dict[str, Any]]:
    """Items whose moment has come (a timer at its end, an alarm at its minute)."""
    out = []
    for i in items:
        if i["kind"] == "timer":
            try:
                if datetime.fromisoformat(i["ends"]).replace(tzinfo=now.tzinfo) <= now:
                    out.append(i)
            except ValueError:
                out.append(i)
    return out


def sentence(request: dict[str, Any], item: dict[str, Any], now: datetime) -> str:
    """What Clive says after setting one."""
    if item["kind"] == "timer":
        return f"{title_of(item) if item['name'] else 'Timer'} set for {say_duration(item['duration'])}."
    at = next_ring(item, now)
    when = ""
    if at:
        day = "today" if at.date() == now.date() else "tomorrow" if at.date() == (now + timedelta(days=1)).date() else at.strftime("%A")
        when = f" {day}"
    rep = ""
    days = item.get("days") or []
    if days == list(range(7)):
        rep = ", every day"
    elif days == [0, 1, 2, 3, 4]:
        rep = ", on weekdays"
    elif days == [5, 6]:
        rep = ", at weekends"
    return f"Alarm set for {item['time']}{when}{rep}."


def clean_phone_item(msg: dict[str, Any], owner: str, now: datetime) -> dict[str, Any] | None:
    """A timer or alarm a phone made for itself, checked: the phone picked the id and rings it, so it is armed from the start."""
    kind = msg.get("kind")
    ident = re.sub(r"[^a-zA-Z0-9_-]", "", str(msg.get("id") or ""))[:24]
    if not ident or kind not in ("timer", "alarm"):
        return None
    base = {
        "id": ident, "kind": kind, "name": _clean_name(msg.get("name") or ""), "owner": owner, "where": f"{owner}'s phone", "device": "phone", "armed": True,
        "created": now.replace(tzinfo=None).isoformat(timespec="seconds"),
    }
    if kind == "timer":
        try:
            datetime.fromisoformat(str(msg.get("ends")))
        except ValueError:
            return None
        return {**base, "ends": str(msg["ends"])[:19], "duration": max(0, min(int(msg.get("duration") or 0), MAX_SECONDS)), "time": "", "days": []}
    time = str(msg.get("time") or "")
    if not re.fullmatch(r"\d\d:\d\d", time) or int(time[:2]) > 23 or int(time[3:]) > 59:
        return None
    days = sorted({int(d) for d in (msg.get("days") or []) if 0 <= int(d) <= 6})
    return {**base, "ends": "", "duration": 0, "time": time, "days": days}
