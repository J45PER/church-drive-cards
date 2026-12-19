"""A planned Home Assistant update, so the apps can say "Home Assistant updating" instead of "No connection" (docs/UPDATE-PLAN.md).

Pure rules; the store, the timers and the sensor are in update_plan.py.
"""

from __future__ import annotations

import re
from datetime import datetime, timedelta
from typing import Any

DEFAULT_MINUTES = 20
MAX_MINUTES = 60
_VERSION = re.compile(r"^[0-9A-Za-z][0-9A-Za-z.\-+]{0,31}$")


def clean_minutes(value: Any) -> int:
    """How long a plan lasts if nobody clears it: 1 to 60 minutes, 20 when missing or not a number."""
    try:
        return max(1, min(int(value), MAX_MINUTES))
    except (TypeError, ValueError):
        return DEFAULT_MINUTES


def new_plan(version: Any, minutes: Any, now: float, silent: bool = False) -> dict[str, Any]:
    """The plan to keep: the version being installed (blank when not said), the time (seconds since 1970) it lapses, and `silent` when
    the update is to send no notices at all (not even the summary afterwards)."""
    v = version.strip() if isinstance(version, str) else ""
    plan: dict[str, Any] = {"version": v if _VERSION.match(v) else "", "until": now + 60 * clean_minutes(minutes)}
    if silent:
        plan["silent"] = True
    return plan


def live(plan: Any, now: float) -> dict[str, Any] | None:
    """The plan if it has not lapsed, otherwise None."""
    if not isinstance(plan, dict):
        return None
    try:
        until = float(plan.get("until"))
    except (TypeError, ValueError):
        return None
    if until <= now:
        return None
    version = plan.get("version")
    kept: dict[str, Any] = {"version": version if isinstance(version, str) and _VERSION.match(version) else "", "until": until}
    if plan.get("silent") is True:
        kept["silent"] = True
    return kept


# The announcements (Jamie, 2026-12-12): the integration sends them itself, to everyone, and holds them in quiet hours.
TITLE = "Clive update"
TAG = "ha-update"
QUIET_START = (23, 30)
QUIET_END = (8, 0)


# From 6pm Friday to 8am Monday every update is silent too (Jamie, 2026-12-19), unless Jamie says an alert must go out.
WEEKEND_START = (18, 0)  # Friday


def is_night(hour: int, minute: int) -> bool:
    """True between 23:30 and 08:00 (local time)."""
    return (hour, minute) >= QUIET_START or (hour, minute) < QUIET_END


def is_quiet(hour: int, minute: int, weekday: int | None = None) -> bool:
    """True when no update notices go out: nights (23:30 to 08:00) and, given [weekday] (Monday is 0), from 18:00 Friday to 08:00 Monday."""
    if is_night(hour, minute):
        return True
    if weekday is None:
        return False
    return weekday in (5, 6) or (weekday == 4 and (hour, minute) >= WEEKEND_START)


def quiet_ends(now: datetime) -> datetime:
    """The next 08:00 (local, same zone as [now]) when quiet no longer holds: the morning after a night, Monday morning after the weekend."""
    end = now.replace(hour=QUIET_END[0], minute=QUIET_END[1], second=0, microsecond=0)
    if end <= now:
        end += timedelta(days=1)
    while end.weekday() in (5, 6):
        end += timedelta(days=1)
    return end


def starting_text() -> str:
    return "Home Assistant is updating the Clive Integration"


def restarting_text() -> str:
    return "Home Assistant is restarting, back soon"


def back_text(version: str) -> str:
    return f"Home Assistant back online, Clive Integration version {version}" if version else "Home Assistant back online"


def overnight_text(versions: list[str]) -> str:
    """One summary of what updated while notices were held."""
    seen = [v for v in dict.fromkeys(versions) if v]
    last = seen[-1] if seen else ""
    return f"Clive Integration in Home Assistant updated to {last} while notices were held." if last else "Clive Integration in Home Assistant updated while notices were held."


def clean_held(held: Any) -> list[str]:
    """The versions of updates that finished in quiet hours and are waiting for the summary."""
    if not isinstance(held, list):
        return []
    return [h for h in held if isinstance(h, str) and (h == "" or _VERSION.match(h))][:10]


def airer_busy(status: dict[str, Any]) -> bool:
    """Whether the heated airer is on, or a run is really going to happen: one already waiting to start, or the next one answered with minutes in the app.
    The evening question says "No answer skips it", so a next run that is unanswered (not asked yet, or asked and left) or answered "Skip" (0) is not due."""
    if status.get("state") == "on" or status.get("waiting"):
        return True
    nxt = status.get("next")
    return bool(nxt) and bool(nxt.get("answered"))


def update_blocked(hour: int, minute: int, airer_busy: bool, force: bool = False, not_before: Any = None) -> str:
    """Why `church_drive.update_now` should wait ("" = go ahead). `not_before` is "HH:MM" local; the airer only matters in quiet hours."""
    if force:
        return ""
    if isinstance(not_before, str) and re.match(r"^([01]\d|2[0-3]):[0-5]\d$", not_before):
        if (hour, minute) < (int(not_before[:2]), int(not_before[3:])):
            return f"Updates are held until {not_before}"
    if airer_busy and is_night(hour, minute):
        return "The heated airer is on or due to run overnight"
    return ""
