"""What each TV is set up as (no Home Assistant in here, so it can be tested alone).

Set up in the Admin app (Devices, TVs & speakers) and kept in the house, so the Media card and the remote in every app read the same thing:
which streamer is joined to the TV, a name, an icon and a device for each input, whether an input is shown, and the four quick apps.

A TV's setup is {"streamer": entity or "", "inputs": {key: {"name", "icon", "device", "hidden"}}, "apps": [four app names], "seen": {"sources", "labels"}}.
`seen` is not set by a person: the house keeps the source list and the TV's own names for its inputs whenever the TV is on, because a TV forgets them the moment it is
off and the apps offer them on an off TV (decided 2027-01-02). Nothing here is ever removed or renamed: new fields only get added, and a field an older house does not
send keeps its saved value.
"""

from __future__ import annotations

from typing import Any

MAX_TVS = 40
MAX_INPUTS = 24
MAX_APPS = 8
NAME_MAX = 40
KEY_MAX = 40
CODE_MAX = 48
MAX_SEEN = 40


def _text(value: Any, limit: int) -> str:
    return value.strip()[:limit] if isinstance(value, str) else ""


def clean_input(value: Any) -> dict[str, Any]:
    """One input's setting with every field present and trimmed."""
    value = value if isinstance(value, dict) else {}
    return {
        "name": _text(value.get("name"), NAME_MAX),
        "icon": _text(value.get("icon"), CODE_MAX),
        "device": _text(value.get("device"), NAME_MAX),
        "hidden": bool(value.get("hidden")),
    }


def clean_seen(value: Any) -> dict[str, Any]:
    """What the house saw a TV offer while it was on: its source names, and its own name for each ({"sources": [], "labels": {}})."""
    value = value if isinstance(value, dict) else {}
    sources: list[str] = []
    for one in value.get("sources") if isinstance(value.get("sources"), list) else ():
        one = _text(one, KEY_MAX)
        if one and one not in sources and len(sources) < MAX_SEEN:
            sources.append(one)
    labels: dict[str, str] = {}
    raw = value.get("labels")
    for key, label in (raw.items() if isinstance(raw, dict) else ()):
        key, label = _text(key, KEY_MAX), _text(label, NAME_MAX)
        if key and label and len(labels) < MAX_SEEN:
            labels[key] = label
    return {"sources": sources, "labels": labels}


def remember(current: Any, sources: Any, labels: Any) -> dict[str, Any]:
    """The setup after a TV that is on showed these sources: kept as seen (an empty list is a TV that says nothing, and changes nothing)."""
    base = clean(current)
    seen = clean_seen({"sources": sources, "labels": labels})
    if seen["sources"]:
        base["seen"] = seen
    return base


def clean(value: Any) -> dict[str, Any]:
    """A TV's setup with every field present: nothing set up is {"streamer": "", "inputs": {}, "apps": [], "seen": {"sources": [], "labels": {}}}."""
    value = value if isinstance(value, dict) else {}
    inputs: dict[str, dict[str, Any]] = {}
    raw = value.get("inputs")
    for key, one in (raw.items() if isinstance(raw, dict) else ()):
        key = _text(key, KEY_MAX)
        if key and len(inputs) < MAX_INPUTS:
            inputs[key] = clean_input(one)
    apps: list[str] = []
    for app in value.get("apps") if isinstance(value.get("apps"), list) else ():
        app = _text(app, CODE_MAX)
        if app and app not in apps and len(apps) < MAX_APPS:
            apps.append(app)
    return {"streamer": _text(value.get("streamer"), 120), "inputs": inputs, "apps": apps, "seen": clean_seen(value.get("seen"))}


def changed(current: Any, patch: dict[str, Any]) -> dict[str, Any]:
    """The setup after [patch]: a field the patch leaves out keeps its value; inputs are merged one by one (an input sent is replaced whole)."""
    base = clean(current)
    if "streamer" in patch:
        base["streamer"] = _text(patch.get("streamer"), 120)
    if isinstance(patch.get("inputs"), dict):
        for key, one in patch["inputs"].items():
            key = _text(key, KEY_MAX)
            if key and (key in base["inputs"] or len(base["inputs"]) < MAX_INPUTS):
                base["inputs"][key] = clean_input(one)
    if isinstance(patch.get("apps"), list):
        base["apps"] = clean({"apps": patch["apps"]})["apps"]
    return base
