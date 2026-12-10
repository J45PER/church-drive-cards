"""A wall panel as a Home Assistant Assist satellite: idle, listening, processing, responding.

The panel's card reads this entity (config key `clive`) and moves Clive's mark from it. The panel reports what it is doing over the websocket
(`church_drive/panel/state`) because it listens on its own microphone; Home Assistant sets processing and responding itself when Clive answers a
question or announces something. `assist_satellite.announce` plays audio on the panel: the panel is sent the audio's address, never the words.
"""

from __future__ import annotations

from homeassistant.components.assist_satellite import (
    AssistSatelliteAnnouncement,
    AssistSatelliteConfiguration,
    AssistSatelliteEntity,
    AssistSatelliteEntityFeature,
)
from homeassistant.components.assist_satellite.entity import AssistSatelliteState
from homeassistant.components.assist_pipeline import PipelineEvent
from homeassistant.config_entries import ConfigEntry
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.dispatcher import async_dispatcher_connect
from homeassistant.helpers.entity_platform import AddEntitiesCallback

from .const import DOMAIN
from .panel_logic import clean_state
from .panels import SIGNAL_PANEL_ADDED, PanelManager, get_manager, panel_signal


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry, async_add_entities: AddEntitiesCallback) -> None:
    manager = get_manager(hass)
    if manager is None:
        return
    known: set[str] = set()

    @callback
    def add(panel_id: str) -> None:
        if panel_id not in known and manager.exists(panel_id):
            known.add(panel_id)
            async_add_entities([PanelSatellite(manager, panel_id)])

    for panel_id in manager.ids():
        add(panel_id)
    entry.async_on_unload(async_dispatcher_connect(hass, SIGNAL_PANEL_ADDED, add))


class PanelSatellite(AssistSatelliteEntity):
    _attr_has_entity_name = True
    _attr_name = None
    _attr_supported_features = AssistSatelliteEntityFeature.ANNOUNCE

    def __init__(self, manager: PanelManager, panel_id: str) -> None:
        self._manager = manager
        self._panel = panel_id
        self._attr_unique_id = f"{panel_id}_satellite"
        self._attr_device_info = manager.device_info(panel_id)

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, panel_signal(self._panel), self._changed))
        # The panel's state as it was (it may have been reported while this was loading).
        self._changed()

    @callback
    def _changed(self) -> None:
        if not self.hass or not self._manager.exists(self._panel):
            return
        state = clean_state(self._manager.state(self._panel))
        # While Clive is announcing, the announcement owns the state (it returns to idle when the audio has played).
        if state and not self._is_announcing:
            self._set_state(AssistSatelliteState(state))
        else:
            self.async_write_ha_state()

    @property
    def available(self) -> bool:
        return self._manager.exists(self._panel)

    @property
    def extra_state_attributes(self) -> dict[str, object]:
        return {"panel": self._panel, "paired": self._manager.paired(self._panel), "connected": self._manager.connected(self._panel)}

    @callback
    def on_pipeline_event(self, event: PipelineEvent) -> None:
        """Nothing to do: the panel runs its own listening and reports its state."""

    @callback
    def async_get_configuration(self) -> AssistSatelliteConfiguration:
        # The panel has no wake word of its own here: it starts listening when someone taps Clive.
        return AssistSatelliteConfiguration(available_wake_words=[], active_wake_words=[], max_active_wake_words=0)

    async def async_set_configuration(self, config: AssistSatelliteConfiguration) -> None:
        return None

    async def async_announce(self, announcement: AssistSatelliteAnnouncement) -> None:
        """Play the audio on the panel and wait until it has (the base class sets responding before and idle after)."""
        try:
            await self._manager.async_speak(self._panel, announcement.media_id, announcement.preannounce_media_id)
        finally:
            # Whatever state it was in before (processing, while Clive worked out the answer) is over once he has spoken.
            self._manager.set_state(self._panel, "idle")
