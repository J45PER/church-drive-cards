"""The rules for the heated airer (no Home Assistant in here, so they are tested on their own).

A heated airer on a smart plug is switched on for a chosen time (1, 2 or 3 hours), by hand or by a daily start that asks first the evening
before. It stops when its time is up, when the cheap electricity rate ends (if the link is on), or when a protection trips: the plug draws too
much, it has been on too long, or it lost contact. Once it has run 1 hour 30 minutes or more within two hours it must cool down for at least
30 minutes before it can start again (a short test does not count).
"""

from __future__ import annotations

import re
from datetime import datetime, timedelta
from typing import Any

DURATIONS = (60, 120, 180)  # minutes
DEFAULT_MINUTES = 120
COOLDOWN_S = 30 * 60  # the least rest between the end of one run and the start of the next, once it has run long enough (below)
COOLDOWN_AFTER_S = 90 * 60  # it only has to cool down after running this long ...
COOLDOWN_WINDOW_S = 2 * 3600  # ... within this long, so a test of a few seconds or minutes starts the next at once
MAX_RUN_S = 3 * 3600  # never on longer than this, even if a timer is lost
OVERPOWER_S = 10  # drawing more than the limit for this long switches it off
NOT_HEATING_W = 20  # on but under this for NOT_HEATING_S is "not heating"
NOT_HEATING_S = 300
WARM_UP_S = 120  # a run is not judged for the first two minutes
LIMIT_MIN, LIMIT_MAX, LIMIT_STEP, DEFAULT_LIMIT = 500, 2500, 100, 1500
LATE_ANSWER_S = 2 * 3600  # an evening question can still be answered this long after the start time
DEFAULT_START, DEFAULT_ASK = "00:30", "21:00"
_TIME = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)$")


def clean_time(value: Any, fallback: str) -> str:
    m = _TIME.match(str(value or "").strip())
    return f"{int(m.group(1)):02d}:{m.group(2)}" if m else fallback


def default_settings() -> dict[str, Any]:
    return {"minutes": DEFAULT_MINUTES, "daily": False, "time": DEFAULT_START, "ask": DEFAULT_ASK, "cheap": True,
            "limit": DEFAULT_LIMIT, "not_heating": True, "dropout": True}


def clean_settings(value: Any, current: dict[str, Any] | None = None) -> dict[str, Any]:
    """Settings from what was sent: a bad value keeps the old one. The duration is one of 1, 2 or 3 hours; the limit is in steps of 100 W."""
    out = default_settings()
    if current:
        out.update({k: current[k] for k in out if k in current})
    if not isinstance(value, dict):
        return out
    if value.get("minutes") in DURATIONS:
        out["minutes"] = int(value["minutes"])
    for key in ("daily", "cheap", "not_heating", "dropout"):
        if key in value:
            out[key] = bool(value[key])
    for key, fallback in (("time", out["time"]), ("ask", out["ask"])):
        if key in value:
            out[key] = clean_time(value[key], fallback)
    if "limit" in value:
        try:
            n = int(round(float(value["limit"]) / LIMIT_STEP) * LIMIT_STEP)
            out["limit"] = max(LIMIT_MIN, min(LIMIT_MAX, n))
        except (TypeError, ValueError):
            pass
    return out


def heated_seconds(runs: list[list[float]], now: float) -> float:
    """How long it was on in the last two hours: [[start, end], ...] clipped to the window."""
    lo = now - COOLDOWN_WINDOW_S
    return sum(max(0.0, min(end, now) - max(start, lo)) for start, end in runs)


def needs_cooldown(runs: list[list[float]], now: float) -> bool:
    """Has it run 1 hour 30 minutes or more in the last two hours? Then it rests for 30 minutes."""
    return heated_seconds(runs, now) >= COOLDOWN_AFTER_S


def cooldown_left(now: float, last_end: float | None) -> int:
    """Seconds still to rest after the last run (0 when it may start)."""
    if last_end is None:
        return 0
    return max(0, int(last_end + COOLDOWN_S - now + 0.999))


def run_end(now: float, minutes: int, cheap_link: bool, cheap_end: float | None) -> tuple[float, str]:
    """When a run that starts now stops, and why: its time is up ("done"), the cheap rate ends ("cheap") or the 3 hour limit ("limit")."""
    end, why = now + minutes * 60, "done"
    if end > now + MAX_RUN_S:
        end, why = now + MAX_RUN_S, "limit"
    if cheap_link and cheap_end is not None and cheap_end < end:
        end, why = cheap_end, "cheap"
    return end, why


def next_occurrence(now: datetime, hhmm: str) -> datetime:
    """The next time the clock reads [hhmm] after [now] (today if it hasn't yet, else tomorrow)."""
    h, m = (int(x) for x in hhmm.split(":"))
    t = now.replace(hour=h, minute=m, second=0, microsecond=0)
    return t if t > now else t + timedelta(days=1)


def ask_time_for(start: datetime, ask_hhmm: str) -> datetime:
    """When the question for a start at [start] is asked: the latest [ask_hhmm] before it (21:00 the evening before a 00:30 start)."""
    h, m = (int(x) for x in ask_hhmm.split(":"))
    t = start.replace(hour=h, minute=m, second=0, microsecond=0)
    return t if t < start else t - timedelta(days=1)


def question_due(now: datetime, start: datetime, ask_hhmm: str, asked_for: str | None) -> bool:
    """Is it time to ask about the start at [start]? Only once, from the ask time until the start."""
    return asked_for != start.isoformat() and ask_time_for(start, ask_hhmm) <= now < start


def check_overpower(now: float, watts: float | None, limit: int, over_since: float | None) -> tuple[bool, float | None]:
    """(trip, over_since): trips once the plug has drawn more than the limit for OVERPOWER_S seconds without a break."""
    if watts is None or watts <= limit:
        return False, None
    since = over_since if over_since is not None else now
    return now - since >= OVERPOWER_S, since


def check_not_heating(now: float, run_start: float, watts: float | None, low_since: float | None) -> tuple[bool, float | None]:
    """(alert, low_since): a run that is on but drawing under NOT_HEATING_W for NOT_HEATING_S seconds (after warming up)."""
    if watts is None or watts >= NOT_HEATING_W or now - run_start < WARM_UP_S:
        return False, None
    since = low_since if low_since is not None else now
    return now - since >= NOT_HEATING_S, since


def words_duration(seconds: float) -> str:
    """"1 h 12 min", "24 min", "40 s" for the card's lines."""
    s = max(0, int(seconds))
    if s < 60:
        return f"{s} s"
    m = (s + 59) // 60
    h, m = divmod(m, 60)
    return f"{h} h {m} min" if h and m else (f"{h} h" if h else f"{m} min")
