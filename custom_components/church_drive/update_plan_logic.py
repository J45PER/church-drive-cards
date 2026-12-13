"""A planned Home Assistant update, so the apps can say "Home Assistant updating" instead of "No connection" (docs/UPDATE-PLAN.md).

Pure rules; the store, the timers and the sensor are in update_plan.py.
"""

from __future__ import annotations

import re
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


def new_plan(version: Any, minutes: Any, now: float) -> dict[str, Any]:
    """The plan to keep: the version being installed (blank when not said) and the time (seconds since 1970) it lapses."""
    v = version.strip() if isinstance(version, str) else ""
    return {"version": v if _VERSION.match(v) else "", "until": now + 60 * clean_minutes(minutes)}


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
    return {"version": version if isinstance(version, str) and _VERSION.match(version) else "", "until": until}


# The announcements (Jamie, 2026-12-12): the integration sends them itself, to everyone, and holds them in quiet hours.
TITLE = "Clive update"
TAG = "ha-update"
QUIET_START = (23, 30)
QUIET_END = (8, 0)


def is_quiet(hour: int, minute: int) -> bool:
    """True between 23:30 and 08:00 (local time), when no update notices go out."""
    return (hour, minute) >= QUIET_START or (hour, minute) < QUIET_END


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
    return f"Clive Integration in Home Assistant updated to {last} overnight." if last else "Clive Integration in Home Assistant updated overnight."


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
    if airer_busy and is_quiet(hour, minute):
        return "The heated airer is on or due to run overnight"
    return ""
