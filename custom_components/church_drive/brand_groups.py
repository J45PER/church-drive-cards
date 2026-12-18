"""Which group each brand icon sits in, as arranged in the Manager (Look, Brand icons).

The Custom Brand Icons pack groups itself by the brand an icon's name starts with. The Manager lets an icon be moved to another brand or to a new group; the
choices are kept here, in Home Assistant's storage, as `{icon name: group label}`. A group is nothing more than the icons that name it, so a group with none is
simply not there. Read with the pack's names (`church_drive/brand_icons`, `names: true`) as `assignments`; changed with `church_drive/manager/brand_group/set`.
"""

from __future__ import annotations

import re
from typing import Any

from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

STORE_VERSION = 1
STORE_KEY = "church_drive.brand_groups"
LABEL_RE = re.compile(r"^[A-Za-z0-9][A-Za-z0-9 &',.+-]{0,39}$")
# icon names in the pack are not all lower case or plain ASCII (ARD, TF1, Hydro-Québec), so letters of any case and any language are allowed, never spaces or anything else
NAME_RE = re.compile(r"^phu:\w[\w.-]{0,100}$")
MAX_ASSIGNED = 2000


def clean_label(label: Any) -> str | None:
    """The group label tidied (spaces squeezed), or None when it is not a usable name."""
    if not isinstance(label, str):
        return None
    text = " ".join(label.split())
    return text if LABEL_RE.match(text) else None


def valid_name(name: Any) -> bool:
    return isinstance(name, str) and bool(NAME_RE.match(name))


class BrandGroups:
    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, STORE_KEY)
        self.data: dict[str, str] = {}

    async def async_load(self) -> None:
        saved = await self._store.async_load() or {}
        self.data = {n: g for n, g in (saved.get("groups") or {}).items() if valid_name(n) and clean_label(g)}

    async def async_set(self, name: str, group: str | None) -> None:
        """Put [name] in [group]; None puts it back where its own name says."""
        if group is None:
            self.data.pop(name, None)
        else:
            if name not in self.data and len(self.data) >= MAX_ASSIGNED:
                raise ValueError("Too many icons have been moved.")
            self.data[name] = group
        await self._store.async_save({"groups": self.data})

    async def async_set_many(self, names: list[str], group: str | None) -> int:
        """Put every icon in [names] in [group] (None puts them all back) with one save; the number moved."""
        fresh = [n for n in dict.fromkeys(names) if n not in self.data]
        if group is not None and len(self.data) + len(fresh) > MAX_ASSIGNED:
            raise ValueError("Too many icons have been moved.")
        for n in dict.fromkeys(names):
            if group is None:
                self.data.pop(n, None)
            else:
                self.data[n] = group
        await self._store.async_save({"groups": self.data})
        return len(set(names))
