"""Who is home, as Church Drive says it: the phone's location AND the home Wi-Fi must agree (Jamie, 2026-12-20), and "since" survives restarts.

Pure rules (no Home Assistant), tested in `test/presence_logic_test.py`.

* Location alone saying Home is not enough: a phone that is in the home zone but not on the home Wi-Fi is "unknown" (`not_on_wifi`), because that is
  as likely to be GPS lag as someone at home. Away and named places are the location's word, unchanged.
* A phone that does not report the Wi-Fi (the Home Assistant app, an iPhone, an old Church Drive app) has no second opinion: the location stands.
* A phone that last reported the Wi-Fi a long time ago has no second opinion either (the flag would be stale), so the location stands.
* "Since": Home Assistant's `last_changed` becomes the restart time on every restart. The house keeps the last status it saw and when it
  began, and keeps that time while the status is the same.
"""

from __future__ import annotations

from datetime import datetime, timedelta
from typing import Any

# A Wi-Fi report older than this is not believed.
WIFI_MAX_AGE = timedelta(hours=12)

HOME = "home"
AWAY = "not_home"
UNKNOWN = "unknown"
NOT_ON_WIFI = "not_on_wifi"
NO_LOCATION = "no_location"


def decide(state: str, wifi: bool | None, wifi_at: datetime | None = None, now: datetime | None = None, stale: bool = False) -> tuple[str, str]:
    """The status and why: (`home`|`not_home`|`unknown`|a place name, "" or `not_on_wifi` or `no_location`).
    A phone that was asked for its location and has not answered (`stale`) cannot be trusted to still be home."""
    if state != HOME:
        return state, ""
    if stale:
        return UNKNOWN, NO_LOCATION
    if wifi is None:
        return HOME, ""
    if wifi_at is not None and now is not None and now - wifi_at > WIFI_MAX_AGE:
        return HOME, ""
    return (HOME, "") if wifi else (UNKNOWN, NOT_ON_WIFI)


def is_transient(status: str, why: str) -> bool:
    """A status that only means "not known yet": the person is `unknown` or `unavailable` with no reason (the phones have not reported since Home
    Assistant started). It is shown, but it must not end the time someone has been home."""
    return status in (UNKNOWN, "unavailable") and not why


def since(record: dict[str, Any] | None, status: str, changed: datetime | None, now: datetime, transient: bool = False) -> dict[str, Any]:
    """The record to keep: `{"status", "since"}` (ISO). The remembered time stands while the status is the same; a new status begins at Home
    Assistant's own change time (all that is known when nothing was remembered). A transient status (see [is_transient]) changes nothing that is
    remembered, so the seconds after a restart, while the phones are still being read, do not reset everyone's time to the restart."""
    if transient and record and record.get("since"):
        return {"status": record.get("status"), "since": record["since"]}
    if record and record.get("status") == status and record.get("since"):
        return {"status": status, "since": record["since"]}
    return {"status": status, "since": (changed or now).isoformat()}
