"""The room-brightness history shown on a light's card (no Home Assistant in here, so it is tested on its own).

A light a sensor action looks after can show the last 24 hours of its sensor's light level as 48 half-hour bars, with the times the light was on.
`bucket_levels` turns a sensor's changes into the brightest reading in each half hour (the last reading carries on until the next one), and
`on_spans` turns a light's on/off changes into stretches of the window as fractions from 0 (24 hours ago) to 1 (now).
"""

from __future__ import annotations

from typing import Any

BUCKETS = 48
WINDOW_S = 24 * 3600


def _num(value: Any) -> float | None:
    try:
        n = float(value)
    except (TypeError, ValueError):
        return None
    return n if n == n and n >= 0 else None  # not NaN, not negative


def bucket_levels(series: list[tuple[float, Any]], now: float, buckets: int = BUCKETS, window: float = WINDOW_S) -> list[float | None]:
    """The brightest reading in each bucket of the window ending at [now], oldest first. [series] is (time, state) pairs, oldest first; a bucket with
    no change in it takes the reading still showing from before; before the first reading, or when the sensor was off or unknown, it is None."""
    step = window / buckets
    start = now - window
    points = [(t, _num(s)) for t, s in sorted(series, key=lambda p: p[0])]
    out: list[float | None] = []
    for i in range(buckets):
        lo, hi = start + i * step, start + (i + 1) * step
        carried = None
        inside: list[float] = []
        for t, v in points:
            if t <= lo:
                carried = v
            elif t < hi:
                if v is not None:
                    inside.append(v)
        readings = inside + ([carried] if carried is not None else [])
        out.append(max(readings) if readings else None)
    return out


def on_spans(changes: list[tuple[float, str]], now: float, window: float = WINDOW_S) -> list[list[float]]:
    """When a light was on: [[from, to], ...] as fractions of the window (0 is 24 hours ago, 1 is now), merging the lights' stretches."""
    start = now - window
    spans: list[list[float]] = []
    on_since: float | None = None
    for t, state in sorted(changes, key=lambda p: p[0]):
        if state == "on" and on_since is None:
            on_since = max(t, start)
        elif state != "on" and on_since is not None:
            spans.append([on_since, max(t, start)])
            on_since = None
    if on_since is not None:
        spans.append([on_since, now])
    return [[round((a - start) / window, 4), round((b - start) / window, 4)] for a, b in spans if b > start and b > a]


def merge_spans(spans: list[list[float]], gap: float = 0.007) -> list[list[float]]:
    """Overlapping stretches, or ones less than [gap] of the window apart (about ten minutes), joined into one: several lights, or a light that
    keeps coming on for motion, make one strip, not a scatter of dots."""
    out: list[list[float]] = []
    for a, b in sorted(spans):
        if out and a - out[-1][1] <= gap:
            out[-1][1] = max(out[-1][1], b)
        else:
            out.append([a, b])
    return out
