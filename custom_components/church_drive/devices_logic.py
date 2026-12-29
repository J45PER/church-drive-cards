"""What the Satellites app is told about each Clive device (no Home Assistant imports, so it can be tested; the glue is clive_devices.py).

A "reading" is one of the device's entities as (domain, original name, device class, diagnostic, entity id, state, attributes).
"""

from __future__ import annotations

from typing import Any, NamedTuple

GONE = ("unavailable", "unknown", "", None)


class Reading(NamedTuple):
    domain: str
    name: str
    device_class: str | None
    diagnostic: bool
    entity_id: str
    state: str | None
    attributes: dict


def version_of(sw_version: str | None) -> str | None:
    """"1.0.0 (ESPHome 2026.12.2)" is version 1.0.0."""
    words = str(sw_version or "").split()
    return words[0] if words else None


def online(readings: list[Reading]) -> bool:
    return any(r.state not in (None, "unavailable") for r in readings)


def _value(readings: list[Reading], domain: str, *names: str) -> Reading | None:
    wanted = {n.lower() for n in names}
    return next((r for r in readings if r.domain == domain and r.name.lower() in wanted and r.state not in GONE), None)


def temperature(readings: list[Reading]) -> str | None:
    """The device's own room temperature; its chip's temperature (a diagnostic) isn't the room's."""
    found = next((r for r in readings if r.domain == "sensor" and r.device_class == "temperature" and not r.diagnostic and r.state not in GONE), None)
    return found.state if found else None


def number(text: str | None) -> float | None:
    try:
        return float(text)
    except (TypeError, ValueError):
        return None


def health(readings: list[Reading]) -> dict[str, Any]:
    """Signal (dBm), address, seconds running, the restart button and any update, from whatever the device's software reports."""
    signal = number(getattr(_value(readings, "sensor", "Wi-Fi signal", "WiFi signal"), "state", None))
    uptime = number(getattr(_value(readings, "sensor", "Uptime"), "state", None))
    ip = _value(readings, "sensor", "IP address")
    restart = next((r for r in readings if r.domain == "button" and r.name.lower() == "restart"), None)
    update = next((r for r in readings if r.domain == "update"), None)
    check = next((r for r in readings if r.domain == "button" and r.name.lower() == "check for update"), None)
    return {
        "signal": None if signal is None else round(signal),
        "ip": ip.state if ip else None,
        "uptime": None if uptime is None else int(uptime),
        "temperature": temperature(readings),
        "restart": restart.entity_id if restart else None,
        "check": check.entity_id if check else None,
        "update": None if update is None else {
            "entity_id": update.entity_id, "available": update.state == "on",
            "installed": update.attributes.get("installed_version"), "latest": update.attributes.get("latest_version"),
            "installing": bool(update.attributes.get("in_progress")),
        },
    }
