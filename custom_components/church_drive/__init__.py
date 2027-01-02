"""Church Drive: the house's custom dashboard cards and universal scenes.

- Cards: serves the bundled church-drive-cards.js and adds it to every
  frontend page, so no Lovelace resource is needed.
- Universal scenes: a scene library (library.py; built-in white and colour
  scenes plus the user's own from the scene builder) that the cards read over
  the websocket and apply to any room, zone or light (apply.py); a scene
  select entity per Hue room/zone (select.py); church_drive.apply_scene; and
  an optional sync of the white scenes to chosen Hue rooms (hue.py).
- Device health (health.py): watches chosen devices, spots ones whose state
  has gone stale (e.g. old readings after a restart), fixes them
  automatically, and reports on sensor.church_drive_device_health for the
  cards; church_drive.health_fix runs a fix on demand.
- People and notifications (people.py, kinds.py): the house's people and
  their phones, picked up from Home Assistant's people; who gets each kind
  of notification (set in Manager); church_drive.notify to send one; and
  sensor.church_drive_people for automations and the cards. Each person's
  places (their names for the zones they go to) are set in Manager.
- Activity log (activity.py): for administrators, what people and the assistant did in the house and who came and went,
  kept for 30 days, read through `church_drive/activity` with filters for day, time of day, kind and person.
- Camera events (events.py): a picture and the recording of every Ring
  doorbell press and motion, kept for a few days, for the cards' events
  viewer.
"""

from __future__ import annotations

import re

from homeassistant.util import dt as dt_util

import asyncio
from datetime import timedelta
import json
import logging
import time
from pathlib import Path
from typing import Any

import aiohttp
import voluptuous as vol

from aiohttp import web
from homeassistant.components import websocket_api
from homeassistant.components.frontend import add_extra_js_url, remove_extra_js_url
from homeassistant.components.http import HomeAssistantView, StaticPathConfig
from homeassistant.components.http.auth import async_sign_path
from homeassistant.components.lovelace.const import LOVELACE_DATA
from homeassistant.config_entries import ConfigEntry
from homeassistant.const import ATTR_ENTITY_ID, EVENT_HOMEASSISTANT_STARTED, Platform
from homeassistant.core import (
    CoreState,
    Event,
    HomeAssistant,
    ServiceCall,
    ServiceResponse,
    SupportsResponse,
    callback,
)
from homeassistant.exceptions import HomeAssistantError, ServiceValidationError
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.dispatcher import async_dispatcher_send

from .alarm_lights import AlarmLights
from .alarm_lights_logic import KINDS as ALARM_LIGHT_TESTS, METHODS as ALARM_LIGHT_METHODS, RULES as ALARM_LIGHT_RULES, WHEN as ALARM_LIGHT_WHEN
from .apply import async_apply
from .blind_schedule import BlindSchedule
from .background_service import COMMANDS as BACKGROUND_COMMANDS, Backgrounds
from .tv_setup import COMMANDS as TV_SETUP_COMMANDS, TvSetups
from .calendar_service import COMMANDS as CALENDAR_COMMANDS, CalendarGoogleView, CalendarMicrosoftView, Calendars
from .heating_guard import HeatingGuard
from .heating_guard_logic import REASONS as GUARD_REASONS
from .live_logic import for_person as live_for_person, may_follow as live_may_follow, message as live_message
from .routines import Routines
from .clock import Clock
from .clock_logic import mine as clock_mine, next_ring as clock_next, title_of as clock_title, visible as clock_visible
from .upcoming_logic import build as build_upcoming
from homeassistant.util.yaml import load_yaml
from .blind_schedule_logic import words_for as blind_words
from .routines_logic import DAY_NAMES as ROUTINE_DAYS
from .sensor_actions import SensorActions
from .purifier_display import PurifierDisplay
from .alarm_tests import AlarmTests
from .purifier_schedule import PurifierSchedule
from .house_check import HouseCheck
from .confirmed_off import ConfirmedOff
from .tasks_watch import TasksWatch
from .tasks_recheck_logic import SETTLE_S as TASKS_RECHECK_SETTLE_S, should_run as tasks_recheck_should_run
from .const import (
    CONF_ASSISTANT_NAME,
    DEFAULT_ASSISTANT_NAME,
    CONF_MAPS_PLACES_KEY,
    CONF_MAPS_TILES_KEY,
    WS_MAPS,
    WS_ASSIST_INFO,
    WS_MAPS_SEARCH,
    CARDS_FILE,
    CONF_HEALTH_ENTITIES,
    CONF_SCENE_GROUPS,
    DOMAIN,
    SERVICE_ADD_TASKS,
    SERVICE_SHOPPING_ADD,
    SERVICE_SHOPPING_READ,
    SERVICE_STEPS_CREATE,
    WS_SHOPPING,
    WS_SHOPPING_ADD,
    WS_SHOPPING_CREATE,
    WS_SHOPPING_DELETE,
    WS_SHOPPING_RENAME,
    WS_TASK_ALERTS,
    WS_TASK_ALERT_SET,
    WS_TASK_ASSIGN_SET,
    WS_SHOPPING_IMPORT,
    WS_SHOPPING_FIELDS,
    WS_SHOPPING_AISLES,
    WS_SHOPPING_FORGET_AISLE,
    WS_SHOPPING_FINISH,
    WS_SHOPPING_FOUND,
    WS_SHOPPING_SUBSTITUTE,
    WS_SHOPPING_USE_SUBSTITUTE,
    WS_SHOPPING_STEP_REMINDER,
    WS_SHOPPING_OVERDUE_OK,
    WS_SHOPPING_SPLIT,
    WS_SHOPPING_DISMISS,
    WS_SHOPPING_NOW,
    WS_SHOPPING_OFFER,
    WS_SNAP_ADD,
    WS_SNAP_BARCODE,
    WS_SNAP_FIX,
    WS_SNAP_LOOKUP,
    WS_SNAP_APPLY,
    WS_SNAP_PHOTO,
    WS_SNAP_SETTINGS,
    WS_SNAP_SETTINGS_SET,
    WS_BINS,
    WS_BINS_LOOKUP,
    WS_BINS_PHOTO,
    WS_BINS_SAVE,
    WS_SHOPPING_ITEM,
    WS_SHOPPING_UPDATE,
    SERVICE_APPLY_SCENE,
    SERVICE_APPLY_GRADIENT,
    SERVICE_APPLY_HYBRID,
    SERVICE_CANCEL_SCHEDULE,
    SERVICE_LIST_SCHEDULES,
    SERVICE_SCHEDULE_ACTION,
    WS_HYBRIDS,
    WS_LIGHT_SCENES,
    WS_LIGHT_SCENES_SET,
    WS_APPROVALS,
    WS_APPROVALS_ANSWER,
    WS_APPROVALS_CANCEL,
    WS_APPROVALS_GATE,
    WS_APPROVALS_REQUEST,
    WS_APPROVALS_SET,
    WS_SAVED_COLOURS,
    WS_SAVED_COLOURS_SET,
    WS_HYBRID_SAVE,
    WS_HYBRID_DELETE,
    WS_LAYOUT,
    WS_LAYOUT_SET,
    SERVICE_MEDIA_CONTROL,
    SERVICE_MEDIA_STATUS,
    SERVICE_CAR_VIEW,
    SERVICE_HEALTH_FIX,
    SERVICE_LOG_LOGO_REQUEST,
    SERVICE_SET_ASSISTANT_DATA,
    SERVICE_SET_PALETTE,
    SERVICE_APPLY_PROPOSAL,
    SERVICE_DECLINE_PROPOSAL,
    SERVICE_SYNC_FIRESTORE,
    WS_MANAGER_WHOAMI,
    WS_MANAGER_PROPOSE,
    WS_MANAGER_PROPOSALS,
    WS_MANAGER_RESOLVE,
    WS_MANAGER_VERSIONS,
    WS_MANAGER_DESIGN,
    WS_MANAGER_GROUPS_SET,
    WS_COLOURS,
    WS_COLOURS_SET,
    EVENT_COLOURS,
    EVENT_NOTICE_TEST,
    SERVICE_NOTIFY,
    SERVICE_UPDATE_DONE,
    SERVICE_UPDATE_NOW,
    UPDATE_ENTITY,
    HACS_REPOSITORY_ID,
    SERVICE_UPDATE_PLANNED,
    SERVICE_SYNC_SCENES,
    SIGNAL_LIBRARY,
    URL_BASE,
    EVENT_ICONS,
    WS_ICON_SET,
    WS_ICONS,
    WS_MEDIA_SOURCES,
    WS_MEDIA_SOURCES_MOVE,
    WS_WATCH,
    WS_WATCH_SET,
    EVENT_WATCH,
    WS_INBOX,
    WS_INBOX_CONFIRM,
    WS_INBOX_DISMISS,
    WS_INBOX_SUBMIT,
    WS_ALARM_LIGHTS,
    WS_ALARM_LIGHTS_SET,
    WS_ALARM_LIGHTS_STOP,
    WS_ACTIVITY,
    WS_CHATS,
    WS_CHATS_RATE,
    WS_CHATS_SENT,
    WS_CLIVE_DEVICES,
    WS_PANEL_LIST,
    WS_ROOM_PANELS,
    WS_ROOM_PANELS_ROOM,
    WS_ROOM_PANELS_SET,
    WS_ROOM_PANELS_REMOVE,
    WS_ROOM_PANELS_COLOUR,
    WS_ROOM_PANELS_COLOUR_DELETE,
    WS_ROOM_PANELS_SCENES,
    WS_ROOM_PANELS_PAIR,
    WS_ROOM_PANELS_PREVIEW,
    WS_PANEL_ADD,
    WS_PANEL_REMOVE,
    WS_PANEL_PAIR,
    WS_PAIR_IDENTIFY,
    WS_DEVICES,
    WS_PANEL_PLACE,
    WS_PANEL_RESET,
    WS_PANEL_STATE,
    WS_PANEL_SUBSCRIBE,
    WS_PANEL_SPOKEN,
    WS_PIN_KEY,
    WS_COMPAT,
    WS_TRACKS,
    WS_BRAND_ICONS,
    WS_ICON_REPLACE,
    WS_ICON_REPLACE_RESET,
    WS_BRAND_GROUP_SET,
    WS_BRAND_GROUP_SET_MANY,
    WS_ICONS_MERGED,
    WS_DESIGN,
    WS_SATELLITE_ADD,
    WS_SATELLITE_ROOM,
    WS_SATELLITE_PLACE,
    SERVICE_PANEL_ADD,
    SERVICE_PANEL_PAIR,
    SERVICE_PANEL_RESET,
    SERVICE_PANEL_REMOVE,
    WS_ALARM_LIGHTS_TEST,
    WS_BLIND_SCHEDULE,
    WS_HEATING_GUARD,
    WS_HEATING_GUARD_SET,
    WS_HEATING_GUARD_REASON,
    WS_ROUTINES,
    WS_SCHEDULES,
    WS_UPCOMING,
    WS_CLOCK,
    WS_CLOCK_CANCEL,
    WS_CLOCK_ARMED,
    WS_CLOCK_ADD,
    WS_ROUTINES_DELETE,
    WS_ROUTINES_SET,
    WS_SENSOR_ACTIONS,
    WS_SENSOR_ACTIONS_DELETE,
    WS_SENSOR_ACTIONS_SET,
    WS_BLIND_SCHEDULE_SET,
    WS_ALARM_TESTS,
    WS_ALARM_TESTS_SET,
    WS_PURIFIER_DISPLAY,
    WS_PURIFIER_DISPLAY_SET,
    WS_PURIFIER_SCHEDULE,
    WS_PURIFIER_SCHEDULE_SET,
    WS_REMINDER_SET,
    WS_REMINDERS,
    WS_LIBRARY,
    WS_TASKS_RECHECK,
    WS_TASKS_CONFIRM_OFF,
    WS_HOUSE_CHECK,
    WS_HOUSE_CHECK_RUN,
    EVENT_TASKS_RECHECK,
    WS_LIGHT_ROLE_SET,
    WS_PRESENCE,
    WS_SUBSCRIBE,
    WS_AIRER,
    WS_AIRER_START,
    WS_AIRER_STOP,
    WS_AIRER_DURATION,
    WS_AIRER_ANSWER,
    WS_AIRER_SET,
    WS_AIRER_DISMISS,
    WS_AIRER_RESET,
    WS_LUX_HISTORY,
    WS_PEOPLE,
    WS_PEOPLE_ASSIGN,
    WS_NOTICES_MISSED,
    WS_PEOPLE_MINE,
    WS_PEOPLE_ICON,
    WS_MESSAGE,
    WS_CAMERA_EVENTS,
    WS_CAMERA_ALERT_SET,
    WS_CAMERA_LINK_SET,
    WS_CAMERA_LINKS,
    WS_CAMERA_SETTINGS,
    WS_PEOPLE_PHONE,
    WS_PEOPLE_PLACES,
    WS_PEOPLE_CARS,
    WS_PEOPLE_ACCESS,
    WS_PEOPLE_COMPUTER,
    WS_PEOPLE_SETTINGS,
    WS_PEOPLE_TRACKING,
    WS_PEOPLE_MAIN_PHONE,
    WS_SCENE_DELETE,
    WS_SCENE_LOOK,
    WS_SCENE_PREVIEW,
    WS_SCENE_SAVE,
)
from .events import URL as EVENTS_URL, CameraEvents, EventFileView
from .maps import GoogleTiles, MapTileView
from .tracks import TracksView, async_latest_ha_tag, async_tracks
from .health import DeviceHealth
from .hue import async_light_abilities, async_sync
from .hybrid import Hybrids
from .light_roles import LightRoles
from .approvals import Approvals
from .heated_airer import HeatedAirer
from .light_scenes import LightScenes
from .light_scenes_logic import closest_lights, scene_card
from .saved_colours import SavedColours
from .layouts import Layouts
from .library import Library, normalise
from .icons import Icons
from .assistant import AssistantData
from .colours import ColourSettings
from .mirror import Mirror
from .proposals import Proposals
from .update_plan import UpdatePlan
from .update_plan_logic import airer_busy, update_blocked
from .media_sources import MediaSources
from .watch import WatchSettings
from .inbox import Inbox
from .shopping import Shopping
from .snap import Snap
from .bins import Bins
from .shopping_logic import STATUSES
from .fcm import Fcm
from .activity import Activity
from .chats import Chats
from .edit_tasks import EditTasks
from .access_logic import can_use, media_call, visible_media
from .clive_devices_logic import ANSWERING_HOURS, shape_panel, shape_phones, shape_satellite
from .panels import PanelError, PanelManager, get_manager as get_panels
from .room_panel_link import RoomPanelLink
from .room_panels import RoomPanels
from .chats_logic import MAX_LIMIT as CHATS_MAX_LIMIT, RATINGS as CHAT_RATINGS
from .activity_logic import KINDS as ACTIVITY_KINDS, MAX_LIMIT as ACTIVITY_MAX_LIMIT
from .alarm_actor import AlarmActor
from .disarm_check import DisarmCheck
from .notice_actions import NoticeActions
from .notice_samples import sample_for
from .people import People
from .reminder_logic import SNOOZE_MINUTES, actions_for
from .reminders import Reminders
from .task_alerts import TaskAlerts
from .task_alerts_logic import LEADS

_LOGGER = logging.getLogger(__name__)
FRONTEND_DIR = Path(__file__).parent / "frontend"
PLATFORMS = [Platform.SELECT, Platform.SENSOR]
# On their own, like the conversation agent, so a fault in either can never stop the rest from loading.
PANEL_PLATFORMS = [Platform.ASSIST_SATELLITE]

SET_PALETTE_SCHEMA = vol.Schema(
    {vol.Required("key"): cv.slug, vol.Optional("name"): cv.string, vol.Optional("colours"): vol.All(cv.ensure_list, [cv.string])}
)
LOG_LOGO_REQUEST_SCHEMA = vol.Schema({vol.Optional("competition", default=""): cv.string, vol.Optional("sport", default=""): cv.string})
HEALTH_FIX_SCHEMA = vol.Schema(
    {
        vol.Required(ATTR_ENTITY_ID): cv.entity_ids,
        vol.Optional("action", default="resync"): vol.In(["refresh", "resync", "nudge", "reconnect"]),
    }
)

NOTIFY_SCHEMA = vol.Schema(
    {
        vol.Optional("kind"): cv.string,
        vol.Optional("people"): vol.All(cv.ensure_list, [cv.string]),
        vol.Required("message"): cv.string,
        vol.Optional("title", default=""): cv.string,
        vol.Optional("admin_message", default=""): cv.string,
        vol.Optional("tag", default=""): cv.string,
        vol.Optional("link", default=""): cv.string,
        vol.Optional("image", default=""): cv.string,
        vol.Optional("critical"): cv.boolean,
        vol.Optional("data"): dict,
        vol.Optional("task_list"): cv.entity_id,
        vol.Optional("task_uid"): cv.string,
    }
)

ADD_TASKS_SCHEMA = vol.Schema(
    {
        vol.Required("text"): vol.All(cv.string, vol.Length(min=1)),
        vol.Optional("source", default=""): cv.string,
        vol.Optional("person"): cv.string,
        vol.Optional("auto_add", default=False): cv.boolean,
        vol.Optional("ai_task_entity"): cv.entity_id,
    }
)

TASK_EDIT = vol.Schema(
    {
        vol.Required("summary"): cv.string,
        vol.Required("list"): cv.string,
        vol.Optional("due", default=""): cv.string,
        vol.Optional("note", default=""): cv.string,
    },
    extra=vol.ALLOW_EXTRA,
)

# A place found with the map search (a shop anywhere), kept on a shopping list with its coordinates.
PLACE = vol.Schema(
    {
        vol.Required("lat"): vol.Coerce(float),
        vol.Required("lon"): vol.Coerce(float),
        vol.Optional("name", default=""): cv.string,
        vol.Optional("address", default=""): cv.string,
    },
    extra=vol.REMOVE_EXTRA,
)

SHOPPING_CHOICE = vol.Schema(
    {
        # An existing list's id, or "new".
        vol.Optional("target", default=""): cv.string,
        vol.Optional("name", default=""): cv.string,
        vol.Optional("people", default=[]): [cv.string],
        vol.Optional("date", default=""): cv.string,
        vol.Optional("time", default=""): cv.string,
        vol.Optional("places", default=[]): [PLACE],
        vol.Optional("include_missed", default=True): cv.boolean,
    }
)

SHOPPING_ADD_SCHEMA = vol.Schema(
    {
        vol.Required("items"): vol.All(cv.ensure_list, [cv.string]),
        vol.Optional("list"): cv.string,
        vol.Optional("person"): cv.string,
        vol.Optional("name", default=""): cv.string,
        vol.Optional("date", default=""): cv.string,
    }
)

STEPS_CREATE_SCHEMA = vol.Schema(
    {
        vol.Required("name"): cv.string,
        vol.Required("steps"): vol.All(cv.ensure_list, [cv.string]),
        vol.Optional("people", default=[]): vol.All(cv.ensure_list, [cv.string]),
        vol.Optional("date", default=""): cv.string,
        vol.Optional("time", default=""): cv.string,
        vol.Optional("at_home", default=False): cv.boolean,
        vol.Optional("project", default=False): cv.boolean,
        vol.Optional("ordered", default=True): cv.boolean,
    }
)

MEDIA_CONTROL_SCHEMA = vol.Schema(
    {
        vol.Required(ATTR_ENTITY_ID): cv.entity_id,
        vol.Required("action"): cv.string,
        vol.Optional("value"): vol.Any(cv.string, vol.Coerce(float)),
    }
)
APPLY_SCENE_SCHEMA = vol.Schema(
    {vol.Required(ATTR_ENTITY_ID): cv.entity_ids, vol.Required("scene"): cv.string, vol.Optional("show_card", default=False): cv.boolean}
)

HEX = vol.Match(r"^#[0-9a-fA-F]{6}$")
CUSTOM_SCENE = vol.Schema(
    {
        vol.Optional("key"): cv.string,
        vol.Required("name"): vol.All(cv.string, vol.Length(min=1, max=32)),
        vol.Required("kind"): vol.In(["white", "colour"]),
        vol.Optional("kelvin", default=2700): vol.All(vol.Coerce(int), vol.Range(min=2000, max=6500)),
        vol.Optional("brightness", default=100): vol.All(vol.Coerce(float), vol.Range(min=1, max=100)),
        vol.Optional("colors", default=[]): vol.All([HEX], vol.Length(max=9)),
        vol.Optional("dynamic", default=False): cv.boolean,
        vol.Optional("speed", default=0.63): vol.All(vol.Coerce(float), vol.Range(min=0, max=1)),
        vol.Optional("icon"): cv.string,
        vol.Optional("ink"): vol.In(["white", "black"]),
    }
)


def _v(text: Any) -> tuple[int, ...]:
    """A version text ("v1.14.0") as numbers to compare; () when it isn't one."""
    found = re.match(r"^v?(\d+)\.(\d+)\.(\d+)", str(text or ""))
    return tuple(int(x) for x in found.groups()) if found else ()


def _library(hass: HomeAssistant) -> Library:
    return hass.data[DOMAIN]["library"]


def _hybrids(hass: HomeAssistant) -> Hybrids:
    return hass.data[DOMAIN]["hybrids"]


def _saved_colours(hass: HomeAssistant) -> SavedColours:
    return hass.data[DOMAIN]["saved_colours"]


def _light_scenes(hass: HomeAssistant) -> LightScenes:
    return hass.data[DOMAIN]["light_scenes"]


def _approvals(hass: HomeAssistant) -> Approvals:
    return hass.data[DOMAIN]["approvals"]


def _airer(hass: HomeAssistant) -> HeatedAirer:
    return hass.data[DOMAIN]["airer"]
def _layouts(hass: HomeAssistant) -> Layouts:
    return hass.data[DOMAIN]["layouts"]


def _people(hass: HomeAssistant) -> People | None:
    return hass.data.get(DOMAIN, {}).get("people")


@websocket_api.websocket_command({vol.Required("type"): WS_PEOPLE})
@websocket_api.async_response
async def ws_people(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """People, their phones, and every kind of notification with who's assigned."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    # The apps track: the newest version there is and the oldest the house still talks to (tracks.json, compat.json). Either is null when unreadable.
    apps_list = ((await async_tracks(hass)).get("tracks") or {}).get("apps") or {}
    apps = {"newest": apps_list.get("latest"), "min": apps_list.get("min")}
    connection.send_result(
        msg["id"], {
            "apps": apps,
            "people": people.people(),
            "kinds": people.kinds(),
            "access": people.access(),
            "stale_hours": people.stale_hours(),
            "rev": people.rev,
            # Which person this login is, so the app can show "me" without guessing from a name.
            "me": people.person_for_user(connection.user.id if connection.user else None),
        }
    )


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_ASSIGN,
        vol.Required("kind"): cv.string,
        vol.Optional("person"): cv.entity_id,
        vol.Required("on"): cv.boolean,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_assign(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Tick or untick a person (or "everyone") for a kind."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set(msg["kind"], msg.get("person"), msg["on"])
    connection.send_result(msg["id"], {"kinds": people.kinds()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_MESSAGE,
        vol.Optional("people"): [cv.string],
        vol.Optional("title"): cv.string,
        vol.Required("message"): cv.string,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_message(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """An administrator's own message to chosen people (none chosen: everyone), from Clive Admin. It goes whether or not a person
    has ticked the kind: it is typed by hand, so it is never held back by the notification settings."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    text = (msg.get("message") or "").strip()[:500]
    if not text:
        connection.send_error(msg["id"], "invalid", "Write a message first")
        return
    title = (msg.get("title") or "").strip()[:60] or "Home Manager"
    chosen = [p for p in (msg.get("people") or []) if p]
    result = await people.async_notify(
        "admin_message", chosen or None, title, text,
        tag=f"church-drive-admin-{int(dt_util.utcnow().timestamp() * 1000)}", test=True,
    )
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_ICON,
        vol.Required("kind"): cv.string,
        vol.Optional("icon"): vol.Any(None, cv.string),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_icon(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Choose the icon a kind of notification carries (empty: back to the built-in one). It goes out with the very next notice."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    if not await people.async_set_icon(msg["kind"], msg.get("icon")):
        connection.send_error(msg["id"], "invalid", "Unknown notification or icon")
        return
    connection.send_result(msg["id"], {"kinds": people.kinds()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_MINE,
        vol.Required("kind"): cv.string,
        vol.Required("on"): cv.boolean,
    }
)
@websocket_api.async_response
async def ws_people_mine(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Tick or untick a kind of notification for the person who is signed in (anyone may change their own)."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    me = people.person_for_user(connection.user.id if connection.user else None)
    if not me:
        connection.send_error(msg["id"], "no_person", "This login isn't linked to a person")
        return
    if not people.may_tick(msg["kind"], me):
        connection.send_error(msg["id"], "unauthorized", "Only an administrator can have that notification")
        return
    await people.async_set(msg["kind"], me, msg["on"])
    connection.send_result(msg["id"], {"kinds": people.kinds(), "me": me})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_NOTICES_MISSED,
        vol.Optional("since", default=0): vol.Coerce(int),
    }
)
@websocket_api.async_response
async def ws_notices_missed(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """What the signed-in person was sent since the app last heard (so an offline phone can catch up)."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    me = people.person_for_user(connection.user.id if connection.user else None)
    now_ms = int(dt_util.utcnow().timestamp() * 1000)
    log = people.notice_log
    items = log.missed(me, msg["since"], now_ms) if me else []
    connection.send_result(msg["id"], {"notices": items, "latest": log.latest(me) if me else 0, "now": now_ms})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_PHONE,
        vol.Required("person"): cv.entity_id,
        vol.Required("service"): cv.string,
        vol.Required("on"): cv.boolean,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_phone(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Switch one of a person's phones on or off for notifications."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set_phone(msg["person"], msg["service"], msg["on"])
    connection.send_result(msg["id"], {"people": people.people()})


@websocket_api.websocket_command({vol.Required("type"): WS_LIBRARY})
@callback
def ws_library(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the scene library (built-in and custom) to the cards."""
    connection.send_result(msg["id"], {"scenes": _library(hass).as_list(), "custom": _library(hass).custom})


@websocket_api.websocket_command({vol.Required("type"): WS_TASKS_RECHECK})
@websocket_api.async_response
async def ws_tasks_recheck(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """A pull-down in an app: look at every watched device now, then sweep the automatic to-do tasks, so a "not responding" task for a device that
    is back clears at once and not at the next quarter-hour sweep. It answers straight away; a request within 20 seconds of the last one that
    ran does nothing (four apps, or a hand pulling again and again, must not run the sweep over and over)."""
    data = hass.data.setdefault(DOMAIN, {})
    now = time.time()
    if not tasks_recheck_should_run(data.get("tasks_recheck_at"), now):
        connection.send_result(msg["id"], {"ok": True, "skipped": True})
        return
    data["tasks_recheck_at"] = now
    connection.send_result(msg["id"], {"ok": True, "skipped": False})
    health = data.get("health")
    if health is not None:
        try:
            health.recheck()
        except Exception:  # noqa: BLE001 - the sweep still runs on the readings held
            _LOGGER.exception("The device re-check from a pull-down failed")
    await asyncio.sleep(TASKS_RECHECK_SETTLE_S)  # let the health sensor publish before the sweep reads it
    hass.bus.async_fire(EVENT_TASKS_RECHECK, {})


@websocket_api.websocket_command({vol.Required("type"): WS_TASKS_CONFIRM_OFF, vol.Required("item"): str})
@websocket_api.async_response
async def ws_tasks_confirm_off(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """"It's off" on a "Check <device> (not responding)" task: the task goes, and the device stays out of the house jobs until it has been back
    for more than two minutes (confirmed_off.py)."""
    confirmed = hass.data.get(DOMAIN, {}).get("confirmed_off")
    if confirmed is None:
        connection.send_error(msg["id"], "not_ready", "Confirming a device is off isn't running")
        return
    connection.send_result(msg["id"], await confirmed.async_confirm(msg["item"]))


@websocket_api.websocket_command({vol.Required("type"): WS_HOUSE_CHECK})
@callback
def ws_house_check(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """When the house was last checked against its schedules, and what it fixed."""
    check = hass.data.get(DOMAIN, {}).get("house_check")
    if check is None:
        connection.send_error(msg["id"], "not_ready", "The house check isn't running")
        return
    connection.send_result(msg["id"], check.status())


@websocket_api.websocket_command({vol.Required("type"): WS_HOUSE_CHECK_RUN})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_house_check_run(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Check the house now (an extra to the hourly check) and say what it found."""
    check = hass.data.get(DOMAIN, {}).get("house_check")
    if check is None:
        connection.send_error(msg["id"], "not_ready", "The house check isn't running")
        return
    user = connection.user.name.split(" ")[0] if connection.user and connection.user.name else "an administrator"
    connection.send_result(msg["id"], await check.async_run(f"{user}'s button"))


@websocket_api.websocket_command({vol.Required("type"): WS_SAVED_COLOURS})
@callback
def ws_saved_colours(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the colours kept for lights (hue and saturation pairs)."""
    connection.send_result(msg["id"], _saved_colours(hass).listing())


@websocket_api.websocket_command({vol.Required("type"): WS_SAVED_COLOURS_SET, vol.Required("colours"): list})
@websocket_api.async_response
async def ws_saved_colours_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Replace the saved colours (anyone signed in: they are the colours a light's settings keep)."""
    connection.send_result(msg["id"], await _saved_colours(hass).async_set(msg["colours"]))


@websocket_api.websocket_command({vol.Required("type"): WS_LIGHT_SCENES})
@callback
def ws_light_scenes(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the scenes hidden on each individual light (light -> scene keys)."""
    connection.send_result(msg["id"], _light_scenes(hass).listing())


@websocket_api.websocket_command({vol.Required("type"): WS_LIGHT_SCENES_SET, vol.Required("light"): str, vol.Required("hidden"): list})
@websocket_api.async_response
async def ws_light_scenes_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Replace the scenes hidden on one light (anyone signed in: they are the choices a light's settings keep)."""
    connection.send_result(msg["id"], await _light_scenes(hass).async_set(msg["light"], msg["hidden"]))


@websocket_api.websocket_command({vol.Required("type"): WS_AIRER})
@callback
def ws_airer(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The heated airer: its state, run, cool-down, next start, the evening question, the cheap rate, the plug's power and the settings."""
    connection.send_result(msg["id"], _airer(hass).status())


@websocket_api.websocket_command({
    vol.Required("type"): WS_AIRER_START, vol.Optional("minutes"): vol.Coerce(int), vol.Optional("normal_ok", default=False): bool, vol.Optional("wait_cheap", default=False): bool,
})
@websocket_api.async_response
async def ws_airer_start(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Start the heated airer now (it answers with a reason instead if it is cooling down or the rate is normal)."""
    try:
        connection.send_result(msg["id"], await _airer(hass).async_start_run(msg.get("minutes"), msg["normal_ok"], msg["wait_cheap"]))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))


@websocket_api.websocket_command({vol.Required("type"): WS_AIRER_STOP})
@websocket_api.async_response
async def ws_airer_stop(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Stop the heated airer now."""
    connection.send_result(msg["id"], await _airer(hass).async_stop_run())


@websocket_api.websocket_command({vol.Required("type"): WS_AIRER_DURATION, vol.Required("minutes"): vol.Coerce(int)})
@websocket_api.async_response
async def ws_airer_duration(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Choose how long it runs: 60, 120 or 180 minutes (for a manual start and the daily one)."""
    connection.send_result(msg["id"], await _airer(hass).async_set_settings({"minutes": msg["minutes"]}))


@websocket_api.websocket_command({vol.Required("type"): WS_AIRER_ANSWER, vol.Required("minutes"): vol.Coerce(int)})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_airer_answer(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Answer the evening question: 60, 120 or 180 minutes, or 0 to skip tonight (administrators)."""
    try:
        connection.send_result(msg["id"], await _airer(hass).async_answer(msg["minutes"]))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))


@websocket_api.websocket_command({
    vol.Required("type"): WS_AIRER_SET, vol.Optional("daily"): bool, vol.Optional("time"): str, vol.Optional("ask"): str, vol.Optional("cheap"): bool,
    vol.Optional("limit"): vol.Coerce(int), vol.Optional("not_heating"): bool, vol.Optional("dropout"): bool,
})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_airer_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change the heated airer's daily start, ask time, cheap-rate link and protections (administrators)."""
    change = {k: v for k, v in msg.items() if k not in ("id", "type")}
    connection.send_result(msg["id"], await _airer(hass).async_set_settings(change))


@websocket_api.websocket_command({vol.Required("type"): WS_AIRER_RESET})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_airer_reset(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Clear the heated airer's cool-down so it can start again now (administrators)."""
    connection.send_result(msg["id"], await _airer(hass).async_reset_cooldown())


@websocket_api.websocket_command({vol.Required("type"): WS_AIRER_DISMISS})
@websocket_api.async_response
async def ws_airer_dismiss(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Close the heated airer's protection pop-up for everyone."""
    await _airer(hass).async_dismiss_trip()
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_APPROVALS})
@callback
def ws_approvals(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The requests this login can see (an administrator: every waiting one; anyone else: their own) and the settings."""
    connection.send_result(msg["id"], _approvals(hass).listing(connection.user.id if connection.user else None))


@websocket_api.websocket_command({vol.Required("type"): WS_APPROVALS_GATE, vol.Required("entities"): list})
@callback
def ws_approvals_gate(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Does this login need an administrator's approval to change these entities now?"""
    needed = _approvals(hass).gate(connection.user.id if connection.user else None, [str(e) for e in msg["entities"]])
    connection.send_result(msg["id"], {"needed": needed})


@websocket_api.websocket_command({
    vol.Required("type"): WS_APPROVALS_REQUEST, vol.Required("domain"): str, vol.Required("service"): str, vol.Required("data"): dict,
})
@websocket_api.async_response
async def ws_approvals_request(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Ask for an administrator's approval of one change."""
    try:
        result = await _approvals(hass).async_request(connection.user.id if connection.user else None, msg["domain"], msg["service"], msg["data"])
    except ValueError as err:
        connection.send_error(msg["id"], "not_needed", str(err))
        return
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command({vol.Required("type"): WS_APPROVALS_ANSWER, vol.Required("id"): int, vol.Required("approve"): bool})
@websocket_api.async_response
async def ws_approvals_answer(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """An administrator approves or denies a waiting request."""
    try:
        result = await _approvals(hass).async_answer(connection.user.id if connection.user else None, msg["id"], msg["approve"])
    except PermissionError as err:
        connection.send_error(msg["id"], "unauthorized", str(err))
        return
    except ValueError as err:
        connection.send_error(msg["id"], "not_waiting", str(err))
        return
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command({vol.Required("type"): WS_APPROVALS_CANCEL, vol.Required("id"): int})
@websocket_api.async_response
async def ws_approvals_cancel(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The person who asked takes the request back."""
    try:
        result = await _approvals(hass).async_cancel(connection.user.id if connection.user else None, msg["id"])
    except ValueError as err:
        connection.send_error(msg["id"], "not_waiting", str(err))
        return
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command({vol.Required("type"): WS_APPROVALS_SET, vol.Optional("kinds"): dict, vol.Optional("minutes"): int})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_approvals_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """An administrator changes which kinds of control need approval, and how long a request lasts."""
    change = {k: msg[k] for k in ("kinds", "minutes") if k in msg}
    connection.send_result(msg["id"], await _approvals(hass).async_set_settings(change))


@websocket_api.websocket_command({vol.Required("type"): WS_LAYOUT})
@callback
def ws_layout(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send this person's own layout (their changes to the house's pages)."""
    connection.send_result(msg["id"], _layouts(hass).get(connection.user.id if connection.user else None))


@websocket_api.websocket_command({vol.Required("type"): WS_LAYOUT_SET, vol.Required("layout"): dict})
@websocket_api.async_response
async def ws_layout_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Replace this person's own layout (only theirs: it is kept against their Home Assistant user)."""
    try:
        cleaned = await _layouts(hass).async_set(connection.user.id if connection.user else None, msg["layout"])
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    connection.send_result(msg["id"], cleaned)


@websocket_api.websocket_command({vol.Required("type"): WS_HYBRIDS, vol.Optional("target"): cv.entity_id})
@callback
def ws_hybrids(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the hybrid scenes (all, or one room's) and which one is playing where."""
    try:
        abilities = async_light_abilities(hass)
    except Exception:  # noqa: BLE001 - the list of hybrid scenes must come even if the Hue bridge doesn't answer
        abilities = {"hue": [], "gradient": []}
    connection.send_result(msg["id"], {**_hybrids(hass).listing(msg.get("target")), "can": abilities, "roles": hass.data[DOMAIN]["light_roles"].all()})


@websocket_api.websocket_command({vol.Required("type"): WS_SUBSCRIBE, vol.Required("event_type"): str})
@callback
def ws_subscribe(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Follow one of the Church Drive events live. Anyone signed in may, which Home Assistant's own `subscribe_events` only allows administrators."""
    event_type = msg["event_type"]
    if not live_may_follow(event_type):
        connection.send_error(msg["id"], websocket_api.ERR_UNAUTHORIZED, "That event can't be followed here")
        return
    user_id = connection.user.id

    @callback
    def forward(event: Event) -> None:
        by = event.context.user_id if event.context else None
        if live_for_person(event_type, by, user_id):
            connection.send_message(websocket_api.event_message(msg["id"], live_message(event_type, dict(event.data), by, event.time_fired.isoformat())))

    # `unsubscribe_events` (what the apps already send) ends this too: it calls whatever is kept under the subscription's id.
    connection.subscriptions[msg["id"]] = hass.bus.async_listen(event_type, forward)
    connection.send_result(msg["id"])


@websocket_api.websocket_command({vol.Required("type"): WS_PRESENCE})
@callback
def ws_presence(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """For each light a presence sensor looks after: is someone there, and how long until it goes off."""
    actions = hass.data.get(DOMAIN, {}).get("sensor_actions")
    connection.send_result(msg["id"], {"lights": actions.presence() if actions is not None else {}})


@websocket_api.websocket_command({
    vol.Required("type"): WS_LUX_HISTORY,
    vol.Required("sensors"): vol.All([cv.entity_id], vol.Length(max=8)),
    vol.Optional("lights", default=[]): vol.All([cv.entity_id], vol.Length(max=12)),
})
@websocket_api.async_response
async def ws_lux_history(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The last 24 hours of a room's light level (48 half-hour bars, the brightest reading in each) and when its lights were on."""
    from datetime import timedelta

    from homeassistant.components.recorder import get_instance, history

    from .lux_history_logic import BUCKETS, WINDOW_S, bucket_levels, merge_spans, on_spans

    now = dt_util.utcnow()
    start = now - timedelta(seconds=WINDOW_S)
    entities = list(msg["sensors"]) + list(msg["lights"])
    if not entities:
        connection.send_result(msg["id"], {"levels": [None] * BUCKETS, "on": []})
        return
    try:
        states = await get_instance(hass).async_add_executor_job(
            lambda: history.get_significant_states(
                hass, start, now, entities, include_start_time_state=True, significant_changes_only=False, no_attributes=True
            )
        )
    except Exception as err:  # noqa: BLE001 - no history (the recorder is off, say) is an answer, not an error
        _LOGGER.debug("No brightness history: %s", err)
        states = {}
    t_now = now.timestamp()

    def series(entity: str) -> list[tuple[float, str]]:
        return [(s.last_changed.timestamp(), s.state) for s in states.get(entity, [])]

    per_sensor = [bucket_levels(series(e), t_now) for e in msg["sensors"]]
    levels = [max((lv[i] for lv in per_sensor if lv[i] is not None), default=None) for i in range(BUCKETS)]
    spans: list[list[float]] = []
    for light in msg["lights"]:
        spans += on_spans(series(light), t_now)
    connection.send_result(msg["id"], {"levels": levels, "on": merge_spans(spans)})


@websocket_api.websocket_command({vol.Required("type"): WS_LIGHT_ROLE_SET, vol.Required("entity_id"): cv.entity_id, vol.Required("role"): cv.string})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_light_role_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Give a light its role in themes: primary, ambient or tertiary (administrators)."""
    try:
        await hass.data[DOMAIN]["light_roles"].async_set(msg["entity_id"], msg["role"])
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    connection.send_result(msg["id"], {"roles": hass.data[DOMAIN]["light_roles"].all()})


@websocket_api.websocket_command({vol.Required("type"): WS_HYBRID_SAVE, vol.Required("hybrid"): dict})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_hybrid_save(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Add or change a hybrid scene (administrators)."""
    try:
        hybrid = await _hybrids(hass).async_save_hybrid(msg["hybrid"])
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    connection.send_result(msg["id"], {"hybrid": hybrid})


@websocket_api.websocket_command({vol.Required("type"): WS_HYBRID_DELETE, vol.Required("hybrid_id"): cv.string})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_hybrid_delete(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Delete a hybrid scene (administrators). Its id is `hybrid_id`: `id` is the websocket message's own."""
    await _hybrids(hass).async_delete(msg["hybrid_id"])
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_WATCH})
@callback
def ws_watch(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the watch settings (which pages and items the watch shows) to the watch app and the Manager card."""
    watch = hass.data.get(DOMAIN, {}).get("watch")
    if watch is None:
        connection.send_error(msg["id"], "not_ready", "The watch settings aren't running")
        return
    connection.send_result(msg["id"], watch.config)


@websocket_api.websocket_command({vol.Required("type"): WS_WATCH_SET, vol.Required("config"): dict})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_watch_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Keep new watch settings (administrators only) and tell the watches."""
    watch = hass.data.get(DOMAIN, {}).get("watch")
    if watch is None:
        connection.send_error(msg["id"], "not_ready", "The watch settings aren't running")
        return
    kept = await watch.async_set(msg["config"])
    hass.bus.async_fire(EVENT_WATCH)
    connection.send_result(msg["id"], kept)


@websocket_api.websocket_command({vol.Required("type"): WS_MEDIA_SOURCES})
@callback
def ws_media_sources(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send which sources people moved between a media player's inputs and apps."""
    store = hass.data.get(DOMAIN, {}).get("media_sources")
    connection.send_result(msg["id"], store.moved if store is not None else {})


@websocket_api.websocket_command(
    {vol.Required("type"): WS_MEDIA_SOURCES_MOVE, vol.Required("entity_id"): str, vol.Required("source"): str, vol.Required("kind"): vol.In(["input", "app"])}
)
@websocket_api.async_response
async def ws_media_sources_move(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Move one source of a media player to its inputs or its apps (anyone signed in)."""
    store = hass.data.get(DOMAIN, {}).get("media_sources")
    if store is None:
        connection.send_error(msg["id"], "not_ready", "The media sources aren't running")
        return
    connection.send_result(msg["id"], await store.async_move(msg["entity_id"], msg["source"], msg["kind"]))


@websocket_api.websocket_command({vol.Required("type"): WS_COLOURS})
@callback
def ws_colours(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the palettes (shipped colours with the owner's changes) to the apps, the watch and the dashboards."""
    colours = hass.data.get(DOMAIN, {}).get("colours")
    if colours is None:
        connection.send_error(msg["id"], "not_ready", "The colours aren't running")
        return
    connection.send_result(msg["id"], colours.config)


@websocket_api.websocket_command({vol.Required("type"): WS_COLOURS_SET, vol.Required("palettes"): dict})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_colours_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Keep new palette changes (administrators only) and tell everything that shows them."""
    colours = hass.data.get(DOMAIN, {}).get("colours")
    if colours is None:
        connection.send_error(msg["id"], "not_ready", "The colours aren't running")
        return
    kept = await colours.async_set(msg["palettes"])
    hass.bus.async_fire(EVENT_COLOURS)
    connection.send_result(msg["id"], kept)


@websocket_api.websocket_command({vol.Required("type"): WS_MANAGER_WHOAMI})
@websocket_api.require_admin
@callback
def ws_manager_whoami(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Who is signed in to the Manager website (administrators only), and how many proposals wait."""
    proposals = hass.data.get(DOMAIN, {}).get("proposals")
    connection.send_result(msg["id"], {"name": connection.user.name, "admin": True, "pending": len(proposals.pending) if proposals else 0, "ready": proposals is not None})


_ICON_NAMES: set[str] | None = None


async def _icon_names(hass: HomeAssistant) -> set[str] | None:
    """The names in the house's icon set (read once from the file Home Assistant serves), or None if it cannot be read."""
    global _ICON_NAMES
    if _ICON_NAMES is None:
        def read() -> set[str] | None:
            try:
                return set(json.loads((FRONTEND_DIR / "clive" / "icons.json").read_text(encoding="utf-8"))["icons"])
            except (OSError, ValueError, KeyError):
                return None

        _ICON_NAMES = await hass.async_add_executor_job(read)
    return _ICON_NAMES


def _proposals_or_error(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]):
    proposals = hass.data.get(DOMAIN, {}).get("proposals")
    if proposals is None:
        connection.send_error(msg["id"], "not_ready", "The Manager proposals aren't running")
    return proposals


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_MANAGER_PROPOSE,
        vol.Required("kind"): cv.string,
        vol.Optional("change"): dict,
        vol.Optional("restore"): int,
        vol.Optional("note"): vol.Any(None, cv.string),
        vol.Optional("urgent", default=False): bool,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_manager_propose(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send a change for checking (administrators only). Nothing changes yet, unless it is marked urgent: then it is applied at once."""
    proposals = _proposals_or_error(hass, connection, msg)
    if proposals is None:
        return
    try:
        colours = hass.data.get(DOMAIN, {}).get("colours")
        palette_keys = set(colours.config["palettes"]) if colours is not None else None
        item = await proposals.async_propose(
            msg["kind"], msg.get("change"), msg.get("note"), connection.user.name, msg["urgent"], msg.get("restore"), palette_keys, await _icon_names(hass),
        )
        if msg["urgent"]:
            if msg["kind"] not in ("palette", "cards"):
                raise ValueError("Clive changes dashboards when checking, so an icon or layout cannot be applied at once: send it without urgent and ask Clive")
            if colours is None:
                raise ValueError("The colours aren't running")
            item = await proposals.async_apply(item["id"], connection.user.name, colours)
            hass.bus.async_fire(EVENT_COLOURS)
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    connection.send_result(msg["id"], item)


@websocket_api.websocket_command({vol.Required("type"): WS_MANAGER_PROPOSALS, vol.Optional("status"): vol.In(["pending", "applied", "declined", "all"])})
@websocket_api.require_admin
@callback
def ws_manager_proposals(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The proposals, newest first (all of them, or one status)."""
    proposals = _proposals_or_error(hass, connection, msg)
    if proposals is not None:
        connection.send_result(msg["id"], proposals.listing(msg.get("status")))


@websocket_api.websocket_command(
    {vol.Required("type"): WS_MANAGER_RESOLVE, vol.Required("id"): cv.string, vol.Required("outcome"): vol.In(["applied", "declined"]), vol.Optional("reason"): vol.Any(None, cv.string)}
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_manager_resolve(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Apply or decline a waiting proposal (administrators only; Claude does the same through the services)."""
    proposals = _proposals_or_error(hass, connection, msg)
    if proposals is None:
        return
    try:
        if msg["outcome"] == "applied":
            pending = proposals.get(msg["id"])
            if pending is not None and pending["kind"] not in ("palette", "cards"):
                raise ValueError("Clive makes this change on the dashboard when checking it, so it cannot be applied from here")
            colours = hass.data.get(DOMAIN, {}).get("colours")
            if colours is None:
                raise ValueError("The colours aren't running")
            item = await proposals.async_apply(msg["id"], connection.user.name, colours)
            hass.bus.async_fire(EVENT_COLOURS)
        else:
            item = await proposals.async_resolve(msg["id"], "declined", msg.get("reason"), connection.user.name)
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    connection.send_result(msg["id"], item)


@websocket_api.websocket_command({vol.Required("type"): WS_MANAGER_VERSIONS, vol.Required("kind"): cv.string})
@websocket_api.require_admin
@callback
def ws_manager_versions(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The past versions of one kind of setting (what each applied change replaced), newest first, to compare or restore."""
    proposals = _proposals_or_error(hass, connection, msg)
    if proposals is not None:
        connection.send_result(msg["id"], proposals.version_list(msg["kind"]))


@websocket_api.websocket_command({vol.Required("type"): WS_MANAGER_DESIGN})
@websocket_api.require_admin
@callback
def ws_manager_design(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """What the Manager has recorded as chosen: each card's palette and note."""
    proposals = _proposals_or_error(hass, connection, msg)
    if proposals is not None:
        connection.send_result(msg["id"], {"cards": proposals.cards, "groups": proposals.groups})


@websocket_api.websocket_command({vol.Required("type"): WS_MANAGER_GROUPS_SET, vol.Required("groups"): dict})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_manager_groups_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Keep how the owner groups the palettes on the website (palette key to group name). It only changes how they are listed, so it applies at once."""
    proposals = _proposals_or_error(hass, connection, msg)
    if proposals is not None:
        connection.send_result(msg["id"], {"groups": await proposals.async_set_groups(msg["groups"])})

@websocket_api.websocket_command({vol.Required("type"): WS_ICONS})
@callback
def ws_icons(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send the mode icons (built-in and changed) to the cards and the app."""
    icons = hass.data.get(DOMAIN, {}).get("icons")
    if icons is None:
        connection.send_error(msg["id"], "not_ready", "Icons aren't running")
        return
    connection.send_result(msg["id"], icons.as_dict())


@websocket_api.websocket_command(
    {vol.Required("type"): WS_ICON_SET, vol.Required("group"): cv.string, vol.Required("key"): cv.string, vol.Optional("icon"): vol.Any(None, cv.string)}
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_icon_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change one mode's icon (or put the built-in one back with no icon)."""
    icons = hass.data.get(DOMAIN, {}).get("icons")
    if icons is None:
        connection.send_error(msg["id"], "not_ready", "Icons aren't running")
        return
    try:
        await icons.async_set(msg["group"], msg["key"], msg.get("icon"))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    hass.bus.async_fire(EVENT_ICONS)
    connection.send_result(msg["id"], icons.as_dict())


@websocket_api.websocket_command({vol.Required("type"): WS_SCENE_SAVE, vol.Required("scene"): CUSTOM_SCENE})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_scene_save(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Add or update a custom scene from the scene builder."""
    scene = msg["scene"]
    if scene["kind"] == "colour" and not scene["colors"]:
        connection.send_error(msg["id"], "invalid", "A colour scene needs at least one colour")
        return
    try:
        key = await _library(hass).async_save_scene(scene)
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    async_dispatcher_send(hass, SIGNAL_LIBRARY)
    connection.send_result(msg["id"], {"key": key})


@websocket_api.websocket_command({
    vol.Required("type"): WS_SCENE_LOOK, vol.Required("key"): cv.string, vol.Optional("icon"): vol.Any(None, cv.string), vol.Optional("ink"): vol.Any(None, cv.string),
})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_scene_look(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Choose a scene's icon and icon colour (white or black), for built-in scenes too; sent with neither it goes back to the default."""
    try:
        look = await _library(hass).async_set_look(msg["key"], msg.get("icon"), msg.get("ink"))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    async_dispatcher_send(hass, SIGNAL_LIBRARY)
    connection.send_result(msg["id"], look)


@websocket_api.websocket_command({vol.Required("type"): WS_SCENE_DELETE, vol.Required("key"): cv.string})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_scene_delete(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Delete a custom scene."""
    await _library(hass).async_delete_scene(msg["key"])
    async_dispatcher_send(hass, SIGNAL_LIBRARY)
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SCENE_PREVIEW,
        vol.Required("entity_id"): cv.entity_ids,
        vol.Required("scene"): CUSTOM_SCENE,
    }
)
@websocket_api.async_response
async def ws_scene_preview(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Try an unsaved scene from the builder on real lights."""
    scene = msg["scene"]
    if scene["kind"] == "colour" and not scene["colors"]:
        connection.send_error(msg["id"], "invalid", "A colour scene needs at least one colour")
        return
    await async_apply(hass, msg["entity_id"], scene.get("key") or "preview", normalise(scene))
    connection.send_result(msg["id"], {})


async def _async_ensure_resource(hass: HomeAssistant, url: str) -> None:
    """Keep a dashboard resource for the cards, at the current version.

    Pages always get the stored resource list, so the cards load even when a
    page is opened while HA is still starting, before this integration has
    added its extra module URL. Both use the same URL, so the browser loads
    the bundle once.
    """
    try:
        resources = hass.data[LOVELACE_DATA].resources
        if getattr(resources, "async_create_item", None) is None:
            return  # resources are managed in YAML
        await resources.async_get_info()  # loads the stored list
        base = f"{URL_BASE}/{CARDS_FILE}"
        ours = [item for item in resources.async_items() if str(item.get("url", "")).startswith(base)]
        if not ours:
            await resources.async_create_item({"res_type": "module", "url": url})
            return
        if ours[0]["url"] != url:
            await resources.async_update_item(ours[0]["id"], {"res_type": "module", "url": url})
        for extra in ours[1:]:
            await resources.async_delete_item(extra["id"])
    except Exception as err:  # noqa: BLE001 - the extra module URL still loads the cards
        _LOGGER.warning("Couldn't register the cards as a dashboard resource: %s", err)


async def _async_remove_resource(hass: HomeAssistant) -> None:
    try:
        resources = hass.data[LOVELACE_DATA].resources
        if getattr(resources, "async_delete_item", None) is None:
            return
        await resources.async_get_info()
        base = f"{URL_BASE}/{CARDS_FILE}"
        for item in list(resources.async_items()):
            if str(item.get("url", "")).startswith(base):
                await resources.async_delete_item(item["id"])
    except Exception as err:  # noqa: BLE001
        _LOGGER.warning("Couldn't remove the cards' dashboard resource: %s", err)


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_PLACES,
        vol.Required("person"): cv.entity_id,
        vol.Required("places"): [
            vol.Schema({vol.Required("zone"): cv.entity_id, vol.Optional("name", default=""): cv.string})
        ],
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_places(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Set a person's places: the zones they go to, each with their name for it."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set_places(msg["person"], msg["places"])
    connection.send_result(msg["id"], {"people": people.people()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_CARS,
        vol.Required("person"): cv.entity_id,
        vol.Required("cars"): [cv.string],
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_cars(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Set a person's cars (car device ids)."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set_cars(msg["person"], msg["cars"])
    connection.send_result(msg["id"], {"people": people.people()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_COMPUTER,
        vol.Required("entity_id"): cv.entity_id,
        vol.Required("computer"): cv.boolean,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_computer(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Mark a device as a personal device / computer (a laptop that shows as a media player) or as a TV or speaker again; computers are left out of Media."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set_computer(msg["entity_id"], bool(msg["computer"]))
    connection.send_result(msg["id"], {"computers": people.computers()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_ACCESS,
        vol.Required("key"): cv.string,
        vol.Required("people"): [cv.entity_id],
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_access(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Set who can use a device (or entity); no people makes it everyone's again (for a TV or speaker: administrators only). Administrators always see everything."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set_access(msg["key"], msg["people"])
    connection.send_result(msg["id"], {"access": people.access(), "visible": people.access_entities()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PEOPLE_TRACKING,
        vol.Required("person"): cv.entity_id,
        vol.Required("tracker"): cv.entity_id,
        vol.Required("on"): cv.boolean,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_tracking(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Make a phone show where someone is, or not."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    try:
        await people.async_set_tracking(msg["person"], msg["tracker"], msg["on"])
    except ValueError as err:
        connection.send_error(msg["id"], "not_found", str(err))
        return
    connection.send_result(msg["id"], {"people": people.people()})


@websocket_api.websocket_command(
    {vol.Required("type"): WS_PEOPLE_MAIN_PHONE, vol.Optional("person"): cv.entity_id, vol.Required("service"): cv.string, vol.Required("on"): cv.boolean}
)
@websocket_api.async_response
async def ws_people_main_phone(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Make a phone the one that says where a person is (their other Church Drive phones then don't), or put it back. Anyone may change their own; an administrator may name the person."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    me = people.person_for_user(connection.user.id if connection.user else None)
    person = msg.get("person") or me
    if person != me and not (connection.user and connection.user.is_admin):
        connection.send_error(msg["id"], "unauthorized", "Only an administrator can change someone else's phone")
        return
    if not person:
        connection.send_error(msg["id"], "no_person", "This login isn't linked to a person")
        return
    try:
        await people.async_set_main_phone(person, msg["service"], msg["on"])
    except ValueError as err:
        connection.send_error(msg["id"], "not_found", str(err))
        return
    connection.send_result(msg["id"], {"people": people.people(), "me": me})


@websocket_api.websocket_command(
    {vol.Required("type"): WS_PEOPLE_SETTINGS, vol.Required("stale_hours"): vol.Coerce(float)}
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_people_settings(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """How many hours before a location counts as old."""
    people = _people(hass)
    if people is None:
        connection.send_error(msg["id"], "not_ready", "People and notifications aren't running")
        return
    await people.async_set_stale_hours(msg["stale_hours"])
    connection.send_result(msg["id"], {"stale_hours": people.stale_hours(), "people": people.people()})


def _inbox(hass: HomeAssistant) -> Inbox | None:
    return hass.data.get(DOMAIN, {}).get("inbox")


def _person_of(hass: HomeAssistant, connection: websocket_api.ActiveConnection) -> str | None:
    """The first name of the person signed in on this connection, if they are one."""
    people = _people(hass)
    if people is None:
        return None
    user = connection.user.id
    return next((p["first"] for p in people.people() if p["user_id"] == user), None)


@websocket_api.websocket_command({vol.Required("type"): WS_INBOX})
@callback
def ws_inbox(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The signed-in person's batches of tasks waiting to be checked, and the lists they can go on."""
    inbox = _inbox(hass)
    if inbox is None:
        connection.send_error(msg["id"], "not_ready", "The task inbox isn't running")
        return
    connection.send_result(msg["id"], {"batches": inbox.batches(_person_of(hass, connection)), "lists": inbox.lists()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_INBOX_SUBMIT,
        vol.Required("text"): cv.string,
        vol.Optional("source", default=""): cv.string,
        vol.Optional("auto_add", default=False): cv.boolean,
    }
)
@websocket_api.async_response
async def ws_inbox_submit(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Send text (shared or highlighted on the phone) to be turned into tasks for checking."""
    inbox = _inbox(hass)
    if inbox is None:
        connection.send_error(msg["id"], "not_ready", "The task inbox isn't running")
        return
    result = await inbox.async_submit(
        msg["text"], msg["source"], _person_of(hass, connection), msg["auto_add"], context=connection.context(msg)
    )
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_INBOX_CONFIRM,
        vol.Required("batch"): cv.string,
        vol.Optional("tasks"): [TASK_EDIT],
        vol.Optional("shopping"): SHOPPING_CHOICE,
    }
)
@websocket_api.async_response
async def ws_inbox_confirm(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Add a batch's checked tasks (as edited) to their lists."""
    inbox = _inbox(hass)
    if inbox is None:
        connection.send_error(msg["id"], "not_ready", "The task inbox isn't running")
        return
    try:
        added = await inbox.async_confirm(msg["batch"], msg.get("tasks"), connection.context(msg), msg.get("shopping"))
    except KeyError:
        connection.send_error(msg["id"], "not_found", "That batch has already been dealt with")
        return
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"added": added})


@websocket_api.websocket_command({vol.Required("type"): WS_INBOX_DISMISS, vol.Required("batch"): cv.string})
@websocket_api.async_response
async def ws_inbox_dismiss(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Throw a batch away without adding anything."""
    inbox = _inbox(hass)
    if inbox is None:
        connection.send_error(msg["id"], "not_ready", "The task inbox isn't running")
        return
    await inbox.async_dismiss(msg["batch"], connection.context(msg))
    connection.send_result(msg["id"], {})


def _shopping(hass: HomeAssistant) -> Shopping | None:
    return hass.data.get(DOMAIN, {}).get("shopping")


def _shopping_ws(func):
    """Shopping websocket commands: find the lists, turn a bad request into an error the app can show."""

    async def wrapper(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        shopping = _shopping(hass)
        if shopping is None:
            connection.send_error(msg["id"], "not_ready", "Shopping lists aren't running")
            return
        try:
            result = await func(hass, shopping, connection, msg)
        except KeyError:
            connection.send_error(msg["id"], "not_found", "That shopping list or item is gone")
            return
        except ValueError as err:
            connection.send_error(msg["id"], "invalid_format", str(err))
            return
        connection.send_result(msg["id"], result)

    wrapper.__name__ = func.__name__
    return wrapper


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING})
@callback
def ws_shopping(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Every shopping list (the signed-in person's first), what wasn't available last time, and the places a list can name."""
    shopping = _shopping(hass)
    if shopping is None:
        connection.send_error(msg["id"], "not_ready", "Shopping lists aren't running")
        return
    connection.send_result(
        msg["id"],
        {
            "lists": shopping.lists(), "mine": _person_of(hass, connection), "missed": shopping.missed(), "swaps": shopping.swap_offers(),
            "zones": shopping.zones(), "people": shopping.firsts(),
            # The aisles items are sorted into (in shop order), what Clive suggests adding, and who is in a shop now.
            "categories": shopping.aisle_names(), "aisles": shopping.aisles(), "remembered": shopping.remembered(), "suggestions": shopping.suggestions(), "now": shopping.shopping_now(), "offer": shopping.offer(), "last_shop": shopping.last_shop(),
        },
    )


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SHOPPING_CREATE,
        vol.Optional("name", default=""): cv.string,
        vol.Optional("people", default=[]): [cv.string],
        vol.Optional("date", default=""): cv.string,
        vol.Optional("time", default=""): cv.string,
        vol.Optional("places", default=[]): [PLACE],
        # An item is its text, or (a step with its own reminders) {text, place, at}.
        vol.Optional("items", default=[]): [vol.Any(cv.string, vol.Schema({vol.Required("text"): cv.string, vol.Optional("place"): PLACE, vol.Optional("at"): cv.string}, extra=vol.ALLOW_EXTRA))],
        vol.Optional("include_missed", default=True): cv.boolean,
        vol.Optional("kind", default="shopping"): vol.In(["shopping", "steps", "project"]),
        vol.Optional("ordered", default=True): cv.boolean,
        vol.Optional("per_step", default=False): cv.boolean,
    }
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_create(hass, shopping, connection, msg):
    """Make a shopping list, or a steps list (kind "steps": a checklist done the same way). Anything not available last time is added to a shopping list and reported back as 'offered'."""
    people = msg["people"] or [p for p in [_person_of(hass, connection)] if p]
    return await shopping.async_create(
        msg["name"], people, msg["date"], msg["places"], msg["items"], msg["include_missed"], connection.context(msg), msg["time"], msg["kind"], msg["ordered"], msg["per_step"]
    )


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SHOPPING_UPDATE,
        vol.Required("list"): cv.string,
        vol.Optional("name"): cv.string,
        vol.Optional("people"): [cv.string],
        vol.Optional("date"): cv.string,
        vol.Optional("time"): cv.string,
        vol.Optional("places"): [PLACE],
        vol.Optional("per_step"): cv.boolean,
        vol.Optional("ordered"): cv.boolean,
    }
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_update(hass, shopping, connection, msg):
    """Rename a list, change who it is for, its date, time or places."""
    return {
        "list": await shopping.async_update(
            msg["list"], msg.get("name"), msg.get("people"), msg.get("date"), msg.get("places"), connection.context(msg), msg.get("time"), msg.get("ordered"), msg.get("per_step")
        )
    }


@websocket_api.websocket_command(
    {vol.Required("type"): WS_SHOPPING_ADD, vol.Required("list"): cv.string, vol.Required("items"): [vol.Any(cv.string, dict)]}
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_add(hass, shopping, connection, msg):
    """Add items to a list."""
    return await shopping.async_add_items(msg["list"], msg["items"], connection.context(msg))


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SHOPPING_ITEM,
        vol.Required("list"): cv.string,
        vol.Required("item"): cv.string,
        vol.Required("status"): vol.In([*STATUSES, "remove"]),
    }
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_item(hass, shopping, connection, msg):
    """Mark an item open, bought or unavailable, or remove it. The list finishes when none is left open."""
    if msg["status"] == "remove":
        return {"list": await shopping.async_remove_item(msg["list"], msg["item"], connection.context(msg))}
    return {"list": await shopping.async_set_item(msg["list"], msg["item"], msg["status"], connection.context(msg))}


@websocket_api.websocket_command(
    {vol.Required("type"): WS_SHOPPING_RENAME, vol.Required("list"): cv.string, vol.Required("item"): cv.string, vol.Required("text"): cv.string}
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_rename(hass, shopping, connection, msg):
    """Change the words of one item or step."""
    return {"list": await shopping.async_rename_item(msg["list"], msg["item"], msg["text"], connection.context(msg))}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_SPLIT, vol.Required("list"): cv.string, vol.Required("item"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_split(hass, shopping, connection, msg):
    """Shopping mode's Confirm: what is in the trolley is bought and the rest is carried over for next time."""
    return {"list": await shopping.async_split_item(msg["list"], msg["item"], connection.context(msg))}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_FOUND, vol.Required("list"): cv.string, vol.Required("text"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_found(hass, shopping, connection, msg):
    """The missing part of an item was found: it goes in the trolley."""
    return {"list": await shopping.async_found(msg["list"], msg["text"], connection.context(msg))}


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SHOPPING_SUBSTITUTE, vol.Required("list"): cv.string, vol.Required("original"): cv.string, vol.Required("text"): cv.string,
        vol.Optional("qty", default=1): vol.Coerce(int), vol.Optional("ean"): cv.string,
    }
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_substitute(hass, shopping, connection, msg):
    """Something was not available and something else was bought instead: it goes in the trolley and Clive remembers the swap."""
    return {"list": await shopping.async_substitute(msg["list"], msg["original"], msg["text"], msg["qty"], msg.get("ean"), connection.context(msg))}


@websocket_api.websocket_command(
    {vol.Required("type"): WS_SHOPPING_STEP_REMINDER, vol.Required("list"): cv.string, vol.Required("item"): cv.string, vol.Optional("place"): vol.Any(None, PLACE), vol.Optional("at", default=""): cv.string}
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_step_reminder(hass, shopping, connection, msg):
    """Set (or clear) the place and the time one step of a steps list reminds at."""
    return {"list": await shopping.async_step_reminder(msg["list"], msg["item"], msg.get("place"), msg["at"], connection.context(msg))}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_OVERDUE_OK, vol.Required("list"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_overdue_ok(hass, shopping, connection, msg):
    """Leave the reminders of the overdue steps as they are (do not ask again)."""
    return {"list": await shopping.async_overdue_ok(msg["list"], connection.context(msg))}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_USE_SUBSTITUTE, vol.Required("list"): cv.string, vol.Required("original"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_use_substitute(hass, shopping, connection, msg):
    """Put the remembered substitute on the list in place of a missed item (one tap)."""
    return {"list": await shopping.async_use_substitute(msg["list"], msg["original"], connection.context(msg))}


@websocket_api.websocket_command(
    {vol.Required("type"): WS_SHOPPING_FINISH, vol.Required("list"): cv.string, vol.Optional("drop", default=[]): vol.All(cv.ensure_list, [cv.string])}
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_finish(hass, shopping, connection, msg):
    """Shopping mode's Finish: part-done items are confirmed and the items not wanted next week are removed."""
    return {"list": await shopping.async_finish(msg["list"], msg["drop"], connection.context(msg))}


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SHOPPING_FIELDS, vol.Required("list"): cv.string, vol.Required("item"): cv.string,
        vol.Optional("qty"): vol.Coerce(int), vol.Optional("pack"): vol.Coerce(int), vol.Optional("note"): cv.string, vol.Optional("cat"): cv.string,
        vol.Optional("got"): vol.Coerce(int),
    }
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_fields(hass, shopping, connection, msg):
    """Change an item's quantity, note or aisle."""
    result = {"list": await shopping.async_set_item_fields(msg["list"], msg["item"], msg.get("qty"), msg.get("note"), msg.get("cat"), connection.context(msg), msg.get("pack"), msg.get("got"))}
    # A pack size set by hand is learned: for the barcode it came from and for that kind of item (Snap to Shop).
    snap = _snap(hass)
    if snap is not None and msg.get("pack") is not None:
        item = next((i for i in result["list"]["items"] if i["id"] == msg["item"]), None)
        if item is not None:
            await snap.async_learn_pack(item["text"], item.get("ean"), msg["pack"])
    return result


@websocket_api.websocket_command(
    {vol.Required("type"): WS_SHOPPING_AISLES, vol.Required("aisles"): [cv.string], vol.Optional("renames", default={}): {cv.string: cv.string}}
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_aisles(hass, shopping, connection, msg):
    """Choose the shopping aisles, in shop order (the catch-all is always last). Renames say which old name became which new one."""
    names = await shopping.async_set_aisles(msg["aisles"], msg["renames"], connection.context(msg))
    return {"categories": names, "aisles": shopping.aisles(), "remembered": shopping.remembered()}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_FORGET_AISLE, vol.Required("key"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_forget_aisle(hass, shopping, connection, msg):
    """Stop always putting a product in the aisle the house chose for it."""
    await shopping.async_forget_aisle(msg["key"], connection.context(msg))
    return {"remembered": shopping.remembered()}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_DISMISS, vol.Required("text"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_dismiss(hass, shopping, connection, msg):
    """Turn down a suggested item: it is not suggested again for a few weeks."""
    await shopping.async_dismiss_suggestion(msg["text"], connection.context(msg))
    return {"suggestions": shopping.suggestions()}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_NOW, vol.Required("on"): cv.boolean, vol.Optional("place", default=""): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_now(hass, shopping, connection, msg):
    """Say the signed-in person has started (or finished) shopping, so the others see it."""
    first = _person_of(hass, connection)
    if not first:
        raise ValueError("This login isn't linked to a person")
    return {"now": await shopping.async_set_now(first, msg["on"], msg["place"], connection.context(msg))}


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_OFFER, vol.Required("accept"): cv.boolean})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_offer(hass, shopping, connection, msg):
    """Answer Clive's offer of the weekly grocery shop: make the trip for the signed-in person (the open items move onto it), or turn it down."""
    if not msg["accept"]:
        await shopping.async_dismiss_offer(connection.context(msg))
        return {"offer": shopping.offer()}
    first = _person_of(hass, connection)
    if not first:
        raise ValueError("This login isn't linked to a person")
    return await shopping.async_accept_offer(first, connection.context(msg))


@websocket_api.websocket_command({vol.Required("type"): WS_SHOPPING_DELETE, vol.Required("list"): cv.string})
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_delete(hass, shopping, connection, msg):
    """Delete a list and its tasks."""
    await shopping.async_delete(msg["list"], connection.context(msg))
    return {}

def _bins(hass: HomeAssistant) -> Bins | None:
    return hass.data.get(DOMAIN, {}).get("bins")


def _bins_ws(func):
    """Bin schedule websocket commands: a bad request or a photo/lookup that fails becomes an error the app can show."""

    async def wrapper(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        bins = _bins(hass)
        if bins is None:
            connection.send_error(msg["id"], "not_ready", "Bin days aren't running")
            return
        try:
            result = await func(hass, bins, connection, msg)
        except ValueError as err:
            connection.send_error(msg["id"], "invalid_format", str(err))
            return
        except HomeAssistantError as err:
            connection.send_error(msg["id"], "unavailable", f"Couldn't read that: {err}")
            return
        connection.send_result(msg["id"], result)

    wrapper.__name__ = func.__name__
    return wrapper


@websocket_api.websocket_command({vol.Required("type"): WS_BINS})
@websocket_api.async_response
@_bins_ws
async def ws_bins(hass, bins, connection, msg):
    """The bin schedule: the bins, the coming collections, the reminder hour and the address number."""
    return bins.schedule()


@websocket_api.websocket_command({vol.Required("type"): WS_BINS_PHOTO, vol.Required("image"): cv.string})
@websocket_api.async_response
@_bins_ws
async def ws_bins_photo(hass, bins, connection, msg):
    """A photo of the council's calendar read into collections, for the person to check (nothing is kept)."""
    return await bins.async_read_photo(msg["image"], connection.context(msg))


@websocket_api.websocket_command({vol.Required("type"): WS_BINS_LOOKUP, vol.Required("uprn"): cv.string})
@websocket_api.async_response
@_bins_ws
async def ws_bins_lookup(hass, bins, connection, msg):
    """The council's dates for an address number, for the person to check (nothing is kept)."""
    return {"status": "found", "collections": await bins.async_lookup(msg["uprn"])}


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_BINS_SAVE,
        vol.Required("collections"): [vol.Schema({vol.Required("date"): cv.string, vol.Required("bins"): [cv.string]})],
        vol.Optional("hour"): vol.All(vol.Coerce(int), vol.Range(min=0, max=23)),
        vol.Optional("uprn"): cv.string,
    }
)
@websocket_api.async_response
@_bins_ws
async def ws_bins_save(hass, bins, connection, msg):
    """Keeps the schedule the person checked (replacing the old one)."""
    return await bins.async_save(msg["collections"], msg.get("hour"), msg.get("uprn"))


def _snap(hass: HomeAssistant) -> Snap | None:
    return hass.data.get(DOMAIN, {}).get("snap")


def _snap_ws(func):
    """Snap to Shop websocket commands: a bad request or a model that can't answer becomes an error the app can show."""

    async def wrapper(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        snap = _snap(hass)
        if snap is None:
            connection.send_error(msg["id"], "not_ready", "Snap to Shop isn't running")
            return
        try:
            result = await func(hass, snap, connection, msg)
        except KeyError:
            connection.send_error(msg["id"], "not_found", "That shopping list is gone")
            return
        except ValueError as err:
            connection.send_error(msg["id"], "invalid_format", str(err))
            return
        except HomeAssistantError as err:
            connection.send_error(msg["id"], "unavailable", f"Couldn't read that photo: {err}")
            return
        connection.send_result(msg["id"], result)

    wrapper.__name__ = func.__name__
    return wrapper


@websocket_api.websocket_command({vol.Required("type"): WS_SNAP_BARCODE, vol.Required("code"): cv.string})
@websocket_api.async_response
@_snap_ws
async def ws_snap_barcode(hass, snap, connection, msg):
    """A scanned barcode: its name, and the list it went on, or why the person is asked."""
    return await snap.async_barcode(msg["code"], connection.context(msg))


@websocket_api.websocket_command({vol.Required("type"): WS_SNAP_PHOTO, vol.Required("image"): cv.string, vol.Required("mode"): vol.In(["product", "list", "auto"]), vol.Optional("ean"): cv.string})
@websocket_api.async_response
@_snap_ws
async def ws_snap_photo(hass, snap, connection, msg):
    """A photo of a product (put on its list when clear) or of a list or receipt (the items found, to tick)."""
    return await snap.async_photo(msg["image"], msg["mode"], connection.context(msg), msg.get("ean", ""))


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SNAP_ADD,
        vol.Optional("list"): cv.string,
        vol.Optional("new_list"): cv.string,
        vol.Required("items"): [vol.Schema({vol.Required("text"): cv.string, vol.Optional("ean"): cv.string})],
    }
)
@websocket_api.async_response
@_snap_ws
async def ws_snap_add(hass, snap, connection, msg):
    """Put what was snapped on the list the person chose, or on a new list with the name given (it is made first)."""
    return await snap.async_add(msg.get("list"), msg.get("new_list"), msg["items"], connection.context(msg))


@websocket_api.websocket_command({vol.Required("type"): WS_SNAP_FIX, vol.Required("ean"): cv.string, vol.Required("name"): cv.string})
@websocket_api.async_response
@_snap_ws
async def ws_snap_fix(hass, snap, connection, msg):
    """Name a barcode, or correct its name; the house keeps it as said."""
    return await snap.async_fix(msg["ean"], msg["name"])


@websocket_api.websocket_command({vol.Required("type"): WS_SNAP_LOOKUP, vol.Required("code"): cv.string})
@websocket_api.async_response
@_snap_ws
async def ws_snap_lookup(hass, snap, connection, msg):
    """A scanned barcode's product, for an item already on a list. Nothing is added."""
    return await snap.async_lookup(msg["code"])


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SNAP_APPLY, vol.Required("list"): cv.string, vol.Required("item"): cv.string, vol.Required("code"): cv.string,
        vol.Required("mode"): vol.In(["update", "link"]),
    }
)
@websocket_api.async_response
@_snap_ws
async def ws_snap_apply(hass, snap, connection, msg):
    """Use a scanned barcode on an item already on a list: update a typed item with the product's name and details, or link a photo item to the barcode."""
    return await snap.async_apply_scan(msg["list"], msg["item"], msg["code"], msg["mode"], connection.context(msg))


@websocket_api.websocket_command({vol.Required("type"): WS_SNAP_SETTINGS})
@websocket_api.async_response
@_snap_ws
async def ws_snap_settings(hass, snap, connection, msg):
    """The barcode sources, the AI Task entity that reads photos, and how sure a list guess must be."""
    return snap.settings()


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SNAP_SETTINGS_SET,
        vol.Optional("sources"): [cv.string],
        vol.Optional("ai_entity"): cv.string,
        vol.Optional("sure"): vol.Coerce(float),
        vol.Optional("keep_days"): vol.Coerce(int),
        vol.Optional("pack_sure"): vol.Coerce(float),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
@_snap_ws
async def ws_snap_settings_set(hass, snap, connection, msg):
    return await snap.async_set_settings(msg.get("sources"), msg.get("ai_entity"), msg.get("sure"), msg.get("keep_days"), msg.get("pack_sure"))


@websocket_api.websocket_command(
    {vol.Required("type"): WS_SHOPPING_IMPORT, vol.Optional("name", default="Shopping"): cv.string, vol.Optional("people", default=[]): [cv.string]}
)
@websocket_api.async_response
@_shopping_ws
async def ws_shopping_import(hass, shopping, connection, msg):
    """Move Home Assistant's own shopping list onto a new list here."""
    people = msg["people"] or [p for p in [_person_of(hass, connection)] if p] or ["everyone"]
    return await shopping.async_import_ha(people, msg["name"], connection.context(msg))


def _reminders(hass: HomeAssistant) -> Reminders | None:
    return hass.data.get(DOMAIN, {}).get("reminders")


@websocket_api.websocket_command({vol.Required("type"): WS_REMINDERS})
@callback
def ws_reminders(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Every task tied to a place, the places a task can be tied to, and the snooze lengths."""
    reminders = _reminders(hass)
    if reminders is None:
        connection.send_error(msg["id"], "not_ready", "Place reminders aren't running")
        return
    alerts = _task_alerts(hass)
    connection.send_result(
        msg["id"], {
            "reminders": reminders.all(), "zones": reminders.zones(), "snooze_minutes": list(SNOOZE_MINUTES),
            # Shared tasks made for named people ({"list|uid": {for, by}}) and the people there are to pick from (only ever added to this reply).
            "assigned": alerts.assigned() if alerts else {}, "people": alerts.firsts() if alerts else [],
        }
    )


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_REMINDER_SET,
        vol.Required("list"): cv.entity_id,
        vol.Required("uid"): cv.string,
        vol.Optional("zone"): vol.Any(None, cv.entity_id),
        vol.Optional("who", default=[]): [cv.string],
    }
)
@websocket_api.async_response
async def ws_reminder_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Tie a task to a place, for the people it's for, or clear it (no zone)."""
    reminders = _reminders(hass)
    if reminders is None:
        connection.send_error(msg["id"], "not_ready", "Place reminders aren't running")
        return
    try:
        kept = await reminders.async_set(msg["list"], msg["uid"], msg.get("zone"), msg["who"])
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"reminder": kept})


def _task_alerts(hass: HomeAssistant) -> TaskAlerts | None:
    return hass.data.get(DOMAIN, {}).get("task_alerts")


@websocket_api.websocket_command({vol.Required("type"): WS_TASK_ALERTS})
@callback
def ws_task_alerts(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The lead (minutes before the due time) kept for each task that has one, and the lengths a task can have."""
    alerts = _task_alerts(hass)
    if alerts is None:
        connection.send_error(msg["id"], "not_ready", "Task alerts aren't running")
        return
    connection.send_result(msg["id"], {"leads": alerts.leads(), "options": list(LEADS)})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_TASK_ALERT_SET,
        vol.Required("list"): cv.entity_id,
        vol.Required("uid"): cv.string,
        vol.Optional("lead"): vol.Any(None, int),
    }
)
@websocket_api.async_response
async def ws_task_alert_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Set how long before its due time a task reminds (0 at the time), or clear it (no lead)."""
    alerts = _task_alerts(hass)
    if alerts is None:
        connection.send_error(msg["id"], "not_ready", "Task alerts aren't running")
        return
    try:
        kept = await alerts.async_set_lead(msg["list"], msg["uid"], msg.get("lead"))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"lead": kept})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_TASK_ASSIGN_SET,
        vol.Required("list"): cv.entity_id,
        vol.Required("uid"): cv.string,
        vol.Optional("who", default=[]): [cv.string],
        vol.Optional("by", default=""): cv.string,
    }
)
@websocket_api.async_response
async def ws_task_assign_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Make a shared task for named people (who), or for everyone again (none, or Everyone). Only they see it and get its reminders."""
    alerts = _task_alerts(hass)
    if alerts is None:
        connection.send_error(msg["id"], "not_ready", "Task alerts aren't running")
        return
    try:
        kept = await alerts.async_set_assign(msg["list"], msg["uid"], msg["who"], msg["by"])
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"assigned": kept})


def _purifier_schedule(hass: HomeAssistant) -> PurifierSchedule | None:
    return hass.data.get(DOMAIN, {}).get("purifier_schedule")


@websocket_api.websocket_command({vol.Required("type"): WS_PURIFIER_SCHEDULE})
@callback
def ws_purifier_schedule(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The purifier's schedules (days, Auto and Sleep times, each with its "Mon-Fri Auto: 07:00-23:30" text), whether they run, and what's next."""
    sched = _purifier_schedule(hass)
    if sched is None:
        connection.send_error(msg["id"], "not_ready", "The purifier schedule isn't running")
        return
    connection.send_result(msg["id"], sched.status())


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PURIFIER_SCHEDULE_SET,
        vol.Optional("enabled"): bool,
        vol.Optional("entity"): cv.entity_id,
        vol.Optional("schedules"): [
            {
                vol.Optional("id"): cv.string,
                vol.Required("days"): [vol.All(vol.Coerce(int), vol.Range(min=0, max=6))],
                vol.Required("auto"): cv.string,
                vol.Required("sleep"): cv.string,
            }
        ],
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_purifier_schedule_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change the purifier schedules (only what's sent changes; a schedule list replaces the old one)."""
    sched = _purifier_schedule(hass)
    if sched is None:
        connection.send_error(msg["id"], "not_ready", "The purifier schedule isn't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type")}
    connection.send_result(msg["id"], await sched.async_set(change))


def _purifier_display(hass: HomeAssistant) -> PurifierDisplay | None:
    return hass.data.get(DOMAIN, {}).get("purifier_display")


@websocket_api.websocket_command({vol.Required("type"): WS_PURIFIER_DISPLAY})
@callback
def ws_purifier_display(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """What the purifier's display does in each mode (off, dim, bright or left alone), the purifier's modes and its display light."""
    display = _purifier_display(hass)
    if display is None:
        connection.send_error(msg["id"], "not_ready", "The purifier display settings aren't running")
        return
    connection.send_result(msg["id"], display.status())


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_PURIFIER_DISPLAY_SET,
        vol.Optional("enabled"): bool,
        vol.Optional("entity"): cv.entity_id,
        vol.Optional("modes"): {cv.string: vol.In(["keep", "off", "dim", "bright"])},
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_purifier_display_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change what the purifier's display does in each mode (only what's sent changes)."""
    display = _purifier_display(hass)
    if display is None:
        connection.send_error(msg["id"], "not_ready", "The purifier display settings aren't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type")}
    connection.send_result(msg["id"], await display.async_set(change))


def _blind_schedule(hass: HomeAssistant) -> BlindSchedule | None:
    return hass.data.get(DOMAIN, {}).get("blind_schedule")


@websocket_api.websocket_command({vol.Required("type"): WS_BLIND_SCHEDULE, vol.Required("entity"): cv.entity_id})
@callback
def ws_blind_schedule(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """One blind's schedules (days, Open and Close times, each with its "Mon-Fri Open 07:30 · Close 20:00" text), whether they run, and what's next."""
    sched = _blind_schedule(hass)
    if sched is None:
        connection.send_error(msg["id"], "not_ready", "The blind schedule isn't running")
        return
    connection.send_result(msg["id"], sched.status(msg["entity"]))


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_BLIND_SCHEDULE_SET,
        vol.Required("entity"): cv.entity_id,
        vol.Optional("enabled"): bool,
        vol.Optional("schedules"): [
            {
                vol.Optional("id"): cv.string,
                vol.Required("days"): [vol.All(vol.Coerce(int), vol.Range(min=0, max=6))],
                vol.Optional("open"): cv.string,
                vol.Optional("close"): cv.string,
                # A fan's or humidifier's speed or mode for its On time: a preset mode, or "percentage:NN".
                vol.Optional("mode"): cv.string,
            }
        ],
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_blind_schedule_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change one blind's schedules (only what's sent changes; a schedule list replaces the old one)."""
    sched = _blind_schedule(hass)
    if sched is None:
        connection.send_error(msg["id"], "not_ready", "The blind schedule isn't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type", "entity")}
    try:
        connection.send_result(msg["id"], await sched.async_set(msg["entity"], change))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))


def _heating_guard(hass: HomeAssistant) -> HeatingGuard | None:
    return hass.data.get(DOMAIN, {}).get("heating_guard")


def _guard_person(hass: HomeAssistant, connection: websocket_api.ActiveConnection) -> str:
    people = hass.data.get(DOMAIN, {}).get("people")
    return people.person_for_user(connection.user.id) if people is not None else ""


@websocket_api.websocket_command({vol.Required("type"): WS_HEATING_GUARD})
@callback
def ws_heating_guard(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Whether the caller sees the Off button on a thermostat, and which zones were switched off on purpose. An administrator also gets everyone's setting and the reasons given."""
    guard = _heating_guard(hass)
    if guard is None:
        connection.send_error(msg["id"], "not_ready", "The heating guard isn't running")
        return
    out = guard.status_for(_guard_person(hass, connection), connection.user.is_admin)
    if connection.user.is_admin:
        people = hass.data.get(DOMAIN, {}).get("people")
        out.update(guard.admin_view(people.people() if people is not None else []))
    connection.send_result(msg["id"], out)


@websocket_api.websocket_command({vol.Required("type"): WS_HEATING_GUARD_SET, vol.Required("person"): cv.entity_id, vol.Required("allowed"): bool})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_heating_guard_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """An administrator lets a person turn the heating off, or hides the Off button from them."""
    guard = _heating_guard(hass)
    if guard is None:
        connection.send_error(msg["id"], "not_ready", "The heating guard isn't running")
        return
    await guard.async_set_allowed(msg["person"], msg["allowed"])
    connection.send_result(msg["id"], {"ok": True})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_HEATING_GUARD_REASON,
        vol.Required("zone"): cv.slug,
        vol.Required("reason"): vol.In(GUARD_REASONS),
        vol.Required("action"): cv.string,
        vol.Optional("mode"): cv.string,
        vol.Optional("target"): vol.Coerce(float),
    }
)
@websocket_api.async_response
async def ws_heating_guard_reason(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Keep why somebody changed (or looked at changing) a thermostat by hand: too cold, too hot or just checking."""
    guard = _heating_guard(hass)
    if guard is None:
        connection.send_error(msg["id"], "not_ready", "The heating guard isn't running")
        return
    await guard.async_record(msg["zone"], msg["reason"], msg["action"], connection.user.id, msg.get("mode", ""), msg.get("target"))
    connection.send_result(msg["id"], {"ok": True})


def _routines(hass: HomeAssistant) -> Routines | None:
    return hass.data.get(DOMAIN, {}).get("routines")


@websocket_api.websocket_command({vol.Required("type"): WS_ROUTINES})
@callback
def ws_routines(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Clive's scheduled actions, soonest first (then the ones that are off or done), each with its "Tomorrow at 08:15" text and when it last ran."""
    routines = _routines(hass)
    if routines is None:
        connection.send_error(msg["id"], "not_ready", "Scheduled actions aren't running")
        return
    connection.send_result(msg["id"], {"routines": routines.all()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_ROUTINES_SET,
        # (Not "id": that is the websocket message's own id, which the app's connection sets over any "id" it is given.)
        vol.Optional("routine_id"): cv.string,
        vol.Optional("name"): cv.string,
        vol.Optional("entities"): [cv.entity_id],
        vol.Optional("action"): cv.string,
        vol.Optional("value"): vol.Any(None, vol.Coerce(float), cv.string),
        vol.Optional("when"): dict,
        vol.Optional("enabled"): bool,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_routines_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Make a scheduled action (no id) or change one (only what's sent changes: its name, devices, action, when, or on/off)."""
    routines = _routines(hass)
    if routines is None:
        connection.send_error(msg["id"], "not_ready", "Scheduled actions aren't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type", "routine_id")}
    try:
        if "routine_id" in msg:
            result = await routines.async_update(msg["routine_id"], change)
        else:
            result = await routines.async_add({**change, "by": connection.user.name if connection.user else "", "src": "user"})
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"routine": result})


@websocket_api.websocket_command({vol.Required("type"): WS_ROUTINES_DELETE, vol.Required("routine_id"): cv.string})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_routines_delete(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Remove a scheduled action."""
    routines = _routines(hass)
    if routines is None:
        connection.send_error(msg["id"], "not_ready", "Scheduled actions aren't running")
        return
    connection.send_result(msg["id"], {"removed": await routines.async_remove(msg["routine_id"])})

def _sensor_actions(hass: HomeAssistant) -> SensorActions | None:
    return hass.data.get(DOMAIN, {}).get("sensor_actions")


@websocket_api.websocket_command({vol.Required("type"): WS_SENSOR_ACTIONS})
@websocket_api.require_admin
@callback
def ws_sensor_actions(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The sensor actions that are set, and every motion or presence sensor the house has (with its readings and its own settings)."""
    actions = _sensor_actions(hass)
    if actions is None:
        connection.send_error(msg["id"], "not_ready", "Sensor actions aren't running")
        return
    connection.send_result(msg["id"], {"actions": actions.all(), "sensors": actions.candidates()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_SENSOR_ACTIONS_SET,
        # (Not "id": that is the websocket message's own id.)
        vol.Optional("action_id"): cv.string,
        vol.Optional("sensor"): cv.entity_id,
        vol.Optional("name"): cv.string,
        vol.Optional("lights"): [cv.entity_id],
        vol.Optional("on_action"): cv.string,
        vol.Optional("scene"): cv.string,
        vol.Optional("off_action"): cv.string,
        vol.Optional("off_delay"): vol.Coerce(int),
        vol.Optional("dim_pct"): vol.Coerce(int),
        vol.Optional("only_dark"): bool,
        vol.Optional("dark_lux"): vol.Coerce(int),
        vol.Optional("lux_sensor"): vol.Any(None, cv.string),
        vol.Optional("window"): vol.Any(None, dict),
        vol.Optional("pct"): vol.Coerce(int),
        vol.Optional("slots"): [dict],
        vol.Optional("off_if_on"): bool,
        vol.Optional("dim_warning"): bool,
        vol.Optional("sensors"): [cv.entity_id],
        vol.Optional("lux_sensors"): [cv.entity_id],
        vol.Optional("enabled"): bool,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_sensor_actions_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Make a sensor action (no action_id) or change one (only what's sent changes)."""
    actions = _sensor_actions(hass)
    if actions is None:
        connection.send_error(msg["id"], "not_ready", "Sensor actions aren't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type", "action_id")}
    try:
        result = await actions.async_set(msg.get("action_id"), change)
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], {"action": result})


@websocket_api.websocket_command({vol.Required("type"): WS_SENSOR_ACTIONS_DELETE, vol.Required("action_id"): cv.string})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_sensor_actions_delete(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Remove a sensor action (the sensor goes back to doing nothing here)."""
    actions = _sensor_actions(hass)
    if actions is None:
        connection.send_error(msg["id"], "not_ready", "Sensor actions aren't running")
        return
    connection.send_result(msg["id"], {"removed": await actions.async_remove(msg["action_id"])})


def _next_fields(nxt: Any) -> dict[str, Any]:
    """A device schedule's "next change" ({"at", "text"}, or text alone) as the Schedules list's `next` and `next_text`."""
    if isinstance(nxt, dict):
        return {"next": nxt.get("at"), "next_text": nxt.get("text")}
    return {"next": None, "next_text": nxt if isinstance(nxt, str) else None}


@websocket_api.websocket_command({vol.Required("type"): WS_SCHEDULES})
@callback
def ws_schedules(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Everything scheduled in the house, in one list for the app's Schedules page: Clive's actions, and the schedules set from device cards
    (blinds, fans and humidifiers, and the air purifier). Each: source (clive, device, purifier), id, title, lines (what happens and when), enabled,
    next (when it next runs, or null), entity, by, done (a one-off that has run)."""
    items: list[dict[str, Any]] = []
    routines = _routines(hass)
    for r in routines.all() if routines else []:
        items.append(
            {
                "source": "clive", "id": r["id"], "title": r["name"], "lines": [r["summary"].split(": ", 1)[-1].removesuffix(" (off)")],
                "enabled": r["enabled"], "next": r["next"], "entity": r["entities"][0], "by": r["by"], "done": bool(r.get("done")),
            }
        )

    def friendly(entity: str) -> str:
        state = hass.states.get(entity)
        return str((state.attributes.get("friendly_name") if state else None) or entity).strip()

    blinds = _blind_schedule(hass)
    for entity, cfg in (blinds._cfg.items() if blinds else []):
        if not cfg["schedules"]:
            continue
        status = blinds.status(entity)
        items.append(
            {
                "source": "device", "id": entity, "title": friendly(entity), "lines": [s["summary"] for s in status["schedules"]],
                "enabled": status["enabled"], **_next_fields(status["next"]),
                "entity": entity, "by": "", "done": False,
            }
        )
    purifier = _purifier_schedule(hass)
    if purifier is not None:
        status = purifier.status()
        if status["schedules"]:
            nxt = status["next"]
            items.append(
                {
                    "source": "purifier", "id": status["entity"], "title": friendly(status["entity"]), "lines": [s["summary"] for s in status["schedules"]],
                    "enabled": status["enabled"], **_next_fields(nxt),
                    "entity": status["entity"], "by": "", "done": False,
                }
            )
    connection.send_result(msg["id"], {"schedules": items})


# House automations that run at a set time and appear in Upcoming: the automation's name -> (what it says, its kind, the card it is set on).
UPCOMING_AUTOMATIONS = {"Battery Notes: Weekly Status Report": ("Weekly battery report", "report", "House")}


def _hm(value: Any) -> str | None:
    text = str(value or "")[:5]
    return text if len(text) == 5 and text[2] == ":" else None


def _clock(hass: HomeAssistant) -> Clock | None:
    return hass.data.get(DOMAIN, {}).get("clock")


def _clock_view(item: dict[str, Any], who: str, now: Any) -> dict[str, Any]:
    ring = clock_next(item, now)
    return {
        "id": item["id"], "kind": item["kind"], "title": clock_title(item), "where": item.get("where", ""), "owner": item.get("owner", ""),
        "mine": clock_mine(item, who), "time": item.get("time", ""), "days": item.get("days", []), "duration": item.get("duration", 0),
        "ends": item.get("ends", ""), "device": item.get("device", ""), "at": ring.replace(tzinfo=None).isoformat(timespec="minutes") if ring else "",
    }


@websocket_api.websocket_command({vol.Required("type"): WS_CLOCK})
@callback
def ws_clock(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Timers and alarms the signed-in person may see: an administrator sees everyone's, anyone else their own and the Clive devices' (satellites, wall
    panels). Each: id, kind (timer or alarm), title, where (where it was set), owner, mine, time, days, duration, ends and at (when it next rings)."""
    clock = _clock(hass)
    if clock is None:
        connection.send_error(msg["id"], "not_ready", "Timers and alarms aren't running")
        return
    who = _person_of(hass, connection) or ""
    now = dt_util.now()
    items = clock_visible(clock.all(), who, bool(connection.user and connection.user.is_admin))
    connection.send_result(msg["id"], {"items": [_clock_view(i, who, now) for i in items]})


@websocket_api.websocket_command({vol.Required("type"): WS_CLOCK_CANCEL, vol.Required("id"): str})
@websocket_api.async_response
async def ws_clock_cancel(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Cancel a timer or alarm: its owner may, and so may an administrator."""
    clock = _clock(hass)
    item = clock.get(msg["id"]) if clock else None
    if clock is None or item is None:
        connection.send_error(msg["id"], "not_found", "That timer or alarm has gone")
        return
    who = _person_of(hass, connection) or ""
    if not (connection.user and connection.user.is_admin) and not clock_mine(item, who):
        connection.send_error(msg["id"], "unauthorized", "That one is not yours")
        return
    connection.send_result(msg["id"], {"removed": await clock.async_remove(msg["id"])})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_CLOCK_ADD, vol.Required("id"): str, vol.Required("kind"): vol.In(["timer", "alarm"]), vol.Optional("name", default=""): str,
        vol.Optional("ends", default=""): str, vol.Optional("duration", default=0): int, vol.Optional("time", default=""): str, vol.Optional("days", default=[]): [int],
    }
)
@websocket_api.async_response
async def ws_clock_add(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """A phone made a timer or alarm for itself (it works with no house, so it is made there first) and tells the house, so it is in the list.
    Phones only: the owner is the signed-in person, and the phone rings it itself (armed)."""
    clock = _clock(hass)
    who = _person_of(hass, connection) or ""
    if clock is None or not who:
        connection.send_error(msg["id"], "not_ready", "Timers and alarms aren't running, or you are not a person here")
        return
    if clock.get(msg["id"]) is not None:
        connection.send_result(msg["id"], {"ok": True, "known": True})
        return
    from .clock_logic import clean_phone_item

    item = clean_phone_item(msg, who, dt_util.now())
    if item is None:
        connection.send_error(msg["id"], "invalid_format", "That timer or alarm doesn't make sense")
        return
    try:
        await clock.async_add(item)
    except ValueError as err:
        connection.send_error(msg["id"], "too_many", str(err))
        return
    connection.send_result(msg["id"], {"ok": True})


@websocket_api.websocket_command({vol.Required("type"): WS_CLOCK_ARMED, vol.Required("id"): str, vol.Optional("armed", default=True): bool})
@websocket_api.async_response
async def ws_clock_armed(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The owner's phone says it has set (or dropped) its own alarm for one of its timers or alarms: while it has, the house does not ring it as well."""
    clock = _clock(hass)
    item = clock.get(msg["id"]) if clock else None
    if clock is None or item is None or not clock_mine(item, _person_of(hass, connection) or ""):
        connection.send_error(msg["id"], "not_found", "That timer or alarm is not yours or has gone")
        return
    connection.send_result(msg["id"], {"ok": await clock.async_mark_armed(msg["id"], msg["armed"])})


@websocket_api.websocket_command({vol.Required("type"): WS_UPCOMING, vol.Optional("days"): vol.All(vol.Coerce(int), vol.Range(min=1, max=31))})
@websocket_api.async_response
async def ws_upcoming(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Everything the house does at a set time in the next `days` days (7 by default), soonest first: Clive's and hand-made routines, the schedules set
    from blind, fan, humidifier and air purifier device pages, the alarm tests, Eco or Off overnight heating and to-do tasks that are due. Each item:
    at, date, time, title, kind, src (clive, user, device), by, card, and tap (where tapping goes)."""
    now = dt_util.now()

    def friendly(entity: str) -> str:
        state = hass.states.get(entity)
        return str((state.attributes.get("friendly_name") if state else None) or entity).strip()

    routines = _routines(hass)
    blinds_obj = _blind_schedule(hass)
    blinds = {e: {**cfg, "name": friendly(e)} for e, cfg in (blinds_obj._cfg.items() if blinds_obj else [])}
    purifier_obj = _purifier_schedule(hass)
    purifier = None
    if purifier_obj is not None and purifier_obj._cfg.get("schedules"):
        purifier = {**purifier_obj._cfg, "name": friendly(purifier_obj._cfg["entity"])}
    tests = []
    tests_obj = hass.data.get(DOMAIN, {}).get("alarm_tests")
    if tests_obj is not None:
        for t in tests_obj.status()["tests"].values():
            if t.get("enabled") and t.get("next"):
                tests.append({"name": t["name"], "at": t["next"]["at"]})
    mode = hass.states.get("input_select.clive_overnight_mode")
    start = hass.states.get("input_datetime.clive_overnight_start")
    stop = hass.states.get("input_datetime.clive_overnight_end")
    overnight = {"mode": mode.state, "start": _hm(start.state), "end": _hm(stop.state)} if mode and start and stop else None
    tasks: list[dict[str, Any]] = []
    todo_ids = [s.entity_id for s in hass.states.async_all("todo")]
    if todo_ids:
        try:
            got = await hass.services.async_call("todo", "get_items", {"entity_id": todo_ids, "status": ["needs_action"]}, blocking=True, return_response=True)
        except Exception:  # noqa: BLE001 - tasks are a bonus: the rest of the list still goes
            got = {}
        for entity, body in (got or {}).items():
            for item in (body or {}).get("items", []):
                if not item.get("due"):
                    continue
                parts = str(item.get("description") or "").split(" · ")
                who = [w.strip() for w in parts[-1][4:].split(",")] if parts and parts[-1].lower().startswith("for ") and parts[-1].lower() != "for everyone" else []
                tasks.append({"title": item.get("summary", ""), "due": str(item["due"]), "for": who})
    # Car charging: the slots Octopus has planned, and the cheap-rate window for a plugged-in car on smart charge.
    def first_state(prefix: str, suffix: str) -> Any:
        return next((s for s in hass.states.async_all("binary_sensor") if s.entity_id.startswith(prefix) and s.entity_id.endswith(suffix)), None)

    off_peak = first_state("binary_sensor.octopus_energy_electricity_", "_off_peak")
    dispatching = first_state("binary_sensor.octopus_energy_", "_intelligent_dispatching")
    plug = hass.states.get("sensor.zappi_plug_status")
    role = hass.states.get("input_select.zappi_car_role")
    smart = hass.states.get("input_boolean.zappi_smart_charge")
    charging = None
    if hass.states.get("select.zappi_charge_mode") is not None and (dispatching is not None or off_peak is not None):
        charging = {
            "entity": "select.zappi_charge_mode",
            "plugged": bool(plug and plug.state not in ("EV Disconnected", "unavailable", "unknown")),
            "smart": bool(smart and smart.state == "on"),
            "role": role.state if role else "",
            "window_start": off_peak.attributes.get("next_start") if off_peak else None,
            "window_end": off_peak.attributes.get("next_end") if off_peak else None,
            "dispatches": [d for d in (dispatching.attributes.get("planned_dispatches") or []) if isinstance(d, dict) and d.get("start") and d.get("end")] if dispatching else [],
        }
    # House automations that run at a set time and are listed by name (read from their own config, so a changed time follows).
    automations: list[dict[str, Any]] = []
    try:
        loaded = await hass.async_add_executor_job(load_yaml, hass.config.path("automations.yaml"))
        automations = [a for a in loaded if isinstance(a, dict)] if isinstance(loaded, list) else []
    except Exception:  # noqa: BLE001 - a bonus: the rest of the list still goes
        automations = []
    # Clive's running timers (timer.clive_*): the app counts them down.
    timers: list[dict[str, Any]] = []
    for st in hass.states.async_all("timer"):
        fin = st.attributes.get("finishes_at")
        if st.state == "active" and fin and st.entity_id.startswith("timer.clive_"):
            name = str(st.attributes.get("friendly_name") or st.entity_id).strip()
            name = name[6:] if name.lower().startswith("clive ") else name
            raw = str(st.attributes.get("duration") or "0:00:00").split(":")
            try:
                secs = int(raw[0]) * 3600 + int(raw[1]) * 60 + int(float(raw[2]))
            except (ValueError, IndexError):
                secs = 0
            timers.append({"name": name[:1].upper() + name[1:] + " timer", "finishes": fin, "duration": secs, "entity": st.entity_id})
    clock_items: list[dict[str, Any]] = []
    clock_obj = _clock(hass)
    if clock_obj is not None:
        who = _person_of(hass, connection) or ""
        for c in clock_visible(clock_obj.all(), who, bool(connection.user and connection.user.is_admin)):
            clock_items.append({**c, "title": clock_title(c), "mine": clock_mine(c, who)})
    items = build_upcoming(
        now, msg.get("days", 7), routines=routines.items() if routines else [], names={}, blinds=blinds, words=blind_words,
        purifier=purifier, tests=tests, overnight=overnight, tasks=tasks,
        charging=charging, automations=automations, known_automations=UPCOMING_AUTOMATIONS, sun=routines.sun if routines else None, timers=timers, clock=clock_items,
    )
    connection.send_result(msg["id"], {"items": items, "now": now.replace(tzinfo=None).isoformat(timespec="minutes")})


def _alarm_tests(hass: HomeAssistant) -> AlarmTests | None:
    return hass.data.get(DOMAIN, {}).get("alarm_tests")


@websocket_api.websocket_command({vol.Required("type"): WS_ALARM_TESTS})
@callback
def ws_alarm_tests(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The monthly tests (house alarm, smoke and heat alarms, CO alarm): each one's day, time, whether it's on, what's next and what it tests."""
    tests = _alarm_tests(hass)
    if tests is None:
        connection.send_error(msg["id"], "not_ready", "The alarm tests aren't running")
        return
    connection.send_result(msg["id"], tests.status())


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_ALARM_TESTS_SET,
        vol.Required("kind"): vol.In(["alarm", "smoke", "co"]),
        vol.Optional("enabled"): bool,
        vol.Optional("day"): vol.All(vol.Coerce(int), vol.Range(min=1, max=31)),
        vol.Optional("time"): cv.string,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_alarm_tests_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change one test's schedule (only what's sent changes)."""
    tests = _alarm_tests(hass)
    if tests is None:
        connection.send_error(msg["id"], "not_ready", "The alarm tests aren't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type", "kind")}
    try:
        connection.send_result(msg["id"], await tests.async_set(msg["kind"], change))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))


def _alarm_lights(hass: HomeAssistant) -> AlarmLights | None:
    return hass.data.get(DOMAIN, {}).get("alarm_lights")


@websocket_api.websocket_command({vol.Required("type"): WS_ALARM_LIGHTS})
@callback
def ws_alarm_lights(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """What the lights do for an alarm: the settings, what's happening now, whether it's day, and the sensors' readings."""
    lights = _alarm_lights(hass)
    if lights is None:
        connection.send_error(msg["id"], "not_ready", "Alarm lights aren't running")
        return
    connection.send_result(msg["id"], lights.status())


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_ALARM_LIGHTS_SET,
        vol.Optional("enabled"): bool,
        vol.Optional("strobe"): [cv.entity_id],
        vol.Optional("constant"): [cv.entity_id],
        vol.Optional("sensors"): [cv.entity_id],
        vol.Optional("lux"): vol.Coerce(float),
        vol.Optional("rule"): vol.In(ALARM_LIGHT_RULES),
        vol.Optional("green_seconds"): vol.Coerce(float),
        vol.Optional("blue_seconds"): vol.Coerce(float),
        vol.Optional("method"): vol.In(ALARM_LIGHT_METHODS),
        vol.Optional("pulse_ms"): vol.Coerce(float),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_alarm_lights_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Change any of the alarm lights settings (only what's sent changes)."""
    lights = _alarm_lights(hass)
    if lights is None:
        connection.send_error(msg["id"], "not_ready", "Alarm lights aren't running")
        return
    change = {k: v for k, v in msg.items() if k not in ("id", "type")}
    connection.send_result(msg["id"], await lights.async_set(change))


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_ALARM_LIGHTS_TEST,
        vol.Required("test"): vol.In(ALARM_LIGHT_TESTS),
        vol.Optional("when", default="auto"): vol.In(ALARM_LIGHT_WHEN),
        vol.Optional("seconds"): vol.Coerce(int),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_alarm_lights_test(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Play an alarm's lights with no alarm and no notification, then put the lights back (a light-only test)."""
    lights = _alarm_lights(hass)
    if lights is None:
        connection.send_error(msg["id"], "not_ready", "Alarm lights aren't running")
        return
    try:
        result = await lights.async_test(msg["test"], msg["when"], msg.get("seconds"))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid_format", str(err))
        return
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command({vol.Required("type"): WS_ALARM_LIGHTS_STOP})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_alarm_lights_stop(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """End a light test now; the lights go back as they were."""
    lights = _alarm_lights(hass)
    if lights is None:
        connection.send_error(msg["id"], "not_ready", "Alarm lights aren't running")
        return
    connection.send_result(msg["id"], await lights.async_stop_test())


def _events(hass: HomeAssistant) -> CameraEvents | None:
    return hass.data.get(DOMAIN, {}).get("events")


@websocket_api.websocket_command({vol.Required("type"): WS_CAMERA_EVENTS, vol.Required("camera"): cv.string})
@callback
def ws_camera_events(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """A camera's saved events (newest first), with signed links to each picture and clip."""
    events = _events(hass)
    if events is None:
        connection.send_error(msg["id"], "not_ready", "Camera events aren't running")
        return
    cam = msg["camera"]
    base = CameraEvents.base_of(cam) or cam
    expires = timedelta(hours=2)

    def sign(name: str | None) -> str | None:
        if not name:
            return None
        return async_sign_path(hass, f"{EVENTS_URL}/{base}/{name}", expires, refresh_token_id=connection.refresh_token_id)

    out = [{**e, "picture": sign(e.pop("jpg")), "clip": sign(e.pop("mp4"))} for e in events.events(base)]
    connection.send_result(msg["id"], {"camera": base, "events": out, "settings": events.settings()})


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_CAMERA_SETTINGS,
        vol.Optional("keep_days"): vol.All(vol.Coerce(int), vol.Range(min=1, max=365)),
        vol.Optional("max_gb"): vol.All(vol.Coerce(float), vol.Range(min=0.5, max=10000)),
        vol.Optional("folder"): cv.string,
        vol.Optional("cooldown"): vol.All(vol.Coerce(int), vol.Range(min=30, max=3600)),
        vol.Optional("snapshot_minutes"): vol.All(vol.Coerce(int), vol.Range(min=0, max=1440)),
        vol.Optional("snapshot_battery_minutes"): vol.All(vol.Coerce(int), vol.Range(min=0, max=1440)),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_camera_settings(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """How long camera events are kept, the space they may use, and where (e.g. a NAS share)."""
    events = _events(hass)
    if events is None:
        connection.send_error(msg["id"], "not_ready", "Camera events aren't running")
        return
    await events.async_set_settings(
        msg.get("keep_days"), msg.get("max_gb"), msg.get("folder"), msg.get("cooldown"),
        msg.get("snapshot_minutes"), msg.get("snapshot_battery_minutes"),
    )
    connection.send_result(msg["id"], events.settings())


@websocket_api.websocket_command({vol.Required("type"): WS_CAMERA_LINKS})
@callback
def ws_camera_links(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Camera links per alarm mode, the cameras, the current mode and the cooldown."""
    events = _events(hass)
    if events is None:
        connection.send_error(msg["id"], "not_ready", "Camera events aren't running")
        return
    connection.send_result(msg["id"], events.links())


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_CAMERA_LINK_SET,
        vol.Required("mode"): vol.In(["disarmed", "home", "away"]),
        vol.Required("trigger"): cv.entity_id,
        vol.Optional("cams"): vol.Any(None, [cv.string]),
        vol.Optional("secs"): vol.All(vol.Coerce(int), vol.Range(min=5, max=120)),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_camera_link_set(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Which cameras a trigger records in a mode (no `cams`: take the trigger out of that mode)."""
    events = _events(hass)
    if events is None:
        connection.send_error(msg["id"], "not_ready", "Camera events aren't running")
        return
    await events.async_set_link(msg["mode"], msg["trigger"], msg.get("cams"), msg.get("secs"))
    connection.send_result(msg["id"], events.links())


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_CAMERA_ALERT_SET,
        vol.Required("mode"): vol.In(["disarmed", "home", "away"]),
        vol.Required("cam"): cv.string,
        vol.Required("on"): cv.boolean,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_camera_alert_set(
    hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]
) -> None:
    """Whether a camera's movement is told to the house in an alarm mode."""
    events = _events(hass)
    if events is None:
        connection.send_error(msg["id"], "not_ready", "Camera events aren't running")
        return
    await events.async_set_alert(msg["mode"], msg["cam"], msg["on"])
    connection.send_result(msg["id"], events.links())


def _maps_option(hass: HomeAssistant, key: str) -> str:
    entries = hass.config_entries.async_entries(DOMAIN)
    return (entries[0].options.get(key) or "").strip() if entries else ""


@websocket_api.websocket_command({vol.Required("type"): WS_MAPS})
@callback
def ws_maps(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Where browsers get Google's map tiles (through Home Assistant), and whether Places search is set up."""
    tiles: GoogleTiles | None = hass.data.get(DOMAIN, {}).get("tiles")
    connection.send_result(
        msg["id"],
        {"tile_url": tiles.url() if tiles else None, "places": bool(_maps_option(hass, CONF_MAPS_PLACES_KEY))},
    )


PLACES_URL = "https://places.googleapis.com/v1/places:searchText"


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_MAPS_SEARCH,
        vol.Required("query"): vol.All(cv.string, vol.Length(min=2, max=200)),
        # Search the whole world instead of near home (a shop on holiday).
        vol.Optional("anywhere", default=False): cv.boolean,
    }
)
@websocket_api.async_response
async def ws_maps_search(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Search Google Places (shops, businesses, addresses) near home, or anywhere, here so the key stays private."""
    key = _maps_option(hass, CONF_MAPS_PLACES_KEY)
    if not key:
        connection.send_error(msg["id"], "no_key", "No Google Places key set")
        return
    body: dict[str, Any] = {"textQuery": msg["query"], "languageCode": "en-GB", "pageSize": 6}
    if not msg["anywhere"]:
        body["regionCode"] = "gb"
        body["locationBias"] = {"circle": {"center": {"latitude": hass.config.latitude, "longitude": hass.config.longitude}, "radius": 50000.0}}
    headers = {"X-Goog-Api-Key": key, "X-Goog-FieldMask": "places.displayName,places.formattedAddress,places.location"}
    try:
        async with asyncio.timeout(10):
            resp = await async_get_clientsession(hass).post(PLACES_URL, json=body, headers=headers)
            result = await resp.json(content_type=None)
    except (aiohttp.ClientError, TimeoutError, ValueError) as err:
        connection.send_error(msg["id"], "unavailable", f"Google search didn't answer: {err}")
        return
    if resp.status != 200:
        message = ((result or {}).get("error") or {}).get("message") or f"HTTP {resp.status}"
        connection.send_error(msg["id"], "google_error", message)
        return
    places = []
    for place in (result or {}).get("places", []):
        where = place.get("location") or {}
        if "latitude" not in where:
            continue
        places.append(
            {
                "name": (place.get("displayName") or {}).get("text", ""),
                "address": place.get("formattedAddress", ""),
                "lat": where["latitude"],
                "lon": where["longitude"],
            }
        )
    connection.send_result(msg["id"], places)


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_ACTIVITY,
        vol.Optional("since"): vol.Coerce(float),
        vol.Optional("until"): vol.Coerce(float),
        vol.Optional("kinds"): [vol.In(ACTIVITY_KINDS)],
        vol.Optional("who"): cv.string,
        vol.Optional("start"): cv.string,
        vol.Optional("end"): cv.string,
        vol.Optional("limit"): vol.All(vol.Coerce(int), vol.Range(min=1, max=ACTIVITY_MAX_LIMIT)),
        vol.Optional("offset"): vol.All(vol.Coerce(int), vol.Range(min=0)),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_activity(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """What people and the assistant did in the house, and who came and went (administrators only).

    Filters: `since`/`until` (times), `kinds` (user, clive, presence), `who` (a first name), and `start`/`end` ("HH:MM", a window
    in every day of the range; it may run over midnight)."""
    activity = hass.data.get(DOMAIN, {}).get("activity")
    if activity is None:
        connection.send_error(msg["id"], "not_ready", "The activity log isn't running")
        return
    filters = {k: v for k, v in msg.items() if k not in ("id", "type")}
    connection.send_result(msg["id"], await activity.async_query(**filters))


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_CHATS,
        vol.Optional("since"): vol.Coerce(float),
        vol.Optional("until"): vol.Coerce(float),
        vol.Optional("mark"): vol.In(["all", "unmarked", "good", "bad", "noted", "tosend"]),
        vol.Optional("limit"): vol.All(vol.Coerce(int), vol.Range(min=1, max=CHATS_MAX_LIMIT)),
        vol.Optional("offset"): vol.All(vol.Coerce(int), vol.Range(min=0)),
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_chats(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Clive's recorded chats, newest first, with how many are marked (administrators only). `available` says whether Home Assistant's chat log could be listened to."""
    chats = hass.data.get(DOMAIN, {}).get("chats")
    if chats is None:
        connection.send_error(msg["id"], "not_ready", "Chats are not being recorded")
        return
    connection.send_result(msg["id"], await chats.async_query(**{k: v for k, v in msg.items() if k not in ("id", "type")}))


@websocket_api.websocket_command(
    {
        vol.Required("type"): WS_CHATS_RATE,
        vol.Required("id"): cv.string,
        vol.Optional("rating"): vol.Any(None, vol.In(list(CHAT_RATINGS))),
        vol.Optional("note"): cv.string,
    }
)
@websocket_api.require_admin
@websocket_api.async_response
async def ws_chats_rate(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Mark a chat good or bad, and leave a note on it (administrators only)."""
    chats = hass.data.get(DOMAIN, {}).get("chats")
    if chats is None:
        connection.send_error(msg["id"], "not_ready", "Chats are not being recorded")
        return
    try:
        entry = await chats.async_rate(msg["id"], msg.get("rating"), msg.get("note"))
    except ValueError as err:
        connection.send_error(msg["id"], "invalid", str(err))
        return
    connection.send_result(msg["id"], entry)


@websocket_api.websocket_command({vol.Required("type"): WS_CHATS_SENT, vol.Required("ids"): [cv.string]})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_chats_sent(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Remember that these chats' notes were sent for checking (administrators only)."""
    chats = hass.data.get(DOMAIN, {}).get("chats")
    if chats is None:
        connection.send_error(msg["id"], "not_ready", "Chats are not being recorded")
        return
    connection.send_result(msg["id"], {"marked": await chats.async_mark_sent(msg["ids"][:200])})



# ---- room panels (room_panels.py)


def _room_panels(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> RoomPanels | None:
    manager = hass.data.get(DOMAIN, {}).get("room_panels")
    if manager is None:
        connection.send_error(msg["id"], "not_ready", "The room panels aren't running")
    return manager


async def _room_panel_change(connection: websocket_api.ActiveConnection, msg: dict[str, Any], change: Any, result: Any) -> None:
    """Make a change and answer with [result], or with the reason it was refused. The paired panels are redrawn."""
    try:
        await change
    except ValueError as err:
        connection.send_error(msg["id"], "refused", str(err))
        return
    connection.send_result(msg["id"], result())
    if (link := connection.hass.data.get(DOMAIN, {}).get("room_panel_link")) is not None:
        connection.hass.async_create_task(link.async_refresh())


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS})
@callback
def ws_room_panels(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Every room panel's settings and the saved room colours."""
    if (manager := _room_panels(hass, connection, msg)) is not None:
        connection.send_result(msg["id"], manager.listing())


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_ROOM, vol.Required("area"): str})
@callback
def ws_room_panels_room(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """What a panel in a room can show."""
    if (manager := _room_panels(hass, connection, msg)) is not None:
        connection.send_result(msg["id"], manager.room(msg["area"]))


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_SET, vol.Required("panel"): str, vol.Optional("settings", default=dict): dict})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_room_panels_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Add a room panel or change its settings."""
    if (manager := _room_panels(hass, connection, msg)) is not None:
        await _room_panel_change(connection, msg, manager.async_set(msg["panel"], msg["settings"]), manager.listing)


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_REMOVE, vol.Required("panel"): str})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_room_panels_remove(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    if (manager := _room_panels(hass, connection, msg)) is None:
        return
    node = (manager.panels.get(msg["panel"]) or {}).get("node")
    await _room_panel_change(connection, msg, manager.async_remove(msg["panel"]), manager.listing)
    if node and (link := hass.data[DOMAIN].get("room_panel_link")) is not None:
        await link.async_unpair(node)


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_COLOUR, vol.Required("name"): str, vol.Required("hex"): str})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_room_panels_colour(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Save a new room colour to the house's list."""
    if (manager := _room_panels(hass, connection, msg)) is not None:
        await _room_panel_change(connection, msg, manager.async_add_colour(msg["name"], msg["hex"]), manager.listing)


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_COLOUR_DELETE, vol.Required("name"): str})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_room_panels_colour_delete(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    if (manager := _room_panels(hass, connection, msg)) is not None:
        await _room_panel_change(connection, msg, manager.async_delete_colour(msg["name"]), manager.listing)


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_SCENES, vol.Required("area"): str, vol.Optional("scenes"): [str]})
@websocket_api.async_response
async def ws_room_panels_scenes(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """A room's scene list; an administrator may send a new one."""
    if (manager := _room_panels(hass, connection, msg)) is None:
        return
    area = msg["area"]
    if "scenes" not in msg:
        connection.send_result(msg["id"], {"area": area, "scenes": manager.room_scenes(area)})
        return
    if not (connection.user and connection.user.is_admin):
        connection.send_error(msg["id"], "unauthorized", "Only an administrator can change a room's scenes")
        return
    await _room_panel_change(connection, msg, manager.async_set_scenes(area, msg["scenes"]), lambda: {"area": area, "scenes": manager.room_scenes(area)})


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_PAIR, vol.Required("code"): str, vol.Required("area"): str, vol.Optional("name", default=""): str, vol.Optional("colour", default=""): str})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_room_panels_pair(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Set up the room panel showing a code."""
    manager = _room_panels(hass, connection, msg)
    if manager is None:
        return
    try:
        panel_id = await hass.data[DOMAIN]["room_panel_link"].async_pair(msg["code"], msg["name"], msg["area"], msg["colour"])
    except ValueError as err:
        connection.send_error(msg["id"], getattr(err, "code", "refused"), str(err))
        return
    connection.send_result(msg["id"], {"panel": panel_id, **manager.listing()})


@websocket_api.websocket_command({vol.Required("type"): WS_ROOM_PANELS_PREVIEW, vol.Required("panel"): str, vol.Optional("settings", default=dict): dict})
@callback
def ws_room_panels_preview(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """What a panel would show, with changes tried on but not saved."""
    link = hass.data.get(DOMAIN, {}).get("room_panel_link")
    if link is None:
        connection.send_error(msg["id"], "not_ready", "The room panels aren't running")
        return
    try:
        connection.send_result(msg["id"], link.preview(msg["panel"], msg["settings"]))
    except ValueError as err:
        connection.send_error(msg["id"], "refused", str(err))


# ---- what a typed pairing code belongs to

@websocket_api.websocket_command({vol.Required("type"): WS_PAIR_IDENTIFY, vol.Required("code"): str})
@websocket_api.require_admin
@callback
def ws_pair_identify(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Which panel is showing a code: "entrance" (with its id), "room", or "" when none the house knows of is. Nothing is paired."""
    code = str(msg["code"]).replace(" ", "").upper()
    entrance = get_panels(hass)
    if entrance is not None and (panel_id := entrance.showing(code)):
        connection.send_result(msg["id"], {"kind": "entrance", "panel": panel_id})
        return
    link = hass.data[DOMAIN].get("room_panel_link")
    kind = "room" if link is not None and code in link.codes().values() else ""
    connection.send_result(msg["id"], {"kind": kind})


# ---- every Clive device (clive_devices.py)

@websocket_api.websocket_command({vol.Required("type"): WS_DEVICES})
@callback
def ws_devices(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Every satellite and panel with its room and how it is doing (any signed-in person; panels only for administrators)."""
    from . import clive_devices  # noqa: PLC0415

    found = clive_devices.listing(hass, get_panels(hass))
    if not connection.user.is_admin:
        found = [d for d in found if d["kind"] == "satellite"]
    connection.send_result(msg["id"], {"devices": found})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_PLACE, vol.Required("panel"): str, vol.Required("area_id"): vol.Any(str, None)})
@websocket_api.require_admin
@callback
def ws_panel_place(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Put an entrance panel in a room."""
    from . import clive_devices  # noqa: PLC0415

    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    if not clive_devices.place_entrance(hass, manager, msg["panel"], msg["area_id"]):
        connection.send_error(msg["id"], "refused", "That panel can't be put there")
        return
    connection.send_result(msg["id"], {})


# ---- wall panels (panels.py)

def _panels_or_error(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> PanelManager | None:
    manager = get_panels(hass)
    if manager is None:
        connection.send_error(msg["id"], "not_ready", "The wall panels aren't running")
    return manager


@websocket_api.websocket_command({vol.Required("type"): WS_TRACKS})
@websocket_api.async_response
async def ws_tracks(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The update list: the newest and the oldest-supported apps version, and where to get it (any signed-in user; docs/RELEASE-TRACKS.md)."""
    connection.send_result(msg["id"], await async_tracks(hass))


def _read_design(icon_overrides: dict[str, Any] | None = None) -> dict[str, bytes | None]:
    base = Path(__file__).parent / "frontend" / "clive"
    out: dict[str, bytes | None] = {}
    for name in ("icons.json", "cards.json", "rules.json", "entities.json", "logos.json", "backgrounds.json"):
        try:
            out[name] = (base / name).read_bytes()
        except OSError:
            out[name] = None
    if icon_overrides and out.get("icons.json") is not None:
        from .icon_overrides import merge  # noqa: PLC0415

        out["icons.json"] = merge(out["icons.json"], icon_overrides)
    return out


@websocket_api.websocket_command({vol.Required("type"): WS_SATELLITE_ADD, vol.Required("host"): str, vol.Optional("key"): str})
@websocket_api.async_response
async def ws_satellite_add(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Add a satellite to Home Assistant for the app (any signed-in person: Home Assistant itself would need an administrator, so Church Drive does the
    ESPHome steps, for a satellite's own name on the local network only)."""
    from . import satellite_setup  # noqa: PLC0415

    if (code := satellite_setup.check_add(msg["host"], msg.get("key"))) is not None:
        connection.send_error(msg["id"], code, "That isn't a satellite on the local network")
        return
    connection.send_result(msg["id"], await satellite_setup.async_add(hass, msg["host"], msg.get("key") or None))


@websocket_api.websocket_command({vol.Required("type"): WS_SATELLITE_ROOM, vol.Required("entity_id"): str})
@websocket_api.async_response
async def ws_satellite_room(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """A satellite's room and the rooms there are (any signed-in person)."""
    from . import satellite_setup  # noqa: PLC0415

    found = satellite_setup.room(hass, msg["entity_id"])
    if found is None:
        connection.send_error(msg["id"], "not_a_satellite", "That isn't a satellite")
        return
    connection.send_result(msg["id"], found)


@websocket_api.websocket_command({vol.Required("type"): WS_SATELLITE_PLACE, vol.Required("entity_id"): str, vol.Optional("name"): str, vol.Optional("area_id"): vol.Any(str, None)})
@websocket_api.async_response
async def ws_satellite_place(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Name a satellite and/or give it a room (any signed-in person; this is the initial assignment)."""
    from . import satellite_setup  # noqa: PLC0415

    error = satellite_setup.place(hass, msg["entity_id"], msg.get("name"), msg.get("area_id"), "area_id" in msg)
    if error is not None:
        connection.send_error(msg["id"], error, "That change isn't possible")
        return
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_DESIGN})
@websocket_api.async_response
async def ws_design(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Where the shared design files are and their revision, so an app only downloads them when they changed (any signed-in user)."""
    from .design_logic import manifest

    overrides = hass.data.get(DOMAIN, {}).get("icon_overrides")
    connection.send_result(msg["id"], manifest(await hass.async_add_executor_job(_read_design, dict(overrides.data) if overrides else None)))


@websocket_api.websocket_command({
    vol.Required("type"): WS_BRAND_ICONS,
    vol.Optional("query", default=""): vol.All(str, vol.Length(max=60)),
    vol.Optional("offset", default=0): vol.All(int, vol.Range(min=0)),
    vol.Optional("limit", default=60): vol.All(int, vol.Range(min=1, max=120)),
    vol.Optional("names", default=False): bool,
    vol.Optional("only", default=list): vol.All([vol.All(str, vol.Length(max=120))], vol.Length(max=500)),
})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_brand_icons(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """A page of the Custom Brand Icons (`phu:`) with their drawings, for the Manager's icon library (the website cannot read the pack itself). Administrators only."""
    from . import brand_icons_logic as pack  # noqa: PLC0415

    folder = Path(hass.config.path("www", "community", "custom-brand-icons"))

    def work() -> dict[str, Any]:
        try:
            loader = (folder / "custom-brand-icons.js").read_text(encoding="utf-8")
        except OSError:
            return {"available": False, "total": 0, "offset": 0, "icons": []}
        manifest, files = pack.parse_manifest(loader), pack.parse_chunk_files(loader)
        if not manifest or not files:
            return {"available": False, "total": 0, "offset": 0, "icons": []}

        def read(n: int) -> str | None:
            try:
                return (folder / files[n]).read_text(encoding="utf-8")
            except (OSError, IndexError):
                return None

        if msg["names"]:
            return {"available": True, **pack.names(manifest, msg["query"])}
        return {"available": True, **pack.page(manifest, read, msg["query"], msg["offset"], msg["limit"], msg["only"] or None)}

    result = await hass.async_add_executor_job(work)
    if msg["names"]:
        # how the Manager has arranged the pack: which group each moved icon is in (an addition; empty until something is moved)
        groups = hass.data.get(DOMAIN, {}).get("brand_groups")
        result["assignments"] = dict(groups.data) if groups else {}
    connection.send_result(msg["id"], result)


@websocket_api.websocket_command({vol.Required("type"): WS_BRAND_GROUP_SET, vol.Required("name"): vol.All(str, vol.Length(min=1, max=120)), vol.Required("group"): vol.Any(None, vol.All(str, vol.Length(max=80)))})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_brand_group_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Move a brand icon to a brand or group (a new name makes a new group), or put it back (group null). A group with no icons is gone. Administrators only."""
    from .brand_groups import clean_label, valid_name  # noqa: PLC0415

    store = hass.data.get(DOMAIN, {}).get("brand_groups")
    if store is None:
        connection.send_error(msg["id"], "not_ready", "Brand icons can't be arranged yet")
        return
    if not valid_name(msg["name"]):
        connection.send_error(msg["id"], "invalid_icon", "That is not a brand icon name")
        return
    group = None if msg["group"] is None else clean_label(msg["group"])
    if msg["group"] is not None and group is None:
        connection.send_error(msg["id"], "invalid_group", "A group name is 1 to 40 letters, numbers, spaces or - & ' , . +")
        return
    try:
        await store.async_set(msg["name"], group)
    except ValueError as err:
        connection.send_error(msg["id"], "too_many", str(err))
        return
    connection.send_result(msg["id"], {"ok": True, "moved": len(store.data)})


@websocket_api.websocket_command({vol.Required("type"): WS_BRAND_GROUP_SET_MANY, vol.Required("names"): vol.All([vol.All(str, vol.Length(min=1, max=120))], vol.Length(min=1, max=600)), vol.Required("group"): vol.Any(None, vol.All(str, vol.Length(max=80)))})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_brand_group_set_many(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Move several brand icons to one brand or group in one go (group null puts them all back). Administrators only."""
    from .brand_groups import clean_label, valid_name  # noqa: PLC0415

    store = hass.data.get(DOMAIN, {}).get("brand_groups")
    if store is None:
        connection.send_error(msg["id"], "not_ready", "Brand icons can't be arranged yet")
        return
    if not all(valid_name(n) for n in msg["names"]):
        connection.send_error(msg["id"], "invalid_icon", "One of those is not a brand icon name")
        return
    group = None if msg["group"] is None else clean_label(msg["group"])
    if msg["group"] is not None and group is None:
        connection.send_error(msg["id"], "invalid_group", "A group name is 1 to 40 letters, numbers, spaces or - & ' , . +")
        return
    try:
        moved = await store.async_set_many(msg["names"], group)
    except ValueError as err:
        connection.send_error(msg["id"], "too_many", str(err))
        return
    connection.send_result(msg["id"], {"ok": True, "moved": moved, "arranged": len(store.data)})


def _shipped_icons() -> bytes:
    return (Path(__file__).parent / "frontend" / "clive" / "icons.json").read_bytes()


@websocket_api.websocket_command({vol.Required("type"): WS_ICONS_MERGED})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_icons_read(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The icon set as the apps get it (the shipped icons with any replaced in the Manager laid over), so the website shows what the apps draw. Administrators only."""
    from .icon_overrides import merge  # noqa: PLC0415

    store = hass.data.get(DOMAIN, {}).get("icon_overrides")
    text = merge(await hass.async_add_executor_job(_shipped_icons), dict(store.data) if store else {})
    connection.send_result(msg["id"], json.loads(text))


@websocket_api.websocket_command({vol.Required("type"): WS_ICON_REPLACE, vol.Required("code"): vol.All(str, vol.Length(min=1, max=60)), vol.Required("p"): vol.All(str, vol.Length(max=41000))})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_icon_set(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Replace one icon with a drawing the Manager tidied (one filled even-odd path); it is served at once to the apps and dashboards. Administrators only."""
    from .icon_overrides import check_path, known_codes  # noqa: PLC0415

    store = hass.data.get(DOMAIN, {}).get("icon_overrides")
    if store is None:
        connection.send_error(msg["id"], "not_ready", "Icons can't be replaced yet")
        return
    if (why := check_path(msg["p"])) is not None:
        connection.send_error(msg["id"], "invalid_icon", why)
        return
    if msg["code"] not in known_codes(json.loads(await hass.async_add_executor_job(_shipped_icons))):
        connection.send_error(msg["id"], "unknown_icon", "That is not an icon in the set")
        return
    try:
        await store.async_set(msg["code"], msg["p"])
    except ValueError as err:
        connection.send_error(msg["id"], "too_many", str(err))
        return
    connection.send_result(msg["id"], {"ok": True, "replaced": len(store.data)})


@websocket_api.websocket_command({vol.Required("type"): WS_ICON_REPLACE_RESET, vol.Required("code"): vol.All(str, vol.Length(min=1, max=60))})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_icon_reset(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Put an icon back to the drawing the set shipped with. Administrators only."""
    store = hass.data.get(DOMAIN, {}).get("icon_overrides")
    if store is None:
        connection.send_error(msg["id"], "not_ready", "Icons can't be put back yet")
        return
    connection.send_result(msg["id"], {"ok": True, "was_replaced": await store.async_reset(msg["code"])})


class CliveIconsView(HomeAssistantView):
    """`/church_drive/clive/icons.json` with the Manager's replacements laid over the shipped file. Registered before the static folder, so it is the one answered; the
    other design files still come from the folder. Public like the folder is (the apps read it before they sign in)."""

    url = "/church_drive/clive/icons.json"
    name = "church_drive:clive:icons"
    requires_auth = False

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass

    async def get(self, request: web.Request) -> web.Response:
        from .icon_overrides import merge  # noqa: PLC0415

        store = self.hass.data.get(DOMAIN, {}).get("icon_overrides")
        body = merge(await self.hass.async_add_executor_job(_shipped_icons), dict(store.data) if store else {})
        return web.Response(body=body, content_type="application/json", headers={"Cache-Control": "no-cache"})


@websocket_api.websocket_command({vol.Required("type"): WS_COMPAT})
@websocket_api.async_response
async def ws_compat(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The house's version and the oldest apps version it works with, so an app can say "update" and never just break (any signed-in user)."""
    from .compat_logic import reply

    text = await hass.async_add_executor_job((Path(__file__).parent / "compat.json").read_text)
    version = await hass.async_add_executor_job(_version)
    connection.send_result(msg["id"], reply(version, text, _os_version(hass), _core_version(), _supervisor_version(hass)))


@websocket_api.websocket_command({vol.Required("type"): WS_PIN_KEY})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_pin_key(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The key that unlocks the house PIN reminder (administrators only; see pin_key.py)."""
    from .pin_key import async_get_key

    connection.send_result(msg["id"], {"key": await async_get_key(hass)})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_LIST})
@callback
def ws_panel_list(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The wall panels, whether each is paired and connected, and its state (administrators only)."""
    if (manager := _panels_or_error(hass, connection, msg)) is not None:
        connection.send_result(msg["id"], {"panels": manager.listing()})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_ADD, vol.Required("panel"): str, vol.Optional("name"): str})
@websocket_api.async_response
async def ws_panel_add(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Add a wall panel: it gets an Assist satellite, a pairing code and its own Clive agent."""
    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    try:
        panel_id = await manager.async_add(msg["panel"], msg.get("name"))
    except PanelError as err:
        connection.send_error(msg["id"], err.code, str(err))
        return
    connection.send_result(msg["id"], {"panel": panel_id})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_REMOVE, vol.Required("panel"): str})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_panel_remove(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    try:
        await manager.async_remove(msg["panel"])
    except PanelError as err:
        connection.send_error(msg["id"], err.code, str(err))
        return
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_PAIR, vol.Required("panel"): str, vol.Required("code"): str})
@websocket_api.async_response
async def ws_panel_pair(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Confirm the code the panel shows."""
    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    try:
        await manager.async_pair(msg["panel"], msg["code"], connection.user.name if connection.user else None)
    except PanelError as err:
        connection.send_error(msg["id"], err.code, str(err))
        return
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_RESET, vol.Required("panel"): str})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_panel_reset(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    try:
        await manager.async_reset(msg["panel"])
    except PanelError as err:
        connection.send_error(msg["id"], err.code, str(err))
        return
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_STATE, vol.Required("panel"): str, vol.Required("state"): str})
@callback
def ws_panel_state(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The panel says what it is doing: idle, listening, processing or responding (anyone signed in, which is the panel's own login)."""
    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    try:
        manager.report_state(msg["panel"], msg["state"])
    except PanelError as err:
        connection.send_error(msg["id"], err.code, str(err))
        return
    connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_SUBSCRIBE, vol.Required("panel"): str})
@callback
def ws_panel_subscribe(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The panel's open line: it is sent `{"type": "announce", "announce_id", "url", "preannounce_url"}` when Clive speaks (the address of audio, never words)."""
    if (manager := _panels_or_error(hass, connection, msg)) is None:
        return
    msg_id = msg["id"]
    try:
        hang_up = manager.listen(msg["panel"], lambda event: connection.send_event(msg_id, event))
    except PanelError as err:
        connection.send_error(msg_id, err.code, str(err))
        return
    connection.subscriptions[msg_id] = hang_up
    connection.send_result(msg_id)


@websocket_api.websocket_command({vol.Required("type"): WS_PANEL_SPOKEN, vol.Required("panel"): str, vol.Required("announce_id"): str})
@callback
def ws_panel_spoken(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The panel has finished playing an announcement."""
    if (manager := _panels_or_error(hass, connection, msg)) is not None:
        manager.speak_done(msg["announce_id"])
        connection.send_result(msg["id"], {})


@websocket_api.websocket_command({vol.Required("type"): WS_CLIVE_DEVICES})
@websocket_api.require_admin
@websocket_api.async_response
async def ws_clive_devices(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The devices he answers on: phones with the Church Drive app (version, last heard) and voice satellites (state, version), and the wake word (administrators only)."""
    from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er  # noqa: PLC0415

    people = _people(hass)
    phones = shape_phones(people.people() if people else [], ANSWERING_HOURS, time.time())
    ent_reg, dev_reg, area_reg = er.async_get(hass), dr.async_get(hass), ar.async_get(hass)
    satellites = []
    for state in hass.states.async_all("assist_satellite"):
        entry = ent_reg.async_get(state.entity_id)
        device = dev_reg.async_get(entry.device_id) if entry and entry.device_id else None
        area_id = (entry.area_id if entry else None) or (device.area_id if device else None)
        area = area_reg.async_get_area(area_id) if area_id else None
        satellites.append(shape_satellite(state.entity_id, state.state, state.name, state.last_changed.isoformat() if state.last_changed else None,
                                          area.name if area else None, device.sw_version if device else None, device.model if device else None))
    wake_word = None
    try:
        from homeassistant.components import assist_pipeline  # noqa: PLC0415

        wake_word = assist_pipeline.async_get_pipeline(hass).wake_word_id
    except Exception:  # noqa: BLE001
        pass
    manager = get_panels(hass)
    panels = [shape_panel(row) for row in manager.listing()] if manager is not None else []
    # The newest app version is a nicety: never hold the answer for it (a slow GitHub read) or fail it.
    try:
        newest_tracks = ((await asyncio.wait_for(async_tracks(hass), 3)).get("tracks") or {})
    except Exception:  # noqa: BLE001
        newest_tracks = {}
    latest = (newest_tracks.get("clive") or newest_tracks.get("apps") or {}).get("latest")
    connection.send_result(msg["id"], {"phones": phones, "satellites": sorted(satellites, key=lambda s: (not s["answering"], s["name"])), "panels": panels, "latest": latest, "wake_word": wake_word})


@websocket_api.websocket_command({vol.Required("type"): WS_ASSIST_INFO})
@websocket_api.async_response
async def ws_assist_info(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """The preferred Assist pipeline's wake word, for anyone signed in (Home Assistant's own pipeline list is administrators only).

    The app names the assistant after it ("hey_clive" is Clive) and listens for it."""
    wake_word = None
    try:
        from homeassistant.components import assist_pipeline

        wake_word = assist_pipeline.async_get_pipeline(hass).wake_word_id
    except Exception:  # noqa: BLE001 - no Assist, or no preferred pipeline: the assistant just has no wake word
        _LOGGER.debug("Couldn't read the preferred Assist pipeline", exc_info=True)
    # With it: how a "done" card's icon moves, misheard names to put right and the household's first names (see assistant.py).
    extra = hass.data.get(DOMAIN, {}).get("assistant")
    connection.send_result(msg["id"], {"wake_word": wake_word or None, "name": assistant_name(hass), **(extra.config if extra is not None else {})})


def assistant_name(hass: HomeAssistant) -> str:
    """What the house calls its voice assistant (one place to change it)."""
    entries = hass.config_entries.async_entries(DOMAIN)
    name = (entries[0].options.get(CONF_ASSISTANT_NAME) if entries else "") or ""
    return name.strip() or DEFAULT_ASSISTANT_NAME


def _os_version(hass: HomeAssistant) -> str | None:
    """The Home Assistant OS version ("18.4"), or None when this isn't a Home Assistant OS install or it can't be read."""
    try:
        from homeassistant.components.hassio import get_os_info

        info = get_os_info(hass)
        return str(info["version"]) if info and info.get("version") else None
    except Exception:  # noqa: BLE001 - the apps just show "Not available"
        return None


def _core_version() -> str | None:
    """The Home Assistant Core version ("2026.12.1")."""
    try:
        from homeassistant.const import __version__

        return str(__version__)
    except Exception:  # noqa: BLE001 - the apps just show "Not available"
        return None


def _supervisor_version(hass: HomeAssistant) -> str | None:
    """The Supervisor version, or None when this isn't a Supervised install or it can't be read."""
    try:
        from homeassistant.components.hassio import get_supervisor_info

        info = get_supervisor_info(hass)
        return str(info["version"]) if info and info.get("version") else None
    except Exception:  # noqa: BLE001 - the apps just show "Not available"
        return None


def _version() -> str:
    return json.loads((Path(__file__).parent / "manifest.json").read_text())["version"]


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Serve the cards, load them on every page, and set up the scenes."""
    data = hass.data.setdefault(DOMAIN, {})
    if "cards_url" not in data:
        # Static paths and websocket commands can't be unregistered, so do
        # them once per run.
        hass.http.register_view(CliveIconsView(hass))   # before the folder, so it answers icons.json with the Manager's replacements laid over
        await hass.http.async_register_static_paths(
            [StaticPathConfig(URL_BASE, str(FRONTEND_DIR), cache_headers=False)]
        )
        for command in (
            ws_tasks_recheck, ws_tasks_confirm_off, ws_house_check, ws_house_check_run, ws_library, ws_saved_colours, ws_saved_colours_set, ws_light_scenes, ws_light_scenes_set, ws_approvals, ws_approvals_gate, ws_approvals_request, ws_approvals_answer, ws_approvals_cancel, ws_approvals_set, ws_layout, ws_layout_set, ws_hybrids, ws_hybrid_save, ws_hybrid_delete, ws_light_role_set, ws_presence, ws_subscribe, ws_lux_history, ws_airer, ws_airer_start, ws_airer_stop, ws_airer_duration, ws_airer_answer, ws_airer_set, ws_airer_dismiss, ws_airer_reset, ws_icons, ws_icon_set, ws_watch, ws_watch_set, ws_media_sources, ws_media_sources_move, ws_colours, ws_colours_set, ws_manager_whoami, ws_manager_propose, ws_manager_proposals, ws_manager_resolve, ws_manager_versions, ws_manager_design, ws_manager_groups_set, ws_scene_save, ws_scene_look, ws_scene_delete, ws_scene_preview, ws_people, ws_people_assign, ws_people_icon, ws_message, ws_people_mine, ws_notices_missed, ws_people_phone,
            ws_people_places, ws_people_cars, ws_people_access, ws_people_computer, ws_people_tracking, ws_people_main_phone, ws_people_settings, ws_camera_events, ws_camera_settings, ws_camera_links, ws_camera_link_set, ws_camera_alert_set, ws_maps, ws_maps_search, ws_assist_info,
            ws_inbox, ws_inbox_submit, ws_inbox_confirm, ws_inbox_dismiss, ws_reminders, ws_reminder_set, ws_task_alerts, ws_task_alert_set, ws_task_assign_set,
            ws_shopping_split, ws_shopping_found, ws_shopping_substitute, ws_shopping_use_substitute, ws_shopping_step_reminder, ws_shopping_overdue_ok, ws_shopping_finish, ws_shopping, ws_shopping_create, ws_shopping_update, ws_shopping_add, ws_shopping_item, ws_shopping_delete, ws_shopping_rename, ws_shopping_import, ws_shopping_fields, ws_shopping_aisles, ws_shopping_forget_aisle, ws_shopping_dismiss, ws_shopping_now, ws_shopping_offer,
            ws_snap_barcode, ws_snap_photo, ws_snap_add, ws_snap_fix, ws_snap_lookup, ws_snap_apply, ws_snap_settings, ws_snap_settings_set, ws_bins, ws_bins_photo, ws_bins_lookup, ws_bins_save,
            ws_alarm_lights, ws_alarm_lights_set, ws_alarm_lights_test, ws_alarm_lights_stop, ws_activity, ws_chats, ws_chats_rate, ws_chats_sent, ws_clive_devices,
            ws_room_panels, ws_room_panels_room, ws_room_panels_set, ws_room_panels_remove, ws_room_panels_colour, ws_room_panels_colour_delete, ws_room_panels_scenes, ws_room_panels_pair, ws_room_panels_preview, ws_pair_identify, ws_devices, ws_panel_place,
            ws_panel_list, ws_panel_add, ws_panel_remove, ws_panel_pair, ws_panel_reset, ws_panel_state, ws_panel_subscribe, ws_panel_spoken, ws_pin_key, ws_compat, ws_tracks, ws_design, ws_brand_icons, ws_icons_read, ws_icon_set, ws_icon_reset, ws_brand_group_set, ws_brand_group_set_many, ws_satellite_add, ws_satellite_room, ws_satellite_place,
            ws_purifier_schedule, ws_purifier_schedule_set, ws_purifier_display, ws_purifier_display_set, ws_blind_schedule, ws_blind_schedule_set, ws_heating_guard, ws_heating_guard_set, ws_heating_guard_reason, ws_routines, ws_routines_set, ws_routines_delete, ws_sensor_actions, ws_sensor_actions_set, ws_sensor_actions_delete, ws_schedules, ws_upcoming, ws_clock, ws_clock_cancel, ws_clock_armed, ws_clock_add, ws_alarm_tests, ws_alarm_tests_set,
        ):
            websocket_api.async_register_command(hass, command)
        hass.http.register_view(CalendarGoogleView(hass))
        hass.http.register_view(CalendarMicrosoftView(hass))
        for command in CALENDAR_COMMANDS:
            websocket_api.async_register_command(hass, command)
        for command in BACKGROUND_COMMANDS:
            websocket_api.async_register_command(hass, command)
        for command in TV_SETUP_COMMANDS:
            websocket_api.async_register_command(hass, command)
    # The version in the URL makes browsers fetch the new bundle after an
    # update. It's read on every setup, so reloading Church Drive after a
    # card-only update is enough: no Home Assistant restart (restarts are
    # when the Philips devices can come back stale).
    version = await hass.async_add_executor_job(_version)
    data["cards_url"] = f"{URL_BASE}/{CARDS_FILE}?v={version}"
    add_extra_js_url(hass, data["cards_url"])
    await _async_ensure_resource(hass, data["cards_url"])

    library = Library(hass)
    await library.async_load()
    data["library"] = library
    light_roles = LightRoles(hass)
    await light_roles.async_load()
    data["light_roles"] = light_roles
    hybrids = Hybrids(hass, library, light_roles)
    await hybrids.async_load()
    data["hybrids"] = hybrids
    saved_colours = SavedColours(hass)
    await saved_colours.async_load()
    data["saved_colours"] = saved_colours
    light_scenes = LightScenes(hass)
    await light_scenes.async_load()
    data["light_scenes"] = light_scenes
    from .icon_overrides import IconOverrides  # noqa: PLC0415

    icon_overrides = IconOverrides(hass)
    await icon_overrides.async_load()
    data["icon_overrides"] = icon_overrides
    from .brand_groups import BrandGroups  # noqa: PLC0415

    brand_groups = BrandGroups(hass)
    await brand_groups.async_load()
    data["brand_groups"] = brand_groups
    approvals = Approvals(hass, lambda: hass.data.get(DOMAIN, {}).get("people"))
    await approvals.async_load()
    approvals.async_start()
    entry.async_on_unload(approvals.async_stop)
    data["approvals"] = approvals
    airer = HeatedAirer(hass, lambda: hass.data.get(DOMAIN, {}).get("people"))
    await airer.async_load()
    airer.async_start()
    entry.async_on_unload(airer.async_stop)
    data["airer"] = airer
    layouts = Layouts(hass)
    await layouts.async_load()
    data["layouts"] = layouts

    # The mode icons are optional extras: if they can't load, the cards use their built-in ones.
    icons = Icons(hass)
    try:
        await icons.async_load()
        data["icons"] = icons
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Icons couldn't load; the cards use their built-in icons")

    # The watch settings are optional too: without them the watch shows every page.
    watch = WatchSettings(hass)
    try:
        await watch.async_load()
        data["watch"] = watch
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The watch settings couldn't load; the watch shows every page")

    # Which sources people moved between a player's inputs and apps: optional, the apps then go by name alone.
    media_sources = MediaSources(hass)
    try:
        await media_sources.async_load()
        data["media_sources"] = media_sources
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The media source moves couldn't load; the apps tell inputs from apps by name")

    # What the apps are told about the assistant (done-card motions, misheard names): optional, the apps carry their own copy.
    assistant_data = AssistantData(hass, str(FRONTEND_DIR / "clive" / "cards.json"))
    try:
        await assistant_data.async_load()
        data["assistant"] = assistant_data
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The assistant's motions and name corrections couldn't load; the apps use their own copy")

    # The colour palettes are optional too: without them everything uses the colours it ships with.
    colours = ColourSettings(hass, str(FRONTEND_DIR / "clive" / "cards.json"))
    try:
        await colours.async_load()
        data["colours"] = colours
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The colour palettes couldn't load; everything uses its shipped colours")

    # Wall panels: optional too, and loaded before the platforms so their entities find them.
    panels = PanelManager(hass)
    try:
        await panels.async_load()
        panels.async_start()
        data["panels"] = panels
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The wall panels couldn't load; the rest of the house is not affected")

    # Room panels: optional too.
    room_panels = RoomPanels(hass)
    try:
        await room_panels.async_load()
        data["room_panels"] = room_panels
        link = RoomPanelLink(hass, room_panels, data.get("library"), lambda: data.get("airer"))
        link.async_start()
        data["room_panel_link"] = link
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The room panels couldn't load; the rest of the house is not affected")

    # The Manager website's proposals: without them the website's editors have nowhere to send changes, and nothing else is affected.
    proposals = Proposals(hass)
    try:
        await proposals.async_load()
        data["proposals"] = proposals
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The Manager proposals couldn't load; the website's editors are off")

    # The planned-update flag the apps read to say "Home Assistant updating"; without it they just say "No connection" as before.
    async def announce(title: str, message: str, tag: str) -> None:
        # To everyone (no kind, no people), the way `church_drive.notify` does it; the integration sends the update notices itself.
        if data.get("people") is not None:
            await data["people"].async_notify(None, None, title, message, tag=tag)

    update_plan = UpdatePlan(hass, version, announce)
    try:
        await update_plan.async_load()
        data["update_plan"] = update_plan
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The update flag couldn't load; the apps will say No connection during an update")

    # The Firestore copy of the design data (only when its key file is in the config folder); Home Assistant stays the source of truth.
    mirror = Mirror(hass, data, version)  # read once above, in a worker thread (reading manifest.json here would block Home Assistant's loop)
    try:
        await mirror.async_start()
        entry.async_on_unload(mirror.async_stop)
        data["mirror"] = mirror
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The Firestore mirror couldn't start; Home Assistant serves the design data itself")

    # Device health must never stop the cards and scenes from loading.
    health = DeviceHealth(hass, entry.options.get(CONF_HEALTH_ENTITIES, []))
    try:
        await health.async_start()
        entry.async_on_unload(health.async_stop)
        data["health"] = health
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Device health couldn't start; the cards and scenes still work")
        data["health"] = None

    # Devices confirmed off from a not-responding task; its own guard, nothing else depends on it.
    confirmed_off = ConfirmedOff(hass)
    try:
        await confirmed_off.async_start()
        entry.async_on_unload(confirmed_off.async_stop)
        data["confirmed_off"] = confirmed_off
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Confirming devices off couldn't start; the to-do tasks still work")

    # A settled job (a battery changed, an update installed) sweeps the automatic to-do tasks at once, not at the next quarter-hour.
    try:
        tasks_watch = TasksWatch(hass)
        tasks_watch.async_start()
        entry.async_on_unload(tasks_watch.async_stop)
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The to-do sweep watcher couldn't start; the quarter-hour sweep still works")

    # People and notifications mustn't stop anything else loading either.
    people = People(hass)
    try:
        await people.async_start()
        entry.async_on_unload(people.async_stop)
        data["people"] = people
        # What a notification's buttons ask for in the house (lights on, vacuum to dock, car charging...).
        # Someone away turning the alarm off is asked "was that you?" (and their phone asked where it is); the buttons are answered below.
        disarm_check = DisarmCheck(hass, people)
        disarm_check.async_start()
        entry.async_on_unload(disarm_check.async_stop)
        data["disarm_check"] = disarm_check
        notice_actions = NoticeActions(hass, approvals, airer, disarm_check)
        notice_actions.async_start()
        entry.async_on_unload(notice_actions.async_stop)

        # Who changed the alarm (Ring only knows its own account): `sensor.church_drive_alarm_actor`, for the alarm cards.
        def first_name_for_user(user_id: str | None) -> str:
            entity = people.person_for_user(user_id)
            return next((p["first"] for p in people.people() if p["entity_id"] == entity), "") if entity else ""

        # Its own guard: the alarm card's "who" must never stop notifications from starting.
        try:
            alarm_actor = AlarmActor(hass, first_name_for_user)
            alarm_actor.async_start()
            entry.async_on_unload(alarm_actor.async_stop)
        except Exception:  # noqa: BLE001
            _LOGGER.exception("The alarm's 'who' record couldn't start; notifications still work")
        # Its own guard: the activity log must never stop notifications from starting.
        try:
            activity = Activity(hass, first_name_for_user, lambda: assistant_name(hass))
            await activity.async_start()
            entry.async_on_unload(activity.async_stop)
            data["activity"] = activity
        except Exception:  # noqa: BLE001
            _LOGGER.exception("The activity log couldn't start; notifications still work")
            data["activity"] = None
        # Its own guard: recording chats must never stop notifications from starting.
        try:
            def who_near(ts: float) -> str | None:
                log = hass.data.get(DOMAIN, {}).get("activity")
                near = [e for e in (log.entries if log else []) if e.get("kind") == "clive" and e.get("by") and abs(float(e.get("ts") or 0) - ts) <= 30]
                return near[-1]["by"] if near else None   # an action he did for someone in that half minute names who asked

            chats = Chats(hass, who_near)
            await chats.async_start()
            entry.async_on_unload(chats.async_stop)
            data["chats"] = chats
        except Exception:  # noqa: BLE001
            _LOGGER.exception("Chats couldn't start recording; notifications still work")
            data["chats"] = None
        # Google push for the Church Drive app (only when its key file is in the config folder).
        fcm = Fcm(hass)
        await fcm.async_start()
        entry.async_on_unload(fcm.async_stop)
        people.fcm = fcm

        # "Send me a test" in the app (Notification styles): a pretend notice of one kind to that person's phones,
        # sent the way a real one is (its buttons, its camera picture, the person's own style for it).
        async def notice_test(event: Event) -> None:
            kind, who = str(event.data.get("kind") or ""), str(event.data.get("who") or "")
            known = next((k for k in people.kinds() if k["key"] == kind), None)
            if not who or known is None:
                return
            events = data.get("events")
            camera = sample_for(kind, known["name"], known["note"])["camera"]
            if events is not None and camera and camera in events.cameras():
                payload = events.notice("ding" if kind == "doorbell" else "motion", camera) if kind in ("doorbell", "night_motion") else {
                    "title": known["sample"]["title"], "message": known["sample"]["message"],
                    "image": f"/api/camera_proxy/camera.{camera}_snapshot", "tag": f"church-drive-{kind}",
                    "link": f"church-drive-camera:camera.{camera}_live_view",
                }
            else:
                payload = {"title": known["sample"]["title"], "message": known["sample"]["message"], "tag": f"church-drive-{kind}"}
            await people.async_notify(
                kind, [who], "Test: " + payload["title"], payload["message"], "", payload.get("tag", "") + "-test",
                payload.get("link", ""), payload.get("image", ""), None, None, event.context, test=True,
            )

        entry.async_on_unload(hass.bus.async_listen(EVENT_NOTICE_TEST, notice_test))
    except Exception:  # noqa: BLE001
        _LOGGER.exception("People and notifications couldn't start; everything else still works")
        data["people"] = None

    # Place reminders mustn't stop anything else loading either.
    reminders = Reminders(hass, data.get("people"))
    try:
        await reminders.async_start()
        entry.async_on_unload(reminders.async_stop)
        data["reminders"] = reminders
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Place reminders couldn't start; everything else still works")
        data["reminders"] = None

    # Task alerts (reminders ahead of a due time, overdue notices) mustn't stop anything else loading either.
    task_alerts = TaskAlerts(hass, data.get("people"))
    try:
        await task_alerts.async_start()
        entry.async_on_unload(task_alerts.async_stop)
        data["task_alerts"] = task_alerts
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Task alerts couldn't start; everything else still works")
        data["task_alerts"] = None

    # The task inbox mustn't stop anything else loading either.
    inbox = Inbox(hass, data.get("people"))
    try:
        await inbox.async_load()
        data["inbox"] = inbox
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The task inbox couldn't start; everything else still works")
        data["inbox"] = None

    # Shopping lists, after the inbox so shared items can land on them.
    shopping = Shopping(hass, data.get("people"))
    try:
        await shopping.async_start()
        entry.async_on_unload(shopping.async_stop)
        data["shopping"] = shopping
        if data.get("inbox") is not None:
            data["inbox"].shopping = shopping
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Shopping lists couldn't start; everything else still works")
        data["shopping"] = None

    # Snap to Shop (barcodes and photos onto the shopping lists) needs the lists, and never stops anything else.
    data["snap"] = None
    if data.get("shopping") is not None:
        snap = Snap(hass, data["shopping"])
        try:
            await snap.async_start()
            entry.async_on_unload(snap.async_stop)
            data["snap"] = snap
        except Exception:  # noqa: BLE001
            _LOGGER.exception("Snap to Shop couldn't start; everything else still works")

    # Bin days (the schedule, its photo and council readers and the evening reminder) read photos through Snap's AI Task, and never stop anything else.
    data["bins"] = None
    if data.get("snap") is not None:
        bins = Bins(hass, data.get("people"), data["snap"])
        try:
            await bins.async_start()
            entry.async_on_unload(bins.async_stop)
            data["bins"] = bins
        except Exception:  # noqa: BLE001
            _LOGGER.exception("Bin days couldn't start; everything else still works")

    # Alarm lights mustn't stop anything else loading either.
    alarm_lights = AlarmLights(hass)
    try:
        await alarm_lights.async_start()
        entry.async_on_unload(alarm_lights.async_stop)
        data["alarm_lights"] = alarm_lights
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Alarm lights couldn't start; everything else still works")
        data["alarm_lights"] = None

    # The purifier schedule mustn't stop anything else loading either.
    purifier_schedule = PurifierSchedule(hass)
    try:
        await purifier_schedule.async_start()
        entry.async_on_unload(purifier_schedule.async_stop)
        data["purifier_schedule"] = purifier_schedule
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The purifier schedule couldn't start; everything else still works")
        data["purifier_schedule"] = None

    # Nor must the purifier's display settings.
    purifier_display = PurifierDisplay(hass)
    try:
        await purifier_display.async_start()
        entry.async_on_unload(purifier_display.async_stop)
        data["purifier_display"] = purifier_display
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The purifier display settings couldn't start; everything else still works")
        data["purifier_display"] = None

    # Nor must the blind schedule.
    routines = Routines(hass)
    try:
        await routines.async_start()
        entry.async_on_unload(routines.async_stop)
        data["routines"] = routines
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Scheduled actions couldn't start; everything else still works")
        data["routines"] = None

    # Timers and alarms (Clive's router makes them; the house rings them).
    clock = Clock(hass, data.get("people"), data.get("panels"))
    try:
        await clock.async_start()
        entry.async_on_unload(clock.async_stop)
        data["clock"] = clock
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Timers and alarms couldn't start; everything else still works")
        data["clock"] = None

    sensor_actions = SensorActions(hass)
    try:
        await sensor_actions.async_start()
        entry.async_on_unload(sensor_actions.async_stop)
        data["sensor_actions"] = sensor_actions
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Sensor actions couldn't start; everything else still works")
        data["sensor_actions"] = None

    # The house check goes last of the things it looks at, so it finds them all.
    house_check = HouseCheck(hass)
    try:
        await house_check.async_start()
        entry.async_on_unload(house_check.async_stop)
        data["house_check"] = house_check
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The house check couldn't start; everything else still works")
        data["house_check"] = None

    edit_tasks = EditTasks(hass)
    try:
        await edit_tasks.async_start()
        entry.async_on_unload(edit_tasks.async_stop)
        data["edit_tasks"] = edit_tasks
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The edit tasks couldn't start; everything else still works")
        data["edit_tasks"] = None

    blind_schedule = BlindSchedule(hass)
    try:
        await blind_schedule.async_start()
        entry.async_on_unload(blind_schedule.async_stop)
        data["blind_schedule"] = blind_schedule
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The blind schedule couldn't start; everything else still works")
        data["blind_schedule"] = None

    # Background: each person's page design and colour wash (docs/BACKGROUNDS.md).
    backgrounds = Backgrounds(hass)
    try:
        await backgrounds.async_start()
        data["backgrounds"] = backgrounds
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The backgrounds couldn't start; everything else still works")
        data["backgrounds"] = None

    # TV setup: inputs, quick apps and joined streamer for each TV (docs/TV-SETUP.md).
    tv_setups = TvSetups(hass)
    try:
        await tv_setups.async_start()
        data["tv_setups"] = tv_setups
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The TV setup couldn't start; everything else still works")
        data["tv_setups"] = None

    # Calendar: people's Google and Outlook calendars for the Tasks app.
    calendars = Calendars(hass)
    try:
        await calendars.async_start()
        entry.async_on_unload(calendars.async_stop)
        data["calendars"] = calendars
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The calendars couldn't start; everything else still works")
        data["calendars"] = None

    # Heating guard: who may turn the heating off, why it was changed by hand, and a zone turned off at the Nest put back.
    people_obj = data.get("people")
    if people_obj is not None:
        try:
            heating_guard = HeatingGuard(
                hass, people_obj.async_notify, first_name_for_user, lambda: assistant_name(hass), people_obj.person_for_user,
                lambda uid: any(p.get("admin") for p in people_obj.people() if p["entity_id"] == people_obj.person_for_user(uid)),
            )
            await heating_guard.async_start()
            entry.async_on_unload(heating_guard.async_stop)
            data["heating_guard"] = heating_guard
        except Exception:  # noqa: BLE001
            _LOGGER.exception("The heating guard couldn't start; everything else still works")
            data["heating_guard"] = None
    else:
        data["heating_guard"] = None

    # Nor must the monthly alarm tests (they tell everyone home before each one, through People).
    alarm_tests = AlarmTests(hass, data.get("people"))
    try:
        await alarm_tests.async_start()
        entry.async_on_unload(alarm_tests.async_stop)
        data["alarm_tests"] = alarm_tests
    except Exception:  # noqa: BLE001
        _LOGGER.exception("The alarm tests couldn't start; everything else still works")
        data["alarm_tests"] = None

    async def shopping_add(call: ServiceCall) -> ServiceResponse:
        shop = data.get("shopping")
        if shop is None:
            raise ServiceValidationError("Shopping lists aren't running")
        d = call.data
        who = data["inbox"]._person(d.get("person")) if data.get("inbox") else None
        try:
            if d.get("list"):
                result = await shop.async_add_items(d["list"], d["items"], call.context)
            else:
                chosen = shop.default_for(who["first"] if who else None)
                if chosen:
                    result = await shop.async_add_items(chosen["id"], d["items"], call.context)
                else:
                    result = await shop.async_create(d["name"] or "Shopping", [who["first"]] if who else ["everyone"], d["date"], [], d["items"], True, call.context)
        except (KeyError, ValueError) as err:
            raise ServiceValidationError(str(err)) from err
        return result if call.return_response else None

    hass.services.async_register(
        DOMAIN, SERVICE_SHOPPING_ADD, shopping_add, schema=SHOPPING_ADD_SCHEMA, supports_response=SupportsResponse.OPTIONAL
    )

    async def shopping_read(call: ServiceCall) -> ServiceResponse:
        """What is on the main list (by aisle), what was not available last time and what Clive suggests, for him to read out."""
        shop = data.get("shopping")
        if shop is None:
            raise ServiceValidationError("Shopping lists aren't running")
        main = shop.main()
        items = [i for i in (shop._public(main)["items"] if main else []) if i["status"] == "open"]
        return {
            "open": [{"text": i["text"], "qty": i["qty"], "note": i["note"], "aisle": i["cat"]} for i in items],
            "not_available_last_time": [m["text"] for m in shop.missed()],
            "suggestions": [{"text": s["text"], "why": s["reason"]} for s in shop.suggestions()],
        }

    hass.services.async_register(DOMAIN, SERVICE_SHOPPING_READ, shopping_read, supports_response=SupportsResponse.ONLY)

    async def steps_create(call: ServiceCall) -> ServiceResponse:
        shop = data.get("shopping")
        if shop is None:
            raise ServiceValidationError("Lists aren't running")
        d = call.data
        places = []
        if d["at_home"]:
            home = hass.states.get("zone.home")
            if home is None or home.attributes.get("latitude") is None:
                raise ServiceValidationError("Home has no position set")
            places = [{"name": "Home", "address": "", "lat": home.attributes["latitude"], "lon": home.attributes["longitude"]}]
        try:
            result = await shop.async_create(
                d["name"], d["people"] or ["everyone"], d["date"], places, d["steps"], False, call.context, d["time"], "project" if d["project"] else "steps", d["ordered"]
            )
        except ValueError as err:
            raise ServiceValidationError(str(err)) from err
        return result if call.return_response else None

    hass.services.async_register(
        DOMAIN, SERVICE_STEPS_CREATE, steps_create, schema=STEPS_CREATE_SCHEMA, supports_response=SupportsResponse.OPTIONAL
    )

    async def add_tasks(call: ServiceCall) -> ServiceResponse:
        if data.get("inbox") is None:
            raise ServiceValidationError("The task inbox isn't running")
        d = call.data
        result = await data["inbox"].async_submit(
            d["text"], d["source"], d.get("person"), d["auto_add"], d.get("ai_task_entity"), call.context
        )
        return result if call.return_response else None

    hass.services.async_register(
        DOMAIN, SERVICE_ADD_TASKS, add_tasks, schema=ADD_TASKS_SCHEMA, supports_response=SupportsResponse.OPTIONAL
    )

    # Camera events mustn't stop anything else loading either.
    events = CameraEvents(hass)
    try:
        await events.async_start()
        entry.async_on_unload(events.async_stop)
        data["events"] = events
        if "events_view" not in data:
            hass.http.register_view(EventFileView(hass))
            data["events_view"] = True
    except Exception:  # noqa: BLE001
        _LOGGER.exception("Camera events couldn't start; everything else still works")
        data["events"] = None

    # Google map tiles through Home Assistant (maps.py), with a Map Tiles key.
    key = (entry.options.get(CONF_MAPS_TILES_KEY) or "").strip()
    data["tiles"] = GoogleTiles(hass, key) if key else None
    if "tracks_view" not in data:
        hass.http.register_view(TracksView())
        data["tracks_view"] = True
    if "tiles_view" not in data:
        hass.http.register_view(MapTileView(hass))
        data["tiles_view"] = True

    async def notify(call: ServiceCall) -> ServiceResponse:
        if data.get("people") is None:
            raise ServiceValidationError("People and notifications aren't running")
        d = call.data
        extra = d.get("data")
        # A reminder about a task gets Done and Snooze buttons, for the one person it names.
        names = d.get("people") or []
        if d.get("task_list") and d.get("task_uid") and len(names) == 1:
            extra = {**(extra or {}), "actions": actions_for(d["task_list"], d["task_uid"], names[0])}
        result = await data["people"].async_notify(
            d.get("kind"), d.get("people"), d.get("title", ""), d["message"], d.get("admin_message", ""),
            d.get("tag", ""), d.get("link", ""), d.get("image", ""), d.get("critical"), extra, call.context,
        )
        return result if call.return_response else None

    hass.services.async_register(
        DOMAIN, SERVICE_NOTIFY, notify, schema=NOTIFY_SCHEMA, supports_response=SupportsResponse.OPTIONAL
    )

    async def update_planned(call: ServiceCall) -> None:
        if data.get("update_plan") is None:
            raise ServiceValidationError("The update flag isn't running")
        await data["update_plan"].async_plan(call.data.get("version"), call.data.get("minutes"))

    async def update_done(call: ServiceCall) -> None:
        if data.get("update_plan") is not None:
            await data["update_plan"].async_clear()

    hass.services.async_register(
        DOMAIN, SERVICE_UPDATE_PLANNED, update_planned,
        schema=vol.Schema({vol.Optional("version"): cv.string, vol.Optional("minutes"): vol.Coerce(int)}),
    )
    hass.services.async_register(DOMAIN, SERVICE_UPDATE_DONE, update_done, schema=vol.Schema({}))

    async def update_now(call: ServiceCall) -> ServiceResponse:
        """One call for a whole update: announce, refresh the Marketplace, install, restart (docs/UPDATE-PLAN.md)."""
        plan = data.get("update_plan")
        if plan is None:
            raise ServiceValidationError("The update flag isn't running")
        local = dt_util.now()
        airer = data.get("airer")
        busy = False
        if airer is not None:
            st = airer.status()
            busy = airer_busy(st)
        why = update_blocked(local.hour, local.minute, busy, call.data.get("force", False), call.data.get("not_before"))
        if why:
            raise ServiceValidationError(why)
        entity = UPDATE_ENTITY
        hacs = hass.data.get("hacs")
        # The newest release is read from GitHub itself: the Marketplace's entry can lag a release by minutes, and an update must not depend on it.
        newest = await async_latest_ha_tag(hass)
        try:  # ask the Marketplace for the newest release (it also needs to know it for the install below)
            repo = hacs.repositories.get_by_id(HACS_REPOSITORY_ID) if hacs is not None else None
            if repo is not None:
                await repo.update_repository(ignore_issues=True, force=True)
        except Exception:  # noqa: BLE001 - the install below still names the version
            _LOGGER.warning("Could not refresh the Marketplace entry", exc_info=True)
        await hass.services.async_call("homeassistant", "update_entity", {"entity_id": entity}, blocking=True)
        state = hass.states.get(entity)
        installed = str(state.attributes.get("installed_version") or "") if state else ""
        listed = str(state.attributes.get("latest_version") or "") if state else ""
        target = newest or (listed if state is not None and state.state == "on" else "")
        if not target or _v(target) <= _v(installed):
            _LOGGER.warning("update_now: nothing to install (installed %s, newest %s, listed %s)", installed, newest, listed)
            return {"updated": False, "reason": "No newer version is waiting", "installed": installed, "latest": newest or listed}
        version = target.lstrip("v")
        await plan.async_plan(version, call.data.get("minutes"), bool(call.data.get("silent")))
        await hass.services.async_call("update", "install", {"entity_id": entity, "version": target}, blocking=True)
        await hass.services.async_call("homeassistant", "restart", {}, blocking=False)
        return {"updated": True, "version": version}

    hass.services.async_register(
        DOMAIN, SERVICE_UPDATE_NOW, update_now,
        schema=vol.Schema({vol.Optional("minutes"): vol.Coerce(int), vol.Optional("force", default=False): cv.boolean,
                           vol.Optional("not_before"): cv.string, vol.Optional("silent", default=False): cv.boolean}),
        supports_response=SupportsResponse.OPTIONAL,
    )

    async def health_fix(call: ServiceCall) -> None:
        if data.get("health") is None:
            raise ServiceValidationError("Device health isn't running")
        for entity_id in call.data[ATTR_ENTITY_ID]:
            await data["health"].async_fix(entity_id, call.data["action"])

    hass.services.async_register(DOMAIN, SERVICE_HEALTH_FIX, health_fix, schema=HEALTH_FIX_SCHEMA)

    # The sports log: what Clive was asked about that had no stored logo or icon of its own, in church_drive_logo_requests.json
    # in the Home Assistant config folder, so the missing ones can be added.
    async def log_logo_request(call: ServiceCall) -> None:
        import json as _json
        from datetime import datetime as _dt

        from .sports_log import LogoRequests

        path = hass.config.path("church_drive_logo_requests.json")

        def _update() -> None:
            try:
                with open(path, encoding="utf-8") as fh:
                    log = LogoRequests({i["competition"].lower() + "|" + ("" if i["sport"] == "football" else i["sport"]): i for i in _json.load(fh)})
            except (OSError, ValueError, KeyError, TypeError):
                log = LogoRequests()
            if log.record(call.data.get("competition"), call.data.get("sport"), _dt.now().replace(microsecond=0).isoformat()):
                with open(path, "w", encoding="utf-8") as fh:
                    _json.dump(log.as_list(), fh, indent=1)

        await hass.async_add_executor_job(_update)

    hass.services.async_register(DOMAIN, SERVICE_LOG_LOGO_REQUEST, log_logo_request, schema=LOG_LOGO_REQUEST_SCHEMA)

    # Change or add one colour palette (administrators, and automations): the apps and dashboards pick it up at once.
    async def set_palette(call: ServiceCall) -> None:
        from homeassistant.exceptions import Unauthorized

        if call.context.user_id:
            user = await hass.auth.async_get_user(call.context.user_id)
            if user is None or not user.is_admin:
                raise Unauthorized(context=call.context)
        store = hass.data.get(DOMAIN, {}).get("colours")
        if store is None:
            return
        await store.async_set_one(call.data["key"], call.data.get("name"), call.data.get("colours"))
        hass.bus.async_fire(EVENT_COLOURS)

    hass.services.async_register(DOMAIN, SERVICE_SET_PALETTE, set_palette, schema=SET_PALETTE_SCHEMA)

    # Change how a done card's icon moves, or the misheard names (administrators): the apps pick it up the next time they connect.
    async def set_assistant_data(call: ServiceCall) -> None:
        from homeassistant.exceptions import Unauthorized

        if call.context.user_id:
            user = await hass.auth.async_get_user(call.context.user_id)
            if user is None or not user.is_admin:
                raise Unauthorized(context=call.context)
        store = hass.data.get(DOMAIN, {}).get("assistant")
        if store is None:
            return
        await store.async_set(call.data.get("motions"), call.data.get("heard"), bool(call.data.get("reset")))

    hass.services.async_register(
        DOMAIN,
        SERVICE_SET_ASSISTANT_DATA,
        set_assistant_data,
        schema=vol.Schema({vol.Optional("motions"): list, vol.Optional("heard"): dict, vol.Optional("reset"): cv.boolean}),
    )

    # Claude (or an administrator) applies or declines a waiting proposal from the Manager website.
    async def _admin_only(call: ServiceCall) -> str:
        from homeassistant.exceptions import Unauthorized

        name = "Claude"
        if call.context.user_id:
            user = await hass.auth.async_get_user(call.context.user_id)
            if user is None or not user.is_admin:
                raise Unauthorized(context=call.context)
            name = user.name or name
        return name

    async def apply_proposal(call: ServiceCall) -> None:
        by = await _admin_only(call)
        proposals, colours = hass.data.get(DOMAIN, {}).get("proposals"), hass.data.get(DOMAIN, {}).get("colours")
        if proposals is None or colours is None:
            return
        await proposals.async_apply(call.data["id"], by, colours)
        hass.bus.async_fire(EVENT_COLOURS)

    async def decline_proposal(call: ServiceCall) -> None:
        by = await _admin_only(call)
        proposals = hass.data.get(DOMAIN, {}).get("proposals")
        if proposals is not None:
            await proposals.async_resolve(call.data["id"], "declined", call.data.get("reason"), by)

    async def sync_firestore(call: ServiceCall) -> None:
        mirror = data.get("mirror")
        if mirror is None or not mirror.configured:
            raise HomeAssistantError("The Firestore mirror is off: there is no key at church_drive/firebase-writer.json in the config folder")
        await mirror.async_sync(force=True)
        if mirror.last_error:
            raise HomeAssistantError(f"Firestore did not take it: {mirror.last_error}")

    hass.services.async_register(DOMAIN, SERVICE_SYNC_FIRESTORE, sync_firestore)
    hass.services.async_register(DOMAIN, SERVICE_APPLY_PROPOSAL, apply_proposal, schema=vol.Schema({vol.Required("id"): cv.string, vol.Optional(ATTR_ENTITY_ID): cv.entity_ids}))
    hass.services.async_register(DOMAIN, SERVICE_DECLINE_PROPOSAL, decline_proposal, schema=vol.Schema({vol.Required("id"): cv.string, vol.Optional("reason"): cv.string}))

    async def sync_scenes(call: ServiceCall | None = None) -> ServiceResponse:
        return await async_sync(hass, entry.options.get(CONF_SCENE_GROUPS, []))

    async def apply_scene(call: ServiceCall) -> None:
        found = library.find(call.data["scene"])
        if found is None:
            raise ServiceValidationError(f"Unknown scene: {call.data['scene']}")
        # A guessed light id used to be accepted silently, so Clive reported a
        # scene as applied when nothing had changed. Say which ones are missing.
        missing = [e for e in call.data[ATTR_ENTITY_ID] if hass.states.get(e) is None]
        if missing:
            lights = hass.states.async_entity_ids("light")
            near = {m: closest_lights(m, lights) for m in missing}
            hint = "; ".join(f"{m} (did you mean {', '.join(n) or 'a light from the house list'}?)" for m, n in near.items())
            raise ServiceValidationError(
                f"No such light: {hint}. Nothing was changed. Ask the person which one they meant, "
                "for example: \"I can't find that light, did you mean <closest>?\""
            )
        await async_apply(hass, call.data[ATTR_ENTITY_ID], found[0], found[1], call.context)
        if call.data["show_card"]:
            # Clive's card for it, to the person who asked (the event is personal: it carries their context).
            names = [(hass.states.get(e).attributes.get("friendly_name") or e) for e in call.data[ATTR_ENTITY_ID]]
            hass.bus.async_fire("church_drive_assistant_show", {"card": scene_card(found[0], found[1]["name"], names)}, context=call.context)

    hass.services.async_register(
        DOMAIN, SERVICE_SYNC_SCENES, sync_scenes, supports_response=SupportsResponse.OPTIONAL
    )
    hass.services.async_register(DOMAIN, SERVICE_APPLY_SCENE, apply_scene, schema=APPLY_SCENE_SCHEMA)

    async def apply_hybrid(call: ServiceCall) -> None:
        try:
            await _hybrids(hass).async_play(call.data["id"], call.context)
        except ValueError as err:
            raise ServiceValidationError(str(err)) from err

    async def apply_gradient(call: ServiceCall) -> None:
        try:
            await _hybrids(hass).async_gradient(list(call.data[ATTR_ENTITY_ID]), list(call.data["colours"]), call.context)
        except ValueError as err:
            raise ServiceValidationError(str(err)) from err

    hass.services.async_register(
        DOMAIN, SERVICE_APPLY_GRADIENT, apply_gradient,
        schema=vol.Schema({vol.Required(ATTR_ENTITY_ID): cv.entity_ids, vol.Required("colours"): [cv.string]}),
    )
    hass.services.async_register(DOMAIN, SERVICE_APPLY_HYBRID, apply_hybrid, schema=vol.Schema({vol.Required("id"): cv.string, vol.Optional(ATTR_ENTITY_ID): cv.entity_ids}))

    _DAYS = {name.lower(): i for i, name in enumerate(ROUTINE_DAYS)}
    _DAYS.update({"monday": 0, "tuesday": 1, "wednesday": 2, "thursday": 3, "friday": 4, "saturday": 5, "sunday": 6})

    def _days(value: Any) -> list[int]:
        if isinstance(value, str):
            value = [v for v in re.split(r"[ ,;/]+", value.strip().lower()) if v]
        days: list[int] = []
        for v in value or []:
            key = str(v).strip().lower()
            if key in ("weekdays", "weekday"):
                days += [0, 1, 2, 3, 4]
            elif key in ("weekends", "weekend"):
                days += [5, 6]
            elif key in ("every day", "daily", "everyday", "all"):
                days += list(range(7))
            elif key in _DAYS:
                days.append(_DAYS[key])
            elif key.isdigit() and 0 <= int(key) <= 6:
                days.append(int(key))
        return sorted(set(days))

    async def schedule_action(call: ServiceCall) -> ServiceResponse:
        """Clive's way to do something later or on repeat: a one-off `at` ("2026-11-21 08:15"), or a `time` with `days`."""
        routines = _routines(hass)
        if routines is None:
            raise ServiceValidationError("Scheduled actions aren't running")
        who = ""
        if call.context.user_id:
            user = await hass.auth.async_get_user(call.context.user_id)
            who = user.name if user and user.name else ""
        d = call.data
        if d.get("time"):
            when: dict[str, Any] = {"kind": "repeat", "time": d["time"], "days": _days(d.get("days")) or list(range(7))}
        else:
            when = {"kind": "once", "at": str(d.get("at", "")).replace(" ", "T")}
        try:
            made = await routines.async_add(
                {"entities": d[ATTR_ENTITY_ID], "action": d["action"], "value": d.get("value"), "name": d.get("name", ""), "when": when, "by": who, "src": "clive"}
            )
        except ValueError as err:
            return {"ok": False, "error": str(err)}
        return {"ok": True, "id": made["id"], "scheduled": made["summary"], "next": made["next"]}

    async def list_schedules(call: ServiceCall) -> ServiceResponse:
        routines = _routines(hass)
        items = routines.all() if routines else []
        return {"count": len(items), "schedules": [{"id": i["id"], "what": i["summary"], "by": i["by"], "next": i["next"], "on": i["enabled"], "done": bool(i.get("done"))} for i in items]}

    async def cancel_schedule(call: ServiceCall) -> ServiceResponse:
        routines = _routines(hass)
        if routines is None:
            raise ServiceValidationError("Scheduled actions aren't running")
        found = routines.find(call.data["which"])
        if not found:
            return {"ok": False, "error": "Nothing scheduled matches that"}
        if len(found) > 1 and not call.data.get("all"):
            return {"ok": False, "error": "More than one matches: ask which", "matches": [{"id": i["id"], "what": i["name"]} for i in found]}
        for item in found:
            await routines.async_remove(item["id"])
        return {"ok": True, "cancelled": [i["name"] for i in found]}

    hass.services.async_register(
        DOMAIN,
        SERVICE_SCHEDULE_ACTION,
        schedule_action,
        schema=vol.Schema(
            {
                vol.Required(ATTR_ENTITY_ID): cv.entity_ids,
                vol.Required("action"): vol.In(["on", "off", "open", "close", "set"]),
                vol.Optional("value"): vol.Any(None, vol.Coerce(float)),
                vol.Optional("name"): cv.string,
                vol.Optional("at"): cv.string,
                vol.Optional("time"): cv.string,
                vol.Optional("days"): vol.Any(cv.string, [cv.string]),
            }
        ),
        supports_response=SupportsResponse.ONLY,
    )
    hass.services.async_register(DOMAIN, SERVICE_LIST_SCHEDULES, list_schedules, supports_response=SupportsResponse.ONLY)
    hass.services.async_register(
        DOMAIN,
        SERVICE_CANCEL_SCHEDULE,
        cancel_schedule,
        schema=vol.Schema({vol.Required("which"): cv.string, vol.Optional("all"): cv.boolean}),
        supports_response=SupportsResponse.ONLY,
    )

    async def media_control(call: ServiceCall) -> ServiceResponse:
        """Control a TV or speaker for whoever asked, if it is theirs to use (the assistant's way in: his own tools are not told who is asking)."""
        entity = call.data[ATTR_ENTITY_ID]
        try:
            service, data = media_call(call.data["action"], call.data.get("value"))
        except ValueError as err:
            raise ServiceValidationError(str(err)) from err
        state = hass.states.get(entity)
        name = state.name if state else entity
        people = _people(hass)
        user = await hass.auth.async_get_user(call.context.user_id) if call.context.user_id else None
        # A call with nobody behind it (an automation) and an administrator may always; a person only the devices that are theirs.
        if user is not None and not user.is_admin and people is not None and not can_use(people.access_entities(), entity, people.person_for_user(user.id) or None):
            return {"done": False, "say": f"{name} isn't one you can use."}
        await hass.services.async_call("media_player", service, {ATTR_ENTITY_ID: entity, **data}, blocking=True, context=call.context)
        return {"done": True, "say": f"Done. {name}."}

    hass.services.async_register(DOMAIN, SERVICE_MEDIA_CONTROL, media_control, schema=MEDIA_CONTROL_SCHEMA, supports_response=SupportsResponse.OPTIONAL)

    async def media_status(call: ServiceCall) -> ServiceResponse:
        """The TVs and speakers the asker may see and what each is doing (an administrator, or a call with nobody behind it, sees all)."""
        people = _people(hass)
        user = await hass.auth.async_get_user(call.context.user_id) if call.context.user_id else None
        players = [
            {"entity_id": s.entity_id, "name": s.name, "state": s.state, "app": s.attributes.get("app_name") or "", "title": s.attributes.get("media_title") or ""}
            for s in hass.states.async_all("media_player")
            if people is None or s.entity_id not in people.computers()
        ]
        everyone = user is None or user.is_admin or people is None
        shown = visible_media({} if everyone else people.access_entities(), players, None if everyone else (people.person_for_user(user.id) or None), everyone)
        return {"players": shown}

    hass.services.async_register(DOMAIN, SERVICE_MEDIA_STATUS, media_status, supports_response=SupportsResponse.ONLY)

    # What a person's car card shows (press and hold it): kept per person, so phones and dashboards match.
    async def car_view(call: ServiceCall) -> None:
        people = _people(hass)
        if people is None:
            raise ServiceValidationError("People and notifications aren't running")
        if not await people.async_set_car_view(call.context.user_id, call.data["car"], call.data["collapsed"], call.data["expanded"]):
            raise ServiceValidationError("Only someone with a person in Home Assistant has car cards")

    hass.services.async_register(
        DOMAIN,
        SERVICE_CAR_VIEW,
        car_view,
        schema=vol.Schema({vol.Required("car"): cv.string, vol.Required("collapsed"): [cv.string], vol.Required("expanded"): [cv.string]}),
    )

    def _panel_manager() -> PanelManager:
        manager = get_panels(hass)
        if manager is None:
            raise ServiceValidationError("The wall panels aren't running")
        return manager

    async def _admin_or_nobody(call: ServiceCall) -> str | None:
        """Adding, confirming or removing a panel is for an administrator (or an automation, which has nobody behind it). Returns who."""
        user = await hass.auth.async_get_user(call.context.user_id) if call.context.user_id else None
        if user is not None and not user.is_admin:
            raise HomeAssistantError("Only an administrator can do this")
        return user.name if user else None

    async def panel_add(call: ServiceCall) -> ServiceResponse:
        await _admin_or_nobody(call)
        try:
            return {"panel": await _panel_manager().async_add(call.data["panel"], call.data.get("name"))}
        except PanelError as err:
            raise ServiceValidationError(str(err)) from err

    async def panel_pair(call: ServiceCall) -> None:
        who = await _admin_or_nobody(call)
        try:
            await _panel_manager().async_pair(call.data["panel"], call.data["code"], who)
        except PanelError as err:
            raise ServiceValidationError(str(err)) from err

    async def panel_reset(call: ServiceCall) -> None:
        """Anyone can reset (it is the panel's own Pair or reset sheet that calls it): it only unpairs, and an administrator has to confirm the new code."""
        try:
            await _panel_manager().async_reset(call.data["panel"])
        except PanelError as err:
            raise ServiceValidationError(str(err)) from err

    async def panel_remove(call: ServiceCall) -> None:
        await _admin_or_nobody(call)
        try:
            await _panel_manager().async_remove(call.data["panel"])
        except PanelError as err:
            raise ServiceValidationError(str(err)) from err

    hass.services.async_register(DOMAIN, SERVICE_PANEL_ADD, panel_add, schema=vol.Schema({vol.Required("panel"): cv.string, vol.Optional("name"): cv.string}), supports_response=SupportsResponse.OPTIONAL)
    hass.services.async_register(DOMAIN, SERVICE_PANEL_PAIR, panel_pair, schema=vol.Schema({vol.Required("panel"): cv.string, vol.Required("code"): cv.string}))
    hass.services.async_register(DOMAIN, SERVICE_PANEL_RESET, panel_reset, schema=vol.Schema({vol.Required("panel"): cv.string}))
    hass.services.async_register(DOMAIN, SERVICE_PANEL_REMOVE, panel_remove, schema=vol.Schema({vol.Required("panel"): cv.string}))
    entry.async_on_unload(entry.add_update_listener(_options_updated))

    async def start(_event: Event | None = None) -> None:
        # The Hue integration is up once HA has started.
        await hass.config_entries.async_forward_entry_setups(entry, PLATFORMS)
        # Clive's front door (a conversation agent): on its own, so that a fault here can never stop the rest from loading.
        try:
            await hass.config_entries.async_forward_entry_setups(entry, [Platform.CONVERSATION])
        except Exception:  # noqa: BLE001
            _LOGGER.warning("Clive's conversation agent could not be set up", exc_info=True)
        try:
            await hass.config_entries.async_forward_entry_setups(entry, PANEL_PLATFORMS)
        except Exception:  # noqa: BLE001
            _LOGGER.warning("The wall panels' Assist satellites could not be set up", exc_info=True)
        await sync_scenes()

    if hass.state is CoreState.running:
        entry.async_create_background_task(hass, start(), "church_drive start")
    else:
        hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STARTED, start)
    return True


async def _options_updated(hass: HomeAssistant, entry: ConfigEntry) -> None:
    await hass.config_entries.async_reload(entry.entry_id)


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Stop loading the cards on new pages and remove the scene entities."""
    hass.services.async_remove(DOMAIN, SERVICE_SYNC_SCENES)
    hass.services.async_remove(DOMAIN, SERVICE_APPLY_SCENE)
    hass.services.async_remove(DOMAIN, SERVICE_APPLY_HYBRID)
    hass.services.async_remove(DOMAIN, SERVICE_SCHEDULE_ACTION)
    hass.services.async_remove(DOMAIN, SERVICE_LIST_SCHEDULES)
    hass.services.async_remove(DOMAIN, SERVICE_CANCEL_SCHEDULE)
    hass.services.async_remove(DOMAIN, SERVICE_MEDIA_CONTROL)
    hass.services.async_remove(DOMAIN, SERVICE_MEDIA_STATUS)
    hass.services.async_remove(DOMAIN, SERVICE_CAR_VIEW)
    for service in (SERVICE_PANEL_ADD, SERVICE_PANEL_PAIR, SERVICE_PANEL_RESET, SERVICE_PANEL_REMOVE):
        hass.services.async_remove(DOMAIN, service)
    if (panels := get_panels(hass)) is not None:
        panels.async_stop()
    if (link := hass.data.get(DOMAIN, {}).get("room_panel_link")) is not None:
        link.async_stop()
    if (plan := hass.data.get(DOMAIN, {}).get("update_plan")) is not None:
        plan.async_shutdown()
    if (tv_setups := hass.data.get(DOMAIN, {}).get("tv_setups")) is not None:
        tv_setups.async_stop()
    hass.services.async_remove(DOMAIN, SERVICE_HEALTH_FIX)
    hass.services.async_remove(DOMAIN, SERVICE_LOG_LOGO_REQUEST)
    hass.services.async_remove(DOMAIN, SERVICE_SET_PALETTE)
    hass.services.async_remove(DOMAIN, SERVICE_SET_ASSISTANT_DATA)
    hass.services.async_remove(DOMAIN, SERVICE_APPLY_PROPOSAL)
    hass.services.async_remove(DOMAIN, SERVICE_DECLINE_PROPOSAL)
    hass.services.async_remove(DOMAIN, SERVICE_SYNC_FIRESTORE)
    hass.services.async_remove(DOMAIN, SERVICE_NOTIFY)
    hass.services.async_remove(DOMAIN, SERVICE_UPDATE_PLANNED)
    hass.services.async_remove(DOMAIN, SERVICE_UPDATE_DONE)
    hass.services.async_remove(DOMAIN, SERVICE_UPDATE_NOW)
    hass.services.async_remove(DOMAIN, SERVICE_ADD_TASKS)
    hass.services.async_remove(DOMAIN, SERVICE_SHOPPING_ADD)
    hass.services.async_remove(DOMAIN, SERVICE_SHOPPING_READ)
    hass.services.async_remove(DOMAIN, SERVICE_STEPS_CREATE)
    url = hass.data.get(DOMAIN, {}).get("cards_url")
    if url:
        remove_extra_js_url(hass, url)
    try:
        await hass.config_entries.async_unload_platforms(entry, PANEL_PLATFORMS)
    except Exception:  # noqa: BLE001
        _LOGGER.debug("The wall panels' satellites were not loaded", exc_info=True)
    try:
        await hass.config_entries.async_unload_platforms(entry, [Platform.CONVERSATION])
    except Exception:  # noqa: BLE001
        _LOGGER.debug("Clive's conversation agent was not loaded", exc_info=True)
    return await hass.config_entries.async_unload_platforms(entry, PLATFORMS)


async def async_remove_entry(hass: HomeAssistant, entry: ConfigEntry) -> None:
    """Integration removed: drop the cards' dashboard resource too."""
    await _async_remove_resource(hass)
