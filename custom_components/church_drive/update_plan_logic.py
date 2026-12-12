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
