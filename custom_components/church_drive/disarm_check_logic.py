"""When the alarm is turned off by someone who is away: who did it, whether to ask, and the words (pure choices, no Home Assistant needed).

The listener is disarm_check.py. The idea: a person whose phone says they are not home turning the alarm off is either a phone running behind
(the person is at the door) or something to look at. The house asks the phone where it is, waits a minute, and only if the person still shows as
away asks them "was that you?", with buttons to say yes or to set the alarm again.
"""

from __future__ import annotations

from typing import Any

# The alarm's states that mean it was on (so going to "disarmed" from one of them is someone turning it off).
ARMED = ("armed_away", "armed_home", "armed_night", "triggered", "pending", "arming")

ASK_AFTER_S = 60          # how long the phone has to say where it is before the question is asked
ANSWER_WINDOW_S = 1800    # a button pressed later than this changes nothing (the moment has passed)
SET_BY_FRESH_S = 180      # the app's note of who set the alarm counts for this long
RING_WAIT_S = 20          # how long to wait for Ring to say who turned it off on the keypad or in its own app
TAG = "church-drive-disarm-check"
ADMIN_TAG = "church-drive-disarm-answer"
LOCATE_MESSAGE = "request_location_update"  # Home Assistant's own words for "report your position now"


def should_check(old: str | None, new: str | None) -> bool:
    """The alarm has just been turned off (from on, not from unavailable or unknown after a restart)."""
    return new == "disarmed" and old in ARMED


def is_away(person_state: str | None) -> bool:
    """A person whose phone doesn't say home. No such person (None) is not asked about."""
    return person_state is not None and person_state != "home"


def first_word(text: str | None) -> str:
    return (text or "").strip().split(" ")[0].lower()


def pick_person(user_person: str, ring_name: str, set_by: str, now_ts: float, people: list[dict[str, Any]]) -> str:
    """The person entity who turned the alarm off, or "" when it can't be told.

    A login from Home Assistant or the app comes first (`user_person`), then the app's note of who set the alarm (`name|time`, fresh), then the
    name Ring gives for the keypad or its own app. Names are matched on the first name.
    """
    if user_person:
        return user_person
    name = ""
    parts = (set_by or "").split("|")
    if len(parts) == 2:
        try:
            if float(parts[1]) > now_ts - SET_BY_FRESH_S:
                name = parts[0]
        except ValueError:
            pass
    name = name or ring_name
    wanted = first_word(name)
    if not wanted or wanted == "someone":
        return ""
    for p in people:
        if first_word(p.get("first") or p.get("name")) == wanted:
            return p["entity_id"]
    return ""


def ring_knows(attrs: dict[str, Any], changed_ts: float, parse: Any) -> bool:
    """Ring has caught up: its last-disarmed time is at or after the change (it lags it by a moment)."""
    t = attrs.get("lastDisarmedTime")
    when = parse(t) if t else None
    return when is not None and when > changed_ts - 60


def ask_title() -> str:
    return "Alarm turned off"


def ask_text() -> str:
    return "Your phone doesn't say you're home. Was it you who turned the alarm off?"


def answer_valid(asked_at: float | None, now_ts: float) -> bool:
    return asked_at is not None and now_ts - asked_at <= ANSWER_WINDOW_S


def rearmed_title() -> str:
    return "Alarm set again"


def rearmed_text(first: str) -> str:
    return f"{first} said turning the alarm off wasn't them, so it was set to away."
