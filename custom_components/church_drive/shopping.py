"""Shopping lists: a list is one task, with items you tick off as bought or unavailable.

Each list has a name, the people it is for, an optional date (and time) and optional places where it will
be bought: found with a Google Maps search, so any shop anywhere, kept with their coordinates. It shows on every person's to-do list as a single task ("Shopping: Weekly (3 of 8)", due on its
date) whose description carries a marker, so the cards and the phone app know to open the list instead
of a plain task. The task is ticked off when no item is left open. Items that were unavailable are
remembered and offered when the next list is made, and again if someone arrives at a shop without a list.
A finished list is deleted a day later, together with its tasks, so nothing piles up.

Ticking items off needs no extra to-do entity: lists are kept here and mirrored onto the to-do lists.
The rules are in shopping_logic.py.
"""

from __future__ import annotations

import logging
import uuid
from datetime import timedelta
from typing import Any, Callable

from homeassistant.const import EVENT_STATE_CHANGED
from homeassistant.core import Context, Event, HomeAssistant, callback
from homeassistant.helpers.dispatcher import async_dispatcher_send
from homeassistant.helpers.event import async_track_time_change
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from . import shopping_logic as sl
from .reminder_logic import arrived_in

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
SIGNAL_SHOPPING = "church_drive_shopping"
EVENT_SHOPPING = "church_drive_shopping_changed"
KEEP_DONE = timedelta(days=1)
AGAIN = timedelta(minutes=30)  # one prompt per person per shop per visit
PLACE_AGAIN = timedelta(hours=3)  # and per place a list names
LINK = "/dashboard-tasks/shopping"
HA_SHOPPING = "todo.shopping_list"


def _clean(value: Any, limit: int = 80) -> str:
    return " ".join(str(value or "").split())[:limit]


class Shopping:
    """The household's shopping lists, kept across restarts."""

    def __init__(self, hass: HomeAssistant, people: Any) -> None:
        self.hass = hass
        self._people = people
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.shopping")
        self._lists: list[dict[str, Any]] = []
        self._missed: list[dict[str, Any]] = []
        self._history: dict[str, Any] = {}  # what has been bought, and on which days (sl.record_bought)
        self._dismissed: dict[str, str] = {}  # suggestions turned down, until a date
        self._swaps: dict[str, Any] = {}  # what was bought instead of something not available (sl.remember_swap)
        self._now: dict[str, Any] = {}  # who is in a shop at the moment: {person, place, since}
        self._habits: list[dict[str, Any]] = []  # when and where the house shops (sl.record_shop)
        self._offer_dismissed = ""  # the date of the shop whose offer was turned down
        self._offer_told = ""  # the date of the shop the evening offer was sent for
        self._reminded = ""  # when the Thursday reminder was last sent (an ISO time)
        self._added_at = ""  # when something was last added to the main list (an ISO time)
        self._aisles: list[str] | None = None  # the aisles the house chose, in shop order (None = the usual ones)
        self._aisle_memory: dict[str, Any] = {}  # the aisle chosen for a product (sl.remember_aisle)
        self._last_shop: dict[str, Any] = {}  # what the last finished shop bought: {at, items: [{text, cat, qty}]}; kept until the next shop is finished
        self._unsub: list[Callable[[], None]] = []
        self._last: dict[tuple[str, str], Any] = {}

    # ---- life ------------------------------------------------------------

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        self._lists = list(data.get("lists", []))
        self._missed = list(data.get("missed", []))
        self._history = dict(data.get("history", {}))
        self._dismissed = dict(data.get("dismissed", {}))
        self._swaps = dict(data.get("swaps", {}))
        self._habits = list(data.get("habits", []))
        self._offer_dismissed = data.get("offer_dismissed", "")
        self._offer_told = data.get("offer_told", "")
        self._reminded = data.get("reminded", "")
        self._added_at = data.get("added_at", "")
        self._aisles = sl.aisle_list(data["aisles"]) if data.get("aisles") is not None else None
        self._aisle_memory = dict(data.get("aisle_memory", {}))
        self._last_shop = dict(data.get("last_shop") or {})
        changed = False
        if not any(l.get("main") for l in self._lists):
            self._lists.insert(0, self._new_main())
            changed = True
        if self._sync_main_people():
            changed = True
        for lst in self._lists:
            # Lists made when places were zones kept zone ids: turn them into places. Every list also gets a time.
            kept = self._places_valid(lst.get("places", []))
            if kept != lst.get("places") or "time" not in lst or "kind" not in lst:
                lst["places"] = kept
                lst.setdefault("time", "")
                lst.setdefault("kind", sl.SHOPPING)
                changed = True
        if changed:
            await self._async_save()
        self._unsub.append(self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._on_state))
        self.hass.async_create_task(self._async_import_main())
        self._unsub.append(async_track_time_change(self.hass, self._on_morning, hour=8, minute=0, second=0))
        self._unsub.append(async_track_time_change(self.hass, self._on_minute, second=0))
        self._unsub.append(async_track_time_change(self.hass, self._on_housekeeping, minute=15, second=0))
        self._unsub.append(async_track_time_change(self.hass, self._on_evening, hour=18, minute=5, second=0))
        self._unsub.append(async_track_time_change(self.hass, self._on_shopping_days, hour=18, minute=0, second=0))
        await self._async_purge()

    @callback
    def async_stop(self) -> None:
        for unsub in self._unsub:
            unsub()
        self._unsub.clear()

    async def _async_save(self) -> None:
        await self._store.async_save(
            {"lists": self._lists, "missed": self._missed, "history": self._history, "dismissed": self._dismissed,
             "habits": self._habits, "offer_dismissed": self._offer_dismissed, "offer_told": self._offer_told, "reminded": self._reminded, "added_at": self._added_at,
             "aisles": self._aisles, "aisle_memory": self._aisle_memory, "last_shop": self._last_shop, "swaps": self._swaps}
        )

    def _changed(self, context: Context | None = None) -> None:
        async_dispatcher_send(self.hass, SIGNAL_SHOPPING)
        self.hass.bus.async_fire(EVENT_SHOPPING, {"open": len([l for l in self._lists if not l["done"]])}, context=context)

    # ---- reading ---------------------------------------------------------

    def _new_main(self) -> dict[str, Any]:
        """The shopping list that is always there: shared by everyone, never finished, with no task on anyone's to-do list."""
        return {
            "id": uuid.uuid4().hex[:12], "kind": sl.SHOPPING, "main": True, "name": "Shopping", "people": self._firsts(), "date": "", "time": "",
            "places": [], "items": [], "created": dt_util.utcnow().isoformat(), "done": False, "done_at": "", "tasks": {},
        }

    def _sync_main_people(self) -> bool:
        """The main list is for everyone, including people added later. True when that changed it."""
        main = self.main()
        if main is None:
            return False
        everyone = self._firsts()
        if everyone and main["people"] != everyone:
            main["people"] = everyone
            return True
        return False

    def main(self) -> dict[str, Any] | None:
        return next((l for l in self._lists if l.get("main")), None)

    def _firsts(self) -> list[str]:
        return [p["first"] for p in self._people.people()] if self._people else []

    def firsts(self) -> list[str]:
        """First names of the people a list can be for."""
        return self._firsts()

    def _todo_of(self, first: str) -> str | None:
        return next((p["list"] for p in (self._people.people() if self._people else []) if p["first"] == first), None)

    def _find(self, list_id: str) -> dict[str, Any]:
        found = next((l for l in self._lists if l["id"] == list_id), None)
        if found is None:
            raise KeyError(list_id)
        return found

    def lists(self, first: str | None = None, kind: str | None = None) -> list[dict[str, Any]]:
        """Every list (or those a person is on, or of one kind), unfinished first, soonest date first."""
        self._sync_main_people()
        mine = [l for l in self._lists if (first is None or first in l["people"]) and (kind is None or sl.kind_of(l) == kind)]
        out = sorted(mine, key=lambda l: (not l.get("main"), l["done"], l["date"] == "", l["date"], l["created"]))
        return [self._public(l) for l in out]

    def missed(self) -> list[dict[str, Any]]:
        return [dict(m) for m in self._missed]

    def aisles(self) -> list[str]:
        """The aisles the house chose, in shop order (without the catch-all)."""
        return sl.aisle_list(self._aisles)

    def aisle_names(self) -> list[str]:
        """Every aisle an item can be in: the chosen ones, then the catch-all."""
        return sl.aisle_names(self._aisles)

    def remembered(self) -> list[dict[str, Any]]:
        """The products the house chose an aisle for: {key, text, cat, ean?}."""
        names = self.aisle_names()
        return [{"key": k, **v} for k, v in self._aisle_memory.items() if sl.canon_aisle(v.get("cat"), names)]

    async def async_set_aisles(self, aisles: list[Any], renames: dict[str, str] | None = None, context: Context | None = None) -> list[str]:
        """Choose the aisles (in shop order). [renames] says which old name became which new one, so their items follow; an item whose aisle
        is gone goes to the catch-all, and the choices remembered for a gone aisle are forgotten."""
        new = sl.aisle_list(aisles)
        low = {a.lower() for a in new}
        move = {sl.clean_aisle(o).lower(): sl.clean_aisle(n) for o, n in (renames or {}).items() if sl.clean_aisle(n).lower() in low}
        names = sl.aisle_names(new)
        for lst in self._lists:
            if sl.kind_of(lst) != sl.SHOPPING:
                continue
            for i in lst["items"]:
                cat = move.get(str(i.get("cat") or "").lower(), i.get("cat"))
                i["cat"] = sl.canon_aisle(cat, names) or sl.OTHER
        kept: dict[str, Any] = {}
        for k, v in self._aisle_memory.items():
            cat = sl.canon_aisle(move.get(str(v.get("cat") or "").lower(), v.get("cat")), names)
            if cat and cat != sl.OTHER:
                kept[k] = {**v, "cat": cat}
        self._aisle_memory = kept
        self._aisles = new
        await self._async_save()
        self._changed(context)
        return self.aisle_names()

    async def async_forget_aisle(self, key: str, context: Context | None = None) -> None:
        """The house no longer wants this product always put in the aisle it chose."""
        self._aisle_memory = sl.forget_aisle(self._aisle_memory, key)
        await self._async_save()
        self._changed(context)

    def default_for(self, first: str | None) -> dict[str, Any] | None:
        """Where shared and spoken items go unless a list is named: the main list, whoever is asking."""
        return self.main()

    def zones(self) -> list[dict[str, str]]:
        out = [{"zone": s.entity_id, "name": "Home" if s.entity_id == "zone.home" else s.name} for s in self.hass.states.async_all("zone")]
        return sorted(out, key=lambda z: z["name"].lower())

    # ---- changing --------------------------------------------------------

    def _people_valid(self, who: list[str]) -> list[str]:
        known = self._firsts()
        named = [w for w in dict.fromkeys(_clean(w) for w in who) if w]
        if any(n.lower() == "everyone" for n in named):
            return known
        return [k for k in known if k.lower() in {n.lower() for n in named}]

    def _places_valid(self, places: list[Any]) -> list[dict[str, Any]]:
        """Checked places from a map search. An old zone id becomes the place that zone is."""
        out = []
        for p in places or []:
            if isinstance(p, str):
                st = self.hass.states.get(p) if p.startswith("zone.") else None
                if st is None:
                    continue
                p = {"name": st.name, "lat": st.attributes.get("latitude"), "lon": st.attributes.get("longitude")}
            out.append(p)
        return sl.clean_places(out)

    @staticmethod
    def _when(lst: dict[str, Any], time: str | None) -> None:
        """Keep a list's time only while it has a date (a time of day means nothing without a day)."""
        lst["time"] = sl.valid_time(time) if lst.get("date") else ""

    @staticmethod
    def _due(lst: dict[str, Any]) -> dict[str, str]:
        """The to-do task's due: the date, or the date and time when the list has one."""
        if not lst["date"]:
            return {}
        if lst.get("time"):
            return {"due_datetime": f"{lst['date']} {lst['time']}:00"}
        return {"due_date": lst["date"]}

    async def async_create(
        self,
        name: str,
        people: list[str],
        date: str = "",
        places: list[Any] | None = None,
        items: list[str] | None = None,
        include_missed: bool = True,
        context: Context | None = None,
        time: str = "",
        kind: str = sl.SHOPPING,
        ordered: bool = True,
        per_step: bool = False,
    ) -> dict[str, Any]:
        """Make a list. Items that weren't available last time are added when [include_missed] (and returned in 'offered').
        A steps list is a checklist: it has no missed items."""
        kind = kind if kind in (sl.STEPS, sl.PROJECT) else sl.SHOPPING
        who = self._people_valid(people)
        if not who:
            raise ValueError("A list needs at least one person")
        offered = [m["text"] for m in self._missed] if include_missed and kind == sl.SHOPPING else []
        entries, _ = sl.add_items([], [*(items or []), *({"text": m["text"], "qty": m.get("qty", 1)} for m in self._missed if m["text"] in offered)], lambda: uuid.uuid4().hex[:8], kind, self.aisle_names(), self._aisle_memory)
        lst = {
            "id": uuid.uuid4().hex[:12],
            "kind": kind,
            "ordered": bool(ordered),
            "per_step": bool(per_step) and kind == sl.STEPS,
            "name": _clean(name),
            "people": who,
            "date": sl.valid_date(date),
            "places": self._places_valid(places or []),
            "items": entries,
            "created": dt_util.utcnow().isoformat(),
            "done": False,
            "done_at": "",
            "tasks": {},
        }
        self._when(lst, time)
        self._lists.append(lst)
        if offered:
            self._missed = sl.drop_missed(self._missed, offered)
        await self._async_after(lst, context)
        if offered:
            await self._async_notify(
                who, "Not available last time",
                f"{', '.join(offered[:8])} {'were' if len(offered) > 1 else 'was'} not available on your last shop. Added to {lst['name'] or 'the new list'}.",
                lst["id"], context,
            )
        return {"list": self._public(lst), "offered": offered}

    async def async_update(
        self, list_id: str, name: str | None, people: list[str] | None, date: str | None, places: list[Any] | None, context: Context | None = None,
        time: str | None = None, ordered: bool | None = None, per_step: bool | None = None,
    ) -> dict[str, Any]:
        lst = self._find(list_id)
        if name is not None:
            lst["name"] = _clean(name)
        if ordered is not None:
            lst["ordered"] = bool(ordered)
        if per_step is not None and sl.kind_of(lst) == sl.STEPS:
            lst["per_step"] = bool(per_step)
        if people is not None:
            who = self._people_valid(people)
            if not who:
                raise ValueError("A list needs at least one person")
            for first in set(lst["people"]) - set(who):
                await self._async_remove_task(lst, first, context)
            lst["people"] = who
        if date is not None:
            lst["date"] = sl.valid_date(date)
        if places is not None:
            lst["places"] = self._places_valid(places)
        self._when(lst, lst.get("time", "") if time is None else time)
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_step_reminder(self, list_id: str, item_id: str, place: Any, at: Any, context: Context | None = None) -> dict[str, Any]:
        """Set (or clear) the place and time one step reminds at."""
        lst = self._find(list_id)
        lst["items"] = sl.set_reminder(lst["items"], item_id, place, at)
        lst["overdue_ok"] = [i for i in lst.get("overdue_ok", []) if i != item_id]
        lst["asked"] = [i for i in lst.get("asked", []) if i != item_id]
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_overdue_ok(self, list_id: str, context: Context | None = None) -> dict[str, Any]:
        """Leave the reminders as they are: do not ask again about the steps that are overdue now."""
        lst = self._find(list_id)
        stamp = dt_util.now().strftime("%Y-%m-%d %H:%M")
        lst["overdue_ok"] = list({*lst.get("overdue_ok", []), *(i["id"] for i in sl.overdue_steps(lst, stamp))})
        await self._async_save()
        self._changed(context)
        return self._public(lst)

    async def async_add_items(self, list_id: str, texts: list[Any], context: Context | None = None) -> dict[str, Any]:
        lst = self._find(list_id)
        lst["items"], added = sl.add_items(lst["items"], texts, lambda: uuid.uuid4().hex[:8], sl.kind_of(lst), self.aisle_names(), self._aisle_memory)
        if sl.kind_of(lst) == sl.SHOPPING:
            lst["items"] = sl.carry_over(lst["items"], self._missed)
            self._missed = sl.drop_missed(self._missed, [i["text"] for i in lst["items"] if i["status"] == sl.OPEN])
            if added and lst.get("main"):
                self._added_at = dt_util.utcnow().isoformat()
        await self._async_after(lst, context)
        return {"list": self._public(lst), "added": added}

    async def async_set_item(self, list_id: str, item_id: str, status: str, context: Context | None = None) -> dict[str, Any]:
        lst = self._find(list_id)
        kind = sl.kind_of(lst)
        before = next((i for i in lst["items"] if i["id"] == item_id), {})
        lst["items"] = sl.set_status(lst["items"], item_id, status, kind)
        if status == sl.OPEN and before.get("orig"):
            self._missed = sl.drop_missed(self._missed, [before["text"]])
        if kind == sl.SHOPPING:
            item = next(i for i in lst["items"] if i["id"] == item_id)
            if status == sl.BOUGHT:
                item["bought_at"] = dt_util.utcnow().isoformat()
                self._history = sl.record_bought(self._history, item["text"], item.get("cat") or sl.guess_category(item["text"], self.aisle_names(), self._aisle_memory, item.get("ean")), dt_util.now().date().isoformat())
            else:
                item.pop("bought_at", None)
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_set_item_fields(
        self, list_id: str, item_id: str, qty: Any = None, note: Any = None, cat: Any = None, context: Context | None = None, pack: Any = None, got: Any = None
    ) -> dict[str, Any]:
        """Change an item's quantity, pack size, note or aisle, or how many are in the trolley so far."""
        lst = self._find(list_id)
        lst["items"] = sl.set_fields(lst["items"], item_id, qty, note, cat, pack, got, self.aisle_names())
        if cat is not None:
            # The house chose this product's aisle: it goes there every time, on any list.
            item = next(i for i in lst["items"] if i["id"] == item_id)
            chosen = sl.canon_aisle(cat, self.aisle_names())
            if chosen and chosen != sl.guess_category(item["text"], self.aisle_names(), None, item.get("ean")):
                self._aisle_memory = sl.remember_aisle(self._aisle_memory, item["text"], item.get("ean"), chosen)
            else:
                self._aisle_memory = sl.forget_aisle(self._aisle_memory, sl.product_key(item["text"]))
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_apply_product(self, list_id: str, item_id: str, text: str, ean: str, pack: Any, context: Context | None = None) -> dict[str, Any]:
        """Make an item match a scanned product (see sl.apply_product)."""
        lst = self._find(list_id)
        aisle = sl.recall_aisle(self._aisle_memory, text, ean, self.aisle_names())
        lst["items"] = sl.apply_product(lst["items"], item_id, text, ean, pack, sl.kind_of(lst), aisle)
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_link_ean(self, list_id: str, item_id: str, ean: str, context: Context | None = None) -> dict[str, Any]:
        lst = self._find(list_id)
        lst["items"] = sl.link_ean(lst["items"], item_id, ean)
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_split_item(self, list_id: str, item_id: str, context: Context | None = None) -> dict[str, Any]:
        """Shopping mode's Confirm: what is in the trolley is bought, and what was missing is carried over (see sl.split_item)."""
        lst = self._find(list_id)
        lst["items"], rest = sl.split_item(lst["items"], item_id, lambda: uuid.uuid4().hex[:8])
        item = next((i for i in lst["items"] if i["id"] == item_id), None)
        if item is not None and item["status"] == sl.BOUGHT:
            item["bought_at"] = dt_util.utcnow().isoformat()
            self._history = sl.record_bought(self._history, item["text"], item.get("cat") or sl.guess_category(item["text"], self.aisle_names(), self._aisle_memory, item.get("ean")), dt_util.now().date().isoformat())
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_found(self, list_id: str, text: str, context: Context | None = None) -> dict[str, Any]:
        """The missing part of an item was found: it goes in the trolley (joining what was already bought of it)."""
        lst = self._find(list_id)
        entry = next((m for m in self._missed if sl.norm(m["text"]) == sl.norm(text)), None)
        if entry is None:
            raise KeyError(text)
        qty = int(entry.get("qty") or 1)
        self._missed = sl.drop_missed(self._missed, [entry["text"]])
        twin = next((i for i in lst["items"] if sl.norm(i["text"]) == sl.norm(entry["text"]) and i["status"] == sl.BOUGHT), None)
        if twin is not None:
            twin["qty"] = int(twin.get("qty") or 1) + qty
            for k in ("orig", "twin"):
                twin.pop(k, None)
        else:
            lst["items"], _ = sl.add_items(lst["items"], [{"text": entry["text"], "qty": qty}], lambda: uuid.uuid4().hex[:8], names=self.aisle_names(), memory=self._aisle_memory)
            new = next(i for i in lst["items"] if sl.norm(i["text"]) == sl.norm(entry["text"]))
            new["status"] = sl.BOUGHT
            new["bought_at"] = dt_util.utcnow().isoformat()
            self._history = sl.record_bought(self._history, new["text"], new.get("cat") or sl.guess_category(new["text"], self.aisle_names(), self._aisle_memory, new.get("ean")), dt_util.now().date().isoformat())
        await self._async_after(lst, context)
        return self._public(lst)

    def swap_offers(self) -> list[dict[str, Any]]:
        """What was bought instead last time, for the items now in Not available last time."""
        return sl.swap_offers(self._swaps, self._missed)

    async def async_substitute(self, list_id: str, original: str, text: str, qty: Any = 1, ean: Any = None, context: Context | None = None) -> dict[str, Any]:
        """Something was not available and something else was bought instead: it goes in the trolley saying what it replaced, and Clive remembers the swap.
        The original stays in Not available last time."""
        lst = self._find(list_id)
        today = dt_util.now().date().isoformat()
        lst["items"] = sl.add_substitute(lst["items"], text, qty, sl.clean_item(original), lambda: uuid.uuid4().hex[:8], ean, self.aisle_names(), self._aisle_memory, dt_util.utcnow().isoformat())
        new = next(i for i in lst["items"] if sl.norm(i["text"]) == sl.norm(sl.clean_item(text)))
        self._history = sl.record_bought(self._history, new["text"], new.get("cat") or sl.guess_category(new["text"], self.aisle_names(), self._aisle_memory, new.get("ean")), today)
        self._swaps = sl.remember_swap(self._swaps, original, new["text"], new.get("ean"), today)
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_use_substitute(self, list_id: str, original: str, context: Context | None = None) -> dict[str, Any]:
        """Next trip: the remembered substitute goes on the list in place of the missed original (one tap; Clive never does this by himself)."""
        lst = self._find(list_id)
        offer = next((o for o in self.swap_offers() if sl.norm(o["original"]) == sl.norm(original)), None)
        if offer is None:
            raise KeyError(original)
        self._missed = sl.drop_missed(self._missed, [offer["original"]])
        lst["items"], _ = sl.add_items(lst["items"], [{"text": offer["text"], "literal": True, "qty": offer["qty"], **({"ean": offer["ean"]} if offer.get("ean") else {})}], lambda: uuid.uuid4().hex[:8], sl.kind_of(lst), self.aisle_names(), self._aisle_memory)
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_finish(self, list_id: str, drop: list[str], context: Context | None = None) -> dict[str, Any]:
        """Shopping mode's Finish: part-done items are confirmed, and the open items the person does not want next week are removed."""
        lst = self._find(list_id)
        for item in [i for i in lst["items"] if i["status"] == sl.OPEN and 0 < int(i.get("got") or 0) < int(i.get("qty") or 1)]:
            lst["items"], _ = sl.split_item(lst["items"], item["id"], lambda: uuid.uuid4().hex[:8])
            done = next(i for i in lst["items"] if i["id"] == item["id"])
            done["bought_at"] = dt_util.utcnow().isoformat()
        lst["items"] = sl.finish_open(lst["items"], drop)
        if lst.get("main"):
            # The basket is cleared so the list is ready for the next trip; what was bought is the Last shop until the next shop is finished.
            lst["items"], bought = sl.finish_trip(lst["items"])
            if bought:
                self._last_shop = {"at": dt_util.utcnow().isoformat(), "items": bought}
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_rename_item(self, list_id: str, item_id: str, text: str, context: Context | None = None) -> dict[str, Any]:
        lst = self._find(list_id)
        lst["items"] = sl.rename_item(lst["items"], item_id, text, sl.kind_of(lst))
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_remove_item(self, list_id: str, item_id: str, context: Context | None = None) -> dict[str, Any]:
        lst = self._find(list_id)
        gone = next((i for i in lst["items"] if i["id"] == item_id), None)
        if gone is not None and gone.get("label") == "frequent" and lst.get("main"):
            # Clive added it and it was taken off again: he leaves it out for a few weeks.
            self._dismissed[sl.norm(gone["text"])] = sl.dismissed_until(dt_util.now().date().isoformat())
        lst["items"] = [i for i in lst["items"] if i["id"] != item_id]
        await self._async_after(lst, context)
        return self._public(lst)

    async def async_delete(self, list_id: str, context: Context | None = None) -> None:
        lst = self._find(list_id)
        if lst.get("main"):
            raise ValueError("The main shopping list is always there")
        for first in list(lst["tasks"]):
            await self._async_remove_task(lst, first, context)
        self._lists.remove(lst)
        await self._async_save()
        self._changed(context)

    async def async_import_ha(self, people: list[str], name: str = "Shopping", context: Context | None = None) -> dict[str, Any]:
        """Move the open items of Home Assistant's own shopping list onto a new list here."""
        result = await self.hass.services.async_call(
            "todo", "get_items", {"entity_id": HA_SHOPPING, "status": ["needs_action"]}, blocking=True, return_response=True, context=context
        )
        found = ((result or {}).get(HA_SHOPPING) or {}).get("items") or []
        made = await self.async_create(name, people, items=[i["summary"] for i in found], include_missed=False, context=context)
        for i in found:
            await self.hass.services.async_call("todo", "remove_item", {"entity_id": HA_SHOPPING, "item": i["uid"]}, blocking=True, context=context)
        return made

    def _public(self, lst: dict[str, Any]) -> dict[str, Any]:
        kind = sl.kind_of(lst)
        names = self.aisle_names()
        out = {**lst, "items": [sl.with_defaults(i, kind, names, self._aisle_memory) for i in lst["items"]], "counts": sl.counts(lst["items"])}
        stamp = dt_util.now().strftime("%Y-%m-%d %H:%M")
        out["overdue"] = [i["id"] for i in sl.overdue_steps(lst, stamp) if i["id"] not in lst.get("overdue_ok", [])]
        return out

    # ---- keeping the to-do tasks and the finished state in step -----------------

    async def _async_after(self, lst: dict[str, Any], context: Context | None) -> None:
        if lst.get("main"):
            # Never finished and not a task anywhere. What is not available goes straight to "not available last time".
            gone = [i for i in lst["items"] if i["status"] == sl.UNAVAILABLE]
            if gone:
                self._missed = sl.merge_missed(self._missed, sl.missed_entries(gone), lst["name"] or "Shopping", dt_util.now().date().isoformat())
                lst["items"] = [i for i in lst["items"] if i["status"] != sl.UNAVAILABLE]
            lst["done"] = False
            await self._async_save()
            self._changed(context)
            return
        was_done = lst["done"]
        lst["done"] = sl.is_done(lst["items"])
        if lst["done"] and not was_done:
            lst["done_at"] = dt_util.utcnow().isoformat()
            if sl.kind_of(lst) == sl.SHOPPING:
                self._missed = sl.merge_missed(self._missed, sl.missed_entries(lst["items"]), lst["name"] or "Shopping", dt_util.now().date().isoformat())
        elif was_done and not lst["done"]:
            lst["done_at"] = ""
        # A project has its own page in the apps; it is not a task on anyone's list.
        for first in ([] if sl.kind_of(lst) == sl.PROJECT else lst["people"]):
            try:
                await self._async_sync_task(lst, first, context)
            except Exception:  # noqa: BLE001 - the list is kept even if a to-do list can't be written
                _LOGGER.warning("Couldn't update %s's to-do task for the shopping list", first, exc_info=True)
        await self._async_save()
        self._changed(context)

    async def _async_find_uid(self, todo: str, list_id: str) -> str | None:
        result = await self.hass.services.async_call(
            "todo", "get_items", {"entity_id": todo}, blocking=True, return_response=True
        )
        for item in ((result or {}).get(todo) or {}).get("items") or []:
            if sl.parse_marker(item.get("description")) == list_id:
                return item.get("uid")
        return None

    async def _async_sync_task(self, lst: dict[str, Any], first: str, context: Context | None) -> None:
        todo = self._todo_of(first)
        if not todo or self.hass.states.get(todo) is None:
            return
        data: dict[str, Any] = {
            "entity_id": todo,
            "rename": sl.task_summary(lst["name"], lst["items"], sl.kind_of(lst)),
            "description": sl.task_description(lst["id"], lst["items"], sl.kind_of(lst)),
            "status": "completed" if lst["done"] else "needs_action",
        }
        data.update(self._due(lst))
        uid = lst["tasks"].get(first)
        if uid:
            data["item"] = uid
            try:
                await self.hass.services.async_call("todo", "update_item", data, blocking=True, context=context)
                return
            except Exception:  # noqa: BLE001 - deleted by hand: make it again below
                lst["tasks"].pop(first, None)
        add = {"entity_id": todo, "item": data["rename"], "description": data["description"]}
        add.update(self._due(lst))
        await self.hass.services.async_call("todo", "add_item", add, blocking=True, context=context)
        uid = await self._async_find_uid(todo, lst["id"])
        if uid:
            lst["tasks"][first] = uid
            if lst["done"]:
                await self.hass.services.async_call(
                    "todo", "update_item", {"entity_id": todo, "item": uid, "status": "completed"}, blocking=True, context=context
                )

    async def _async_remove_task(self, lst: dict[str, Any], first: str, context: Context | None) -> None:
        uid = lst["tasks"].pop(first, None)
        todo = self._todo_of(first)
        if not uid or not todo or self.hass.states.get(todo) is None:
            return
        try:
            await self.hass.services.async_call("todo", "remove_item", {"entity_id": todo, "item": uid}, blocking=True, context=context)
        except Exception:  # noqa: BLE001 - already gone
            _LOGGER.debug("Couldn't remove %s from %s", uid, todo, exc_info=True)

    async def _async_purge(self) -> None:
        """Delete lists finished more than a day ago, with their tasks."""
        cutoff = (dt_util.utcnow() - KEEP_DONE).isoformat()
        old = [l for l in self._lists if l["done"] and l["done_at"] and l["done_at"] < cutoff and sl.kind_of(l) != sl.PROJECT]
        for lst in old:
            for first in list(lst["tasks"]):
                await self._async_remove_task(lst, first, None)
            self._lists.remove(lst)
        if old:
            await self._async_save()
            self._changed()

    async def _on_housekeeping(self, _now: Any) -> None:
        main = self.main()
        changed = self._sync_main_people()
        if main is not None:
            kept = sl.clear_old_bought(main["items"], dt_util.utcnow().isoformat())
            if len(kept) != len(main["items"]):
                main["items"] = kept
                changed = True
            # What the house buys regularly and is due again goes on the list by itself, marked Frequently purchased.
            with_due, added = sl.with_frequent(main["items"], self.suggestions(), lambda: uuid.uuid4().hex[:8])
            if added:
                main["items"] = with_due
                changed = True
        if changed:
            await self._async_save()
            self._changed()
        await self._async_purge()

    # ---- what to suggest, and who is shopping ----------------------------------------

    def last_shop(self) -> dict[str, Any] | None:
        """What the last finished shop bought (until the next shop is finished), or None."""
        return self._last_shop if self._last_shop.get("items") else None

    def suggestions(self) -> list[dict[str, Any]]:
        """Things usually bought that are due again and not on the main list (Clive offers them)."""
        main = self.main()
        open_texts = [i["text"] for i in (main["items"] if main else []) if i["status"] == sl.OPEN]
        return sl.suggestions(self._history, dt_util.now().date().isoformat(), open_texts, self._dismissed)

    async def async_dismiss_suggestion(self, text: str, context: Context | None = None) -> None:
        """Stop suggesting an item for a few weeks."""
        key = sl.norm(text)
        if key:
            self._dismissed[key] = sl.dismissed_until(dt_util.now().date().isoformat())
            await self._async_save()
            self._changed(context)

    def shopping_now(self) -> dict[str, Any] | None:
        """Who is in a shop right now, and how many items are left on the main list (a stale entry, over three hours, is dropped)."""
        if not self._now:
            return None
        since = dt_util.parse_datetime(self._now.get("since", ""))
        if since is None or dt_util.utcnow() - since > timedelta(hours=3):
            self._now = {}
            return None
        main = self.main()
        left = len([i for i in (main["items"] if main else []) if i["status"] == sl.OPEN])
        return {**self._now, "left": left}

    async def async_set_now(self, first: str, on: bool, place: str = "", context: Context | None = None) -> dict[str, Any] | None:
        """Say someone has started (or finished) shopping, so the others see it on the list."""
        if on:
            self._now = {"person": first, "place": _clean(place), "since": dt_util.utcnow().isoformat()}
            self._note_shop(_clean(place))
        elif self._now.get("person") == first:
            self._now = {}
        self._changed(context)
        return self.shopping_now()

    def _note_shop(self, place: str, lat: Any = None, lon: Any = None) -> None:
        """Note a visit to a shop (today, now), so the usual day, time and shop can be learned."""
        now = dt_util.now()
        self._habits = sl.record_shop(self._habits, now.date().isoformat(), now.strftime("%H:%M"), place, lat, lon)
        self.hass.async_create_task(self._async_save())

    def offer(self) -> dict[str, Any] | None:
        """The weekly grocery shop Clive offers to make a trip for, or None (see sl.offer_for)."""
        main = self.main()
        open_items = len([i for i in (main["items"] if main else []) if i["status"] == sl.OPEN])
        trips = {l["date"] for l in self._lists if not l.get("main") and sl.kind_of(l) == sl.SHOPPING and not l["done"] and l["date"]}
        now = dt_util.now().replace(tzinfo=None)
        return sl.offer_for(sl.usual_shop(self._habits), now, trips, open_items, self._offer_dismissed)

    async def async_accept_offer(self, first: str, context: Context | None = None) -> dict[str, Any]:
        """Make the offered trip for [first]: the usual date, time and shop, with what is open on the main list moved onto it."""
        offer = self.offer()
        main = self.main()
        if offer is None or main is None:
            raise ValueError("There is nothing to offer right now")
        moving = [i for i in main["items"] if i["status"] == sl.OPEN]
        places = [{"name": offer["place"], "address": "", "lat": offer["lat"], "lon": offer["lon"]}] if offer["place"] and "lat" in offer else []
        made = await self.async_create(
            offer["name"], [first], offer["date"], places, [{"text": i["text"], "qty": i.get("qty", 1), "note": i.get("note", ""), "cat": i.get("cat")} for i in moving],
            include_missed=False, context=context, time=offer["time"],
        )
        main["items"] = [i for i in main["items"] if i not in moving]
        await self._async_after(main, context)
        return made

    async def async_dismiss_offer(self, context: Context | None = None) -> None:
        offer = self.offer()
        if offer is not None:
            self._offer_dismissed = offer["date"]
            await self._async_save()
            self._changed(context)

    async def _on_shopping_days(self, now: Any) -> None:
        """Thursday and Friday at 6pm: everyone is reminded to add to the main list. On Friday, when the weekly grocery shop is tomorrow, the
        reminder carries that offer (one notification, not two); otherwise it is skipped if something was added since Thursday's."""
        if self._people is None:
            return
        local = dt_util.as_local(now)
        main = self.main()
        n = len([i for i in (main["items"] if main else []) if i["status"] == sl.OPEN])
        link = f"{LINK}?list={main['id']}" if main else LINK
        try:
            if local.weekday() == 3:
                self._reminded = dt_util.utcnow().isoformat()
                await self._async_save()
                await self._people.async_notify("shopping_reminder", None, "Shopping this weekend", "Anything to add to the shopping list?", tag="shopping-reminder", link=link)
            elif local.weekday() == 4:
                offer = self.offer()
                if offer is not None and offer["date"] == (local.date() + timedelta(days=1)).isoformat() and self._offer_told != offer["date"]:
                    self._offer_told = offer["date"]
                    await self._async_save()
                    where = f" at {offer['place']}" if offer["place"] else ""
                    await self._people.async_notify(
                        "shopping_offer", None, "Last call for the shopping list",
                        f"{n} items so far. Anything missing? {offer['day']} {offer['time']}{where}: tap to make it a trip",
                        tag="shopping-offer", link="/dashboard-mobile/todo",
                    )
                elif not self._added_at or self._added_at <= self._reminded:
                    await self._people.async_notify("shopping_reminder", None, "Last call for the shopping list", f"{n} items so far. Anything missing?", tag="shopping-reminder", link=link)
        except Exception:  # noqa: BLE001 - a courtesy
            _LOGGER.debug("Couldn't send the shopping reminder", exc_info=True)

    async def _on_evening(self, _now: Any) -> None:
        """The evening before the usual shop: tell people the weekly grocery shop can be made a trip (once for each shop)."""
        offer = self.offer()
        if offer is None or offer["date"] != (dt_util.now().date() + timedelta(days=1)).isoformat() or self._offer_told == offer["date"]:
            return
        self._offer_told = offer["date"]
        await self._async_save()
        if self._people is None:
            return
        where = f" at {offer['place']}" if offer["place"] else ""
        try:
            await self._people.async_notify(
                "shopping_offer", None, "Weekly Grocery Shop", f"{offer['day']} {offer['time']}{where}: tap to make it a trip",
                tag="shopping-offer", link="/dashboard-mobile/todo",
            )
        except Exception:  # noqa: BLE001 - a courtesy
            _LOGGER.debug("Couldn't send the weekly grocery shop offer", exc_info=True)

    async def _async_import_main(self) -> None:
        """Move anything on Home Assistant's own shopping list (a voice assistant added it, say) onto the main list."""
        main = self.main()
        if main is None or self.hass.states.get(HA_SHOPPING) is None:
            return
        try:
            result = await self.hass.services.async_call(
                "todo", "get_items", {"entity_id": HA_SHOPPING, "status": ["needs_action"]}, blocking=True, return_response=True
            )
            found = ((result or {}).get(HA_SHOPPING) or {}).get("items") or []
            if not found:
                return
            await self.async_add_items(main["id"], [i["summary"] for i in found])
            for i in found:
                await self.hass.services.async_call("todo", "remove_item", {"entity_id": HA_SHOPPING, "item": i["uid"]}, blocking=True)
        except Exception:  # noqa: BLE001 - tried again at the next change
            _LOGGER.debug("Couldn't move Home Assistant's shopping list onto the main list", exc_info=True)

    # ---- reminding -------------------------------------------------------

    async def _async_notify(self, who: list[str], title: str, message: str, list_id: str, context: Context | None = None, tag: str = "", shop: bool = False) -> None:
        if self._people is None:
            return
        link = f"{LINK}?list={list_id}" if list_id else LINK
        if shop:
            main = self.main()
            link = f"{LINK}?list={list_id or (main['id'] if main else '')}&mode=shop"
        try:
            await self._people.async_notify(None, who, title, message, tag=tag or f"shopping-{list_id}", link=link, context=context)
        except Exception:  # noqa: BLE001 - a courtesy
            _LOGGER.debug("Couldn't send the shopping reminder", exc_info=True)

    async def _on_morning(self, _now: Any) -> None:
        """On a list's date, remind the people it is for."""
        today = dt_util.now().date().isoformat()
        for lst in sl.due_today(self._lists, today):
            if lst.get("time"):
                continue  # a list with a time reminds at that time instead
            c = sl.counts(lst["items"])
            steps = sl.kind_of(lst) == sl.STEPS
            await self._async_notify(
                lst["people"], "Steps today" if steps else "Shopping today",
                f"{lst['name'] or ('Steps' if steps else 'Shopping')}: {c[sl.OPEN]} to {'do' if steps else 'get'}.",
                lst["id"], tag=f"{'steps' if steps else 'shopping'}-day-{lst['id']}",
            )

    async def _on_minute(self, now: Any) -> None:
        """At a list's time on its date, remind the people it is for, naming the place when it has one."""
        local = dt_util.as_local(now)
        today, hm = local.date().isoformat(), local.strftime("%H:%M")
        stamp = f"{today} {hm}"
        for lst in self._lists:
            if lst["done"] or sl.kind_of(lst) != sl.STEPS or not lst.get("per_step"):
                continue
            # A step's own time: only when it is the step to do now (an In order list waits for the steps before it).
            for step in sl.steps_due_at(lst, stamp):
                where = f" at {step['place']['name']}" if step.get("place") else ""
                await self._async_notify(lst["people"], "Time for a step", f"{lst['name'] or 'Steps'}: {step['text']}{where}.", lst["id"], tag=f"steps-step-{step['id']}")
            # A later step's time has passed while an earlier one is not done: ask once if the reminders need changing.
            late = [i for i in sl.overdue_steps(lst, stamp) if i["id"] not in lst.get("asked", [])]
            if late:
                lst["asked"] = [*lst.get("asked", []), *(i["id"] for i in late)]
                await self._async_save()
                self._changed()
                names = ", ".join(f'"{i["text"]}"' for i in late[:3])
                await self._async_notify(
                    lst["people"], "A step is overdue", f"{lst['name'] or 'Steps'}: {names} {'is' if len(late) == 1 else 'are'} overdue and an earlier step is not done. Open the list to change the reminders.",
                    lst["id"], tag=f"steps-overdue-{lst['id']}",
                )
        for lst in self._lists:
            if lst["done"] or lst["date"] != today or lst.get("time") != hm or sl.kind_of(lst) == sl.PROJECT:
                continue
            where = f" at {lst['places'][0]['name']}" if lst["places"] else ""
            c = sl.counts(lst["items"])
            steps = sl.kind_of(lst) == sl.STEPS
            await self._async_notify(
                lst["people"], "Time for your steps" if steps else "Time to go shopping",
                f"{lst['name'] or ('Steps' if steps else 'Shopping')}{where}: {c[sl.OPEN]} to {'do' if steps else 'get'}.",
                lst["id"], tag=f"{'steps' if steps else 'shopping'}-time-{lst['id']}",
            )

    async def _async_guard(self, todo: str) -> None:
        """Re-open the shopping tasks on [todo] that were ticked while their list still has items to get."""
        try:
            result = await self.hass.services.async_call(
                "todo", "get_items", {"entity_id": todo, "status": ["completed"]}, blocking=True, return_response=True
            )
        except Exception:  # noqa: BLE001
            return
        ticked = {sl.parse_marker(i.get("description")) for i in ((result or {}).get(todo) or {}).get("items") or []}
        for lst in self._lists:
            if lst["done"] or lst["id"] not in ticked:
                continue
            for first in lst["people"]:
                if self._todo_of(first) == todo:
                    try:
                        await self._async_sync_task(lst, first, None)
                    except Exception:  # noqa: BLE001
                        _LOGGER.debug("Couldn't put %s's shopping task back", first, exc_info=True)

    @callback
    def _on_state(self, event: Event) -> None:
        new = event.data.get("new_state")
        old = event.data.get("old_state")
        if new is not None and new.entity_id == HA_SHOPPING:
            if new.state not in ("0", "unknown", "unavailable"):
                self.hass.async_create_task(self._async_import_main())
            return
        if new is not None and new.entity_id.startswith("todo."):
            # A shopping task is only finished by finishing its list: if someone ticks it, put it back.
            if any(not l["done"] and self._todo_of(f) == new.entity_id for l in self._lists for f in l["tasks"]):
                self.hass.async_create_task(self._async_guard(new.entity_id))
            return
        if new is None or not new.entity_id.startswith("person."):
            return
        self._check_near(old, new)
        if old is None or old.state in ("unknown", "unavailable") or old.state == new.state:
            return
        if self._now:
            # They have left the shop they were at: Shopping mode stops being offered on their account.
            first = next((p["first"] for p in (self._people.people() if self._people else []) if p["entity_id"] == new.entity_id), None)
            if sl.has_left_shop(self._now, first, old.state, new.state):
                self._now = {}
                self._changed()
        if new.state in ("not_home", "home", "unknown", "unavailable", ""):
            return
        self.hass.async_create_task(self._async_arrived(new.entity_id, new.state))

    def _check_near(self, old: Any, new: Any) -> None:
        """A phone has moved close to a place one of the person's lists will be bought at: bring that list up."""
        if not any(sl.step_places(l) and not l["done"] for l in self._lists):
            return
        accuracy = new.attributes.get("gps_accuracy")
        if isinstance(accuracy, (int, float)) and accuracy > 200:
            return  # a vague fix could put them anywhere
        first = next((p["first"] for p in (self._people.people() if self._people else []) if p["entity_id"] == new.entity_id), None)
        if first is None:
            return
        mine = sl.for_person(self._lists, first)
        if self._now.get("person") == first and any(p["name"] == self._now.get("place") for l in mine for p in l["places"]):
            if not any(sl.near_place(sl.step_places(l), new.attributes.get("latitude"), new.attributes.get("longitude")) for l in mine):
                self._now = {}  # they have moved away from the place Shopping mode was brought up for
                self._changed()
        for lst in mine:
            here = sl.step_places(lst)
            hit = sl.near_place(here, new.attributes.get("latitude"), new.attributes.get("longitude"))
            if hit is None:
                continue
            if old is not None and sl.near_place(here, old.attributes.get("latitude"), old.attributes.get("longitude")):
                continue  # they were already there
            key = (first, f"{lst['id']}|{hit['lat']},{hit['lon']}")
            now = dt_util.utcnow()
            seen = self._last.get(key)
            if seen and now - seen < PLACE_AGAIN:
                continue
            self._last[key] = now
            if sl.kind_of(lst) == sl.SHOPPING:  # a steps list with a place (a location reminder) is not a shop: no Shopping mode
                self._now = {"person": first, "place": hit["name"], "since": now.isoformat()}
                self._changed()
            if lst.get("per_step"):
                steps_here = [i["text"] for i in sl.current_steps(lst) if i.get("place") and sl.near_place([i["place"]], hit["lat"], hit["lon"])]
                said = (f"At {hit['name']}", f"{lst['name'] or 'Steps'}: {', '.join(steps_here)}.")
            else:
                said = sl.arrival_message(hit["name"], [lst], [])
            if said:
                self.hass.async_create_task(self._async_notify([first], said[0], said[1], lst["id"], tag=f"shopping-near-{lst['id']}", shop=True))

    async def _async_arrived(self, person_entity: str, state: str) -> None:
        first = next((p["first"] for p in (self._people.people() if self._people else []) if p["entity_id"] == person_entity), None)
        if first is None:
            return
        zone = next((z for z in self.hass.states.async_all("zone") if arrived_in(state, z.entity_id, z.name)), None)
        if zone is None:
            return
        # Zones named like a shop bring up lists with no place of their own; a list with places comes up near those instead.
        if not sl.is_shop_zone(zone.name, set(), zone.entity_id):
            return
        now = dt_util.utcnow()
        seen = self._last.get((first, zone.entity_id))
        if seen and now - seen < AGAIN:
            return
        self._last[(first, zone.entity_id)] = now
        mine = [l for l in sl.for_person(self._lists, first) if not l["places"] and sl.kind_of(l) == sl.SHOPPING]
        self._sync_main_people()
        main = self.main()
        if main is not None and any(i["status"] == sl.OPEN for i in main["items"]):
            self._now = {"person": first, "place": zone.name, "since": dt_util.utcnow().isoformat()}
            self._note_shop(zone.name, zone.attributes.get("latitude"), zone.attributes.get("longitude"))
            self._changed()
        said = sl.arrival_message(zone.name, mine, self._missed)
        if said is None:
            return
        await self._async_notify([first], said[0], said[1], mine[0]["id"] if mine else "", tag=f"shopping-at-{zone.entity_id}", shop=True)
