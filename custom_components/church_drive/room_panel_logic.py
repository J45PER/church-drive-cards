"""Rules for room panels (the small wall panels that control one room, such as the office NSPanel): what a panel shows, the saved room colours
and each room's scene list. Pure: no Home Assistant, so it is tested on its own. `room_panels.py` stores it and answers the apps.

A panel's Home page is four rows high. A light slider takes one row and any other card two; what doesn't fit goes on the next page.
"""

from __future__ import annotations

import re
from typing import Any

PAGE_ROWS = 4
MAX_ITEMS = 24
MAX_COLOURS = 24
MAX_SCENES = 9

# Card types: how many rows each takes, and whether it needs the entity it controls.
CARD_ROWS = {"slider": 1, "airer": 2, "climate": 2, "fan": 2, "device": 1}
ENTITY_CARDS = {"climate": "climate", "fan": "fan"}
# How the apps group what can be added.
CARD_GROUPS = {"airer": "Cleaning", "climate": "Climate", "fan": "Climate", "device": "Device health"}

DEFAULT_COLOUR = "Emerald"
BUILTIN_COLOURS = [("Emerald", "#00674F"), ("Indigo", "#6366F1"), ("Purple", "#A855F7"), ("Blue", "#3B82F6"), ("Teal", "#14B8A6"), ("Coral", "#FB7185")]
DEFAULT_SCENES = ["bright", "cool_bright", "dimmed", "concentrate", "energise", "relax", "late_glow", "moonlight", "cyber_fidelity"]

IDLE_SECONDS = (30, 60, 300)
DEFAULT_SCREEN = {"brightness": 80, "idle_s": 60, "night_dim": True, "night_from": "22:00", "night_to": "07:00"}
DEFAULT_ALERTS = {"airer": True, "lights": True, "cold": True}

_ID = re.compile(r"[a-z0-9_]{1,40}")
_ENTITY = re.compile(r"[a-z_]+\.[a-z0-9_]+")
_DEVICE = re.compile(r"[A-Za-z0-9]{8,64}")
_HEX = re.compile(r"#[0-9a-fA-F]{6}")
_KEY = re.compile(r"[a-z0-9_]{1,64}")


def clean_id(value: Any) -> str | None:
    text = str(value or "").strip().lower().replace("-", "_").replace(" ", "_")
    return text if _ID.fullmatch(text) else None


def clean_name(value: Any, limit: int = 40) -> str:
    return " ".join(str(value or "").split())[:limit]


def _entity(value: Any, domain: str) -> str | None:
    text = str(value or "")
    return text if _ENTITY.fullmatch(text) and text.split(".")[0] == domain else None


def clean_item(raw: Any) -> dict[str, Any] | None:
    """One card on the Home page, or None when it makes no sense."""
    if not isinstance(raw, dict) or raw.get("type") not in CARD_ROWS:
        return None
    kind = raw["type"]
    if kind == "slider":
        given = raw.get("lights") if isinstance(raw.get("lights"), list) else []
        lights = list(dict.fromkeys(x for x in (_entity(v, "light") for v in given) if x))
        return {"type": kind, "name": clean_name(raw.get("name"), 24) or "Lights", "lights": lights}
    if kind in ENTITY_CARDS:
        entity = _entity(raw.get("entity"), ENTITY_CARDS[kind])
        return {"type": kind, "entity": entity} if entity else None
    if kind == "device":
        # A device's health line names the Home Assistant device, in the same field, so an older app keeps it.
        device = str(raw.get("entity") or "")
        return {"type": kind, "entity": device} if _DEVICE.fullmatch(device) else None
    return {"type": kind}


def clean_items(raw: Any, fallback: list[dict] | None = None) -> list[dict]:
    """The cards in order. Anything that isn't a list keeps [fallback]; the airer, and a given entity's card, appear once."""
    if not isinstance(raw, list):
        return list(fallback or [])
    out: list[dict] = []
    seen: set[tuple] = set()
    for item in (clean_item(r) for r in raw[:MAX_ITEMS]):
        if item is None:
            continue
        key = (item["type"], item.get("entity"))
        if item["type"] != "slider":
            if key in seen:
                continue
            seen.add(key)
        out.append(item)
    return out


def pages(items: list[dict]) -> list[list[dict]]:
    """The cards split into pages of four rows, in order; a card is never split."""
    out: list[list[dict]] = [[]]
    used = 0
    for item in items:
        rows = CARD_ROWS[item["type"]]
        if used + rows > PAGE_ROWS:
            out.append([])
            used = 0
        out[-1].append(item)
        used += rows
    return out


def _clock(value: Any, fallback: str) -> str:
    match = re.fullmatch(r"(\d{1,2}):(\d{2})", str(value or ""))
    if match and int(match[1]) < 24 and int(match[2]) < 60:
        return f"{int(match[1]):02d}:{match[2]}"
    return fallback


def clean_screen(raw: Any, current: dict | None = None) -> dict[str, Any]:
    out = {**DEFAULT_SCREEN, **(current or {})}
    if not isinstance(raw, dict):
        return out
    level = raw.get("brightness")
    if isinstance(level, (int, float)) and not isinstance(level, bool) and level == level:
        out["brightness"] = int(round(max(10, min(100, level))))
    if raw.get("idle_s") in IDLE_SECONDS:
        out["idle_s"] = raw["idle_s"]
    if isinstance(raw.get("night_dim"), bool):
        out["night_dim"] = raw["night_dim"]
    out["night_from"] = _clock(raw.get("night_from"), out["night_from"])
    out["night_to"] = _clock(raw.get("night_to"), out["night_to"])
    return out


def clean_alerts(raw: Any, current: dict | None = None) -> dict[str, bool]:
    out = {**DEFAULT_ALERTS, **(current or {})}
    if isinstance(raw, dict):
        out.update({k: raw[k] for k in DEFAULT_ALERTS if isinstance(raw.get(k), bool)})
    return out


# ---- colours


def colour_list(custom: list[dict] | None) -> list[dict[str, Any]]:
    """The saved list every panel picks from: the built-in ones, then the house's own."""
    out = [{"name": n, "hex": h, "builtin": True} for n, h in BUILTIN_COLOURS]
    return out + [{"name": c["name"], "hex": c["hex"], "builtin": False} for c in (custom or [])]


def add_colour(custom: list[dict], name: Any, value: Any) -> list[dict]:
    """[custom] with a new colour; raises ValueError with a sentence for the person."""
    label = clean_name(name, 16)
    if not label:
        raise ValueError("Give the colour a name")
    if not _HEX.fullmatch(str(value or "")):
        raise ValueError("That isn't a colour")
    if any(c["name"].casefold() == label.casefold() for c in colour_list(custom)):
        raise ValueError("That name is already in the list")
    if len(custom) >= MAX_COLOURS:
        raise ValueError("The list is full: delete a colour first")
    return [*custom, {"name": label, "hex": str(value).upper()}]


def hex_of(name: str, custom: list[dict] | None) -> str:
    listed = colour_list(custom)
    return next((c["hex"] for c in listed if c["name"] == name), listed[0]["hex"])


# ---- scenes


def clean_scenes(raw: Any, fallback: list[str] | None = None) -> list[str]:
    """A room's scene keys in order, at most nine; nothing usable keeps [fallback], else the house's nine."""
    keys = list(dict.fromkeys(k for k in raw if isinstance(k, str) and _KEY.fullmatch(k)))[:MAX_SCENES] if isinstance(raw, list) else []
    return keys or list(fallback or DEFAULT_SCENES)


# ---- a room


def suggest_items(lights: list[dict], airer: bool) -> list[dict]:
    """What a panel starts with in a room. [lights] are `{entity, name, members}`; a group has members.

    The room's smaller light groups (such as Main and Ambience) are a slider each; a room without them has one slider for all its lights.
    """
    singles = [x["entity"] for x in lights if not x.get("members")]
    zones = [x for x in lights if x.get("members") and set(x["members"]) < set(singles)]
    if zones:
        items = [{"type": "slider", "name": x["name"], "lights": [x["entity"]]} for x in zones[:PAGE_ROWS]]
    else:
        items = [{"type": "slider", "name": "Lights", "lights": singles}] if singles else []
    if airer:
        items.append({"type": "airer"})
    return clean_items(items)


def clean_panel(raw: Any, current: dict | None = None) -> dict[str, Any]:
    """A panel's stored record with the fields in [raw] changed; fields left out keep what they were."""
    raw = raw if isinstance(raw, dict) else {}
    old = current or {}
    ask = raw.get("ask_normal_rate")
    # A paired panel remembers which ESPHome device it is.
    linked = {k: str(raw.get(k) or old.get(k))[:64] for k in ("device", "node") if raw.get(k) or old.get(k)}
    # What the panel's software can draw: it says when it starts.
    speaks = raw["speaks"] if isinstance(raw.get("speaks"), int) else old.get("speaks")
    if speaks:
        linked["speaks"] = speaks
    return {
        **linked,
        "name": clean_name(raw.get("name")) or old.get("name") or "Room panel",
        "area": clean_name(raw["area"], 64) if isinstance(raw.get("area"), str) else old.get("area", ""),
        "colour": clean_name(raw.get("colour"), 16) or old.get("colour") or DEFAULT_COLOUR,
        "items": clean_items(raw.get("items"), old.get("items")),
        "screen": clean_screen(raw.get("screen"), old.get("screen")),
        "alerts": clean_alerts(raw.get("alerts"), old.get("alerts")),
        "ask_normal_rate": ask if isinstance(ask, bool) else old.get("ask_normal_rate", True),
    }


# ---- device health


def device_kind(domains: set[str], name: str, model: str) -> str | None:
    """Which devices are worth a health line: a ping check, the router, or a smart-home hub or bridge. None for the rest."""
    words = f"{name} {model}".casefold()
    if model == "Home Assistant App":
        return None
    if "ping" in domains:
        return "ping"
    if "upnp" in domains:
        return "router"
    if name == "Home Assistant Core" or "hub" in words or "bridge" in words or "tahoma" in words:
        return "hub"
    return None


def device_icon(kind: str, name: str, maker: str) -> str:
    """The panel's and the app's icon for it, by key."""
    maker = maker.casefold()
    if name == "Home Assistant Core":
        return "ha"
    if maker.startswith("eero"):
        return "eero"
    if maker.startswith("aqara"):
        return "aqara"
    if maker.startswith("signify"):
        return "hue"
    return "net" if kind == "ping" else "server"


def speed_text(down: Any, up: Any) -> str:
    """"512↓ 52↑ Mbps", or "" without both figures."""
    try:
        return f"{float(down):.0f}↓ {float(up):.0f}↑ Mbps"
    except (TypeError, ValueError):
        return ""
