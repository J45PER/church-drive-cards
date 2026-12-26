"""Rules for talking to a room panel: what it is sent, and what its taps do. Pure, so it is tested on its own.

The panel's firmware is the same on every panel and knows no entities. Home Assistant sends it its cards (`config`) and their figures
(`state`), and the panel sends back what was tapped (`actions`). `room_panel_link.py` does the sending.
"""

from __future__ import annotations

import hmac
import json
from typing import Any, Callable

PROTOCOL = 1
CODE_DIGITS = 6
MAX_WRONG = 5
LOCK_SECONDS = 5 * 60
CARD_KINDS = {"slider": "s", "airer": "a"}  # the cards this firmware can draw; others are left out until it can

# A state getter: (entity id) -> (state, attributes) or None.
Get = Callable[[str], "tuple[str, dict] | None"]


class Guesses:
    """A run of wrong codes locks pairing for a while. `now` is passed in (seconds)."""

    def __init__(self) -> None:
        self.wrong = 0
        self.locked_until = 0.0

    def locked(self, now: float) -> bool:
        return now < self.locked_until

    def missed(self, now: float) -> None:
        self.wrong += 1
        if self.wrong >= MAX_WRONG:
            self.wrong, self.locked_until = 0, now + LOCK_SECONDS


def valid_code(code: Any) -> str | None:
    """"P48291" from newer panel firmware, or six digits from older; spaces and small letters are allowed."""
    text = str(code or "").replace(" ", "").upper()
    digits = text[1:] if text.startswith("P") else text
    return text if len(text) == CODE_DIGITS and text.isascii() and digits.isdigit() else None


def match(code: str, shown: dict[str, str]) -> str | None:
    """The one device showing [code] ([shown] is device id to the code on its screen), or None when none or more than one does."""
    found = [device for device, its in shown.items() if its and hmac.compare_digest(its.encode(), code.encode())]
    return found[0] if len(found) == 1 else None


def compact(value: Any) -> str:
    return json.dumps(value, separators=(",", ":"), ensure_ascii=False)


def cards(record: dict) -> list[dict]:
    return [c for c in record["items"] if c["type"] in CARD_KINDS]


def config(record: dict, colour_hex: str, scene_names: list[str]) -> dict[str, Any]:
    """What the panel draws: its name, room colour, cards, scenes and screen settings."""
    return {
        "v": PROTOCOL,
        "name": record["name"],
        "colour": colour_hex,
        "cards": [{"k": CARD_KINDS[c["type"]], "n": c.get("name", "Airer")} for c in cards(record)],
        "scenes": scene_names,
        "screen": {"b": record["screen"]["brightness"], "idle": record["screen"]["idle_s"]},
    }


def _number(value: Any) -> float | None:
    try:
        number = float(value)
    except (TypeError, ValueError):
        return None
    return number if number == number else None


def level(lights: list[str], get: Get) -> int:
    """A slider's place: its brightest light, 0 when all are off. A light that is on without a brightness counts as full."""
    best = 0
    for entity in lights:
        found = get(entity)
        if not found or found[0] != "on":
            continue
        raw = _number(found[1].get("brightness"))
        best = max(best, 100 if raw is None else max(1, round(raw * 100 / 255)))
    return best


def room_lights(record: dict) -> list[str]:
    """Every light on the panel's sliders, once each: what the right button switches."""
    return list(dict.fromkeys(e for c in cards(record) if c["type"] == "slider" for e in c["lights"]))


def watched(record: dict, inside: str, thermostat: str, weather: str, airer: str) -> list[str]:
    """The entities whose changes the panel needs to hear about."""
    extra = [airer] if any(c["type"] == "airer" for c in cards(record)) else []
    return list(dict.fromkeys(x for x in [*room_lights(record), inside, thermostat, weather, *extra] if x))


def state(record: dict, get: Get, inside: str, thermostat: str, weather: str, airer: str) -> dict[str, Any]:
    """The figures on the panel now. A figure that isn't available is left empty."""

    def figure(entity: str, attribute: str | None = None, places: str = "{:g}") -> str:
        found = get(entity) if entity else None
        number = _number(None if not found else found[1].get(attribute) if attribute else found[0])
        return "" if number is None else places.format(number)

    heating = get(thermostat) if thermostat else None
    sky = get(weather) if weather else None
    running = get(airer) if airer else None
    attrs = heating[1] if heating else {}
    return {
        "l": [level(c["lights"], get) if c["type"] == "slider" else int(bool(running and running[0] == "on")) for c in cards(record)],
        "on": any(level([e], get) for e in room_lights(record)),
        "in": figure(inside, places="{:.1f}"),
        "set": figure(thermostat, "temperature"),
        "heat": "eco" if attrs.get("preset_mode") == "eco" else "heating" if attrs.get("hvac_action") == "heating" else "idle",
        "out": figure(weather, "temperature", "{:.0f}"),
        "sky": sky[0] if sky else "",
    }


def actions(record: dict, data: dict, scene_names: list[str], airer: str) -> list[tuple[str, str, dict]]:
    """The service calls for one thing tapped on the panel, or none when it makes no sense (the panel's words are not trusted)."""
    kind = data.get("action")
    shown = cards(record)
    if kind == "level":
        at, value = _number(data.get("card")), _number(data.get("value"))
        if at is None or value is None or not 0 <= int(at) < len(shown) or shown[int(at)]["type"] != "slider" or not shown[int(at)]["lights"]:
            return []
        lights, percent = shown[int(at)]["lights"], int(max(0, min(100, value)))
        if not percent:
            return [("light", "turn_off", {"entity_id": lights})]
        return [("light", "turn_on", {"entity_id": lights, "brightness_pct": percent})]
    if kind == "toggle_all":
        lights = room_lights(record)
        on = str(data.get("value")) == "off"  # the panel says what it wants: "off" or "on"
        return [("light", "turn_off" if on else "turn_on", {"entity_id": lights})] if lights else []
    if kind == "scene":
        lights = room_lights(record)
        name = data.get("value")
        return [("church_drive", "apply_scene", {"entity_id": lights, "scene": name})] if lights and name in scene_names else []
    if kind == "airer_stop" and any(c["type"] == "airer" for c in shown):
        return [("switch", "turn_off", {"entity_id": airer})]
    return []
