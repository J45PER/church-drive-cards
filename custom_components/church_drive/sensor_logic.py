"""The plain rules behind sensor actions (no Home Assistant in here, so they can be tested alone).

A sensor action says what lights do when a presence or motion sensor sees someone and when the room empties:

    {"id": "a1b2c3d4", "sensor": "binary_sensor.cloakroom_presence", "name": "Cloakroom", "lights": ["light.cloakroom"],
     "on_action": "on", "scene": "", "off_action": "off", "off_delay": 60, "dim_pct": 20,
     "only_dark": false, "dark_lux": 30, "lux_sensor": "", "window": null, "enabled": true}

`on_action` is on, scene (the Church Drive scene named in `scene`) or none; `off_action` is off, dim (to `dim_pct`) or none, `off_delay`
seconds after the sensor last saw anyone. `only_dark` limits the "someone's there" action to when it is dark: below `dark_lux` on
`lux_sensor`, or, with no light-level sensor, while the sun is down. `window` ({"start": "22:00", "end": "06:00"}) limits it to a
time of day. `slots` give the "someone's there" action a different look at different times of day: each is
{"start": "18:00", "end": "23:00", "on_action": "scene", "scene": "relax", "pct": 0}, the first one that covers the time wins, and any
other time uses the sensor's own `on_action`, `scene` and `pct` (a brightness percentage, 0 to leave the light's level alone). Times are the
house's local time.
"""

from __future__ import annotations

import re
import secrets
from typing import Any

MAX_SENSORS = 40
MAX_GROUP = 8
MAX_LIGHTS = 12
MAX_SLOTS = 6
ON_ACTIONS = ("on", "scene", "hybrid", "none")
OFF_ACTIONS = ("off", "dim", "restore", "none")
_TIME = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)$")


def clean_time(value: Any) -> str | None:
    m = _TIME.match(str(value or "").strip())
    return f"{int(m.group(1)):02d}:{m.group(2)}" if m else None


def clean_window(value: Any) -> dict[str, str] | None:
    if not isinstance(value, dict):
        return None
    start, end = clean_time(value.get("start")), clean_time(value.get("end"))
    return {"start": start, "end": end} if start and end and start != end else None


def clean_slots(value: Any) -> list[dict[str, Any]]:
    """The time slots from what was sent: each needs a start and an end that differ; a bad one is dropped, and no more than MAX_SLOTS are kept."""
    out: list[dict[str, Any]] = []
    for raw in value if isinstance(value, (list, tuple)) else []:
        if not isinstance(raw, dict):
            continue
        window = clean_window(raw)
        if window is None:
            continue
        action = raw.get("on_action") if raw.get("on_action") in ON_ACTIONS else "on"
        scene = str(raw.get("scene") or "").strip()[:60]
        if action in ("scene", "hybrid") and not scene:
            continue
        out.append({**window, "on_action": action, "scene": scene if action in ("scene", "hybrid") else "", "pct": _int(raw.get("pct"), 0, 100, 0)})
    return out[:MAX_SLOTS]


def _int(value: Any, low: int, high: int, default: int) -> int:
    try:
        return max(low, min(high, int(float(value))))
    except (TypeError, ValueError):
        return default


def clean_sensor(raw: dict[str, Any], old: dict[str, Any] | None = None) -> dict[str, Any]:
    """A sensor action from what was sent (over `old` when it is a change); ValueError says what's wrong."""
    base = {
        "sensor": "", "name": "", "lights": [], "on_action": "on", "scene": "", "off_action": "off", "off_delay": 60, "dim_pct": 20,
        "only_dark": False, "dark_lux": 30, "lux_sensor": "", "window": None, "enabled": True, "pct": 0, "slots": [],
        "off_if_on": False, "sensors": [], "lux_sensors": [], "dim_warning": True,
    }
    item = {**base, **(old or {}), **{k: v for k, v in raw.items() if k in base}}
    sensor = str(item["sensor"]).strip()
    if not sensor.startswith("binary_sensor."):
        raise ValueError("Choose a motion or presence sensor")
    lights = item["lights"] if isinstance(item["lights"], (list, tuple)) else [item["lights"]]
    lights = [str(x) for x in lights if str(x).startswith("light.")][:MAX_LIGHTS]
    if not lights:
        raise ValueError("Choose a light for it to switch")
    on_action = item["on_action"] if item["on_action"] in ON_ACTIONS else "on"
    scene = str(item["scene"] or "").strip()
    if on_action in ("scene", "hybrid") and not scene:
        raise ValueError("Choose which scene or theme to play")
    lux = str(item["lux_sensor"] or "").strip()
    # A group: the sensor above plus any others, which together count as one (someone seen by any of them is someone there, and the room empties
    # when all have gone). The light level is the brightest of their readings.
    extra = item["sensors"] if isinstance(item["sensors"], (list, tuple)) else []
    sensors = list(dict.fromkeys([sensor] + [str(x).strip() for x in extra if str(x).strip().startswith("binary_sensor.")]))[:MAX_GROUP]
    extra_lux = item["lux_sensors"] if isinstance(item["lux_sensors"], (list, tuple)) else []
    lux_list = list(dict.fromkeys(x for x in [lux] + [str(y).strip() for y in extra_lux] if x.startswith("sensor.")))[:MAX_GROUP]
    return {
        "id": (old or {}).get("id") or secrets.token_hex(4),
        "sensor": sensor,
        "name": str(item["name"] or "").strip()[:60] or sensor.split(".", 1)[1].replace("_", " ").title(),
        "lights": lights,
        "on_action": on_action,
        "scene": scene[:60],
        "off_action": item["off_action"] if item["off_action"] in OFF_ACTIONS else "off",
        "off_delay": _int(item["off_delay"], 1, 3600, 60),
        "dim_pct": _int(item["dim_pct"], 1, 100, 20),
        "only_dark": bool(item["only_dark"]),
        "dark_lux": _int(item["dark_lux"], 1, 2000, 30),
        "lux_sensor": lux_list[0] if lux_list else "",
        "lux_sensors": lux_list,
        "sensors": sensors,
        "window": clean_window(item["window"]),
        "enabled": bool(item["enabled"]),
        "pct": _int(item["pct"], 0, 100, 0),
        "slots": clean_slots(item["slots"]),
        "off_if_on": bool(item["off_if_on"]),
        "dim_warning": bool(item["dim_warning"]),
    }


def clean_sensors(raw: Any) -> dict[str, dict[str, Any]]:
    """What was stored, kept if it is still a valid sensor action (a bad one is dropped, not the whole list)."""
    out: dict[str, dict[str, Any]] = {}
    for entry in raw if isinstance(raw, list) else []:
        try:
            item = clean_sensor(entry, {"id": entry.get("id")} if isinstance(entry, dict) and entry.get("id") else None)
        except (ValueError, AttributeError, TypeError):
            continue
        out[item["id"]] = item
    return out


def minutes_of(clock: str) -> int:
    h, m = clock.split(":")
    return int(h) * 60 + int(m)


def in_window(now_minutes: int, window: dict[str, str] | None) -> bool:
    """Whether the time of day (minutes after midnight) is inside the window, which may run past midnight. No window is always."""
    if not window:
        return True
    start, end = minutes_of(window["start"]), minutes_of(window["end"])
    return start <= now_minutes < end if start < end else now_minutes >= start or now_minutes < end


def is_dark(item: dict[str, Any], lux: float | None, sun_down: bool) -> bool:
    """Dark means below the light level on its sensor, or, when there is no reading, the sun being down."""
    if item["lux_sensors"] and lux is not None:
        return lux < item["dark_lux"]
    return sun_down


# How long a room that was dark when its light came on is still taken to be dark: the light itself raises what its sensor reads, and a motion
# sensor is slow to read the drop after the light goes off, so for a while the reading says "bright" about a room the light has just left.
LIT_HOLD_ON_S = 600
LIT_HOLD_OFF_S = 240


def hold_until(now: float, dark_seen: float | None, extend: float) -> float:
    """When the "still dark" hold ends if it is extended by [extend] seconds from [now]. A hold only covers the lag in a sensor's reading, so it can
    never run past the time the room was last seen really dark ([dark_seen], a reading under the dark level taken with no hold on it) plus what an
    on and an off hold add up to. Without that, motion every few minutes kept renewing the hold, and the lights came on in broad daylight."""
    ceiling = (dark_seen if dark_seen is not None else float("-inf")) + LIT_HOLD_ON_S + LIT_HOLD_OFF_S
    return min(now + extend, ceiling)


def lux_for_decision(lux: float | None, held: bool) -> float | None:
    """The light level to decide "is it dark" from: nothing brighter than the dark level while the action's own light is, or has just been, on."""
    return 0.0 if held else lux


def pick_look(item: dict[str, Any], now_minutes: int) -> dict[str, Any]:
    """What to do for someone being seen at this time of day: the first time slot that covers it, else the sensor's own look."""
    for slot in item["slots"]:
        if in_window(now_minutes, slot):
            return {"on_action": slot["on_action"], "scene": slot["scene"], "pct": slot["pct"]}
    return {"on_action": item["on_action"], "scene": item["scene"], "pct": item["pct"]}


def should_act_on_presence(item: dict[str, Any], now_minutes: int, lux: float | None, sun_down: bool) -> bool:
    """Whether someone being seen should do the "someone's there" action now."""
    if not item["enabled"] or pick_look(item, now_minutes)["on_action"] == "none":
        return False
    if item["only_dark"] and not is_dark(item, lux, sun_down):
        return False
    return in_window(now_minutes, item["window"])


def delay_text(seconds: int) -> str:
    return f"{seconds} s" if seconds < 60 else f"{seconds // 60} min" if seconds % 60 == 0 else f"{seconds // 60} min {seconds % 60} s"


def summary(item: dict[str, Any]) -> str:
    """One line for the card: "Light follows presence · off after 1 min · when it's dark"."""
    parts = []
    parts.append({"on": "Light follows presence", "scene": "Plays a scene when someone's there", "hybrid": "Plays a theme when someone's there", "none": "Does nothing when someone's there"}[item["on_action"]])
    if item["off_action"] == "off":
        parts.append(f"off after {delay_text(item['off_delay'])}")
    elif item["off_action"] == "dim":
        parts.append(f"dims to {item['dim_pct']}% after {delay_text(item['off_delay'])}")
    elif item["off_action"] == "restore":
        parts.append(f"goes back to how it was after {delay_text(item['off_delay'])}")
    if item["slots"]:
        parts.append(f"{len(item['slots'])} time slot{'s' if len(item['slots']) != 1 else ''}")
    if item["only_dark"]:
        parts.append("when it's dark")
    if item["window"]:
        parts.append(f"{item['window']['start']}–{item['window']['end']}")
    if not item["enabled"]:
        parts.insert(0, "Off")
    return " · ".join(parts)


def expand_lights(lights: list[str], members_of: dict[str, list[str]]) -> list[str]:
    """The individual lights behind [lights]: a room or zone (a Hue group such as light.garden) is replaced by its own lights.

    A group reports one colour for all its lights, so putting a group "back as it was" gave every light in it the same colour (the garden
    spotlight took the patio light strip's theme, and came on when it had been off). [members_of] maps each group to its lights; one level
    inside a group is opened too, and nothing repeats.
    """
    out: list[str] = []
    for light in lights:
        for member in members_of.get(light) or [light]:
            for leaf in members_of.get(member) or [member]:
                if leaf not in out:
                    out.append(leaf)
    return out


def light_snapshot(state: str, attrs: dict) -> dict:
    """What to keep of one light to put it back: on or off, and (when on) its brightness and its colour or white tone."""
    keep: dict = {"state": "on" if state == "on" else "off"}
    if keep["state"] == "on":
        if attrs.get("brightness") is not None:
            keep["brightness"] = attrs["brightness"]
        mode = attrs.get("color_mode")
        if mode == "color_temp" and attrs.get("color_temp_kelvin"):
            keep["color_temp_kelvin"] = attrs["color_temp_kelvin"]
        elif mode in ("xy", "hs", "rgb") and attrs.get("xy_color"):
            keep["xy_color"] = list(attrs["xy_color"])
    return keep


def restore_calls(snapshot: dict[str, dict]) -> list[tuple[str, str, dict]]:
    """The service calls that put each light back as it was: the ones that were off are switched off (whatever a scene did to them since),
    the ones that were on get their brightness and colour back."""
    calls: list[tuple[str, str, dict]] = []
    for entity, keep in snapshot.items():
        if keep.get("state") != "on":
            calls.append(("light", "turn_off", {"entity_id": entity}))
            continue
        data: dict = {"entity_id": entity}
        for key in ("brightness", "color_temp_kelvin", "xy_color"):
            if keep.get(key) is not None:
                data[key] = keep[key]
        calls.append(("light", "turn_on", data))
    return calls
