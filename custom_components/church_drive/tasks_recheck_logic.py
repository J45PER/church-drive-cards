"""When a pull-down may ask the house to re-check its devices and sweep the automatic to-do tasks (no Home Assistant in here, so it is tested alone).

The sweep reads every device and every to-do list, so a hand that pulls down again and again, or four apps pulling at once, must not run it
over and over: a request within RECHECK_GAP_S of the last one that ran is answered but does nothing.
"""

from __future__ import annotations

RECHECK_GAP_S = 20  # seconds between two re-checks that actually run
SETTLE_S = 1.5  # after the device check, before the sweep, so the sweep reads the health sensor's new answer


def should_run(last: float | None, now: float, gap: float = RECHECK_GAP_S) -> bool:
    """Has it been long enough since the last re-check that ran (None: none yet)? A clock that went backwards counts as long enough."""
    return last is None or now < last or now - last >= gap
