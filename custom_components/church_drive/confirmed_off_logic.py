"""Confirming a device is off, for the "Check <device> (not responding)" house task (no Home Assistant in here, so it is tested alone).

A person says "it's off" on the task: the task goes, and the device is kept out of the house jobs (the `ignore_in_to_dos` label) until it has
been back for more than BACK_FOR_S seconds. If it then stops responding again, a new task is made and can be confirmed again.
"""

from __future__ import annotations

from collections.abc import Iterable

LABEL = "ignore_in_to_dos"
BACK_FOR_S = 120  # how long a device must have been reporting for it to count as back on
TASKS_LIST = "todo.priorities_automatic"
_PREFIX = "Check "
_SUFFIX = " (not responding)"


def device_name(item: str) -> str | None:
    """The device a not-responding task is about ("Check My Boy Hugo (not responding)" -> "My Boy Hugo"), or None for any other task."""
    text = (item or "").strip()
    if not (text.startswith(_PREFIX) and text.endswith(_SUFFIX)):
        return None
    name = text[len(_PREFIX) : len(text) - len(_SUFFIX)].strip()
    return name or None


def key_for(name: str) -> str:
    return " ".join(name.lower().split())


def is_back(readings: Iterable[tuple[bool, float]], now: float, secs: float = BACK_FOR_S) -> bool:
    """readings: (reporting, when it last changed) for each of the device's entities. Back when one has been reporting for more than `secs`."""
    return any(ok and now - since > secs for ok, since in readings)
