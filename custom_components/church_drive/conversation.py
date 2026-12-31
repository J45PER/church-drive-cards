"""Clive's front door: a conversation agent that hands each request to the fast or the strong Claude agent (clive_router_logic.py).

The Assist pipeline talks to this one. It answers nothing itself: it asks the fast agent (Claude with a small model) for a plain command and the
strong agent (Claude with the bigger model) for everything else, with the same instructions and tools, and gives back the answer as it comes. If the
fast agent is missing or answers with an error, the strong agent answers instead, so choosing it can only make Clive quicker, never silent.
"""

from __future__ import annotations

import logging

from homeassistant.components import conversation
from homeassistant.components.conversation import ConversationEntity, ConversationEntityFeature, ConversationInput, ConversationResult
from homeassistant.config_entries import ConfigEntry
from homeassistant.const import MATCH_ALL
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers import entity_registry as er
from homeassistant.helpers.dispatcher import async_dispatcher_connect
from homeassistant.helpers.entity_platform import AddEntitiesCallback
from homeassistant.helpers import device_registry as dr, intent
from homeassistant.util import dt as dt_util

from .const import DOMAIN

from .clock_logic import make_alarm, make_timer, parse as parse_clock, sentence as clock_sentence, title_of as clock_title
from .clive_router_logic import FAST, SIGN_OFFS, STRONG, Router, is_dismissal
from .panels import SIGNAL_PANEL_ADDED, PanelManager, get_manager

_LOGGER = logging.getLogger(__name__)

STRONG_AGENT = "conversation.claude_conversation"
FAST_AGENT = "conversation.claude_conversation_fast"


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry, async_add_entities: AddEntitiesCallback) -> None:
    async_add_entities([CliveRouter(entry)])
    manager = get_manager(hass)
    if manager is None:
        return
    known: set[str] = set()

    @callback
    def add(panel_id: str) -> None:
        if panel_id not in known and manager.exists(panel_id):
            known.add(panel_id)
            async_add_entities([PanelClive(entry, manager, panel_id)])

    for panel_id in manager.ids():
        add(panel_id)
    entry.async_on_unload(async_dispatcher_connect(hass, SIGNAL_PANEL_ADDED, add))


class CliveRouter(ConversationEntity):
    _attr_has_entity_name = True
    _attr_name = "Clive"
    _attr_supported_features = ConversationEntityFeature.CONTROL

    def __init__(self, entry: ConfigEntry) -> None:
        self._attr_unique_id = f"{entry.entry_id}_clive_router"
        self._router = Router()
        self._sign_off = 0
        self._clock_said: dict[str, list[str]] = {}

    @property
    def supported_languages(self) -> list[str] | str:
        return MATCH_ALL

    def _fast_available(self) -> bool:
        return er.async_get(self.hass).async_get(FAST_AGENT) is not None and self.hass.states.get(FAST_AGENT) is not None

    async def async_process(self, user_input: ConversationInput) -> ConversationResult:
        """Hand the request on. (Not _async_handle_message: the chosen agent keeps the chat log, so this one does not open a second.)"""
        if is_dismissal(user_input.text):
            # Nothing to think about: a short sign-off, with no question (the app closes after it, and "Anything else?" would be asked of nobody).
            speech = SIGN_OFFS[self._sign_off % len(SIGN_OFFS)]
            self._sign_off += 1
            response = intent.IntentResponse(language=user_input.language)
            response.async_set_speech(speech)
            return ConversationResult(response=response, conversation_id=user_input.conversation_id, continue_conversation=False)
        handled = await self._clock_request(user_input)
        if handled is not None:
            return handled
        model = self._router.choose(user_input.text, user_input.conversation_id, self._fast_available())
        result = await self._ask(user_input, FAST_AGENT if model == FAST else STRONG_AGENT)
        if model == FAST and result.response.response_type == intent.IntentResponseType.ERROR:
            _LOGGER.warning("Clive's fast agent could not answer %r (%s): asking the strong one", user_input.text, result.response.error_code if hasattr(result.response, "error_code") else "error")
            model = STRONG
            result = await self._ask(user_input, STRONG_AGENT)
        self._router.remember(result.conversation_id or user_input.conversation_id, model)
        return result

    def _origin(self, user_input: ConversationInput) -> tuple[str, str, str]:
        """Who is asking and where: (owner's first name, where it shows, the device) for a phone, or no owner for a satellite or wall panel."""
        panel = getattr(self, "_panel", None)
        manager = getattr(self, "_manager", None)
        if panel and manager is not None:
            return "", manager.name(panel), f"panel:{panel}"
        registry = er.async_get(self.hass)
        satellite = user_input.satellite_id
        if not satellite and user_input.device_id:
            satellite = next((e.entity_id for e in er.async_entries_for_device(registry, user_input.device_id) if e.domain == "assist_satellite"), None)
        if satellite:
            entry = registry.async_get(satellite)
            device = dr.async_get(self.hass).async_get(entry.device_id) if entry and entry.device_id else None
            name = (device.name_by_user or device.name) if device else ""
            return "", name or satellite, f"sat:{satellite}"
        people = self.hass.data.get(DOMAIN, {}).get("people")
        first = next((p["first"] for p in people.people() if p.get("user_id") == user_input.context.user_id), "") if people is not None and user_input.context.user_id else ""
        return first, (f"{first}'s phone" if first else "A phone"), "phone"

    async def _clock_request(self, user_input: ConversationInput) -> ConversationResult | None:
        """"Set a timer for 10 minutes", "alarm for 7am", "cancel the timer": done here, with no model (quick and the same every time)."""
        clock = self.hass.data.get(DOMAIN, {}).get("clock")
        now = dt_util.now()
        request = parse_clock(user_input.text, now) if clock is not None else None
        if request is None:
            return None
        owner, where, device = self._origin(user_input)
        speech = ""
        if request["op"] == "cancel":
            mine = [i for i in clock.all() if i["kind"] == request["what"] and i.get("owner", "") == owner and i.get("device") == device]
            if request["name"]:
                mine = [i for i in mine if request["name"].lower() in (i.get("name") or "").lower()]
            if not mine:
                speech = f"There is no {request['what']} to cancel here."
            else:
                chosen = mine if request["all"] else mine[:1]
                for i in chosen:
                    await clock.async_remove(i["id"])
                speech = f"Cancelled {len(chosen)} {request['what']}s." if len(chosen) > 1 else f"Cancelled the {clock_title(chosen[0]).lower()}."
        else:
            made = make_timer(request, now, owner, where, device) if request["op"] == "timer" else make_alarm(request, now, owner, where, device)
            if made is None:
                return None
            try:
                await clock.async_add(made)
            except ValueError as err:
                speech = str(err) + "."
            else:
                speech = clock_sentence(request, made, now)
        if user_input.conversation_id:
            notes = self._clock_said.setdefault(user_input.conversation_id, [])
            notes.append(f'The person said "{user_input.text}" and the house answered "{speech}"')
            del notes[:-5]
            while len(self._clock_said) > 50:
                self._clock_said.pop(next(iter(self._clock_said)))
        response = intent.IntentResponse(language=user_input.language)
        response.async_set_speech(speech)
        return ConversationResult(response=response, conversation_id=user_input.conversation_id, continue_conversation=False)

    async def _ask(self, user_input: ConversationInput, agent_id: str) -> ConversationResult:
        return await conversation.async_converse(
            self.hass,
            text=user_input.text,
            conversation_id=user_input.conversation_id,
            context=user_input.context,
            language=user_input.language,
            agent_id=agent_id,
            device_id=user_input.device_id,
            satellite_id=user_input.satellite_id,
            extra_system_prompt=self._with_clock_notes(user_input),
        )

    def _with_clock_notes(self, user_input: ConversationInput) -> str | None:
        """The timers and alarms the house made in this chat are done by the house itself (no tool call is in the chat), so the model is told they are real and is not to take them back."""
        notes = self._clock_said.get(user_input.conversation_id or "")
        if not notes:
            return user_input.extra_system_prompt
        told = ("Earlier in this chat the house itself, with no tool call, set or cancelled timers and alarms. They are real and done: never say you did not set them or take them back. "
                + "; ".join(notes) + ".")
        return f"{user_input.extra_system_prompt}\n{told}" if user_input.extra_system_prompt else told


def spoken_text(result: ConversationResult) -> str:
    """The words of an answer, to be spoken (never written on the panel)."""
    try:
        return str(result.response.speech.get("plain", {}).get("speech") or "").strip()
    except AttributeError:
        return ""


class PanelClive(CliveRouter):
    """Clive for one wall panel: the panel's suggestion pills send their text here (config key `clive_agent`).

    It answers exactly as Clive does, then says the answer through the panel's own satellite (assist_satellite.announce), so the answer is heard
    and nothing he says is drawn. The satellite shows processing while he works and responding while the audio plays.
    """

    def __init__(self, entry: ConfigEntry, manager: PanelManager, panel_id: str) -> None:
        super().__init__(entry)
        self._manager = manager
        self._panel = panel_id
        self._attr_unique_id = f"{panel_id}_clive"
        self._attr_device_info = manager.device_info(panel_id)

    async def async_process(self, user_input: ConversationInput) -> ConversationResult:
        speaking = self._manager.exists(self._panel) and self._manager.paired(self._panel)
        if speaking:
            self._manager.set_state(self._panel, "processing")
        try:
            result = await super().async_process(user_input)
        except Exception:
            self._manager.set_state(self._panel, "idle")
            raise
        satellite = self._manager.satellite_entity_id(self._panel)
        text = spoken_text(result)
        if speaking and satellite and text:
            self.hass.async_create_background_task(self._say(satellite, text), f"church_drive {self._panel} speaks")
        elif speaking:
            self._manager.set_state(self._panel, "idle")
        return result

    async def _say(self, satellite: str, text: str) -> None:
        try:
            await self.hass.services.async_call("assist_satellite", "announce", {"entity_id": satellite, "message": text, "preannounce": False}, blocking=True)
        except Exception as err:  # noqa: BLE001
            _LOGGER.warning("Clive could not speak on %s: %s", satellite, err)
            self._manager.set_state(self._panel, "idle")
