"""Setting up a satellite for anyone (docs/RELEASE-TRACKS.md is the plan; the Satellites app is the user).

Adding a device to Home Assistant, and putting it in a room, are administrator-only in Home Assistant itself. The people of the house can do
the *setup* of a Church Drive satellite (add it, name it, give it a room) because Church Drive does those steps itself, for one kind of
device only: an ESPHome satellite on the local network. Everything else about a satellite stays with administrators. This file holds the
rules and the steps, with no Home Assistant in it so they can be tested; satellite_setup.py connects them to Home Assistant.
"""

from __future__ import annotations

import re
from collections.abc import Awaitable, Callable
from typing import Any

# `clive-round.local`, `rnd1-000123-4.local`: the satellite's own name on the network, nothing else (no ports, paths, addresses or other domains).
_HOST = re.compile(r"^[a-z0-9][a-z0-9-]{0,40}\.local$")
# An ESPHome API encryption key: 32 bytes in base64 (44 characters, the last "=").
_KEY = re.compile(r"^[A-Za-z0-9+/]{43}=$")
PORT = 6053
MAX_STEPS = 5


def valid_host(host: Any) -> bool:
    return isinstance(host, str) and bool(_HOST.fullmatch(host))


def valid_key(key: Any) -> bool:
    return isinstance(key, str) and bool(_KEY.fullmatch(key))


def clean_name(name: Any) -> str | None:
    """A device name the person typed: trimmed, 1 to 60 characters, no control characters; None if it isn't one."""
    if not isinstance(name, str):
        return None
    text = name.strip()
    return text if 1 <= len(text) <= 60 and text.isprintable() else None


def is_satellite_entity(entity_id: Any, platform: str | None) -> bool:
    """The entity the app names to say which device it means: a satellite's `select.<name>_design` made by ESPHome. Nothing else can be placed."""
    return isinstance(entity_id, str) and entity_id.startswith("select.") and entity_id.endswith("_design") and platform == "esphome"


Init = Callable[[], Awaitable[dict[str, Any]]]
Configure = Callable[[str, dict[str, Any]], Awaitable[dict[str, Any]]]


async def add_to_house(init: Init, configure: Configure, host: str, key: str | None) -> dict[str, Any]:
    """Adds the satellite through ESPHome's configuration flow (the host, then the encryption key if it asks), as Settings > Devices > Add does.
    Returns {"error": None | sentence, "already_there": bool}. `init` starts the flow and `configure` sends one step."""
    try:
        step = await init()
        sent_host = sent_key = False
        for _ in range(MAX_STEPS):
            kind = step.get("type")
            if kind == "create_entry":
                return {"error": None, "already_there": False}
            if kind == "abort":
                if step.get("reason") == "already_configured":
                    return {"error": None, "already_there": True}
                return {"error": f"Home Assistant stopped: {str(step.get('reason', '')).replace('_', ' ')}.", "already_there": False}
            if kind != "form":
                return {"error": "Home Assistant answered something unexpected.", "already_there": False}
            errors = (step.get("errors") or {}).get("base") or ""
            flow_id = step.get("flow_id", "")
            if step.get("step_id") == "authenticate" or errors in ("invalid_psk", "requires_encryption_key"):
                if errors == "invalid_psk" and sent_key:
                    return {"error": "Home Assistant says that API key is wrong for this satellite.", "already_there": False}
                if not key:
                    return {"error": "This satellite needs its encryption key.", "already_there": False}
                sent_key = True
                step = await configure(flow_id, {"noise_psk": key})
            else:
                if sent_host and errors:
                    words = {"resolve_error": f"Home Assistant can't find {host} on the network yet. Wait a minute and try again.",
                             "connection_error": f"Home Assistant can't reach {host} yet. Wait a minute and try again."}
                    return {"error": words.get(errors, f"Home Assistant couldn't add it ({errors})."), "already_there": False}
                sent_host = True
                step = await configure(flow_id, {"host": host, "port": PORT})
        return {"error": "Home Assistant didn't finish adding it.", "already_there": False}
    except Exception as err:  # noqa: BLE001 - whatever the flow raises is a sentence for the person, never a crash
        return {"error": f"Home Assistant couldn't add it ({type(err).__name__}).", "already_there": False}
