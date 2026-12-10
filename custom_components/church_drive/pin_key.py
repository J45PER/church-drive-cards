"""The key that locks the house PIN reminder.

The reminder (`input_text.house_pin_reminder`) is the house PIN encrypted by the Clive Admin app (AES-256-GCM) on the phone that set it. This key is
what any administrator's phone fetches to read it back. It lives in Home Assistant's own storage, never in an entity, so history, the logbook, Assist and
the entity list only ever show the encrypted text. Only an administrator can ask for it (`church_drive/pin/key`), and the app keeps it in memory just long
enough to decrypt. Anyone with the host's files and a backup has both halves; that is the cost of every administrator being able to see the PIN.
"""

from __future__ import annotations

import asyncio

from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

from .panel_logic import new_reminder_key, valid_reminder_key

STORE_KEY = "church_drive.pin_key"
_LOCK = asyncio.Lock()  # two first requests at once must not make two keys


async def async_get_key(hass: HomeAssistant) -> str:
    """The key, made the first time it is asked for and the same ever after."""
    store: Store[dict] = Store(hass, 1, STORE_KEY)
    async with _LOCK:
        data = await store.async_load()
        if isinstance(data, dict) and valid_reminder_key(data.get("key")):
            return data["key"]
        key = new_reminder_key()
        await store.async_save({"key": key})
        return key
