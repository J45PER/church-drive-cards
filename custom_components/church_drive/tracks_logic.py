"""The update list (docs/RELEASE-TRACKS.md, "The update list in Home Assistant"): pure parts, no network and no files.

`build` turns what the integration ships (tracks.json, compat.json) and what GitHub says (the newest `apps-v` release) into
`{"format": 1, "tracks": {"apps": {"latest", "min", "url"}}}`. Anything unreadable is None, and None never locks anyone out.
"""

from __future__ import annotations

import json
import re
from typing import Any

FORMAT = 1
REPO = "J45PER/church-drive-cards"
_TAG = re.compile(r"^apps-v(\d+)\.(\d+)\.(\d+)$")


def _semver(value: Any) -> tuple[int, int, int] | None:
    found = re.fullmatch(r"\s*v?(\d+)\.(\d+)\.(\d+)\s*", str(value or ""))
    return (int(found.group(1)), int(found.group(2)), int(found.group(3))) if found else None


def _text(version: tuple[int, int, int] | None) -> str | None:
    return ".".join(map(str, version)) if version else None


def _key(text: Any, field: str) -> tuple[int, int, int] | None:
    try:
        return _semver(json.loads(text).get(field))
    except (ValueError, TypeError, AttributeError):
        return None


def latest_from_releases(releases: Any) -> str | None:
    """The newest `apps-vX.Y.Z` among GitHub's releases (a list of dicts with tag_name and draft), or None. Drafts are ignored."""
    best = None
    for release in releases if isinstance(releases, list) else []:
        if not isinstance(release, dict) or release.get("draft"):
            continue
        found = _TAG.match(str(release.get("tag_name") or ""))
        if found:
            version = (int(found.group(1)), int(found.group(2)), int(found.group(3)))
            if best is None or version > best:
                best = version
    return _text(best)


def build(tracks_text: Any, compat_text: Any, github_latest: Any = None) -> dict[str, Any]:
    """The update list. `latest` is the higher of what shipped with the integration and what GitHub reports (the shipped one is a floor,
    so a stale or failed GitHub read can't make it go backwards); `min` is compat.json's min_apps."""
    shipped, found = _key(tracks_text, "apps"), _semver(github_latest)
    latest = max((v for v in (shipped, found) if v), default=None)
    latest_text = _text(latest)
    return {
        "format": FORMAT,
        "tracks": {
            "apps": {
                "latest": latest_text,
                "min": _text(_key(compat_text, "min_apps")),
                "url": f"https://github.com/{REPO}/releases/tag/apps-v{latest_text}" if latest_text else None,
            },
            # The panel app and the satellite devices have their own releases elsewhere; until the house reads them `latest` and `url` are null.
            # `min` is compat.json's min_panels / min_devices, null (nothing is too old) until one is set.
            "panels": {"latest": None, "min": _text(_key(compat_text, "min_panels")), "url": None},
            "devices": {"latest": None, "min": _text(_key(compat_text, "min_devices")), "url": None},
        },
    }
