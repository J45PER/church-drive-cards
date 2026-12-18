"""The design manifest (`church_drive/design`, docs/RELEASE-TRACKS.md "Shared designs from Home Assistant"): pure, no files, no network.

The design files themselves are already served at /church_drive/clive/ (icons.json, cards.json, rules.json, entities.json, logos.json, backgrounds.json, built from design/clive by
tools/export-clive-assets.mjs, which CI checks). The manifest adds a `revision` so an app can tell whether its kept copy is still current
without downloading everything: it changes only when a file's bytes change, and not with a release that leaves the design alone.
"""

from __future__ import annotations

import hashlib
import json
from typing import Any

FORMAT = 1
BASE = "/church_drive/clive"
FILES = ("icons.json", "cards.json", "rules.json", "entities.json", "logos.json", "backgrounds.json")
# Small files the answer also carries inline (parsed), so an app needs no second request (and no sign-in for a file) to have them.
INLINE = ("rules.json", "entities.json")


def manifest(contents: dict[str, bytes | None]) -> dict[str, Any]:
    """`contents` maps each file name to its bytes (None when it can't be read). A file that is missing is left out of `files`, and the
    revision covers only what was read (None if nothing was), so a half-readable design never looks current."""
    files: dict[str, Any] = {}
    digest = hashlib.sha256()
    for name in FILES:
        data = contents.get(name)
        if data is None:
            continue
        digest.update(name.encode() + b"\0" + hashlib.sha256(data).digest())
        files[name.removesuffix(".json")] = {"url": f"{BASE}/{name}", "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
    complete = len(files) == len(FILES)
    inline: dict[str, Any] = {}
    for name in INLINE:
        try:
            inline[name.removesuffix(".json")] = json.loads(contents[name]) if contents.get(name) is not None else None
        except ValueError:
            inline[name.removesuffix(".json")] = None
    return {"format": FORMAT, "revision": digest.hexdigest()[:12] if complete else None, "files": files, "inline": {k: v for k, v in inline.items() if v is not None}}
