"""Snap to Shop: the rules, with no Home Assistant in them (see docs/SNAP-TO-SHOP.md).

A barcode (an EAN) or a photo becomes the name of something to buy, and a decision about which shopping list it goes on. The cache of
barcodes, the barcode sources, the model call and the photo files live in snap.py; everything that can be decided from plain data is here.
"""

from __future__ import annotations

import re
from datetime import datetime, timedelta
from typing import Any

MODES = ("barcode", "product", "list", "auto")  # auto: one photo that is a single product or a list, the model tells which
MAX_CACHE = 5000
MAX_NAME = 80
KEEP_PHOTOS = timedelta(days=7)
KEEP_CHOICES = (1, 3, 7, 14)  # days a photo may be kept, as the settings page offers them
SURE = 0.7  # below this a guess is asked about instead of used
MAX_FOUND = 40  # items read from one list or receipt photo
GROCERY = "shopping"  # the id the apps use for the main list in a suggestion


def _clean(value: Any, limit: int = MAX_NAME) -> str:
    return " ".join(str(value or "").split())[:limit]


# ---- barcodes ----------------------------------------------------------------


def _check_ok(digits: str) -> bool:
    """The check digit of an EAN-8 or EAN-13 (the last digit makes the weighted sum a multiple of ten)."""
    body, check = digits[:-1], int(digits[-1])
    total = 0
    for i, ch in enumerate(reversed(body)):
        total += int(ch) * (3 if i % 2 == 0 else 1)
    return (10 - total % 10) % 10 == check


def valid_ean(code: Any) -> str | None:
    """The barcode as a 13 digit EAN (or an 8 digit EAN-8), or None when it isn't one. UPC-A (12) is padded with a zero and a 14 digit GTIN
    that starts with 0 loses it, so the same product always has the same key."""
    digits = re.sub(r"\D", "", str(code or ""))
    if len(digits) == 12:
        digits = "0" + digits
    elif len(digits) == 14 and digits[0] == "0":
        digits = digits[1:]
    if len(digits) not in (8, 13):
        return None
    return digits if _check_ok(digits) else None


# ---- naming ------------------------------------------------------------------


def first_brand(brands: Any) -> str:
    return _clean(str(brands or "").split(",")[0], 40)


def item_text(name: Any, brand: Any = "") -> str:
    """What goes on the list: the brand and the name, without saying the brand twice."""
    n, b = _clean(name), _clean(brand, 40)
    if b and b.lower() not in n.lower():
        n = f"{b} {n}"
    return _clean(n)


def parse_off(payload: Any) -> dict[str, str] | None:
    """A product from an Open Food Facts answer ({"status": 1, "product": {...}}), or None when it has no usable name."""
    if not isinstance(payload, dict) or payload.get("status") not in (1, "1", True):
        return None
    p = payload.get("product")
    if not isinstance(p, dict):
        return None
    name = _clean(p.get("product_name_en") or p.get("product_name_uk") or p.get("product_name") or p.get("generic_name"))
    if not name:
        return None
    return {"name": name, "brand": first_brand(p.get("brands")), "size": _clean(p.get("quantity"), 30)}


# ---- multipacks ------------------------------------------------------------------

MAX_KINDS = 500
MODEL_PACK_SURE = 0.6  # a model's multipack guess below this is ignored
_UNITS = {"ml", "cl", "l", "ltr", "litre", "litres", "g", "kg", "mg", "oz", "pint", "pints", "x", "pack", "packs", "of", "can", "cans", "bottle", "bottles",
          "multipack", "pk", "the", "and", "with", "in"}


def parse_pack(quantity: Any) -> int:
    """How many are in a pack, from a size such as "8 x 330 ml", "4x150g" or "pack of 6"; 1 when it does not say (one item or a single size)."""
    text = str(quantity or "").lower()
    for pattern in (r"(\d{1,2})\s*[x×]\s*\d", r"(?:pack|multipack|case|box)\s+of\s+(\d{1,2})", r"(\d{1,2})\s*(?:pack|pk|cans|bottles|pots|bars)\b"):
        m = re.search(pattern, text)
        if m and 2 <= int(m.group(1)) <= 99:
            return int(m.group(1))
    return 1


def kind_key(name: Any) -> str:
    """What kind of thing an item is, for remembering its pack size: its words without numbers, sizes and joining words ("Pepsi Max No Sugar
    330 ml" and "pepsi max no sugar 8 x 330ml" are the same kind)."""
    words = dict.fromkeys(w for w in re.findall(r"[a-z]+", str(name or "").lower()) if w not in _UNITS and len(w) > 1)
    return " ".join(words)


def kind_pack(kinds: dict[str, int], name: Any) -> int | None:
    """The pack size learned for this kind of item, or None. A learned kind matches an item that has all its words; the one with the most words wins."""
    have = set(kind_key(name).split())
    best, size = 0, None
    for key, pack in kinds.items():
        words = set(key.split())
        if words and words <= have and len(words) > best:
            best, size = len(words), pack
    return size


def learn_kind(kinds: dict[str, int], name: Any, pack: Any) -> dict[str, int]:
    """Remember a pack size the house chose for a kind of item (1 means it is bought singly). The oldest are forgotten when it is full."""
    key = kind_key(name)
    if not key:
        return kinds
    out = {k: v for k, v in kinds.items() if k != key}
    out[key] = max(1, min(int(pack), 99))
    return dict(list(out.items())[-MAX_KINDS:])


def pack_hints(kinds: dict[str, int], limit: int = 25) -> str:
    """What the house has learned, as lines to tell a model ("- pepsi max no sugar: pack of 8", "- weetabix: single")."""
    return "\n".join(f"- {k}: {'single' if v == 1 else f'pack of {v}'}" for k, v in list(kinds.items())[-limit:])


def resolve_pack(entry_pack: Any, fixed: bool, kinds: dict[str, int], name: Any, model_pack: Any = None, model_conf: Any = None, sure: float = MODEL_PACK_SURE) -> int:
    """The pack size to put on an item: what the house set for this barcode, then what the barcode's size says, then what it has learned for this kind
    of item, then the model's guess when it is sure enough, else single."""
    if fixed:
        return max(1, int(entry_pack or 1))
    if int(entry_pack or 1) > 1:
        return int(entry_pack)
    learned = kind_pack(kinds, name)
    if learned is not None:
        return learned
    try:
        guess = int(model_pack or 1)
    except (TypeError, ValueError):
        guess = 1
    return max(1, min(guess, 99)) if _conf(model_conf, 0.0) >= sure else 1


# ---- the house cache ------------------------------------------------------------


def make_entry(ean: str, name: Any, brand: Any, size: Any, source: str, today: str, usual: str = "") -> dict[str, Any]:
    return {
        "pack": parse_pack(size),
        "ean": ean, "name": _clean(name), "brand": _clean(brand, 40), "size": _clean(size, 30), "source": _clean(source, 20),
        "list": _clean(usual, 40), "seen": today, "fixed": False,
    }


def entry_from_photo(ean: Any, found: dict[str, Any] | None, today: str) -> dict[str, Any] | None:
    """What to remember for a barcode nobody online knew, from the product the model read in a photo taken for it. None when the barcode isn't
    one or the photo gave no name."""
    key = valid_ean(ean)
    if key is None or not found or not str(found.get("name") or "").strip():
        return None
    return make_entry(key, found["name"], "", found.get("size", ""), "photo", today)


def cache_put(cache: dict[str, Any], entry: dict[str, Any]) -> dict[str, Any]:
    """Keep an entry, unless the house has corrected the one already there (a correction sticks). The oldest go when it is full."""
    old = cache.get(entry["ean"])
    if old and old.get("fixed") and not entry.get("fixed"):
        return cache
    out = dict(cache)
    if old and not entry.get("list"):
        entry = {**entry, "list": old.get("list", "")}
    out[entry["ean"]] = entry
    if len(out) > MAX_CACHE:
        for ean in sorted(out, key=lambda e: out[e].get("seen", ""))[: len(out) - MAX_CACHE]:
            del out[ean]
    return out


def cache_fix(cache: dict[str, Any], ean: str, name: Any, brand: Any = None, today: str = "") -> dict[str, Any]:
    """Someone renamed what a barcode is. It is kept as they said, and online sources never overwrite it again."""
    text = _clean(name)
    if not text:
        return cache
    old = cache.get(ean) or make_entry(ean, "", "", "", "person", today)
    entry = {**old, "name": text, "fixed": True, "seen": today or old.get("seen", "")}
    if brand is not None:
        entry["brand"] = _clean(brand, 40)
    return {**cache, ean: entry}


def cache_photo(cache: dict[str, Any], ean: str, photo: Any) -> dict[str, Any]:
    """A photo someone took of a product is linked to its barcode: kept past the usual week, and the next scan of it can show it."""
    name = str(photo or "")
    if ean not in cache or photo_stamp(name) is None:
        return cache
    return {**cache, ean: {**cache[ean], "photo": name}}


def linked_photos(cache: dict[str, Any]) -> set[str]:
    return {str(e["photo"]) for e in cache.values() if isinstance(e, dict) and e.get("photo")}


def cache_pack(cache: dict[str, Any], ean: str, pack: Any) -> dict[str, Any]:
    """The house set the pack size of a barcode by hand; it sticks."""
    if ean not in cache:
        return cache
    return {**cache, ean: {**cache[ean], "pack": max(1, min(int(pack), 99)), "pack_fixed": True}}


def remember_list(cache: dict[str, Any], ean: str, list_name: str) -> dict[str, Any]:
    """The list an item usually goes on, so its next snap needs no guess."""
    if ean not in cache or not list_name:
        return cache
    return {**cache, ean: {**cache[ean], "list": _clean(list_name, 40)}}


# ---- reading what a model says -----------------------------------------------------

STRUCTURE_HELP = (
    'Return {"items": [{"name": "...", "brand": "...", "size": "...", "confidence": 0.0-1.0, "list": "...", "list_confidence": 0.0-1.0}]}'
)


def _conf(value: Any, default: float = 0.5) -> float:
    try:
        return max(0.0, min(1.0, float(value)))
    except (TypeError, ValueError):
        return default


def clean_found(data: Any, mode: str) -> list[dict[str, Any]]:
    """The items a model read, tidied: no empty names, no repeats, a confidence for each, and only one item for a product photo."""
    raw = data.get("items") if isinstance(data, dict) else data
    if not isinstance(raw, list):
        return []
    out: list[dict[str, Any]] = []
    seen: set[str] = set()
    for r in raw:
        if not isinstance(r, dict):
            continue
        text = item_text(r.get("name"), r.get("brand"))
        key = text.lower()
        if not text or key in seen:
            continue
        seen.add(key)
        out.append(
            {
                "name": text, "size": _clean(r.get("size"), 30), "confidence": _conf(r.get("confidence"), 0.6),
                "list": _clean(r.get("list"), 40), "list_confidence": _conf(r.get("list_confidence"), 0.5),
                "pack": max(1, min(int(r["pack"]), 99)) if str(r.get("pack") or "").isdigit() else 1, "pack_confidence": _conf(r.get("pack_confidence"), 0.0),
            }
        )
    out.sort(key=lambda i: -i["confidence"])
    return out[:1] if mode == "product" else out[:MAX_FOUND]


# ---- which list ----------------------------------------------------------------------


def _is_grocery(name: str) -> bool:
    return name.strip().lower() in ("", "shopping", "groceries", "grocery", "food", "shopping list", "supermarket")


def match_list(lists: list[dict[str, Any]], name: str) -> dict[str, Any] | None:
    key = name.strip().lower()
    return next((l for l in lists if l.get("name", "").strip().lower() == key), None)


def route(item: dict[str, Any], lists: list[dict[str, Any]], main_id: str, usual: str = "", sure: float = SURE) -> dict[str, Any]:
    """Which list an item goes on. Returns {"list": id} when decided, {"ask": "choose"} when unsure (the person picks), or
    {"ask": "make", "new_name": "Gifts"} when it fits a list that doesn't exist yet (Clive asks once, then makes it).

    A list the house already uses for this barcode wins. Groceries are the default: no suggestion, or a grocery one, goes on the main list.
    """
    if usual:
        known = match_list(lists, usual)
        if known:
            return {"list": known["id"]}
    wanted = _clean(item.get("list"), 40)
    conf = _conf(item.get("list_confidence"), 0.5)
    if _is_grocery(wanted):
        return {"list": main_id} if conf >= sure or not wanted else {"ask": "choose"}
    if conf < sure:
        return {"ask": "choose"}
    known = match_list(lists, wanted)
    if known:
        return {"list": known["id"]}
    return {"ask": "make", "new_name": wanted}


# ---- photos kept for a week ------------------------------------------------------------


def keep_for(days: Any) -> timedelta:
    """How long photos are kept: one of the choices, else a week."""
    try:
        d = int(days)
    except (TypeError, ValueError):
        return KEEP_PHOTOS
    return timedelta(days=d) if d in KEEP_CHOICES else KEEP_PHOTOS


def photo_stamp(name: str) -> datetime | None:
    """When a saved photo was taken, from its file name (snap-YYYYmmddHHMMSS-xxxx.jpg)."""
    m = re.match(r"^snap-(\d{14})-[0-9a-f]+\.(?:jpg|png)$", name)
    if not m:
        return None
    try:
        return datetime.strptime(m.group(1), "%Y%m%d%H%M%S")
    except ValueError:
        return None


def photo_name(now: datetime, token: str) -> str:
    return f"snap-{now.strftime('%Y%m%d%H%M%S')}-{re.sub('[^0-9a-f]', '', token.lower())[:8] or '0'}.jpg"


def expired_photos(names: list[str], now: datetime, keep: timedelta = KEEP_PHOTOS) -> list[str]:
    """The saved photos older than the keep time. A file that isn't one of ours is never listed."""
    out = []
    for n in names:
        at = photo_stamp(n)
        if at is not None and now - at > keep:
            out.append(n)
    return out
