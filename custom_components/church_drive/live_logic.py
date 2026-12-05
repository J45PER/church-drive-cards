"""Live updates for people who are not administrators: the rules only (the command is in __init__.py).

Home Assistant lets only administrators subscribe to events of its own choosing, so a phone signed in as anybody else was refused every
`church_drive_*` event the apps ask for (Clive's pictures and links, and the "this page changed, look again" nudges), and each refusal is logged as an
error. `church_drive/subscribe` hands a signed-in person the events listed here instead. Their data is only ever ids and counts, never what a page holds.
"""

from __future__ import annotations

from typing import Any

# The events the apps follow. The activity log's, the icons' and the colours' are not here: only administrators have those pages.
LIVE_EVENTS = frozenset({
    "church_drive_airer_changed",
    "church_drive_alarm_tests_changed",
    "church_drive_approvals_changed",
    "church_drive_assistant_show",
    "church_drive_blind_schedule_changed",
    "church_drive_heating_guard_changed",
    "church_drive_hybrids_changed",
    "church_drive_layout_changed",
    "church_drive_light_scenes_changed",
    "church_drive_purifier_display_changed",
    "church_drive_purifier_schedule_changed",
    "church_drive_routines_changed",
    "church_drive_saved_colours_changed",
    "church_drive_sensor_actions_changed",
    "church_drive_shopping_changed",
})

# What Clive shows is for the person who asked him, and the event carries their Home Assistant user, so nobody else is sent it.
PERSONAL_EVENTS = frozenset({"church_drive_assistant_show"})


def may_follow(event_type: str) -> bool:
    """Whether a person who is not an administrator may follow this event."""
    return event_type in LIVE_EVENTS


def for_person(event_type: str, context_user_id: str | None, user_id: str) -> bool:
    """Whether an event that happened goes to this person: every followed event does, except Clive's, which only goes to who asked."""
    if event_type not in LIVE_EVENTS:
        return False
    if event_type in PERSONAL_EVENTS:
        return bool(context_user_id) and context_user_id == user_id
    return True


def message(event_type: str, data: dict[str, Any], context_user_id: str | None, time_fired: str) -> dict[str, Any]:
    """The event as Home Assistant's own `subscribe_events` sends it, so the apps read both the same way."""
    return {
        "event_type": event_type,
        "data": data,
        "origin": "LOCAL",
        "time_fired": time_fired,
        "context": {"id": "", "parent_id": None, "user_id": context_user_id},
    }
