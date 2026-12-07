"""Heating guard: the rules, with no Home Assistant in them (tested in test/heating_guard_logic_test.py).

Three things, all about people changing a thermostat that Clive is looking after:
- who may turn the heating off (an administrator switches it per person in Manager; the app and the dashboard card hide Off for the rest);
- why somebody changed it by hand (Too cold, Too hot, Just checking), kept so that learning can tell a slip from a wish;
- what to do when a zone is turned off at the Nest itself: put it back after a short wait and say so, while an Off set from the Clive app or Home
  Assistant is respected until somebody turns it on (with one reminder after a day).
"""

from __future__ import annotations

from typing import Any

REASONS = ("too_cold", "too_hot", "just_checking")
REASON_WORDS = {"too_cold": "too cold", "too_hot": "too hot", "just_checking": "just checking"}
ACTIONS = ("down", "off", "up", "mode")
RESTORE_AFTER_S = 120  # how long an Off made outside the Clive app and Home Assistant waits before it is put back
REMINDER_AFTER_S = 24 * 3600  # a proper Off gets one reminder after this long
LOG_KEEP = 200
LOG_DAYS = 90


def zone_of(entity_id: str) -> str:
    """"downstairs" for climate.downstairs."""
    return entity_id.removeprefix("climate.")


def clean_state(raw: Any) -> dict[str, Any]:
    """The stored state, made safe to use: {"blocked": [person ids], "log": [...], "off": {zone: {...}}}."""
    raw = raw if isinstance(raw, dict) else {}
    blocked = sorted({str(p) for p in raw.get("blocked", []) if isinstance(p, str) and p.startswith("person.")})
    log = [e for e in raw.get("log", []) if isinstance(e, dict) and e.get("reason") in REASONS and isinstance(e.get("ts"), (int, float))]
    off = {}
    for zone, v in (raw.get("off") or {}).items():
        if isinstance(zone, str) and isinstance(v, dict) and isinstance(v.get("since"), (int, float)):
            off[zone] = {"since": float(v["since"]), "by": str(v.get("by", "")), "reminded": bool(v.get("reminded"))}
    return {"blocked": blocked, "log": log[-LOG_KEEP:], "off": off}


def can_turn_off(blocked: list[str], person_id: str, is_admin: bool = False) -> bool:
    """Whether a person sees the Off button. Everyone does until an administrator switches it off for them; a login with no person does too.
    (An administrator is never blocked here: blocking one is not offered, but a stale entry must not lock the house's owner out.)"""
    if is_admin:
        return True
    return person_id not in blocked


def set_allowed(blocked: list[str], person_id: str, allowed: bool) -> list[str]:
    """The blocked list with [person_id] allowed or not."""
    rest = [p for p in blocked if p != person_id]
    return sorted(rest if allowed else rest + [person_id])


def clean_reason(reason: Any) -> str | None:
    return reason if reason in REASONS else None


def make_entry(ts: float, zone: str, reason: str, action: str, who: str, mode: str = "", target: float | None = None) -> dict[str, Any]:
    """One hand change as it is kept. [action] is what they tried (down, up, off or mode); Just checking means nothing was changed."""
    e: dict[str, Any] = {"ts": float(ts), "zone": zone, "reason": reason, "action": action if action in ACTIONS else "mode", "who": who, "applied": reason != "just_checking"}
    if mode:
        e["mode"] = mode
    if target is not None:
        e["target"] = float(target)
    return e


def prune(log: list[dict[str, Any]], now: float) -> list[dict[str, Any]]:
    return [e for e in log if now - e["ts"] <= LOG_DAYS * 86400][-LOG_KEEP:]


def classify(user_id: str | None, parent_id: str | None) -> str:
    """Where a change to a thermostat came from, by the context Home Assistant gives it.
    "person": a login (the Clive app, the dashboard or the developer tools); "automation": a script or automation (Clive himself, the overnight setting);
    "outside": nothing at all, which is the Nest's own dial or app (or anything else that reaches the thermostat without going through Home Assistant)."""
    if user_id:
        return "person"
    if parent_id:
        return "automation"
    return "outside"


def should_put_back(source: str, now_state: str, controlled: bool, marked_off: bool) -> bool:
    """After the wait: put the thermostat back only when it is still off, was turned off from outside, Clive is in charge of the zone,
    and nobody has since turned it off properly (which would have marked it)."""
    return source == "outside" and now_state == "off" and controlled and not marked_off


def previous_mode(old_state: str, modes: list[str]) -> str | None:
    """The mode to go back to: the one it was in, if it can still be set and is not Off."""
    if old_state and old_state != "off" and (not modes or old_state in modes):
        return old_state
    return next((m for m in ("heat", "auto", "heat_cool") if m in modes), None)


def reminder_due(entry: dict[str, Any], now: float) -> bool:
    """A proper Off that has lasted a day and has not been reminded about yet."""
    return not entry.get("reminded") and now - entry["since"] >= REMINDER_AFTER_S


BLOCKED_PUT_BACK_S = 3  # a person with Off hidden who turns a thermostat off anyway: how long before it is put back


def should_block_off(source: str, blocked: list[str], person_id: str, is_admin: bool = False) -> bool:
    """Whether a thermostat turned off is to be undone because the person who did it may not turn the heating off.
    Only a change by a person's login counts (the Clive app, the Home Assistant app, a dashboard, a voice request made as them)."""
    return source == "person" and not can_turn_off(blocked, person_id, is_admin)


def blocked_off_text(name: str, assistant: str) -> tuple[str, str]:
    """(title, message) to a person who turned a thermostat off when an administrator has hidden Off from them."""
    return (
        f"{name} can't be turned off from your account",
        f"{assistant} turned it back on. An administrator has hidden Off from you; ask one of them if it really needs to go off.",
    )


def put_back_text(name: str, assistant: str) -> tuple[str, str]:
    """(title, message) when a zone turned off at the Nest was put back."""
    return (
        f"{name} was turned off at the Nest",
        f"{assistant} turned it back on. To keep it off, switch it off in the {assistant} app or Home Assistant.",
    )


def reminder_text(name: str, since: float, assistant: str, hhmm: str, yesterday: bool) -> tuple[str, str]:
    """(title, message) for the reminder a day after a proper Off."""
    when = f"yesterday at {hhmm}" if yesterday else f"at {hhmm}"
    return (f"{name} heating is still off", f"It was switched off {when}. {assistant} will not turn it on by himself. Leave it off?")


def status(state: dict[str, Any], person_id: str, is_admin: bool, now: float | None = None) -> dict[str, Any]:
    """What the app and the dashboard card read: whether this person sees Off, and which zones have been switched off on purpose."""
    return {
        "can_turn_off": can_turn_off(state["blocked"], person_id, is_admin),
        "off_zones": sorted(state["off"]),
    }
