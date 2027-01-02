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
CARD_KINDS = {"slider": "s", "airer": "a", "climate": "h", "device": "d"}  # the cards the firmware can draw; others are left out
NEWER_KINDS = ("climate", "device")  # sent only to software that says it speaks 2: older software would draw them as sliders
HEAT_MODES = ("heat", "eco", "off")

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
    newer = (record.get("speaks") or 0) >= 2
    return [c for c in record["items"] if c["type"] in CARD_KINDS and (newer or c["type"] not in NEWER_KINDS)]


def _card(card: dict, looks: dict) -> dict[str, str]:
    look = looks.get(card.get("entity")) or {}
    out = {"k": CARD_KINDS[card["type"]], "n": look.get("name") or card.get("name", "Airer")}
    if card["type"] == "device":
        out["i"] = look.get("icon", "server")
    return out


def config(record: dict, colour_hex: str, scene_names: list[str], looks: dict | None = None) -> dict[str, Any]:
    """What the panel draws: its name, room colour, cards, scenes and screen settings. [looks] names the thermostats and devices."""
    return {
        "v": PROTOCOL,
        "name": record["name"],
        "colour": colour_hex,
        "cards": [_card(c, looks or {}) for c in cards(record)],
        "scenes": scene_names,
        "screen": _screen(record["screen"]),
    }


def _screen(screen: dict) -> dict[str, Any]:
    return {"b": screen["brightness"], "idle": screen["idle_s"], "night": bool(screen.get("night_dim", True)),
            "from": screen.get("night_from", "22:00"), "to": screen.get("night_to", "07:00")}


def screen_change(value: str) -> dict[str, Any]:
    """One screen setting changed on the panel ("b:70", "idle:60", "night:1", "from:22:00", "to:07:00"), or nothing."""
    key, _, text = str(value or "").partition(":")
    if key == "night":
        return {"night_dim": text == "1"}
    if key in ("from", "to"):
        return {f"night_{key}": text}
    number = _number(text)
    if number is None:
        return {}
    return {"brightness": number} if key == "b" else {"idle_s": int(number)} if key == "idle" else {}


COLD_BY = 1.0  # degrees under the set temperature before the room counts as cold


def notes(record: dict, get: Get, room: str, inside: str, thermostat: str, airer: str, away: bool, airer_since: str) -> list[dict[str, str]]:
    """What the panel's notifications list: each with an id, two lines and the button that fixes it ("" for none)."""
    alerts = record.get("alerts") or {}
    out = []
    running = get(airer) if airer else None
    if alerts.get("airer", True) and any(c["type"] == "airer" for c in cards(record)) and running and running[0] == "on":
        out.append({"i": "airer", "t": "Airer on", "s": f"Since {airer_since}" if airer_since else "Running", "a": "Stop"})
    if alerts.get("lights", True) and away and any(level([e], get) for e in room_lights(record)):
        out.append({"i": "lights", "t": "Lights left on", "s": "Nobody's home", "a": "Turn off"})
    here, wanted = get(inside) if inside else None, get(thermostat) if thermostat else None
    now = _number(here[0]) if here else None
    target = _number(wanted[1].get("temperature")) if wanted else None
    if alerts.get("cold", True) and now is not None and target is not None and now <= target - COLD_BY:
        out.append({"i": "cold", "t": f"{room} is getting cold", "s": f"{now:.1f}°, below the set temperature", "a": ""})
    return out


def air(status: dict, on: bool, clock: Callable[[Any], str]) -> dict[str, Any]:
    """The airer card, from the heated airer's status. [clock] writes a time of day."""
    run, waiting, cooling, ahead = status.get("run"), status.get("waiting"), status.get("cooldown"), status.get("next")
    cheap, settings = status.get("cheap") or {}, status.get("settings") or {}
    if on or run:
        line = f"Running until {clock(run['end'])}" if run else "Running"
    elif waiting:
        line = f"Starts at {clock(waiting['not_before'])}"
    elif cooling:
        line = f"Cooling down, {cooling['words']}"
    elif ahead and ahead.get("answered"):
        line = f"Starts at {ahead['time']}"
    else:
        line = "Off"
    dear = bool(settings.get("cheap") and cheap.get("known") and cheap.get("on") is False)
    rate = _number(cheap.get("rate_p"))
    return {"on": bool(on or run), "line": line, "wait": bool(waiting), "tonight": bool(waiting or (ahead and ahead.get("answered"))),
            "mins": int(settings.get("minutes") or 120), "dear": dear,
            "cheap_at": clock(cheap["start"]) if dear and cheap.get("start") else "", "rate": f"{rate:.0f}p" if rate is not None else ""}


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
    extra += [c["entity"] for c in cards(record) if c["type"] == "climate"]
    return list(dict.fromkeys(x for x in [*room_lights(record), inside, thermostat, weather, *extra] if x))


def heat_figures(found: tuple[str, dict] | None) -> dict[str, str]:
    """A thermostat card: what it reads and is doing, the temperature it's set to, and which of its three buttons is on."""
    if not found:
        return {"line": "Data not available", "set": "", "mode": ""}
    mode, attrs = found
    now, target = _number(attrs.get("current_temperature")), _number(attrs.get("temperature"))
    eco = attrs.get("preset_mode") == "eco"
    doing = "Off" if mode == "off" else "Eco" if eco else "Heating" if attrs.get("hvac_action") == "heating" else "Idle"
    return {"line": f"{now:.1f}° now · {doing}" if now is not None else doing,
            "set": "" if target is None else f"{target:g}", "mode": "off" if mode == "off" else "eco" if eco else "heat"}


def state(record: dict, get: Get, inside: str, thermostat: str, weather: str, airer: str, devices: dict | None = None) -> dict[str, Any]:
    """The figures on the panel now. A figure that isn't available is left empty. [devices] is each device line's {d, on}."""

    def figure(entity: str, attribute: str | None = None, places: str = "{:g}") -> str:
        found = get(entity) if entity else None
        number = _number(None if not found else found[1].get(attribute) if attribute else found[0])
        return "" if number is None else places.format(number)

    heating = get(thermostat) if thermostat else None
    sky = get(weather) if weather else None
    running = get(airer) if airer else None
    attrs = heating[1] if heating else {}
    shown = cards(record)
    extras = [heat_figures(get(c["entity"])) if c["type"] == "climate" else (devices or {}).get(c["entity"], {}) if c["type"] == "device" else None for c in shown]
    return {
        **({"x": extras} if any(x is not None for x in extras) else {}),
        "l": [level(c["lights"], get) if c["type"] == "slider" else int(c["type"] == "airer" and bool(running and running[0] == "on")) for c in shown],
        "on": any(level([e], get) for e in room_lights(record)),
        "in": figure(inside, places="{:.1f}"),
        "set": figure(thermostat, "temperature"),
        "heat": "eco" if attrs.get("preset_mode") == "eco" else "heating" if attrs.get("hvac_action") == "heating" else "idle",
        "out": figure(weather, "temperature", "{:.0f}"),
        "sky": sky[0] if sky else "",
    }


def last_scene(lights: list[str], groups: dict[str, list[str]], active: dict[str, str], when: dict[str, float]) -> tuple[str, float] | None:
    """The scene last applied to any of the room's [lights], as (key, when). A Hue room or zone counts if it holds one of them ([groups])."""
    mine = set(lights)
    found = [(when.get(e, 0.0), key) for e, key in active.items() if e in mine or mine.intersection(groups.get(e, []))]
    if not found:
        return None
    since, key = max(found)
    return key, since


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
    if kind == "heat":
        at = _number(data.get("card"))
        if at is None or not 0 <= int(at) < len(shown) or shown[int(at)]["type"] != "climate":
            return []
        entity, value = shown[int(at)]["entity"], str(data.get("value"))
        if value.startswith("set:"):
            to = _number(value[4:])
            return [("climate", "set_temperature", {"entity_id": entity, "temperature": to})] if to is not None and 7 <= to <= 30 else []
        if value == "off":
            return [("climate", "set_hvac_mode", {"entity_id": entity, "hvac_mode": "off"})]
        if value in ("heat", "eco"):
            preset = {"entity_id": entity, "preset_mode": "eco" if value == "eco" else "none"}
            return [("climate", "set_hvac_mode", {"entity_id": entity, "hvac_mode": "heat"}), ("climate", "set_preset_mode", preset)]
        return []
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
