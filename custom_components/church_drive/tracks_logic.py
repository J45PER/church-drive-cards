"""The update list (docs/RELEASE-TRACKS.md, "The update list in Home Assistant"): pure parts, no network and no files.

`build` turns what the integration ships (tracks.json, compat.json) and what GitHub says (the newest release of each app) into
`{"format": 1, "tracks": {"apps": {"latest", "min", "url"}, "clive": {...}, "tasks": {...}, "satellites": {...}, "admin": {...}}}`.
Each app has its own version and release (`clive-v`, `tasks-v`, `satellites-v`, `admin-v`; before the split they shared `apps-v`).
`apps` is the phone app's entry, kept as it was (it only ever gains fields). Anything unreadable is None, and None never locks anyone out.
"""

from __future__ import annotations

import json
import re
from typing import Any

FORMAT = 1
REPO = "J45PER/church-drive-cards"
_TAG = re.compile(r"^apps-v(\d+)\.(\d+)\.(\d+)$")
APP_KEYS = ("clive", "tasks", "satellites", "admin")
_APP_TAG = re.compile(r"^(clive|tasks|satellites|admin)-v(\d+)\.(\d+)\.(\d+)$")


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


def latest_by_app(releases: Any) -> dict[str, str | None]:
    """The newest release of each app among GitHub's releases: {"clive", "tasks", "satellites", "admin"} from their own `<app>-vX.Y.Z` tags, and
    "apps" from the old shared `apps-vX.Y.Z` ones. Drafts are ignored; anything not found is None."""
    best: dict[str, tuple[int, int, int] | None] = {k: None for k in (*APP_KEYS, "apps")}
    for release in releases if isinstance(releases, list) else []:
        if not isinstance(release, dict) or release.get("draft"):
            continue
        tag = str(release.get("tag_name") or "")
        found = _APP_TAG.match(tag)
        key, version = (found.group(1), tuple(int(x) for x in found.groups()[1:])) if found else (None, None)
        if not found and _TAG.match(tag):
            key, version = "apps", _semver(tag[len("apps-v"):])
        if key and version and (best[key] is None or version > best[key]):
            best[key] = version
    return {k: _text(v) for k, v in best.items()}


_HA_TAG = re.compile(r"^v(\d+)\.(\d+)\.(\d+)$")


def latest_ha_tag(releases: Any) -> str | None:
    """The newest Home Assistant release tag ("v1.14.0") among GitHub's releases (drafts and pre-releases ignored), or None."""
    best: tuple[int, int, int] | None = None
    for release in releases if isinstance(releases, list) else []:
        if not isinstance(release, dict) or release.get("draft") or release.get("prerelease"):
            continue
        found = _HA_TAG.match(str(release.get("tag_name") or ""))
        if found:
            version = tuple(int(x) for x in found.groups())
            if best is None or version > best:
                best = version
    return "v" + ".".join(str(x) for x in best) if best else None


def _by_app(tracks_text: Any) -> dict[str, str | None]:
    try:
        raw = json.loads(tracks_text).get("by_app") or {}
        return {k: _text(_semver(raw.get(k))) for k in APP_KEYS}
    except (ValueError, TypeError, AttributeError):
        return {k: None for k in APP_KEYS}


STAGES = ("alpha", "beta", "release")


def _clive(tracks_text: Any) -> dict[str, str | None]:
    """Clive himself (his logic and what he can do) has his own version and stage, in tracks.json: `{"clive": {"version": "0.1.0", "stage": "beta"}}`. Nulls when unreadable."""
    try:
        raw = json.loads(tracks_text).get("clive") or {}
        stage = str(raw.get("stage") or "").lower()
        return {"version": _text(_semver(raw.get("version"))), "stage": stage if stage in STAGES else None}
    except (ValueError, TypeError, AttributeError):
        return {"version": None, "stage": None}


def _min_for(compat_text: Any, key: str) -> str | None:
    if key == "clive":
        return _text(_key(compat_text, "min_apps"))
    try:  # compat.json calls the Tasks app "todo"
        return _text(_semver((json.loads(compat_text).get("min_by_app") or {}).get("todo" if key == "tasks" else key)))
    except (ValueError, TypeError, AttributeError):
        return None


def build(tracks_text: Any, compat_text: Any, github_latest: Any = None) -> dict[str, Any]:
    """The update list. `latest` is the higher of what shipped with the integration and what GitHub reports (the shipped one is a floor,
    so a stale or failed GitHub read can't make it go backwards); `min` is compat.json's min_apps (the phone app) or its min_by_app entry.
    [github_latest] is `latest_by_app`'s answer, or just a version text for the old shared `apps-v` release."""
    gh = github_latest if isinstance(github_latest, dict) else {"apps": github_latest}
    shipped, shipped_apps = _by_app(tracks_text), _key(tracks_text, "apps")
    legacy = _semver(gh.get("apps"))
    apps_tracks: dict[str, Any] = {}
    for key in APP_KEYS:
        own = _semver(gh.get(key))
        floor = _semver(shipped.get(key)) or (shipped_apps if key == "clive" else None)
        latest = max((v for v in (floor, own, legacy) if v), default=None)
        text = _text(latest)
        # the tag of the release it came from: its own, else the old shared one
        tag = f"{key}-v{text}" if text and own == latest else f"apps-v{text}"
        apps_tracks[key] = {"latest": text, "min": _min_for(compat_text, key), "url": f"https://github.com/{REPO}/releases/tag/{tag}" if text else None}
    return {
        "format": FORMAT,
        # Clive's own version and stage (shown on the Manager's Home page); an addition, older readers ignore it.
        "clive": _clive(tracks_text),
        "tracks": {
            # `apps` is the phone app's entry as it always was (older apps read it); the four below are each app's own.
            "apps": dict(apps_tracks["clive"]),
            **apps_tracks,
            # The panel app and the satellite devices have their own releases elsewhere; until the house reads them `latest` and `url` are null.
            # `min` is compat.json's min_panels / min_devices, null (nothing is too old) until one is set.
            "panels": {"latest": None, "min": _text(_key(compat_text, "min_panels")), "url": None},
            "devices": {"latest": None, "min": _text(_key(compat_text, "min_devices")), "url": None},
        },
    }
