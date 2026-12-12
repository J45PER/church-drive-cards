"""The plain rules behind shopping lists (no Home Assistant in here, so they can be tested alone).

A shopping list has a name, the people it is for, an optional date, optional places (zones) where it
will be bought, and items. Each item is open, bought or unavailable. The list shows on each person's
to-do list as one task that carries a marker in its description, and is ticked off when no item is
left open. Items that were unavailable are remembered ("missed") and offered the next time a list is made.
"""

from __future__ import annotations

import math
import re
from datetime import date, datetime, time as dtime, timedelta
from typing import Any

OPEN, BOUGHT, UNAVAILABLE = "open", "bought", "unavailable"
STATUSES = (OPEN, BOUGHT, UNAVAILABLE)
# A list is either shopping (items bought or unavailable) or steps (a checklist: each step open or done, "bought").
SHOPPING, STEPS = "shopping", "steps"
# A project is a longer checklist with its own page in the apps (not a task on anyone's to-do list): steps, a target date and who it is for.
PROJECT = "project"
KINDS = (SHOPPING, STEPS, PROJECT)
MARKER = "church-drive-shopping:"
# A steps task's marker has this word after the id, so the cards and app say "to do" instead of "to get".
STEPS_WORD = " steps"
MAX_ITEMS = 200
PACK_STATES = ("known", "unsure")  # a shopping item's "psize": the pack is known, or Clive is not sure of it; nothing means it was never asked

# The aisles a shopping item is sorted into, in the order a usual shop walks them. Each has words that say an item belongs there.
CATEGORIES: list[tuple[str, tuple[str, ...]]] = [
    ("Fruit and veg", ("banana", "apple", "orange", "lemon", "lime", "grape", "berries", "strawberr", "blueberr", "raspberr", "melon", "pear", "peach", "plum", "avocado", "tomato", "potato", "onion", "garlic", "carrot", "broccoli", "cauliflower", "cabbage", "lettuce", "salad", "spinach", "rocket", "cucumber", "pepper", "mushroom", "courgette", "aubergine", "celery", "leek", "sprout", "pea", "bean", "corn", "herb", "basil", "parsley", "coriander", "ginger", "fruit", "veg")),
    ("Meat and fish", ("chicken", "beef", "pork", "lamb", "bacon", "sausage", "mince", "steak", "ham", "turkey", "salmon", "fish", "cod", "tuna", "prawn", "haddock", "burger", "gammon")),
    ("Dairy", ("milk", "cheese", "cheddar", "butter", "yoghurt", "yogurt", "cream", "egg", "margarine", "mozzarella", "feta", "halloumi", "custard")),
    ("Bakery", ("bread", "loaf", "roll", "bun", "bagel", "wrap", "pitta", "croissant", "crumpet", "muffin", "cake", "baguette", "sourdough", "tortilla")),
    ("Cupboard", ("pasta", "rice", "noodle", "flour", "sugar", "oil", "sauce", "ketchup", "mayo", "beans", "soup", "tin", "tinned", "cereal", "oats", "porridge", "stock", "spice", "salt", "jam", "honey", "peanut butter", "curry", "lentil", "chickpea", "nuts")),
    ("Snacks", ("crisps", "chocolate", "biscuit", "sweets", "snack", "popcorn", "cookie", "bar", "ice cream", "dessert")),
    ("Drinks", ("tea", "coffee", "juice", "squash", "water", "cola", "lemonade", "beer", "wine", "cider", "gin", "vodka", "whisky", "drink", "fizzy", "cordial")),
    ("Household", ("bin bag", "washing", "dishwasher", "tablet", "kitchen roll", "toilet", "tissue", "foil", "cling", "sponge", "bleach", "cleaner", "spray", "detergent", "softener", "nappies", "shampoo", "soap", "toothpaste", "deodorant", "batteries", "bulb", "candle", "wipes")),
]
OTHER = "Unsorted"  # where an item goes when no aisle fits (older lists called it "Other")
LEGACY_OTHER = "Other"
DEFAULT_AISLES = [c for c, _ in CATEGORIES]
CATEGORY_NAMES = DEFAULT_AISLES + [OTHER]
MAX_AISLES = 30
MAX_AISLE_NAME = 30
MAX_REMEMBERED = 400

# Words in a zone's name that mean a shop, so arriving there can bring up the list.
SHOP_WORDS = (
    "supermarket", "tesco", "asda", "sainsbury", "morrisons", "aldi", "lidl", "waitrose", "co-op", "coop",
    "m&s", "marks", "iceland", "ocado", "booths", "costco", "farmfoods", "spar", "shop", "store", "market", "pharmacy", "boots",
)

_LEAD = re.compile(r"^\s*(?:[-*••☐☑\[\]x ]+\s*)?(?:(?:please|also|and)\s+)?(?:buy|get|pick up|grab|need|order)\s+(?:some\s+|more\s+)?", re.I)


def checklist(kind: str) -> bool:
    """Whether a kind is a checklist (steps or a project): each item is open or done, never unavailable."""
    return kind in (STEPS, PROJECT)


def norm(text: Any) -> str:
    return " ".join(str(text or "").lower().split())


def clean_item(text: Any, kind: str = SHOPPING) -> str:
    """An item as shown: bullets and 'buy ' removed (not for steps, where "Get a ladder" stays as written), first letter capital, no longer than a task."""
    t = " ".join(str(text or "").split())
    t = re.sub(r"^[-*••☐]+\s*", "", t)
    t = t.strip(" .,;") if checklist(kind) else _LEAD.sub("", t).strip(" .,;")
    return (t[:1].upper() + t[1:])[:120]


def clean_aisle(name: Any) -> str:
    return " ".join(str(name or "").split())[:MAX_AISLE_NAME]


def aisle_list(raw: Any) -> list[str]:
    """The aisles the house chose, in shop order: cleaned, no repeats (any case), never the catch-all. Nothing chosen means the usual ones."""
    if raw is None:
        return list(DEFAULT_AISLES)
    out: list[str] = []
    for a in raw if isinstance(raw, (list, tuple)) else []:
        name = clean_aisle(a)
        if name and name.lower() not in (OTHER.lower(), LEGACY_OTHER.lower()) and name.lower() not in {o.lower() for o in out}:
            out.append(name)
    return out[:MAX_AISLES]


def aisle_names(aisles: Any = None) -> list[str]:
    """Every aisle an item can be in: the chosen ones, then the catch-all."""
    return [*aisle_list(aisles), OTHER]


def canon_aisle(cat: Any, names: list[str] | None = None) -> str | None:
    """[cat] as one of [names] (any case; the old "Other" is the catch-all), or None when it is not one."""
    names = names or CATEGORY_NAMES
    c = clean_aisle(cat)
    if c.lower() == LEGACY_OTHER.lower():
        c = OTHER
    return next((n for n in names if n.lower() == c.lower()), None) if c else None


# Words that are a size or a joining word, so they say nothing about what the product is (the same as snap_logic's kind_key).
_SIZE_WORDS = {"ml", "cl", "l", "ltr", "litre", "litres", "g", "kg", "mg", "oz", "pint", "pints", "x", "pack", "packs", "of", "can", "cans", "bottle", "bottles",
               "multipack", "pk", "the", "and", "with", "in"}


def product_key(text: Any) -> str:
    """What product an item is, ignoring size and case ("Heinz Tomato Ketchup 460g" and "heinz tomato ketchup 700 g" are the same)."""
    words = dict.fromkeys(w for w in re.findall(r"[a-z]+", str(text or "").lower()) if w not in _SIZE_WORDS and len(w) > 1)
    return " ".join(words)


def remember_aisle(memory: dict[str, Any], text: Any, ean: Any, cat: str) -> dict[str, Any]:
    """[memory] with the aisle the house chose for this product (kept by name, and by barcode when it has one)."""
    key = product_key(text)
    if not key:
        return memory
    out = {k: v for k, v in memory.items() if k != key}
    out[key] = {"text": clean_item(text)[:80], "cat": cat, **({"ean": str(ean)[:14]} if ean else {})}
    return dict(list(out.items())[-MAX_REMEMBERED:])


def recall_aisle(memory: dict[str, Any] | None, text: Any, ean: Any = None, names: list[str] | None = None) -> str | None:
    """The aisle the house chose for this product: by barcode first, then by name. None when it never chose, or that aisle is gone."""
    if not memory:
        return None
    hit = next((v for v in memory.values() if ean and v.get("ean") == str(ean)), None) or memory.get(product_key(text))
    return canon_aisle(hit.get("cat"), names) if hit else None


def forget_aisle(memory: dict[str, Any], key: str) -> dict[str, Any]:
    return {k: v for k, v in memory.items() if k != key}


def guess_category(text: Any, names: list[str] | None = None, memory: dict[str, Any] | None = None, ean: Any = None) -> str:
    """The aisle an item belongs in: the one the house chose for this product, else the one its words say, else the catch-all.
    An aisle that has been removed is never guessed."""
    names = names or CATEGORY_NAMES
    chosen = recall_aisle(memory, text, ean, names)
    if chosen:
        return chosen
    n = f" {norm(text)} "
    guess = OTHER
    if any(w in n for w in (" kitchen roll", " toilet roll", " bin bag", " washing ", " dishwasher")):
        guess = "Household"
    else:
        for name, words in CATEGORIES:
            if any(f" {w}" in n or n.strip().startswith(w) for w in words):
                guess = name
                break
    return guess if guess in names else OTHER


_QTY_WORD = re.compile(r"^\s*(\d{1,3})\s*(?:x|×)?\s+(?!\d)(.+)$", re.I)
_QTY_TAIL = re.compile(r"^(.+?)\s+(?:x|×)?\s*(\d{1,3})\s*$", re.I)


def parse_item(text: Any, kind: str = SHOPPING) -> tuple[str, int, str]:
    """(name, quantity, note) from what was typed: "milk 2", "2 milk", "2x milk", "milk x2" and "milk (semi-skimmed)" or "milk - semi-skimmed".
    A checklist step is left as written."""
    raw = " ".join(str(text or "").split())
    if checklist(kind):
        return clean_item(raw, kind), 1, ""
    note = ""
    m = re.search(r"\s*[(\[](.{1,60})[)\]]\s*$", raw) or re.search(r"\s+-\s+(.{1,60})$", raw)
    if m:
        note = m.group(1).strip()
        raw = raw[: m.start()].strip()
    qty = 1
    m = _QTY_TAIL.match(raw)
    if m and not re.search(r"\d", m.group(1)):
        raw, qty = m.group(1), int(m.group(2))
    else:
        m = _QTY_WORD.match(raw)
        if m:
            qty, raw = int(m.group(1)), m.group(2)
    return clean_item(raw, kind), max(1, min(qty, 99)), note[:60]


def with_defaults(item: dict[str, Any], kind: str = SHOPPING, names: list[str] | None = None, memory: dict[str, Any] | None = None) -> dict[str, Any]:
    """An item with the fields a shopping item always has (older lists were saved without them)."""
    if checklist(kind):
        return item
    return {**item, "qty": int(item.get("qty") or 1), "pack": int(item.get("pack") or 1), "note": str(item.get("note") or ""), "cat": canon_aisle(item.get("cat"), names) or guess_category(item.get("text"), names, memory, item.get("ean"))}


def add_items(items: list[dict[str, Any]], texts: list[Any], new_id: Any, kind: str = SHOPPING, names: list[str] | None = None, memory: dict[str, Any] | None = None) -> tuple[list[dict[str, Any]], int]:
    """[items] with each of [texts] added unless an open item already says the same. Returns (items, how many were added).
    A text may carry a quantity and a note ("milk 2", "bread (seeded)"); an entry may also be a dict with text, qty, note and cat.
    An item that was bought or unavailable and is asked for again is reopened."""
    out = [dict(i) for i in items]
    added = 0
    for raw in texts:
        given = raw if isinstance(raw, dict) else {}
        if given.get("literal"):
            # A product name from a scan or a photo: kept as written, so a number in it ("... Treats 5") is not read as how many to buy.
            text, qty, note = clean_item(" ".join(str(given.get("text") or "").split()), kind), 1, ""
        else:
            text, qty, note = parse_item(given.get("text") if given else raw, kind)
        if given:
            qty = max(1, min(int(given.get("qty") or qty), 99))
            note = str(given.get("note") if given.get("note") is not None else note)[:60]
        if not text or len(out) >= MAX_ITEMS:
            continue
        same = next((i for i in out if norm(i["text"]) == norm(text)), None)
        if same is not None:
            if same["status"] != OPEN:
                same["status"] = OPEN
                same.pop("bought_at", None)
                if given.get("label") in LABELS:
                    same["label"] = given["label"]
                added += 1
            if not checklist(kind) and (qty > 1 or note):
                same["qty"] = qty if qty > 1 else same.get("qty", 1)
                same["note"] = note or same.get("note", "")
            continue
        entry: dict[str, Any] = {"id": new_id(), "text": text, "status": OPEN}
        if given.get("label") in LABELS and not checklist(kind):
            entry["label"] = given["label"]
        if checklist(kind):
            place, at = clean_place(given.get("place")), valid_at(given.get("at"))
            if place:
                entry["place"] = place
            if at:
                entry["at"] = at
        if not checklist(kind):
            cat = canon_aisle(given.get("cat"), names) or guess_category(text, names, memory, given.get("ean"))
            entry.update({"qty": qty, "note": note, "cat": cat})
            if given.get("pack") and int(given["pack"]) > 1:
                entry["pack"] = max(2, min(int(given["pack"]), 99))
            if given.get("ean"):
                entry["ean"] = str(given["ean"])[:14]
            if given.get("psize") in PACK_STATES:
                entry["psize"] = given["psize"]
            if given.get("photo"):
                entry["photo"] = str(given["photo"])[:60]
        out.append(entry)
        added += 1
    return out, added


def set_fields(items: list[dict[str, Any]], item_id: str, qty: Any = None, note: Any = None, cat: Any = None, pack: Any = None, got: Any = None, names: list[str] | None = None) -> list[dict[str, Any]]:
    """[items] with one item's quantity (how many to buy), pack size (how many in one pack, 1 = not a multipack), note or aisle changed."""
    if not any(i["id"] == item_id for i in items):
        raise KeyError(item_id)
    if cat is not None:
        cat = canon_aisle(cat, names)
        if cat is None:
            raise ValueError("Unknown aisle")
    out = []
    for i in items:
        if i["id"] != item_id:
            out.append(dict(i))
            continue
        j = dict(i)
        if any(v is not None for v in (qty, note, cat, pack)):
            j.pop("label", None)  # edited by hand: an ordinary item now
        if qty is not None:
            j["qty"] = max(1, min(int(qty), 99))
        if pack is not None:
            j["psize"] = "known"  # someone said what the pack is, so it is not asked again
            p = max(1, min(int(pack), 99))
            if p > 1:
                j["pack"] = p
            else:
                j.pop("pack", None)
        if note is not None:
            j["note"] = str(note)[:60]
        if cat is not None:
            j["cat"] = cat
        if qty is not None or got is not None:
            # How many are in the trolley so far (Shopping mode's stepper): never more than are needed, and nothing is stored for none.
            n = max(0, min(int(got if got is not None else j.get("got", 0)), j["qty"]))
            if n:
                j["got"] = n
            else:
                j.pop("got", None)
        out.append(j)
    return out


def set_status(items: list[dict[str, Any]], item_id: str, status: str, kind: str = SHOPPING) -> list[dict[str, Any]]:
    if status not in STATUSES or (checklist(kind) and status == UNAVAILABLE):
        raise ValueError(f"Unknown status: {status}")
    if not any(i["id"] == item_id for i in items):
        raise KeyError(item_id)
    target = next(i for i in items if i["id"] == item_id)
    if not checklist(kind):
        # Taking a part-bought item back out of the trolley puts all of it back on the list, and finding the missing part puts it in the trolley.
        if status == OPEN and target.get("orig"):
            return [
                {**{k: v for k, v in i.items() if k not in ("orig", "twin", "bought_at")}, "qty": target["orig"], "status": OPEN} if i["id"] == item_id else dict(i)
                for i in items if i["id"] != target.get("twin")
            ]
        if status == BOUGHT and target.get("twin_of") and any(i["id"] == target["twin_of"] for i in items):
            return [
                {**{k: v for k, v in i.items() if k not in ("orig", "twin")}, "qty": i["qty"] + target["qty"]} if i["id"] == target["twin_of"] else dict(i)
                for i in items if i["id"] != item_id
            ]
    return [{**{k: v for k, v in i.items() if not (status == OPEN and k == "got")}, "status": status} if i["id"] == item_id else dict(i) for i in items]


def split_item(items: list[dict[str, Any]], item_id: str, new_id: Any) -> tuple[list[dict[str, Any]], dict[str, Any] | None]:
    """Shopping mode's Confirm: what was put in the trolley (`got`, fewer than were needed) is bought, and the rest becomes a new unavailable item.
    Returns (items, the new item, or None when nothing was missing). The bought item remembers how many were wanted (`orig`) so taking it back out
    of the trolley restores them all."""
    target = next((i for i in items if i["id"] == item_id), None)
    if target is None:
        raise KeyError(item_id)
    got, need = int(target.get("got") or 0), int(target.get("qty") or 1)
    if got <= 0:
        return [dict(i) for i in items], None
    if got >= need:
        return [{**{k: v for k, v in i.items() if k != "got"}, "status": BOUGHT} if i["id"] == item_id else dict(i) for i in items], None
    rest = {k: v for k, v in target.items() if k not in ("got", "bought_at", "orig", "twin", "ean")}
    rest.update({"id": new_id(), "qty": need - got, "status": UNAVAILABLE, "twin_of": item_id})
    out = [
        {**{k: v for k, v in i.items() if k != "got"}, "qty": got, "status": BOUGHT, "orig": need, "twin": rest["id"]} if i["id"] == item_id else dict(i)
        for i in items
    ]
    out.append(rest)
    return out, rest


def rename_item(items: list[dict[str, Any]], item_id: str, text: Any, kind: str = SHOPPING) -> list[dict[str, Any]]:
    """[items] with one item's words changed (cleaned like a new one). An empty text is refused, as is a clash with another item."""
    clean = clean_item(text, kind)
    if not clean:
        raise ValueError("An item needs some words")
    if not any(i["id"] == item_id for i in items):
        raise KeyError(item_id)
    if any(i["id"] != item_id and norm(i["text"]) == norm(clean) for i in items):
        raise ValueError("Another item already says that")
    return [{**{k: v for k, v in i.items() if k != "label"}, "text": clean} if i["id"] == item_id else dict(i) for i in items]


def apply_product(items: list[dict[str, Any]], item_id: str, text: Any, ean: Any, pack: Any = None, kind: str = SHOPPING, aisle: str | None = None) -> list[dict[str, Any]]:
    """[items] with one item made to match a scanned product: its words, its barcode, its pack size (when the barcode says it is a multipack) and,
    when the house already knows this product's aisle, that aisle. It counts as edited, so its label goes. A clash with another item is refused."""
    clean = clean_item(" ".join(str(text or "").split()), kind)
    if not clean:
        raise ValueError("An item needs some words")
    if not any(i["id"] == item_id for i in items):
        raise KeyError(item_id)
    if any(i["id"] != item_id and norm(i["text"]) == norm(clean) for i in items):
        raise ValueError("Another item already says that")
    out = []
    for i in items:
        if i["id"] != item_id:
            out.append(dict(i))
            continue
        j = {k: v for k, v in i.items() if k != "label"}
        j["text"] = clean
        j["ean"] = str(ean)[:14]
        if pack is not None and int(pack) > 1:
            j["pack"] = max(2, min(int(pack), 99))
            j["psize"] = "known"
        if aisle:
            j["cat"] = aisle
        out.append(j)
    return out


def link_ean(items: list[dict[str, Any]], item_id: str, ean: Any) -> list[dict[str, Any]]:
    """[items] with one item's barcode set (its name and the rest stay as they are)."""
    if not any(i["id"] == item_id for i in items):
        raise KeyError(item_id)
    return [{**i, "ean": str(ean)[:14]} if i["id"] == item_id else dict(i) for i in items]


def counts(items: list[dict[str, Any]]) -> dict[str, int]:
    c = {OPEN: 0, BOUGHT: 0, UNAVAILABLE: 0}
    for i in items:
        c[i["status"]] = c.get(i["status"], 0) + 1
    c["total"] = len(items)
    return c


def is_done(items: list[dict[str, Any]]) -> bool:
    """A list is done when it has items and none is left open."""
    return bool(items) and all(i["status"] != OPEN for i in items)


def task_summary(name: str, items: list[dict[str, Any]], kind: str = SHOPPING) -> str:
    c = counts(items)
    word = "Steps" if kind == STEPS else "Shopping"
    base = f"{word}: {name}" if name and norm(name) != norm(word) else word
    return f"{base} ({c['total'] - c[OPEN]} of {c['total']})" if c["total"] else base


def task_description(list_id: str, items: list[dict[str, Any]], kind: str = SHOPPING) -> str:
    """The open items, one a line, then the marker the cards and app look for (with STEPS_WORD after it for a steps list)."""
    lines = [f"• {i['text']}" for i in items if i["status"] == OPEN][:20]
    return "\n".join([*lines, f"{MARKER}{list_id}{STEPS_WORD if kind == STEPS else ''}"])


def kind_of(lst: dict[str, Any]) -> str:
    kind = lst.get("kind")
    return kind if kind in (STEPS, PROJECT) else SHOPPING


def parse_marker(description: Any) -> str | None:
    """The shopping list id a task's description points at, if it does."""
    m = re.search(re.escape(MARKER) + r"([0-9a-f]{6,32})", str(description or ""))
    return m.group(1) if m else None


def missed_from(items: list[dict[str, Any]]) -> list[str]:
    return [i["text"] for i in items if i["status"] == UNAVAILABLE]


def merge_missed(missed: list[dict[str, Any]], texts: list[Any], list_name: str, today: str, limit: int = 60) -> list[dict[str, Any]]:
    """Add the unavailable items of a finished list to what is remembered, without repeats. A text may be a dict with `text` and `qty`
    (how many were missing); an item already remembered keeps the larger amount, never the two added together."""
    out = [dict(m) for m in missed]
    for t in texts:
        text = str(t.get("text") if isinstance(t, dict) else t)
        qty = max(1, min(int((t.get("qty") if isinstance(t, dict) else 1) or 1), 99))
        same = next((m for m in out if norm(m["text"]) == norm(text)), None)
        if same is None:
            out.append({"text": text, "list": list_name, "date": today, **({"qty": qty} if qty > 1 else {})})
        elif qty > int(same.get("qty") or 1):
            same["qty"] = qty
    return out[-limit:]


def missed_entries(items: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """The unavailable items of a list with how many of each were missing."""
    return [{"text": i["text"], "qty": int(i.get("qty") or 1)} for i in items if i["status"] == UNAVAILABLE]


def carry_over(items: list[dict[str, Any]], missed: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Open items asked for again after being missed keep the larger of the two amounts (1 short of 3, then 3 wanted, is 3 and not 4)."""
    want = {norm(m["text"]): int(m.get("qty") or 1) for m in missed}
    return [{**i, "qty": want[norm(i["text"])]} if i["status"] == OPEN and int(i.get("qty") or 1) < want.get(norm(i["text"]), 0) else dict(i) for i in items]


def finish_open(items: list[dict[str, Any]], drop: list[str]) -> list[dict[str, Any]]:
    """Shopping mode's Finish: the open items the person said are not wanted next week are removed (the others stay on the list)."""
    return [dict(i) for i in items if not (i["status"] == OPEN and i["id"] in drop)]


LABELS = ("frequent", "last", "missed")  # why an item is on the list, shown under its name: Frequently purchased, From last shop, Not available last time
MAX_FREQUENT = 6  # how many Frequently purchased items Clive keeps on the list at once


def finish_trip(items: list[dict[str, Any]]) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    """Finish: (what stays on the list, what was bought). The bought items leave the list (the next trip starts clear) and become the Last shop;
    what stays loses its label (why it was there was for that shop)."""
    kept = [{k: v for k, v in i.items() if k != "label"} for i in items if i["status"] != BOUGHT]
    bought = [{"text": i["text"], "cat": i.get("cat", ""), "qty": int(i.get("qty") or 1)} for i in items if i["status"] == BOUGHT]
    return kept, bought


def with_frequent(items: list[dict[str, Any]], due: list[dict[str, Any]], new_id: Any) -> tuple[list[dict[str, Any]], int]:
    """[items] with Clive's due suggestions added as Frequently purchased, so that at most MAX_FREQUENT of them are open. Returns (items, how many were added)."""
    room = MAX_FREQUENT - len([i for i in items if i["status"] == OPEN and i.get("label") == "frequent"])
    if room <= 0:
        return items, 0
    out = [dict(i) for i in items]
    added = 0
    on_list = {norm(i["text"]) for i in out if i["status"] == OPEN}
    for s in due:
        if added >= room or len(out) >= MAX_ITEMS or norm(s["text"]) in on_list:
            continue
        out.append({"id": new_id(), "text": s["text"], "status": OPEN, "qty": 1, "note": "", "cat": s.get("cat") or OTHER, "label": "frequent"})
        added += 1
    return out, added


def add_substitute(items: list[dict[str, Any]], text: Any, qty: Any, instead: Any, new_id: Any, ean: Any = None, names: list[str] | None = None, memory: dict[str, Any] | None = None, now: str = "") -> list[dict[str, Any]]:
    """[items] with what was bought instead of something that was not available: in the trolley (bought) with `instead` saying what it replaced.
    One already in the trolley gains the quantity."""
    clean = clean_item(" ".join(str(text or "").split()))
    if not clean:
        raise ValueError("A substitute needs some words")
    n = max(1, min(int(qty or 1), 99))
    out = [dict(i) for i in items]
    same = next((i for i in out if norm(i["text"]) == norm(clean) and i["status"] == BOUGHT), None)
    if same is not None:
        same["qty"] = min(99, int(same.get("qty") or 1) + n)
        same["instead"] = str(instead)[:80]
        return out
    out, _ = add_items(out, [{"text": clean, "literal": True, "qty": n, **({"ean": str(ean)} if ean else {})}], new_id, SHOPPING, names, memory)
    new = next(i for i in out if norm(i["text"]) == norm(clean))
    new.update({"status": BOUGHT, "bought_at": now, "qty": n, "instead": str(instead)[:80]})
    return out


def remember_swap(swaps: dict[str, Any], original: Any, text: Any, ean: Any, today: str, limit: int = 60) -> dict[str, Any]:
    """Clive remembers what was bought instead of an item that was not available (only ever offered, never swapped by himself)."""
    key = norm(original)
    sub = clean_item(" ".join(str(text or "").split()))
    if not key or not sub or norm(sub) == key:
        return dict(swaps)
    out = {k: v for k, v in swaps.items() if k != key}
    out[key] = {"original": clean_item(original)[:80], "text": sub, **({"ean": str(ean)[:14]} if ean else {}), "date": today}
    for old in sorted(out, key=lambda k: out[k].get("date", ""))[: max(0, len(out) - limit)]:
        del out[old]
    return out


def swap_offers(swaps: dict[str, Any], missed: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """The remembered swaps for items that are in Not available last time: [{"original", "text", "qty"}]."""
    out = []
    for m in missed:
        hit = swaps.get(norm(m["text"]))
        if hit:
            out.append({"original": m["text"], "text": hit["text"], "qty": int(m.get("qty") or 1), **({"ean": hit["ean"]} if hit.get("ean") else {})})
    return out


def drop_missed(missed: list[dict[str, Any]], texts: list[str]) -> list[dict[str, Any]]:
    """Forget items that are on a list again (or were bought)."""
    gone = {norm(t) for t in texts}
    return [dict(m) for m in missed if norm(m["text"]) not in gone]


def valid_date(value: Any) -> str:
    """YYYY-MM-DD or empty."""
    text = str(value or "").strip()[:10]
    try:
        return date.fromisoformat(text).isoformat() if text else ""
    except ValueError:
        return ""


def for_person(lists: list[dict[str, Any]], first: str) -> list[dict[str, Any]]:
    """Open (not finished) lists the person is on, soonest date first, undated last."""
    mine = [l for l in lists if first in l["people"] and not l.get("done")]
    return sorted(mine, key=lambda l: (l["date"] == "", l["date"], l["created"]))


def pick_list(lists: list[dict[str, Any]], first: str) -> dict[str, Any] | None:
    """Where shared items go by default: the person's soonest open shopping list (never a steps list)."""
    mine = [l for l in for_person(lists, first) if kind_of(l) == SHOPPING]
    return mine[0] if mine else None


def due_today(lists: list[dict[str, Any]], today: str) -> list[dict[str, Any]]:
    return [l for l in lists if l["date"] == today and not l.get("done") and kind_of(l) != PROJECT]


def is_shop_zone(zone_name: str, list_places: set[str], zone_entity: str) -> bool:
    """Whether a zone is somewhere to shop: one a list says it will be bought at, or named like a shop."""
    if zone_entity in list_places:
        return True
    n = norm(zone_name)
    return any(w in n for w in SHOP_WORDS)


MAX_PLACES = 5
NEAR_METRES = 150  # how close counts as "at the shop"


def clean_place(raw: Any) -> dict[str, Any] | None:
    """A place from a map search ({name, address, lat, lon}), checked, or None if it isn't one."""
    if not isinstance(raw, dict):
        return None
    try:
        lat, lon = float(raw.get("lat")), float(raw.get("lon"))
    except (TypeError, ValueError):
        return None
    if not (-90 <= lat <= 90 and -180 <= lon <= 180) or (lat == 0 and lon == 0):
        return None
    name = " ".join(str(raw.get("name") or "").split())[:80]
    address = " ".join(str(raw.get("address") or "").split())[:160]
    return {"name": name or address or "Shop", "address": address, "lat": round(lat, 6), "lon": round(lon, 6)}


def clean_places(raw: Any) -> list[dict[str, Any]]:
    """Up to MAX_PLACES checked places, without repeats."""
    out: list[dict[str, Any]] = []
    for item in raw or []:
        p = clean_place(item)
        if p and not any(abs(p["lat"] - q["lat"]) < 1e-5 and abs(p["lon"] - q["lon"]) < 1e-5 for q in out):
            out.append(p)
    return out[:MAX_PLACES]


def valid_time(value: Any) -> str:
    """HH:MM or empty."""
    m = re.fullmatch(r"\s*([01]?\d|2[0-3]):([0-5]\d)\s*", str(value or ""))
    return f"{int(m.group(1)):02d}:{m.group(2)}" if m else ""


def distance_m(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    """Metres between two points on the earth (haversine)."""
    r = 6371000.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp, dl = p2 - p1, math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(a))


def near_place(places: list[dict[str, Any]], lat: Any, lon: Any, metres: float = NEAR_METRES) -> dict[str, Any] | None:
    """The first place within [metres] of a position, or None (also when the position is unknown)."""
    try:
        la, lo = float(lat), float(lon)
    except (TypeError, ValueError):
        return None
    return next((p for p in places if distance_m(la, lo, p["lat"], p["lon"]) <= metres), None)


def maps_url(place: dict[str, Any]) -> str:
    """A Google Maps link that starts directions to the place."""
    return f"https://www.google.com/maps/dir/?api=1&destination={place['lat']},{place['lon']}"


def list_line(l: dict[str, Any]) -> str:
    c = counts(l["items"])
    if kind_of(l) == STEPS:
        return f"{l['name'] or 'Steps'} ({c[OPEN]} to do)"
    return f"{l['name'] or 'Shopping'} ({c[OPEN]} to get)"


def has_left_shop(now: dict[str, Any] | None, person: str | None, old_state: str, new_state: str) -> bool:
    """Whether [person] has just walked out of the shop the house says they are in (a zone state to home or away)."""
    if not now or person is None or now.get("person") != person:
        return False
    return old_state == now.get("place") and new_state in ("not_home", "home")


def arrival_message(place: str, mine: list[dict[str, Any]], missed: list[dict[str, Any]]) -> tuple[str, str] | None:
    """(title, message) for arriving at a shop, or None when there is nothing to say."""
    open_lists = [l for l in mine if counts(l["items"])[OPEN]]
    if open_lists:
        names = ", ".join(list_line(l) for l in open_lists[:3])
        if all(kind_of(l) == STEPS for l in open_lists):
            return f"At {place}: steps to do", f"{names}."
        return f"At {place}: shopping list", f"{names}."
    if missed:
        texts = ", ".join(m["text"] for m in missed[:8]) + (" …" if len(missed) > 8 else "")
        return f"At {place}: not available last time", f"You couldn't get: {texts}."
    return None



# ---- what people buy, and when ---------------------------------------------------

MAX_HISTORY = 400
MIN_BUYS = 3  # how many times an item must have been bought before it is suggested


def record_bought(history: dict[str, Any], text: str, cat: str, today: str) -> dict[str, Any]:
    """[history] with one purchase of [text] recorded on [today] (a date): the item's usual aisle and the last dozen days it was bought."""
    key = norm(text)
    if not key:
        return history
    out = {k: dict(v) for k, v in history.items()}
    entry = out.get(key) or {"text": text, "cat": cat, "dates": []}
    entry["text"], entry["cat"] = text, cat or entry.get("cat", OTHER)
    if not entry["dates"] or entry["dates"][-1] != today:
        entry["dates"] = [*entry["dates"], today][-12:]
    out[key] = entry
    if len(out) > MAX_HISTORY:
        oldest = sorted(out, key=lambda k: out[k]["dates"][-1])[: len(out) - MAX_HISTORY]
        for k in oldest:
            out.pop(k, None)
    return out


def _gaps(dates: list[str]) -> list[int]:
    days = [date.fromisoformat(d) for d in dates]
    return [(b - a).days for a, b in zip(days, days[1:]) if (b - a).days > 0]


def usual_gap(dates: list[str]) -> int | None:
    """The usual number of days between purchases (the middle gap), or None when there is too little to say."""
    gaps = sorted(_gaps(dates))
    return gaps[len(gaps) // 2] if len(dates) >= MIN_BUYS and gaps else None


def reason_for(gap: int) -> str:
    if 5 <= gap <= 9:
        return "most weeks"
    if gap >= 10:
        weeks = round(gap / 7)
        return f"every {weeks} weeks"
    return f"every {gap} days"


def suggestions(history: dict[str, Any], today: str, open_texts: list[str], dismissed: dict[str, str], limit: int = 6) -> list[dict[str, Any]]:
    """Things usually bought that are due again and not already on the list, most overdue first, each with its aisle and why.
    Something dismissed stays out until the date kept for it."""
    here = date.fromisoformat(today)
    on_list = {norm(t) for t in open_texts}
    out = []
    for key, entry in history.items():
        if key in on_list or dismissed.get(key, "") > today:
            continue
        gap = usual_gap(entry["dates"])
        if gap is None:
            continue
        since = (here - date.fromisoformat(entry["dates"][-1])).days
        if since < max(1, round(gap * 0.8)):
            continue
        out.append({"text": entry["text"], "cat": entry.get("cat", OTHER), "reason": reason_for(gap), "overdue": since - gap})
    out.sort(key=lambda s: -s["overdue"])
    return out[:limit]


def dismissed_until(today: str, weeks: int = 4) -> str:
    return (date.fromisoformat(today) + timedelta(weeks=weeks)).isoformat()


def clear_old_bought(items: list[dict[str, Any]], now_iso: str, hours: int = 24) -> list[dict[str, Any]]:
    """The main list's items without those bought more than [hours] ago (an item bought with no time kept is left)."""
    from datetime import datetime

    cutoff = datetime.fromisoformat(now_iso) - timedelta(hours=hours)
    keep = []
    for i in items:
        stamp = i.get("bought_at")
        if i["status"] == BOUGHT and stamp and datetime.fromisoformat(stamp) < cutoff:
            continue
        keep.append(i)
    return keep



# ---- the usual shop, and Clive offering it ------------------------------------------------

MAX_HABITS = 12
MIN_SHOPS = 3  # visits to the same shop on the same weekday before it counts as a habit
OFFER_FROM = dtime(18, 0)  # the evening before, from this time
OFFER_NAME = "Weekly grocery shop"
DAYS = ("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")


def round_time(hhmm: str) -> str:
    """A time of day to the nearest half hour ("10:07" is "10:00", "10:20" is "10:30")."""
    h, m = int(hhmm[:2]), int(hhmm[3:5])
    total = round((h * 60 + m) / 30) * 30
    return f"{(total // 60) % 24:02d}:{total % 60:02d}"


def record_shop(habits: list[dict[str, Any]], day: str, hhmm: str, place: str, lat: Any = None, lon: Any = None) -> list[dict[str, Any]]:
    """[habits] with a visit to a shop on [day] (a date) at [hhmm] noted; one a day, the last dozen kept."""
    if any(h["date"] == day for h in habits):
        return [dict(h) for h in habits]
    entry: dict[str, Any] = {"date": day, "dow": date.fromisoformat(day).weekday(), "time": round_time(hhmm), "place": place}
    if lat is not None and lon is not None:
        entry.update({"lat": lat, "lon": lon})
    return [*[dict(h) for h in habits], entry][-MAX_HABITS:]


def usual_shop(habits: list[dict[str, Any]]) -> dict[str, Any] | None:
    """The weekday, time and shop that come up most (at least MIN_SHOPS times together), or None."""
    groups: dict[tuple[int, str], list[dict[str, Any]]] = {}
    for h in habits:
        groups.setdefault((h["dow"], h.get("place", "")), []).append(h)
    if not groups:
        return None
    (dow, place), found = max(groups.items(), key=lambda kv: (len(kv[1]), kv[1][-1]["date"]))
    if len(found) < MIN_SHOPS:
        return None
    times = sorted(h["time"] for h in found)
    last = found[-1]
    out = {"dow": dow, "time": times[len(times) // 2], "place": place}
    if last.get("lat") is not None and last.get("lon") is not None:
        out.update({"lat": last["lat"], "lon": last["lon"]})
    return out


def offer_for(usual: dict[str, Any] | None, now: datetime, trip_dates: set[str], open_items: int, dismissed_for: str = "") -> dict[str, Any] | None:
    """The weekly shop Clive offers to make a trip for: the next time the usual weekday and time come round, offered from 18:00 the day
    before. Nothing when there is no habit yet, nothing to buy, a trip already on that date, or it was turned down for that date."""
    if usual is None or open_items <= 0:
        return None
    hh, mm = int(usual["time"][:2]), int(usual["time"][3:5])
    target = now.date() + timedelta(days=(usual["dow"] - now.weekday()) % 7)
    if datetime.combine(target, dtime(hh, mm)) < now:
        target += timedelta(days=7)
    iso = target.isoformat()
    if now < datetime.combine(target - timedelta(days=1), OFFER_FROM) or iso in trip_dates or dismissed_for == iso:
        return None
    out = {"name": OFFER_NAME, "date": iso, "time": usual["time"], "place": usual.get("place", ""), "day": DAYS[usual["dow"]]}
    if usual.get("lat") is not None and usual.get("lon") is not None:
        out.update({"lat": usual["lat"], "lon": usual["lon"]})
    return out


# ---- reminders on the steps of a steps list (decided 2026-12-12, Jamie; docs/STEP-REMINDERS.md) ----------------------------------

def valid_at(value: Any) -> str:
    """"YYYY-MM-DD HH:MM" or empty."""
    m = re.fullmatch(r"\s*(\d{4}-\d{2}-\d{2})[ T]([01]?\d|2[0-3]):([0-5]\d)\s*", str(value or ""))
    if not m:
        return ""
    try:
        date.fromisoformat(m.group(1))
    except ValueError:
        return ""
    return f"{m.group(1)} {int(m.group(2)):02d}:{m.group(3)}"


def current_steps(lst: dict[str, Any]) -> list[dict[str, Any]]:
    """The steps whose reminders may fire: on an In order list only the first one still open, otherwise every open step."""
    open_items = [i for i in lst["items"] if i["status"] == OPEN]
    return open_items[:1] if lst.get("ordered", True) else open_items


def step_places(lst: dict[str, Any]) -> list[dict[str, Any]]:
    """The places a steps list reminds at right now: the list's own, or (a list with a place per step) those of the current steps."""
    if not lst.get("per_step"):
        return list(lst["places"])
    return [i["place"] for i in current_steps(lst) if i.get("place")]


def steps_due_at(lst: dict[str, Any], stamp: str) -> list[dict[str, Any]]:
    """The current steps whose time is exactly [stamp] ("YYYY-MM-DD HH:MM")."""
    return [i for i in current_steps(lst) if i.get("at") == stamp]


def overdue_steps(lst: dict[str, Any], stamp: str) -> list[dict[str, Any]]:
    """Open steps that cannot be done yet (an earlier step is still open on an In order list) whose time has already passed."""
    if not lst.get("ordered", True) or not lst.get("per_step"):
        return []
    now_ids = {i["id"] for i in current_steps(lst)}
    return [i for i in lst["items"] if i["status"] == OPEN and i["id"] not in now_ids and i.get("at") and i["at"] < stamp]


def set_reminder(items: list[dict[str, Any]], item_id: str, place: Any, at: Any) -> list[dict[str, Any]]:
    """[items] with one step's place and time replaced (an empty place or time takes it away)."""
    if not any(i["id"] == item_id for i in items):
        raise KeyError(item_id)
    out = []
    for i in items:
        j = dict(i)
        if i["id"] == item_id:
            j.pop("place", None)
            j.pop("at", None)
            p, a = clean_place(place), valid_at(at)
            if p:
                j["place"] = p
            if a:
                j["at"] = a
        out.append(j)
    return out
