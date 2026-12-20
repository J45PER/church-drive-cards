"""Which of a TV's or speaker's sources are inputs and which are apps (no Home Assistant in here, so it's tested on its own).

A media player lists everything it can switch to in one `source_list`. The inputs (HDMI 1, Live TV, an antenna) are found by name;
a source the TV has renamed (an HDMI input called "Apple TV") can't be told from an app, so anyone can press and hold it in the apps
and move it. What was moved is kept in the house, so every phone and the watch agree. A moved source stays moved whatever its name.
"""

from __future__ import annotations

import re
from typing import Any

# Names that are inputs on their own: HDMI 2, Live TV, TV, antenna, tuner, AV, component, composite, USB, aux, line in, optical.
_INPUT_RE = re.compile(r"(?:\bhdmi\b|\bhdmi\s*\d|^live\s*tv$|^tv$|\bantenna\b|\baerial\b|\btuner\b|^av\s*\d?$|\bcomponent\b|\bcomposite\b|\busb\s*\d?$|\baux\b|line[\s-]*in|\boptical\b)", re.I)
_ENTITY_RE = re.compile(r"^media_player\.[a-z0-9_]+$")
MAX_PER_PLAYER = 60
MAX_NAME = 80
KINDS = ("input", "app")


def looks_like_input(name: str) -> bool:
    """True when the name alone says it is an input (HDMI 1, Live TV, Antenna)."""
    return bool(_INPUT_RE.search(name or ""))


def clean(raw: Any) -> dict[str, dict[str, list[str]]]:
    """The saved moves made safe: {media_player: {"inputs": [names], "apps": [names]}}, a name in at most one list."""
    out: dict[str, dict[str, list[str]]] = {}
    if not isinstance(raw, dict):
        return out
    for entity, value in raw.items():
        if not isinstance(entity, str) or not _ENTITY_RE.match(entity) or not isinstance(value, dict):
            continue
        inputs = _names(value.get("inputs"))
        apps = [n for n in _names(value.get("apps")) if n not in inputs]
        if inputs or apps:
            out[entity] = {"inputs": inputs, "apps": apps}
    return out


def _names(raw: Any) -> list[str]:
    out: list[str] = []
    for item in raw if isinstance(raw, list) else []:
        if isinstance(item, str) and item.strip() and len(item) <= MAX_NAME and item not in out:
            out.append(item)
    return out[:MAX_PER_PLAYER]


def split(sources: list[str], moved: dict[str, list[str]] | None = None) -> tuple[list[str], list[str]]:
    """(inputs, apps) for a player's source list, each in the TV's own order."""
    moved = moved or {}
    to_inputs = set(moved.get("inputs") or [])
    to_apps = set(moved.get("apps") or [])
    inputs: list[str] = []
    apps: list[str] = []
    for name in sources:
        if name in to_inputs or (name not in to_apps and looks_like_input(name)):
            inputs.append(name)
        else:
            apps.append(name)
    return inputs, apps


def move(current: Any, entity_id: str, source: str, kind: str) -> dict[str, dict[str, list[str]]]:
    """The saved moves with one source moved to "input" or "app" on one player (unchanged if it isn't valid)."""
    data = clean(current)
    if kind not in KINDS or not _ENTITY_RE.match(entity_id or "") or not source or len(source) > MAX_NAME:
        return data
    entry = data.setdefault(entity_id, {"inputs": [], "apps": []})
    entry["inputs"] = [n for n in entry["inputs"] if n != source]
    entry["apps"] = [n for n in entry["apps"] if n != source]
    entry["inputs" if kind == "input" else "apps"].append(source)
    return clean(data)
