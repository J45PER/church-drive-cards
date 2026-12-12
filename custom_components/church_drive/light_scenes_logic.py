"""The plain rules behind which scenes each light shows (no Home Assistant in here, so they can be tested alone).

Every individual light's Scenes card offers the whole scene library; people can hide the ones they don't want on a light. What is kept is the
scenes *hidden* per light (so a scene added to the library later shows until someone hides it), shared by everyone and changed in the apps.
"""

from __future__ import annotations

from typing import Any

MAX_HIDDEN = 300
MAX_LIGHTS = 500


def clean_keys(value: Any) -> list[str]:
    """The scene keys from something sent in: strings only, trimmed, no blanks or repeats, in order, at most 300."""
    out: list[str] = []
    for item in value if isinstance(value, (list, tuple)) else []:
        if not isinstance(item, str):
            continue
        key = item.strip()
        if key and key not in out:
            out.append(key)
        if len(out) == MAX_HIDDEN:
            break
    return out


def clean_entity(value: Any) -> str:
    """The light's entity id, or an empty string when it isn't one (`light.` and something after it)."""
    if not isinstance(value, str):
        return ""
    entity = value.strip().lower()
    return entity if entity.startswith("light.") and len(entity) > len("light.") else ""


def clean(value: Any) -> dict[str, list[str]]:
    """The whole store from something saved or sent in: light -> its hidden scene keys; a light with none hidden is left out."""
    out: dict[str, list[str]] = {}
    for entity, keys in (value.items() if isinstance(value, dict) else []):
        entity = clean_entity(entity)
        hidden = clean_keys(keys)
        if entity and hidden and len(out) < MAX_LIGHTS:
            out[entity] = hidden
    return out


def with_light(current: dict[str, list[str]], entity: Any, keys: Any) -> dict[str, list[str]]:
    """[current] with [entity]'s hidden scenes replaced by [keys] (an empty list shows them all again). An entity that isn't a light changes nothing."""
    light = clean_entity(entity)
    if not light:
        return dict(current)
    return clean({**current, light: clean_keys(keys)})


def closest_lights(wanted: str, lights: list[str], count: int = 3) -> list[str]:
    """The real light entity ids that look most like a guessed one."""
    import difflib

    wanted = str(wanted).strip().lower()
    return difflib.get_close_matches(wanted, [x.lower() for x in lights], n=count, cutoff=0.5)


def scene_card(key: str, name: str, lights: list[str]) -> dict[str, Any]:
    """The card Clive shows after a scene: a "done" card (so every older app still shows a receipt) with the scene's key, which makes the phone draw the lit bulb with the scene's icon on a badge. `lights` are the friendly names of the lights it went to."""
    names = [str(n).strip() for n in lights if str(n).strip()]
    detail = ", ".join(names) if len(names) <= 2 else f"{len(names)} lights"
    return {"kind": "done", "name": str(name), "detail": detail, "scene_key": str(key), "ok": True}
