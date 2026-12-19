"""The Background setting, kept per person in the house (docs/BACKGROUNDS.md).

`church_drive/background/get` gives the signed-in person's setting (the defaults when they have none, or no person is linked to their login);
`church_drive/background/set` changes some of its fields. Apps, the Home Assistant dashboard and the Manager website all read it the same way.
"""

from __future__ import annotations

from typing import Any

import voluptuous as vol

from homeassistant.components import websocket_api
from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

import base64
import binascii

from .background_logic import DEFAULT, DESIGNS, clean, changed
from .const import DOMAIN

STORE_VERSION = 1
MAX_PHOTO_BYTES = 150_000  # the app sends a 256 px square JPEG (about 20 KB); anything bigger is refused


class Backgrounds:
    """Each person's choice, saved in .storage/church_drive.background."""

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, f"{DOMAIN}.background")
        self._people: dict[str, dict[str, Any]] = {}
        self._photo_store: Store = Store(hass, STORE_VERSION, f"{DOMAIN}.avatars")
        self._photos: dict[str, str] = {}

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        self._people = {p: clean(v) for p, v in (data.get("people") or {}).items() if isinstance(p, str)}
        await self.async_load_photos()

    async def async_load_photos(self) -> None:
        data = await self._photo_store.async_load() or {}
        self._photos = {p: v for p, v in (data.get("photos") or {}).items() if isinstance(p, str) and isinstance(v, str)}

    def photo(self, person: str) -> str:
        """The person's own photo as base64 JPEG, or "" when they have none."""
        return self._photos.get(person, "")

    async def async_set_photo(self, person: str, image: str) -> dict[str, Any]:
        """Keeps a photo (a base64 JPEG) and makes it the person's avatar."""
        try:
            raw = base64.b64decode(image, validate=True)
        except (binascii.Error, ValueError) as err:
            raise ValueError("the photo is not base64") from err
        if not raw.startswith(b"\xff\xd8"):
            raise ValueError("the photo is a JPEG")
        if len(raw) > MAX_PHOTO_BYTES:
            raise ValueError("the photo is too big")
        self._photos[person] = image
        await self._photo_store.async_save({"photos": self._photos})
        return await self.async_set(person, {"avatar": "upload"})

    def get(self, person: str) -> dict[str, Any]:
        return dict(self._people.get(person) or DEFAULT)

    async def async_set(self, person: str, patch: dict[str, Any]) -> dict[str, Any]:
        self._people[person] = changed(self._people.get(person) or DEFAULT, patch)
        await self._store.async_save({"people": self._people})
        return self.get(person)


def _person(hass: HomeAssistant, connection: Any) -> str:
    people = hass.data.get(DOMAIN, {}).get("people")
    user = connection.user.id if connection.user else None
    return people.person_for_user(user) if people is not None and user else ""


@websocket_api.websocket_command({vol.Required("type"): "church_drive/background/get"})
@websocket_api.async_response
async def ws_background_get(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
    service = hass.data.get(DOMAIN, {}).get("backgrounds")
    person = _person(hass, connection)
    setting = service.get(person) if service is not None and person else dict(DEFAULT)
    connection.send_result(msg["id"], {**setting, "person": person, "designs": list(DESIGNS)})


@websocket_api.websocket_command(
    {
        vol.Required("type"): "church_drive/background/set",
        vol.Optional("design"): str,
        vol.Optional("source"): str,
        vol.Optional("sample"): str,
        vol.Optional("colour"): vol.Coerce(float),
        vol.Optional("strength"): vol.Coerce(float),
        vol.Optional("level"): vol.Coerce(float),
        vol.Optional("walkthrough_seen"): bool,
        vol.Optional("avatar"): str,
    }
)
@websocket_api.async_response
async def ws_background_set(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
    service = hass.data.get(DOMAIN, {}).get("backgrounds")
    if service is None:
        connection.send_error(msg["id"], "not_ready", "Backgrounds aren't running")
        return
    person = _person(hass, connection)
    if not person:
        connection.send_error(msg["id"], "no_person", "Your login isn't linked to a person in the house")
        return
    try:
        setting = await service.async_set(person, msg)
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {**setting, "person": person, "designs": list(DESIGNS)})


@websocket_api.websocket_command({vol.Required("type"): "church_drive/avatar/get"})
@websocket_api.async_response
async def ws_avatar_get(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
    """The signed-in person's own photo (base64 JPEG), or "" when they have none."""
    service = hass.data.get(DOMAIN, {}).get("backgrounds")
    person = _person(hass, connection)
    connection.send_result(msg["id"], {"image": service.photo(person) if service is not None and person else ""})


@websocket_api.websocket_command({vol.Required("type"): "church_drive/avatar/set", vol.Required("image"): str})
@websocket_api.async_response
async def ws_avatar_set(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
    """Keeps the person's own photo and makes it their avatar."""
    service = hass.data.get(DOMAIN, {}).get("backgrounds")
    if service is None:
        connection.send_error(msg["id"], "not_ready", "Backgrounds aren't running")
        return
    person = _person(hass, connection)
    if not person:
        connection.send_error(msg["id"], "no_person", "Your login isn't linked to a person in the house")
        return
    try:
        setting = await service.async_set_photo(person, msg["image"])
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {**setting, "person": person, "designs": list(DESIGNS)})


COMMANDS = (ws_background_get, ws_background_set, ws_avatar_get, ws_avatar_set)
