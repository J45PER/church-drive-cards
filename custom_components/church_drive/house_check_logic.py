"""The rules of the house check: what a device should be doing now, and whether to put it right (no Home Assistant in here, so they are tested alone).

The check runs on the hour and when an administrator asks. It looks at what each schedule last said (a routine, a blind, fan or purifier schedule, a
presence sensor whose room has emptied) and at what the device is doing. A device that does not match is put right, unless somebody changed it after
the schedule's moment and not long ago: that was a choice, and it is left alone (HAND_HOLD_S). A device that is unavailable cannot be told anything.
"""

from __future__ import annotations

from datetime import datetime, timedelta
from typing import Any

HAND_HOLD_S = 3 * 3600  # a change made by hand this recently, after the schedule's moment, is left alone
LOOK_BACK = timedelta(hours=24)  # a schedule's last moment counts as "what it should be now" for a day
GRACE_S = 120  # a state that changed within this long of the moment is the schedule's own doing, not a hand change
STARTUP_S = 10 * 60  # the hourly check does not run in the first minutes after Home Assistant starts (devices are still reporting)

OK, FIX, HAND, SKIP = "ok", "fix", "hand", "skip"
UNREADABLE = ("unavailable", "unknown")


def verdict(state: str, matches: bool, moment: datetime, changed: datetime, now: datetime) -> str:
    """ok (as it should be), fix (put it right), hand (somebody chose otherwise lately: leave it) or skip (cannot be told)."""
    if state in UNREADABLE:
        return SKIP
    if matches:
        return OK
    since = (changed - moment).total_seconds()
    if since > GRACE_S and (now - changed).total_seconds() < HAND_HOLD_S:
        return HAND
    return FIX


def wanted_state(domain: str, action: str) -> str | None:
    """The state a device reports once it has done `action`, or None where the state does not say (a scene, a brightness, a position)."""
    if action == "on":
        return "on"
    if action == "off":
        return "off"
    if domain == "cover" and action in ("open", "close"):
        return "open" if action == "open" else "closed"
    return None


def state_matches(domain: str, action: str, state: str) -> bool | None:
    """Whether a device in `state` is as `action` leaves it; None where its state cannot say."""
    wanted = wanted_state(domain, action)
    if wanted is None:
        return None
    if domain == "cover" and wanted == "open":
        return state in ("open", "opening")
    if domain == "cover" and wanted == "closed":
        return state in ("closed", "closing")
    return state == wanted


def last_moment(moments: list[datetime], now: datetime) -> datetime | None:
    """The latest of the moments that are not in the future and not older than a day."""
    ok = [m for m in moments if now - LOOK_BACK <= m <= now]
    return max(ok) if ok else None


def room_is_empty(sensor_states: list[str], sensor_changed: list[datetime], off_delay: int, now: datetime) -> datetime | None:
    """When a room emptied, if it has been empty for longer than its delay (plus a minute's grace): every sensor off, none unreadable."""
    if not sensor_states or any(s != "off" for s in sensor_states):
        return None
    since = max(sensor_changed)
    return since if (now - since).total_seconds() > off_delay + 60 else None


def summary_line(fixed: int, checked: int, left: int) -> str:
    """"Fixed 2 of 31 checked", "All 31 as they should be" and so on, for the admin row."""
    if checked == 0:
        return "Nothing to check"
    if fixed == 0 and left == 0:
        return f"All {checked} as they should be"
    parts = []
    if fixed:
        parts.append(f"fixed {fixed}")
    if left:
        parts.append(f"left {left} you changed")
    return f"{', '.join(parts).capitalize()} of {checked} checked"


def clean_result(raw: Any) -> dict[str, Any] | None:
    """A saved result, or None where it is not one."""
    if not isinstance(raw, dict) or not isinstance(raw.get("at"), str):
        return None
    return {
        "at": raw["at"],
        "by": str(raw.get("by") or "")[:40],
        "checked": int(raw.get("checked") or 0),
        "fixed": [str(x)[:120] for x in (raw.get("fixed") or [])][:60],
        "left": [str(x)[:120] for x in (raw.get("left") or [])][:60],
        "failed": [str(x)[:120] for x in (raw.get("failed") or [])][:60],
    }
