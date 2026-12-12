"""Snap to Shop: a barcode or a photo becomes an item on the right shopping list (rules in snap_logic.py, plan in docs/SNAP-TO-SHOP.md).

A barcode is looked up in the house's cache first, then in the online sources in order (Open Food Facts and its sister databases); the answer
is kept, so the house asks the internet once per product. A photo (a product, or a list or receipt) is read by whichever Home Assistant AI Task
entity is set, so the model can be changed without touching this code. Photos are kept in the media folder for a week and then deleted.
"""

from __future__ import annotations

import base64
import logging
import os
import uuid
from typing import Any, Callable

import aiohttp
from homeassistant.core import Context, HomeAssistant, callback
from homeassistant.helpers import entity_registry as er
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.event import async_track_time_change
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from . import shopping_logic as sl
from . import snap_logic as sn

_LOGGER = logging.getLogger(__name__)

STORE_KEY = "church_drive.snap"
FOLDER = "church_drive_snaps"
MAX_IMAGE = 6_000_000  # bytes of base64 from the app (it sends about 300 kB)
TIMEOUT = aiohttp.ClientTimeout(total=6)
# The barcode databases, tried in this order. They share one answer format, so they share one reader.
SOURCES = {
    "off": "https://world.openfoodfacts.org",
    "obf": "https://world.openbeautyfacts.org",
    "opff": "https://world.openpetfoodfacts.org",
    "opf": "https://world.openproductsfacts.org",
}
FIELDS = "product_name,product_name_en,product_name_uk,generic_name,brands,quantity"
AGENT = "ChurchDrive-SnapToShop (Home Assistant integration)"

STRUCTURE = {
    "items": {
        "description": "What was found, most certain first",
        "required": True,
        "selector": {
            "object": {
                "multiple": True,
                "fields": {
                    "name": {"required": True, "selector": {"text": {}}},
                    "brand": {"selector": {"text": {}}},
                    "size": {"selector": {"text": {}}},
                    "confidence": {"selector": {"number": {"min": 0, "max": 1, "step": 0.05}}},
                    "list": {"selector": {"text": {}}},
                    "list_confidence": {"selector": {"number": {"min": 0, "max": 1, "step": 0.05}}},
                    "pack": {"selector": {"number": {"min": 1, "max": 99, "step": 1}}},
                    "pack_confidence": {"selector": {"number": {"min": 0, "max": 1, "step": 0.05}}},
                },
            }
        },
    }
}

PRODUCT = """This is a photo of ONE product, taken in a UK home or shop. Name it the way it would be written on a shopping list: the brand and the
product, with the size if it is printed on it (for example "Hovis Soft White Bread 800 g"). If you cannot tell what it is, return no items.
Say how sure you are of the name (confidence, 0 to 1).
Also say which shopping list it belongs on, from these existing lists: {lists}. Everyday food and household goods belong on "{main}".
If it clearly belongs somewhere else, such as clothes, a toy or a present, give a short name for that kind of list (for example "Clothes" or
"Gifts"), using an existing list when one fits. Say how sure you are of that (list_confidence, 0 to 1).
Also say whether it is normally bought as a multipack: pack is how many are in the pack you can see or that this is usually sold in (8 for a
multipack of cans, 1 for something sold singly such as a box of cereal, a loaf or a jar), and pack_confidence how sure you are (0 to 1).{hints}"""

AUTO = """This is a photo taken in a UK home or shop. It is either ONE product (a pack, a bottle, an item of clothing...), or a shopping list
(handwritten or printed), or a till receipt. If it is one product, return just that product, named the way it would be written on a shopping list:
the brand and the product, with the size if it is printed on it (for example "Hovis Soft White Bread 800 g"). If it is a list or a receipt, read every
item that could be bought again, one per entry, in plain words ("semi-skimmed milk", not "SEMI SKIM 2L PM"), leaving out prices, totals, dates, the
shop's details, card or payment lines, bags and carrier charges. If you cannot tell what it is, return no items.
Say how sure you are of each (confidence, 0 to 1). For each item also say which shopping list it belongs on, from these existing lists: {lists}.
Everyday food and household goods belong on "{main}". If an item clearly belongs on another kind of list, such as clothes or presents, give a short
name for it, using an existing list when one fits, and how sure you are (list_confidence, 0 to 1).
Also say whether it is normally bought as a multipack: pack is how many are in the pack you can see or that this is usually sold in (8 for a
multipack of cans, 1 for something sold singly such as a box of cereal, a loaf or a jar), and pack_confidence how sure you are (0 to 1).{hints}"""

LIST = """This is a photo of a shopping list (handwritten or printed) or a till receipt from a UK shop. Read every item that could be bought
again, one per entry, in plain words ("semi-skimmed milk", not "SEMI SKIM 2L PM"). Leave out prices, totals, dates, the shop's details, card or
payment lines, bags and carrier charges. Say how sure you are of each (confidence, 0 to 1).
For each item also say which shopping list it belongs on, from these existing lists: {lists}. Everyday food and household goods belong on
"{main}". If an item clearly belongs on another kind of list, such as clothes or presents, give a short name for it, using an existing list when one
fits, and how sure you are (list_confidence, 0 to 1).
Also say whether it is normally bought as a multipack: pack is how many are in the pack you can see or that this is usually sold in (8 for a
multipack of cans, 1 for something sold singly such as a box of cereal, a loaf or a jar), and pack_confidence how sure you are (0 to 1).{hints}"""


class Snap:
    """The barcode cache, the sources, the model and the photo files."""

    def __init__(self, hass: HomeAssistant, shopping: Any) -> None:
        self.hass = hass
        self._shopping = shopping
        self._store: Store = Store(hass, 1, STORE_KEY)
        self._cache: dict[str, Any] = {}
        self._kinds: dict[str, int] = {}  # pack size learned for a kind of item ("pepsi max no sugar" -> 8, "weetabix" -> 1)
        self._pstate: dict[str, str] = {}  # whether the pack size of an item just read is known or not sure, until it is added (sl.PACK_STATES)
        self._guess: dict[str, int] = {}  # pack sizes guessed for the items of the last photo, until they are added
        self._settings: dict[str, Any] = {"sources": list(SOURCES), "ai_entity": "", "sure": sn.SURE, "keep_days": 7, "pack_sure": sn.MODEL_PACK_SURE}
        self._unsub: list[Callable[[], None]] = []

    # ---- life ------------------------------------------------------------

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        self._cache = dict(data.get("cache", {}))
        self._kinds = {k: int(v) for k, v in (data.get("kinds") or {}).items()}
        self._settings = {**self._settings, **{k: v for k, v in (data.get("settings") or {}).items() if k in self._settings}}
        self._unsub.append(async_track_time_change(self.hass, self._on_sweep, hour=3, minute=30, second=0))
        self.hass.async_create_task(self.async_sweep())

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsub:
            unsub()
        self._unsub.clear()

    async def _async_save(self) -> None:
        await self._store.async_save({"cache": self._cache, "kinds": self._kinds, "settings": self._settings})

    # ---- settings ----------------------------------------------------------

    def settings(self) -> dict[str, Any]:
        return {**self._settings, "available_sources": list(SOURCES), "cached": len(self._cache), "learned": len(self._kinds), "ai_entities": self._ai_entities()}

    async def async_set_settings(self, sources: list[str] | None = None, ai_entity: str | None = None, sure: float | None = None, keep_days: int | None = None, pack_sure: float | None = None) -> dict[str, Any]:
        if sources is not None:
            self._settings["sources"] = [s for s in sources if s in SOURCES]
        if ai_entity is not None:
            self._settings["ai_entity"] = ai_entity if ai_entity in self._ai_entities() else ""
        if sure is not None:
            self._settings["sure"] = max(0.3, min(0.95, float(sure)))
        if pack_sure is not None:
            self._settings["pack_sure"] = max(0.3, min(0.95, float(pack_sure)))
        if keep_days is not None and keep_days in sn.KEEP_CHOICES:
            self._settings["keep_days"] = keep_days
        await self._async_save()
        return self.settings()

    def _ai_entities(self) -> list[str]:
        reg = er.async_get(self.hass)
        return sorted(e.entity_id for e in reg.entities.values() if e.domain == "ai_task" and not e.disabled)

    def _ai_entity(self) -> str | None:
        chosen = self._settings.get("ai_entity")
        return chosen if chosen in self._ai_entities() else next(iter(self._ai_entities()), None)

    # ---- the lists ---------------------------------------------------------

    def _lists(self) -> list[dict[str, Any]]:
        return [{"id": l["id"], "name": l["name"]} for l in self._shopping.lists(kind=sl.SHOPPING) if not l.get("done")]

    def _main_id(self) -> str:
        main = self._shopping.main()
        return main["id"] if main else ""

    def _decide(self, item: dict[str, Any], usual: str = "") -> dict[str, Any]:
        return sn.route(item, self._lists(), self._main_id(), usual, float(self._settings.get("sure", sn.SURE)))

    # ---- a barcode ---------------------------------------------------------------

    async def _async_online(self, ean: str) -> dict[str, str] | None:
        session = async_get_clientsession(self.hass)
        for key in self._settings.get("sources", []):
            base = SOURCES.get(key)
            if not base:
                continue
            try:
                async with session.get(
                    f"{base}/api/v2/product/{ean}.json", params={"fields": FIELDS}, headers={"User-Agent": AGENT}, timeout=TIMEOUT
                ) as resp:
                    if resp.status != 200:
                        continue
                    found = sn.parse_off(await resp.json(content_type=None))
            except (aiohttp.ClientError, TimeoutError, ValueError):
                continue
            if found:
                return {**found, "source": key}
        return None

    async def _async_entry(self, ean: str) -> dict[str, Any] | None:
        """What the house knows of a barcode: its cache, then the online sources (kept, so the internet is asked once). None when nobody knows it."""
        entry = self._cache.get(ean)
        if entry is None:
            online = await self._async_online(ean)
            if online is None:
                return None
            entry = sn.make_entry(ean, online["name"], online["brand"], online["size"], online["source"], dt_util.now().date().isoformat())
            self._cache = sn.cache_put(self._cache, entry)
            await self._async_save()
        return entry

    async def async_barcode(self, code: str, context: Context | None = None) -> dict[str, Any]:
        """Look a barcode up and, when the list is clear, put the item on it. See _answer for the shapes."""
        ean = sn.valid_ean(code)
        if ean is None:
            return {"status": "invalid"}
        entry = await self._async_entry(ean)
        if entry is None:
            return {"status": "unknown", "ean": ean}
        item = {"name": sn.item_text(entry["name"], entry.get("brand")), "size": entry.get("size", ""), "pack": entry.get("pack", 1), "pack_fixed": bool(entry.get("pack_fixed"))}
        return await self._answer(item, entry.get("list", ""), ean, context)

    async def async_lookup(self, code: str) -> dict[str, Any]:
        """A scanned barcode's product, for an item already on a list (nothing is added): {"status": "found", ean, name, size, pack}, "unknown" or "invalid"."""
        ean = sn.valid_ean(code)
        if ean is None:
            return {"status": "invalid"}
        entry = await self._async_entry(ean)
        if entry is None:
            return {"status": "unknown", "ean": ean}
        return {"status": "found", "ean": ean, "name": sn.item_text(entry["name"], entry.get("brand")), "brand": entry.get("brand", ""), "size": entry.get("size", ""), "pack": int(entry.get("pack") or 1)}

    async def async_apply_scan(self, list_id: str, item_id: str, code: str, mode: str, context: Context | None = None) -> dict[str, Any]:
        """Use a scanned barcode on an item that is already on a list. "update" gives a typed item the product's name and details; "link" sets the
        barcode on an item that came from a photo and keeps that photo under the barcode (past the usual week), leaving the name as it is."""
        found = await self.async_lookup(code)
        if found["status"] != "found":
            return found
        ean = found["ean"]
        item = next((i for l in self._shopping.lists() if l["id"] == list_id for i in l["items"] if i["id"] == item_id), None)
        if item is None:
            raise KeyError(item_id)
        if mode == "link":
            await self._shopping.async_link_ean(list_id, item_id, ean, context)
            if item.get("photo"):
                self._cache = sn.cache_photo(self._cache, ean, item["photo"])
                await self._async_save()
        else:
            await self._shopping.async_apply_product(list_id, item_id, found["name"], ean, found["pack"], context)
        return {**found, "status": "applied", "mode": mode}

    async def _answer(self, item: dict[str, Any], usual: str, ean: str, context: Context | None, photo: str = "") -> dict[str, Any]:
        """{"status": "added", ...} when the list was clear, or {"status": "ask", "ask": "choose" | "make", ...} when the person decides."""
        route = self._decide(item, usual)
        pack = self._pack_of(item)
        state = self._pack_state(item)
        self._pstate[ean or sl.norm(item["name"])] = state
        base = {"item": item["name"], "size": item.get("size", ""), "pack": pack, "pack_state": state, "ean": ean, "lists": self._lists(), "suggested": item.get("list", "")}
        if "list" in route:
            return {**base, **await self.async_add(route["list"], None, [{"text": item["name"], "ean": ean, "pack": pack, "psize": state, **({"photo": photo} if photo else {})}], context), "status": "added"}
        return {**base, "status": "ask", **route}

    def _pack_state(self, item: dict[str, Any]) -> str:
        """"known" when the pack size is set for the barcode, read from its size, learned or guessed with confidence; "unsure" when the model saw a
        multipack but is not sure; "" when nothing says (the person is asked once)."""
        if item.get("pack_fixed") or int(item.get("pack") or 1) > 1 or sn.kind_pack(self._kinds, item.get("name")) is not None or item.get("size"):
            return "known"
        try:
            model = int(item.get("model_pack") or 1)
        except (TypeError, ValueError):
            model = 1
        if model > 1:
            return "known" if self._pack_of(item) > 1 else "unsure"
        return "known" if sn._conf(item.get("pack_confidence"), 0.0) >= float(self._settings.get("pack_sure", sn.MODEL_PACK_SURE)) else ""

    def _pack_of(self, item: dict[str, Any]) -> int:
        """The pack size to put on an item: set for its barcode, or read from its size, or learned for this kind of item, or the model's sure guess."""
        return sn.resolve_pack(item.get("pack"), bool(item.get("pack_fixed")), self._kinds, item.get("name"), item.get("model_pack"), item.get("pack_confidence"), float(self._settings.get("pack_sure", sn.MODEL_PACK_SURE)))

    # ---- a photo --------------------------------------------------------------------

    async def async_photo(self, image: str, mode: str, context: Context | None = None, ean: str = "") -> dict[str, Any]:
        """Read a product photo (one item, put on its list when clear) or a list or receipt photo (every item, for the person to tick)."""
        if mode not in sn.MODES or mode == "barcode" or not image or len(image) > MAX_IMAGE:
            raise ValueError("That photo can't be read")
        entity = self._ai_entity()
        if entity is None:
            raise ValueError("No AI Task entity is set up to read photos")
        raw = base64.b64decode(image.split(",")[-1], validate=False)
        name = sn.photo_name(dt_util.now().replace(tzinfo=None), uuid.uuid4().hex)
        await self.hass.async_add_executor_job(self._write, name, raw)
        lists = self._lists()
        prompt = {"product": PRODUCT, "list": LIST, "auto": AUTO}[mode].format(
            lists=", ".join(l["name"] for l in lists) or "Shopping", main=next((l["name"] for l in lists if l["id"] == self._main_id()), "Shopping"),
            hints=("\nThis house has told you before:\n" + sn.pack_hints(self._kinds)) if self._kinds else "",
        )
        result = await self.hass.services.async_call(
            "ai_task",
            "generate_data",
            {
                "task_name": "Church Drive snap", "instructions": prompt, "entity_id": entity, "structure": STRUCTURE,
                "attachments": [{"media_content_id": f"media-source://media_source/local/{FOLDER}/{name}", "media_content_type": "image/jpeg"}],
            },
            blocking=True,
            return_response=True,
            context=context,
        )
        found = sn.clean_found((result or {}).get("data"), mode)
        if not found:
            return {"status": "unreadable"}
        if mode == "product" or (mode == "auto" and len(found) == 1):
            # A photo taken for a barcode nobody knew: the house remembers what it saw under that barcode, so the next scan is instant.
            entry = sn.entry_from_photo(ean, found[0], dt_util.now().date().isoformat()) if mode == "product" else None
            key = entry["ean"] if entry else None
            if entry:
                self._cache = sn.cache_put(self._cache, entry)
                await self._async_save()
            return await self._answer({**found[0], "model_pack": found[0].get("pack"), "pack": 1}, "", key or "", context, name if mode == "product" else "")
        main = self._main_id()
        items = []
        for f in found:
            route = self._decide(f)
            guessed = {"name": f["name"], "model_pack": f.get("pack"), "pack_confidence": f.get("pack_confidence")}
            pack = self._pack_of(guessed)
            self._guess[sl.norm(f["name"])] = pack
            self._pstate[sl.norm(f["name"])] = self._pack_state(guessed)
            items.append({"name": f["name"], "size": f["size"], "confidence": f["confidence"], "pack": pack, **route, "on_list": self._on_list(f["name"], route.get("list", main))})
        return {"status": "found", "items": items, "lists": lists}

    async def async_read_image(self, image: str, instructions: str, structure: dict[str, Any], task_name: str, context: Context | None = None) -> dict[str, Any]:
        """Reads any photo with the AI Task entity that reads snaps (the bin calendar uses this): what the model found, as the structure says."""
        if not image or len(image) > MAX_IMAGE:
            raise ValueError("That photo can't be read")
        entity = self._ai_entity()
        if entity is None:
            raise ValueError("No AI Task entity is set up to read photos")
        raw = base64.b64decode(image.split(",")[-1], validate=False)
        name = sn.photo_name(dt_util.now().replace(tzinfo=None), uuid.uuid4().hex)
        await self.hass.async_add_executor_job(self._write, name, raw)
        result = await self.hass.services.async_call(
            "ai_task", "generate_data",
            {
                "task_name": task_name, "instructions": instructions, "entity_id": entity, "structure": structure,
                "attachments": [{"media_content_id": f"media-source://media_source/local/{FOLDER}/{name}", "media_content_type": "image/jpeg"}],
            },
            blocking=True, return_response=True, context=context,
        )
        return (result or {}).get("data") or {}

    def _on_list(self, text: str, list_id: str) -> bool:
        lst = next((l for l in self._shopping.lists() if l["id"] == list_id), None)
        return bool(lst) and any(sl.norm(i["text"]) == sl.norm(text) and i["status"] == sl.OPEN for i in lst["items"])

    # ---- adding ----------------------------------------------------------------------

    async def async_add(
        self, list_id: str | None, new_list: str | None, items: list[dict[str, Any]], context: Context | None = None
    ) -> dict[str, Any]:
        """Put [items] ({"text", optional "ean"}) on a list, making the list first when [new_list] is a name. The list is remembered for each
        barcode, so its next snap needs no guess. Returns the list, the new item ids (for Undo) and which items were already on it."""
        created = None
        if new_list:
            existing = sn.match_list(self._lists(), new_list)
            if existing:
                list_id = existing["id"]
            else:
                created = await self._shopping.async_create(new_list, self._shopping.firsts(), include_missed=False, context=context)
                list_id = created["id"]
        if not list_id:
            raise KeyError("list")
        before = {sl.norm(i["text"]): i for l in self._shopping.lists() if l["id"] == list_id for i in l["items"] if i["status"] == sl.OPEN}
        texts = [sl.clean_item(i.get("text")) for i in items]
        entries = []
        for i in items:
            pack = int(i.get("pack") or self._guess.pop(sl.norm(sl.clean_item(i.get("text"))), 0) or sn.kind_pack(self._kinds, i.get("text")) or 1)
            state = i.get("psize") or self._pstate.pop(i.get("ean") or "", "") or self._pstate.pop(sl.norm(sl.clean_item(i.get("text"))), "")
            entries.append({"text": i["text"], "literal": True, **({"photo": i["photo"]} if i.get("photo") else {}), **({"pack": pack} if pack > 1 else {}), **({"ean": i["ean"]} if i.get("ean") else {}), **({"psize": state} if state else {})})
        await self._shopping.async_add_items(list_id, entries, context)
        lst = next(l for l in self._shopping.lists() if l["id"] == list_id)
        ids, already = [], []
        for text in texts:
            now = next((i for i in lst["items"] if sl.norm(i["text"]) == sl.norm(text)), None)
            if now is None:
                continue
            (already if sl.norm(text) in before else ids).append(now["id"])
        remembered = False
        for i in items:
            ean = sn.valid_ean(i.get("ean"))
            if ean and ean in self._cache:
                self._cache = sn.remember_list(self._cache, ean, lst["name"])
                remembered = True
        if remembered:
            await self._async_save()
        return {"list": list_id, "list_name": lst["name"], "item_ids": ids, "already": already, "created": bool(created)}

    async def async_learn_pack(self, text: str, ean: Any, pack: Any) -> None:
        """Someone set the pack size of an item by hand (1 = bought singly): remember it for that barcode and for that kind of item."""
        self._kinds = sn.learn_kind(self._kinds, text, pack)
        key = sn.valid_ean(ean)
        if key:
            self._cache = sn.cache_pack(self._cache, key, pack)
        await self._async_save()

    async def async_fix(self, ean: str, name: str) -> dict[str, Any]:
        """Someone renamed what a barcode is (or named a barcode nobody online knew). It is kept as they said."""
        key = sn.valid_ean(ean)
        if key is None:
            raise ValueError("That isn't a barcode")
        self._cache = sn.cache_fix(self._cache, key, name, today=dt_util.now().date().isoformat())
        await self._async_save()
        return {"ean": key, "name": self._cache[key]["name"]}

    # ---- photos kept for a week ---------------------------------------------------------

    def _folder(self) -> str:
        media = (getattr(self.hass.config, "media_dirs", None) or {}).get("local") or self.hass.config.path("media")
        return os.path.join(media, FOLDER)

    def _write(self, name: str, raw: bytes) -> None:
        os.makedirs(self._folder(), exist_ok=True)
        with open(os.path.join(self._folder(), name), "wb") as fh:
            fh.write(raw)

    def _sweep(self, now: Any) -> int:
        try:
            names = os.listdir(self._folder())
        except OSError:
            return 0
        kept = sn.linked_photos(self._cache)  # a photo linked to a barcode is not thrown away with the rest
        gone = [n for n in sn.expired_photos(names, now.replace(tzinfo=None), sn.keep_for(self._settings.get("keep_days"))) if n not in kept]
        for n in gone:
            try:
                os.remove(os.path.join(self._folder(), n))
            except OSError:
                _LOGGER.debug("Couldn't delete the old snap photo %s", n)
        return len(gone)

    async def async_sweep(self) -> int:
        return await self.hass.async_add_executor_job(self._sweep, dt_util.now())

    async def _on_sweep(self, _now: Any) -> None:
        await self.async_sweep()
