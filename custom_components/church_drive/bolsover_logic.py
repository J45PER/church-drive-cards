"""Bolsover District Council's bin days, worked out from what its "Check your bin day" lookup says about an address (rules only; bins.py asks).

The council's own page sits behind a bot check, but its self-service lookup does not: given an address's UPRN it answers with the weekday the
bins go out ("Route") and which of two alternating weeks each stream is on ("WeekBlack" for the black bin, "WeekBandG" for burgundy and
green, each "1" or "2"). Weeks alternate forever from a fixed Monday, so the dates for any months ahead follow. This is the same rule the
community UK Bin Collection Data scraper uses (checked against the published calendar by its author).

Two things the lookup does not say, so they are here: the food caddy (not part of this lookup; add it from a photo or by hand), and when the
garden bin is not collected (a winter break, taken as 8 November to 18 March, as the council has published before; the person can correct a
date when they check the schedule).
"""

from __future__ import annotations

from datetime import date, timedelta
from typing import Any

# Monday 8 January 2024 is the start of the council's "Week 1".
EPOCH = date(2024, 1, 8)
DAYS = {"mo": 0, "tu": 1, "we": 2, "th": 3, "fr": 4}
WEEKS_AHEAD = 30  # about seven months of collections
GARDEN_BREAK_FROM = (11, 8)  # month, day
GARDEN_BREAK_TO = (3, 18)


def weekday_of(route: Any) -> int | None:
    """0 (Monday) to 4 (Friday) from a route such as "Thursday A", else None."""
    return DAYS.get(str(route or "").strip().lower()[:2])


def week_parity(day: date) -> str:
    """"1" or "2": which of the alternating weeks the week of [day] is."""
    monday = day - timedelta(days=day.weekday())
    return "1" if ((monday - EPOCH).days // 7) % 2 == 0 else "2"


def garden_on_break(day: date) -> bool:
    """True from 8 November to 18 March, when the garden bin isn't collected."""
    md = (day.month, day.day)
    return md >= GARDEN_BREAK_FROM or md < GARDEN_BREAK_TO


def collections_from(row: Any, start: date, weeks: int = WEEKS_AHEAD) -> list[dict[str, Any]]:
    """The collections from [start] on, from the lookup's answer (`Route`, `WeekBlack`, `WeekBandG`). Raises ValueError when it isn't one."""
    if not isinstance(row, dict):
        raise ValueError("The council didn't give bin days for that address")
    weekday = weekday_of(row.get("Route"))
    black, other = str(row.get("WeekBlack") or ""), str(row.get("WeekBandG") or "")
    if weekday is None or black not in ("1", "2") or other not in ("1", "2"):
        raise ValueError("The council didn't give bin days for that address")
    day = start + timedelta(days=(weekday - start.weekday()) % 7)
    out: list[dict[str, Any]] = []
    for _ in range(weeks):
        bins: list[str] = []
        parity = week_parity(day)
        if black == parity:
            bins.append("general")
        if other == parity:
            bins.append("recycling")
            if not garden_on_break(day):
                bins.append("garden")
        if bins:
            out.append({"date": day.isoformat(), "bins": bins})
        day += timedelta(days=7)
    return out


def row_of(answer: Any) -> Any:
    """The address's row inside the lookup's answer, or None."""
    try:
        return answer["integration"]["transformed"]["rows_data"]["0"]
    except (KeyError, TypeError):
        return None


def uprn_ok(value: Any) -> str:
    """The UPRN as digits (an address's number, 1 to 12 digits), or "" when it isn't one."""
    text = "".join(str(value or "").split())
    return text if text.isdigit() and 1 <= len(text) <= 12 else ""


def extend(have: list[dict[str, Any]], fresh: list[dict[str, Any]], today: date) -> list[dict[str, Any]]:
    """[have] with the dates in [fresh] that come after its last one added (what was set by hand before is kept)."""
    last = max((c["date"] for c in have), default="")
    return have + [c for c in fresh if c["date"] > last and c["date"] >= today.isoformat()]


def needs_more(have: list[dict[str, Any]], today: date, weeks: int = 8) -> bool:
    """True when the schedule runs out in under [weeks] weeks."""
    last = max((c["date"] for c in have), default="")
    return last < (today + timedelta(weeks=weeks)).isoformat()
