"""The rules for approval requests (no Home Assistant in here, so they are tested on their own).

A person who is not an administrator, and who is away, needs an administrator's approval to change some controls while an
administrator is home. The controls are chosen by kind (heating, fans and air purifiers to begin with). The person asks; an
administrator approves or denies; on approval the house makes the exact change. A request that nobody answers expires.
"""

from __future__ import annotations

from typing import Any

# The kinds of control an administrator can ask approval for, and whether each needs it to begin with.
KINDS: dict[str, dict[str, Any]] = {
    "heating": {"name": "Heating", "default": True},
    "fans": {"name": "Fans and air purifiers", "default": True},
    "lights": {"name": "Lights", "default": False},
    "doors": {"name": "Doors and alarm", "default": False},
    "other": {"name": "Other devices", "default": False},
}
DEFAULT_MINUTES = 30
MIN_MINUTES, MAX_MINUTES = 5, 240
KEEP_ANSWERED_S = 600  # how long an answered request is still shown to the person who asked

PENDING, APPROVED, DENIED, EXPIRED, CANCELLED, FAILED = "pending", "approved", "denied", "expired", "cancelled", "failed"


def kind_of(entity_id: str) -> str:
    """Which kind of control an entity is."""
    domain = str(entity_id).split(".", 1)[0]
    if domain == "climate":
        return "heating"
    if domain == "fan":
        return "fans"
    if domain == "light":
        return "lights"
    if domain in ("lock", "alarm_control_panel", "cover"):
        return "doors"
    return "other"


def default_settings() -> dict[str, Any]:
    return {"kinds": {k: bool(v["default"]) for k, v in KINDS.items()}, "minutes": DEFAULT_MINUTES}


def clean_settings(value: Any, current: dict[str, Any] | None = None) -> dict[str, Any]:
    """Settings from what was sent: kinds that are known (true or false), minutes between 5 and 240; anything else keeps its old value."""
    out = default_settings()
    if current:
        out["kinds"].update({k: bool(v) for k, v in (current.get("kinds") or {}).items() if k in KINDS})
        out["minutes"] = _minutes(current.get("minutes"), out["minutes"])
    if isinstance(value, dict):
        sent = value.get("kinds")
        if isinstance(sent, dict):
            out["kinds"].update({k: bool(v) for k, v in sent.items() if k in KINDS})
        if "minutes" in value:
            out["minutes"] = _minutes(value["minutes"], out["minutes"])
    return out


def _minutes(value: Any, fallback: int) -> int:
    try:
        n = int(float(value))
    except (TypeError, ValueError):
        return fallback
    return max(MIN_MINUTES, min(MAX_MINUTES, n))


def needs_approval(settings: dict[str, Any], entity_ids: list[str], person: dict[str, Any] | None, admin_home: bool) -> bool:
    """Does this person need approval to change these entities now? Only a person who is not an administrator, who is away, while an
    administrator is home, and only for a kind that is switched on. A call that names no entity, or nobody behind the call, needs none."""
    if person is None or person.get("admin") or not admin_home or person.get("home") == "home":
        return False
    kinds = settings.get("kinds") or {}
    return any(kinds.get(kind_of(e)) for e in entity_ids)


def describe(name: str, domain: str, service: str, data: dict[str, Any]) -> str:
    """What is being asked, in a few plain words: "Upstairs heating to 23°"."""
    name = (name or "").strip() or "Device"
    if domain == "climate":
        if service == "set_temperature" and data.get("temperature") is not None:
            return f"{name} to {_num(data['temperature'])}°"
        if service == "set_preset_mode" and data.get("preset_mode"):
            return f"{name} to {_title(data['preset_mode'])}"
        if service == "set_hvac_mode" and data.get("hvac_mode"):
            return f"{name} to {_title(data['hvac_mode'])}"
    if service == "set_preset_mode" and data.get("preset_mode"):
        return f"{name} to {_title(data['preset_mode'])}"
    if service == "set_percentage" and data.get("percentage") is not None:
        return f"{name} to {_num(data['percentage'])}%"
    if service in ("turn_on", "turn_off"):
        return f"{name} {'on' if service == 'turn_on' else 'off'}"
    return f"{name}: {service.replace('_', ' ')}"


def _num(value: Any) -> str:
    try:
        f = float(value)
    except (TypeError, ValueError):
        return str(value)
    return str(int(f)) if f == int(f) else f"{f:g}"


def _title(text: Any) -> str:
    return str(text).replace("_", " ").strip().capitalize()


def new_request(rid: int, person: dict[str, Any], entity_ids: list[str], names: list[str], domain: str, service: str,
                data: dict[str, Any], now: float, minutes: int) -> dict[str, Any]:
    """A request waiting for an administrator."""
    name = names[0] if names else "Device"
    return {
        "id": rid,
        "person": person["entity_id"],
        "person_name": person.get("first") or person.get("name") or "",
        "entities": list(entity_ids),
        "domain": domain,
        "service": service,
        "data": dict(data),
        "text": describe(name, domain, service, data),
        "status": PENDING,
        "created": now,
        "expires": now + minutes * 60,
        "answered": None,
    }


def expire_due(requests: list[dict[str, Any]], now: float) -> list[dict[str, Any]]:
    """Mark waiting requests that have run out of time as expired; return the ones just expired."""
    out = []
    for r in requests:
        if r["status"] == PENDING and now >= r["expires"]:
            r["status"] = EXPIRED
            r["answered"] = r["expires"]
            out.append(r)
    return out


def tidy(requests: list[dict[str, Any]], now: float) -> list[dict[str, Any]]:
    """Drop answered requests older than ten minutes (the person has been told), and keep at most 50."""
    keep = [r for r in requests if r["status"] == PENDING or now - (r.get("answered") or r["created"]) <= KEEP_ANSWERED_S]
    return keep[-50:]


def replace_same(requests: list[dict[str, Any]], person: str, entities: list[str]) -> list[dict[str, Any]]:
    """A new request for the same person and the same control replaces the one still waiting."""
    for r in requests:
        if r["status"] == PENDING and r["person"] == person and r["entities"] == entities:
            r["status"] = CANCELLED
            r["answered"] = r["created"]
    return requests


def visible_to(requests: list[dict[str, Any]], person: str | None, admin: bool) -> list[dict[str, Any]]:
    """An administrator sees every waiting request; a person sees their own, waiting or just answered."""
    if admin:
        return [r for r in requests if r["status"] == PENDING]
    return [r for r in requests if person and r["person"] == person and r["status"] != CANCELLED]


def public(r: dict[str, Any]) -> dict[str, Any]:
    """A request as the apps see it (without the call itself)."""
    return {k: r[k] for k in ("id", "person", "person_name", "entities", "text", "status", "created", "expires", "answered")}
