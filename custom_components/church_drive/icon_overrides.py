"""Icons replaced from the Manager (Look, Icons): the website uploads an SVG, tidies it to the set's one-colour even-odd path, and sends it here.

The replacements are kept in Home Assistant's storage and laid over the shipped `icons.json` whenever it is served (`/church_drive/clive/icons.json`, the
`church_drive/design` revision and the Manager's own read), so the apps, the dashboards and the website all draw what the Icons page shows. A release
that ships new icons keeps the replacements; "Put back the original" removes one. Only additions to the file: each replaced icon is marked in `overrides`.
"""

from __future__ import annotations

import json
import re
from datetime import datetime, timezone
from typing import Any

from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

STORE_VERSION = 1
STORE_KEY = "church_drive.icon_overrides"
# The set stores every icon as one even-odd path; only path data characters are accepted, so nothing else can be smuggled into the file.
PATH_RE = re.compile(r"^<path fill-rule='evenodd' d='([MLHVCSQTAZmlhvcsqtaz0-9eE .,+-]{1,40000})'/>$")
MAX_REPLACED = 400


def check_path(p: Any) -> str | None:
    """None when [p] is a valid one-path icon, otherwise a plain sentence saying why not."""
    if not isinstance(p, str) or not PATH_RE.match(p):
        return "That is not a single filled path in the set's format."
    return None


def known_codes(shipped: dict[str, Any]) -> set[str]:
    """Every code an icon can be replaced under: the drawn ones, and the ones still to draw (a replacement gives them a drawing)."""
    return set((shipped.get("icons") or {})) | set((shipped.get("names") or {})) | set(shipped.get("pending") or [])


def merge(shipped_bytes: bytes, overrides: dict[str, dict[str, Any]]) -> bytes:
    """The shipped icons.json with the replacements laid over it. Untouched bytes when nothing is replaced, so the design revision only moves when an icon does."""
    if not overrides:
        return shipped_bytes
    try:
        doc = json.loads(shipped_bytes)
    except ValueError:
        return shipped_bytes
    icons = doc.setdefault("icons", {})
    marked: dict[str, Any] = {}
    for code, ov in sorted(overrides.items()):
        p = ov.get("p")
        if check_path(p) is not None:
            continue
        shipped = icons.get(code)
        icons[code] = {**(shipped or {"n": (doc.get("names") or {}).get(code, code), "s": "Replaced"}), "p": p}
        marked[code] = {"at": ov.get("at")}
    doc["pending"] = [c for c in doc.get("pending") or [] if c not in icons]
    doc["count"] = len(icons)
    doc["overrides"] = marked
    return json.dumps(doc, ensure_ascii=False, separators=(",", ":")).encode("utf-8")


class IconOverrides:
    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, STORE_KEY)
        self.data: dict[str, dict[str, Any]] = {}

    async def async_load(self) -> None:
        saved = await self._store.async_load() or {}
        self.data = {c: v for c, v in (saved.get("icons") or {}).items() if isinstance(v, dict) and check_path(v.get("p")) is None}

    async def async_set(self, code: str, p: str) -> None:
        if code not in self.data and len(self.data) >= MAX_REPLACED:
            raise ValueError("Too many icons have been replaced.")
        self.data[code] = {"p": p, "at": datetime.now(timezone.utc).isoformat(timespec="seconds")}
        await self._store.async_save({"icons": self.data})

    async def async_reset(self, code: str) -> bool:
        if self.data.pop(code, None) is None:
            return False
        await self._store.async_save({"icons": self.data})
        return True
