"""The Background setting (docs/BACKGROUNDS.md): pure rules, no Home Assistant, so they are easy to test.

Each person chooses a page design (one of the eleven in design/clive/backgrounds.json, or none), where the wash of colour behind every page
comes from, and how strong the colour and the design are. The choice is kept in the house against the person, so every app they sign in to,
the Home Assistant dashboard and the Manager website all use it.
"""

from __future__ import annotations

from typing import Any

DESIGNS = ("none", "drift", "tide", "dune", "cove", "groove", "ripple", "facet", "ribbon", "melt", "prism", "quilt")
AVATARS = ("none", "upload", "tux", "ginger", "pearl", "nap", "clive", "house", "shield", "bulb", "plant", "doorbell", "gamepad", "game-tablet", "missile-toad", "spark", "robot", "ghost")  # the picture in the profile button: the initial, their own photo, or one of the sixteen premade (design/clive/avatars.json)
SOURCES = ("none", "page", "user", "sample")  # no colour, each page's own colours, the person's own colour, one sample colour
SAMPLES = ("indigo", "purple", "green", "blue", "red", "amber", "orange", "teal", "lime", "coral")
COLOUR_RANGE = (10, 40)  # percent: how strong the wash of colour is
STRENGTH_RANGE = (4, 40)  # percent: how strong the design is (older apps; the level below replaces it)
LEVEL_RANGE = (1, 10)  # the design's opacity as a level: 10 is 5% and 1 is 0.5% (more is too much)
DEFAULT: dict[str, Any] = {"design": "none", "source": "page", "sample": "teal", "colour": 25, "strength": 16, "level": 4, "walkthrough_seen": False, "avatar": "none"}


def _int(value: Any, low: int, high: int, default: int) -> int:
    try:
        number = int(round(float(value)))
    except (TypeError, ValueError):
        return default
    return max(low, min(high, number))


def clean(raw: Any) -> dict[str, Any]:
    """A valid setting from anything stored or sent: a field that is missing or not allowed takes its default."""
    raw = raw if isinstance(raw, dict) else {}
    design = raw.get("design")
    source = raw.get("source")
    sample = raw.get("sample")
    return {
        "design": design if design in DESIGNS else DEFAULT["design"],
        "source": source if source in SOURCES else DEFAULT["source"],
        "sample": sample if sample in SAMPLES else DEFAULT["sample"],
        "colour": _int(raw.get("colour"), *COLOUR_RANGE, DEFAULT["colour"]),
        "strength": _int(raw.get("strength"), *STRENGTH_RANGE, DEFAULT["strength"]),
        "level": _int(raw.get("level"), *LEVEL_RANGE, DEFAULT["level"]),
        "avatar": raw.get("avatar") if raw.get("avatar") in AVATARS else DEFAULT["avatar"],
        "walkthrough_seen": raw.get("walkthrough_seen") is True,  # the one-time walkthrough in the phone app has been done or skipped
    }


def changed(current: dict[str, Any], patch: dict[str, Any]) -> dict[str, Any]:
    """The setting with the fields in `patch` changed. A field that is present but not allowed is an error (ValueError), so a typo is not saved."""
    out = dict(clean(current))
    for key, allowed in (("design", DESIGNS), ("source", SOURCES), ("sample", SAMPLES), ("avatar", AVATARS)):
        if key in patch and patch[key] is not None:
            if patch[key] not in allowed:
                raise ValueError(f"{key} is one of {', '.join(allowed)}")
            out[key] = patch[key]
    for key, (low, high) in (("colour", COLOUR_RANGE), ("strength", STRENGTH_RANGE), ("level", LEVEL_RANGE)):
        if key in patch and patch[key] is not None:
            try:
                number = int(round(float(patch[key])))
            except (TypeError, ValueError) as err:
                raise ValueError(f"{key} is a number from {low} to {high}") from err
            if not low <= number <= high:
                raise ValueError(f"{key} is a number from {low} to {high}")
            out[key] = number
    if "walkthrough_seen" in patch and patch["walkthrough_seen"] is not None:
        if not isinstance(patch["walkthrough_seen"], bool):
            raise ValueError("walkthrough_seen is true or false")
        out["walkthrough_seen"] = patch["walkthrough_seen"]
    return out
