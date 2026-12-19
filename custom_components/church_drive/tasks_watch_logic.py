"""When a change in the house should sweep the automatic to-do tasks at once (no Home Assistant in here, so it is tested alone).

The sweep ("Church Drive: automatic to-do tasks") runs every 15 minutes, so a task whose job was done (a battery changed, an update
installed) stayed on the list for up to a quarter of an hour. These are the changes that settle one, so the house can ask for the
sweep as soon as they happen.
"""

from __future__ import annotations

import re

DEFAULT_LOW_BELOW = 30.0
_BATTERY = re.compile(r"^sensor\..*_battery_plus(_\d+)?$")
_LOW = re.compile(r"^binary_sensor\..*_battery_plus_low(_\d+)?$")
UNREADABLE = ("unavailable", "unknown", "")


def _number(value: str | None) -> float | None:
    try:
        return float(value) if value not in UNREADABLE and value is not None else None
    except ValueError:
        return None


def should_sweep(entity_id: str, old: str | None, new: str | None, low_below: float = DEFAULT_LOW_BELOW) -> bool:
    """Does this change of state settle (or raise) an automatic task? An update that appeared or went away; a battery that crossed the
    "low" line either way, or a low flag that flipped. A battery that only moved a few per cent changes nothing."""
    if old == new:
        return False
    if entity_id.startswith("update."):
        return (old == "on") != (new == "on")
    if _LOW.match(entity_id):
        return (old == "on") != (new == "on")
    if _BATTERY.match(entity_id):
        a, b = _number(old), _number(new)
        if a is None or b is None:
            return False
        return (a < low_below) != (b < low_below)
    return False
