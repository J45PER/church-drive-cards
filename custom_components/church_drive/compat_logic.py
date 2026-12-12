"""What the house tells an app about versions (docs/RELEASE-TRACKS.md, phase 3).

The reply of `church_drive/compat`: the integration's own version, and the oldest apps version it still talks to (`min_apps`, from
compat.json). The app compares: older than `min_apps` and it says "update the app"; needing a newer integration than `integration` and it says
"Home Assistant needs updating". Both only ever show a notice that can be closed, and anything missing means no notice. The reply only ever
gains fields (`format` stays 1).
"""

from __future__ import annotations

import json
import re
from typing import Any

FORMAT = 1
# The apps that may run an older version until the house says one of them must update (min_by_app in compat.json, 2026-12-12).
APP_KEYS = ("todo", "satellites", "admin")
_SEMVER = re.compile(r"^\d+\.\d+\.\d+$")


def _clean(value: Any) -> str | None:
    return value if isinstance(value, str) and _SEMVER.match(value) else None


_OS = re.compile(r"^[0-9A-Za-z][0-9A-Za-z.\-+]{0,31}$")


def _clean_os(value: Any) -> str | None:
    return value if isinstance(value, str) and _OS.match(value) else None


def reply(integration_version: Any, compat_text: Any, os_version: Any = None, core_version: Any = None, supervisor_version: Any = None) -> dict[str, Any]:
    """The `church_drive/compat` reply. A compat.json that can't be read means no minimum (nobody is told to update).

    `os` is the Home Assistant OS version (for the apps' About page); it is left out when the house isn't a Home Assistant OS install.
    `core` is the Home Assistant Core version and `supervisor` the Supervisor's; each is left out when it can't be read."""
    by_app: dict[str, str] = {}
    try:
        data = json.loads(compat_text)
        minimum = _clean(data.get("min_apps"))
        raw = data.get("min_by_app")
        if isinstance(raw, dict):
            by_app = {k: v for k, v in raw.items() if k in APP_KEYS and _clean(v)}
    except (ValueError, TypeError, AttributeError):
        minimum = None
    out: dict[str, Any] = {"format": FORMAT, "integration": _clean(integration_version), "min_apps": minimum}
    if by_app:
        out["min_by_app"] = by_app
    os_clean = _clean_os(os_version)
    if os_clean:
        out["os"] = os_clean
    for key, value in (("core", core_version), ("supervisor", supervisor_version)):
        clean = _clean_os(value)
        if clean:
            out[key] = clean
    return out
