"""Each TV's setup, kept in the house (tv_setup_logic.py; docs/TV-SETUP.md).

`church_drive/tv_setup/get` gives every TV's setup to any signed-in person (the Media card and the remote read it); `church_drive/tv_setup/set`
changes one TV's setup and is for administrators (the Admin app's setup sheet). Fields only ever get added.
"""

from __future__ import annotations

from typing import Any

import voluptuous as vol

from homeassistant.components import websocket_api
from homeassistant.const import EVENT_STATE_CHANGED
from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.helpers.storage import Store

from .const import DOMAIN
from .tv_setup_logic import MAX_TVS, changed, clean, remember

STORE_VERSION = 1


OFF_STATES = ("off", "unavailable", "unknown")


class TvSetups:
    """Saved in .storage/church_drive.tv_setup."""

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self._store: Store = Store(hass, STORE_VERSION, f"{DOMAIN}.tv_setup")
        self._tvs: dict[str, dict[str, Any]] = {}
        self._unsub: Any = None

    async def async_start(self) -> None:
        data = await self._store.async_load() or {}
        self._tvs = {k: clean(v) for k, v in (data.get("tvs") or {}).items() if isinstance(k, str) and k.startswith("media_player.")}
        # A TV forgets its inputs when it goes off, so keep them while it is on (the apps offer them on an off TV).
        self._unsub = self.hass.bus.async_listen(EVENT_STATE_CHANGED, self._on_state, event_filter=self._is_tv_event)
        for state in self.hass.states.async_all("media_player"):
            self._note(state)

    @callback
    def async_stop(self) -> None:
        if self._unsub is not None:
            self._unsub()
            self._unsub = None

    @staticmethod
    @callback
    def _is_tv_event(data: Any) -> bool:
        return str(data.get("entity_id", "")).startswith("media_player.")

    @callback
    def _on_state(self, event: Event) -> None:
        self._note(event.data.get("new_state"))

    @callback
    def _note(self, state: Any) -> None:
        if state is None or state.state in OFF_STATES or state.attributes.get("device_class") != "tv":
            return
        sources = state.attributes.get("source_list")
        if not isinstance(sources, list) or not sources:
            return
        new = remember(self._tvs.get(state.entity_id), sources, state.attributes.get("custom_labels"))
        if new == clean(self._tvs.get(state.entity_id)):
            return
        if state.entity_id not in self._tvs and len(self._tvs) >= MAX_TVS:
            return
        self._tvs[state.entity_id] = new
        self._store.async_delay_save(lambda: {"tvs": self._tvs}, 30)

    def all(self) -> dict[str, dict[str, Any]]:
        return {k: clean(v) for k, v in self._tvs.items()}

    async def async_set(self, entity_id: str, patch: dict[str, Any]) -> dict[str, Any]:
        if entity_id not in self._tvs and len(self._tvs) >= MAX_TVS:
            raise ValueError("Too many TVs are set up.")
        self._tvs[entity_id] = changed(self._tvs.get(entity_id), patch)
        await self._store.async_save({"tvs": self._tvs})
        return self._tvs[entity_id]


@websocket_api.websocket_command({vol.Required("type"): "church_drive/tv_setup/get"})
@websocket_api.async_response
async def ws_tv_setup_get(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
    service = hass.data.get(DOMAIN, {}).get("tv_setups")
    connection.send_result(msg["id"], {"tvs": service.all() if service is not None else {}})


@websocket_api.websocket_command(
    {
        vol.Required("type"): "church_drive/tv_setup/set",
        vol.Required("entity_id"): str,
        vol.Optional("streamer"): str,
        vol.Optional("inputs"): dict,
        vol.Optional("apps"): list,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_tv_setup_set(hass: HomeAssistant, connection: Any, msg: dict[str, Any]) -> None:
    service = hass.data.get(DOMAIN, {}).get("tv_setups")
    if service is None:
        connection.send_error(msg["id"], "not_ready", "TV setup isn't running")
        return
    if not msg["entity_id"].startswith("media_player."):
        connection.send_error(msg["id"], "invalid_format", "That is not a media player")
        return
    try:
        setup = await service.async_set(msg["entity_id"], msg)
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"entity_id": msg["entity_id"], **setup})


COMMANDS = (ws_tv_setup_get, ws_tv_setup_set)
