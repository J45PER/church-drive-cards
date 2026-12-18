"""The Custom Brand Icons pack (the `phu:` icons) as the Manager can browse it. The pack is a small loader file (MANIFEST: icon name to chunk number,
CHUNKS: the chunk files) and chunk files that each hold `export default {"name":[x,y,w,h,"path"]}`. The website cannot read the pack itself (Home Assistant
sends no CORS header for it), so the integration reads the files and answers a page at a time. Pure: it takes the files' text."""
from __future__ import annotations

import json
import re

MAX_PAGE = 120


def _json_after(text: str, marker: str, opener: str) -> object | None:
    at = text.find(marker)
    if at < 0:
        return None
    start = text.find(opener, at)
    if start < 0:
        return None
    try:
        value, _ = json.JSONDecoder().raw_decode(text[start:])
    except ValueError:
        return None
    return value


def parse_manifest(loader: str) -> dict[str, int]:
    """Icon name to chunk number, from the loader's `MANIFEST = {...}`. Empty when the text is not the new loader."""
    found = _json_after(loader, "MANIFEST = {", "{")
    if not isinstance(found, dict):
        return {}
    return {str(k): int(v) for k, v in found.items() if isinstance(v, int) and v >= 0}


def parse_chunk_files(loader: str) -> list[str]:
    """The chunk file names in order, from `CHUNKS = [...]` (any `?v=` query is dropped)."""
    found = _json_after(loader, "CHUNKS = [", "[")
    return [str(f).split("?")[0] for f in found if isinstance(f, str)] if isinstance(found, list) else []


def parse_chunk(text: str) -> dict[str, list]:
    """The icons in a chunk: name to [x, y, width, height, path]."""
    # The chunks are JavaScript object literals, which may end with a trailing comma (`"x":[...],\n};`); JSON does not allow it. Icon paths never contain braces or
    # brackets, so a comma before a closing one is always a trailing comma.
    start = text.find("{", max(text.find("export default"), 0))
    end = text.rfind("}")
    found = None
    if start >= 0 and end > start:
        try:
            found = json.loads(re.sub(r",(\s*[}\]])", r"\1", text[start:end + 1]))
        except ValueError:
            found = None
    out: dict[str, list] = {}
    if isinstance(found, dict):
        for name, d in found.items():
            if isinstance(d, list) and len(d) >= 5 and isinstance(d[4], str):
                out[str(name)] = d
    return out


def page(manifest: dict[str, int], read_chunk, query: str = "", offset: int = 0, limit: int = 60, only: list[str] | None = None) -> dict:
    """A page of icons: names matching [query] (all when empty), or exactly the names in [only] (with or without `phu:`), sorted, [offset] on, at most [limit] (and never more than MAX_PAGE). [read_chunk] takes a chunk number and gives its text or None."""
    limit = max(1, min(int(limit or 60), MAX_PAGE))
    offset = max(0, int(offset or 0))
    q = str(query or "").strip().lower()
    if only:
        wanted = {str(n).removeprefix("phu:") for n in only}
        names = sorted(n for n in manifest if n in wanted)
    else:
        names = sorted(n for n in manifest if q in n.lower())
    chosen = names[offset:offset + limit]
    cache: dict[int, dict[str, list]] = {}
    icons = []
    for name in chosen:
        n = manifest[name]
        if n not in cache:
            text = read_chunk(n)
            cache[n] = parse_chunk(text) if text else {}
        d = cache[n].get(name)
        if d:
            icons.append({"name": f"phu:{name}", "box": [d[0], d[1], d[2], d[3]], "path": d[4]})
    return {"total": len(names), "offset": offset, "icons": icons}


def names(manifest: dict[str, int], query: str = "") -> dict:
    """Every icon name matching [query] (all when empty), sorted, without the drawings, so the Manager can group and count the pack cheaply."""
    q = str(query or "").strip().lower()
    found = sorted(f"phu:{n}" for n in manifest if q in n.lower())
    return {"total": len(found), "names": found}
