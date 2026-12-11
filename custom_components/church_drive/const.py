"""Constants for Church Drive."""

DOMAIN = "church_drive"

# The cards bundle shipped in ./frontend, served by Home Assistant and loaded
# on every dashboard page (no Lovelace resource needed).
CARDS_FILE = "church-drive-cards.js"
URL_BASE = "/church_drive"

# Options: the Hue rooms/zones (bridge group ids) the universal scenes sync to.
CONF_SCENE_GROUPS = "scene_groups"

SERVICE_SYNC_SCENES = "sync_scenes"
SERVICE_APPLY_SCENE = "apply_scene"
SERVICE_APPLY_HYBRID = "apply_hybrid"
SERVICE_APPLY_GRADIENT = "apply_gradient"
SERVICE_SCHEDULE_ACTION = "schedule_action"
SERVICE_LIST_SCHEDULES = "list_schedules"
SERVICE_CANCEL_SCHEDULE = "cancel_schedule"
SERVICE_MEDIA_CONTROL = "media_control"
SERVICE_MEDIA_STATUS = "media_status"
WS_LIBRARY = "church_drive/library"
WS_SCENE_SAVE = "church_drive/scene/save"
WS_SCENE_DELETE = "church_drive/scene/delete"
WS_SCENE_LOOK = "church_drive/scene/look"
WS_SCENE_PREVIEW = "church_drive/scene/preview"
WS_HYBRIDS = "church_drive/hybrids"
WS_SAVED_COLOURS = "church_drive/saved_colours"
WS_SAVED_COLOURS_SET = "church_drive/saved_colours/set"
WS_LIGHT_SCENES = "church_drive/light_scenes"
WS_LIGHT_SCENES_SET = "church_drive/light_scenes/set"
WS_APPROVALS = "church_drive/approvals"
WS_APPROVALS_GATE = "church_drive/approvals/gate"
WS_APPROVALS_REQUEST = "church_drive/approvals/request"
WS_APPROVALS_ANSWER = "church_drive/approvals/answer"
WS_APPROVALS_CANCEL = "church_drive/approvals/cancel"
WS_APPROVALS_SET = "church_drive/approvals/set"
WS_HYBRID_SAVE = "church_drive/hybrid/save"
WS_HYBRID_DELETE = "church_drive/hybrid/delete"
WS_PRESENCE = "church_drive/presence"
WS_SUBSCRIBE = "church_drive/subscribe"
WS_AIRER = "church_drive/airer"
WS_AIRER_START = "church_drive/airer/start"
WS_AIRER_STOP = "church_drive/airer/stop"
WS_AIRER_DURATION = "church_drive/airer/duration"
WS_AIRER_ANSWER = "church_drive/airer/answer"
WS_AIRER_SET = "church_drive/airer/set"
WS_AIRER_DISMISS = "church_drive/airer/dismiss"
WS_AIRER_RESET = "church_drive/airer/reset_cooldown"
WS_LUX_HISTORY = "church_drive/lux_history"
WS_LIGHT_ROLE_SET = "church_drive/light_role/set"
WS_LAYOUT = "church_drive/layout"
WS_LAYOUT_SET = "church_drive/layout/set"

# Dispatcher signals: a scene was applied; the library changed.
SIGNAL_ACTIVE = "church_drive_active"
SIGNAL_LIBRARY = "church_drive_library"

# Device health: watched entities (options), the fix action, the update signal.
CONF_HEALTH_ENTITIES = "health_entities"
SERVICE_HEALTH_FIX = "health_fix"
SERVICE_LOG_LOGO_REQUEST = "log_logo_request"
SERVICE_SET_PALETTE = "set_palette"
SERVICE_SET_ASSISTANT_DATA = "set_assistant_data"
SIGNAL_HEALTH = "church_drive_health"
# A pull-down in an app asks the house to re-check its devices now and then sweep the automatic to-do tasks (tasks_recheck_logic.py).
WS_TASKS_RECHECK = "church_drive/tasks/recheck"
WS_TASKS_CONFIRM_OFF = "church_drive/tasks/confirm_off"  # "It's off" on a not-responding task (confirmed_off.py)
EVENT_TASKS_RECHECK = "church_drive_tasks_recheck"  # the "Church Drive: automatic to-do tasks" automation sweeps when this fires
# The house check (house_check.py): on the hour, and when an administrator asks, put right what does not match its schedules.
WS_HOUSE_CHECK = "church_drive/house_check"
WS_HOUSE_CHECK_RUN = "church_drive/house_check/run"

# People and notifications.
SERVICE_NOTIFY = "notify"
EVENT_NOTICE_TEST = "church_drive_notice_test"  # fired by the Church Drive app's "Send me a test"
WS_PEOPLE = "church_drive/people"
WS_PEOPLE_ASSIGN = "church_drive/people/assign"
WS_PEOPLE_MINE = "church_drive/people/mine"
WS_PEOPLE_ICON = "church_drive/people/icon"
WS_NOTICES_MISSED = "church_drive/notices/missed"
WS_PEOPLE_PHONE = "church_drive/people/phone"
WS_PEOPLE_PLACES = "church_drive/people/places"
WS_PEOPLE_CARS = "church_drive/people/cars"
WS_PEOPLE_ACCESS = "church_drive/people/access"
WS_PEOPLE_TRACKING = "church_drive/people/tracking"
WS_PEOPLE_MAIN_PHONE = "church_drive/people/main_phone"
WS_PEOPLE_SETTINGS = "church_drive/people/settings"

# Mode icons (icons.py): read by the cards and the app, changed in the Icon Styles card.
WS_ICONS = "church_drive/icons"
WS_ICON_SET = "church_drive/icons/set"
EVENT_ICONS = "church_drive_icons_changed"

# Clive's colour palettes (colours.py): read by the apps, the watch, the satellites and the dashboards, changed by an administrator.
WS_COLOURS = "church_drive/colours"
WS_COLOURS_SET = "church_drive/colours/set"
EVENT_COLOURS = "church_drive_colours_changed"

# The Manager website's proposals and version history (proposals.py): administrators only. Claude applies or declines through the services.
WS_MANAGER_WHOAMI = "church_drive/manager/whoami"
WS_MANAGER_PROPOSE = "church_drive/manager/propose"
WS_MANAGER_PROPOSALS = "church_drive/manager/proposals"
WS_MANAGER_RESOLVE = "church_drive/manager/resolve"
WS_MANAGER_VERSIONS = "church_drive/manager/versions"
WS_MANAGER_DESIGN = "church_drive/manager/design"
WS_MANAGER_GROUPS_SET = "church_drive/manager/groups/set"
SERVICE_APPLY_PROPOSAL = "apply_proposal"
SERVICE_DECLINE_PROPOSAL = "decline_proposal"
SERVICE_SYNC_FIRESTORE = "sync_firestore"

# The watch companion's pages and items (watch.py): read by the watch app, set in the Manager dashboard's Watch panel.
WS_WATCH = "church_drive/watch"
WS_WATCH_SET = "church_drive/watch/set"
EVENT_WATCH = "church_drive_watch_changed"

# Camera events (events.py).
WS_CAMERA_EVENTS = "church_drive/camera/events"
WS_CAMERA_SETTINGS = "church_drive/camera/settings"
WS_CAMERA_LINKS = "church_drive/camera/links"
WS_CAMERA_LINK_SET = "church_drive/camera/links/set"
WS_CAMERA_ALERT_SET = "church_drive/camera/alerts/set"

# Google maps (options): the Map Tiles key goes to browsers (lock it to Home
# Assistant's addresses); the Places key stays here, for searching.
CONF_MAPS_TILES_KEY = "google_tiles_key"
CONF_MAPS_PLACES_KEY = "google_places_key"
CONF_ASSISTANT_NAME = "assistant_name"
# What the voice assistant is called until the house sets a name (Settings > Devices & services > Church Drive > Configure > Assistant name).
DEFAULT_ASSISTANT_NAME = "Clive"
WS_MAPS = "church_drive/maps"
WS_MAPS_SEARCH = "church_drive/maps/search"
WS_ASSIST_INFO = "church_drive/assist/info"

# Task inbox (inbox.py): text in, checked tasks out to the to-do lists.
SERVICE_ADD_TASKS = "add_tasks"
WS_INBOX = "church_drive/inbox"
WS_INBOX_SUBMIT = "church_drive/inbox/submit"
WS_INBOX_CONFIRM = "church_drive/inbox/confirm"
WS_INBOX_DISMISS = "church_drive/inbox/dismiss"

# Place reminders and snoozing (reminders.py).
WS_REMINDERS = "church_drive/reminders"
WS_REMINDER_SET = "church_drive/reminders/set"

# Shopping lists (shopping.py): one task per list, items bought or unavailable.
SERVICE_SHOPPING_ADD = "shopping_add"
SERVICE_SHOPPING_READ = "shopping_read"
SERVICE_STEPS_CREATE = "steps_create"
WS_SHOPPING = "church_drive/shopping"
WS_SHOPPING_CREATE = "church_drive/shopping/create"
WS_SHOPPING_UPDATE = "church_drive/shopping/update"
WS_SHOPPING_ADD = "church_drive/shopping/add"
WS_SHOPPING_ITEM = "church_drive/shopping/item"
WS_SHOPPING_DELETE = "church_drive/shopping/delete"
WS_SHOPPING_RENAME = "church_drive/shopping/rename"
WS_TASK_ALERTS = "church_drive/task_alerts"
WS_TASK_ALERT_SET = "church_drive/task_alerts/set"
WS_SHOPPING_IMPORT = "church_drive/shopping/import"
WS_SHOPPING_FIELDS = "church_drive/shopping/fields"
WS_SHOPPING_SPLIT = "church_drive/shopping/split"
WS_SHOPPING_FOUND = "church_drive/shopping/found"
WS_SHOPPING_FINISH = "church_drive/shopping/finish"
WS_SHOPPING_DISMISS = "church_drive/shopping/dismiss"
WS_SHOPPING_NOW = "church_drive/shopping/now"
WS_SHOPPING_OFFER = "church_drive/shopping/offer"
WS_SNAP_BARCODE = "church_drive/snap/barcode"
WS_SNAP_PHOTO = "church_drive/snap/photo"
WS_SNAP_ADD = "church_drive/snap/add"
WS_SNAP_FIX = "church_drive/snap/fix"
WS_SNAP_SETTINGS = "church_drive/snap/settings"
WS_SNAP_SETTINGS_SET = "church_drive/snap/settings/set"

# Bin collections (bins.py).
WS_BINS = "church_drive/bins"
WS_BINS_PHOTO = "church_drive/bins/photo"
WS_BINS_SAVE = "church_drive/bins/save"
WS_BINS_LOOKUP = "church_drive/bins/lookup"

# What the lights do when an alarm goes off (alarm_lights.py).
WS_ALARM_LIGHTS = "church_drive/alarm_lights"
WS_ALARM_LIGHTS_SET = "church_drive/alarm_lights/set"
WS_ALARM_LIGHTS_TEST = "church_drive/alarm_lights/test"
WS_ALARM_LIGHTS_STOP = "church_drive/alarm_lights/stop"
WS_PURIFIER_SCHEDULE = "church_drive/purifier_schedule"
WS_PURIFIER_SCHEDULE_SET = "church_drive/purifier_schedule/set"
WS_PURIFIER_DISPLAY = "church_drive/purifier_display"
WS_PURIFIER_DISPLAY_SET = "church_drive/purifier_display/set"
WS_BLIND_SCHEDULE = "church_drive/blind_schedule"
WS_BLIND_SCHEDULE_SET = "church_drive/blind_schedule/set"
WS_HEATING_GUARD = "church_drive/heating_guard"
WS_HEATING_GUARD_SET = "church_drive/heating_guard/set_off"
WS_HEATING_GUARD_REASON = "church_drive/heating_guard/reason"
WS_ROUTINES = "church_drive/routines"
WS_SCHEDULES = "church_drive/schedules"
WS_UPCOMING = "church_drive/upcoming"
WS_ROUTINES_SET = "church_drive/routines/set"
WS_ROUTINES_DELETE = "church_drive/routines/delete"
WS_SENSOR_ACTIONS = "church_drive/sensor_actions"
WS_SENSOR_ACTIONS_SET = "church_drive/sensor_actions/set"
WS_SENSOR_ACTIONS_DELETE = "church_drive/sensor_actions/delete"
WS_ALARM_TESTS = "church_drive/alarm_tests"
WS_ALARM_TESTS_SET = "church_drive/alarm_tests/set"

# Who did what in the house, for administrators (activity.py).
WS_ACTIVITY = "church_drive/activity"
WS_CHATS = "church_drive/chats"
WS_CHATS_RATE = "church_drive/chats/rate"
WS_CHATS_SENT = "church_drive/chats/sent"
WS_CLIVE_DEVICES = "church_drive/clive/devices"

# Wall panels (panels.py): an Assist satellite each, an administrator adds and confirms them. The panel itself reports its state and plays what it is sent.
WS_PANEL_LIST = "church_drive/panel/list"
WS_PANEL_ADD = "church_drive/panel/add"
WS_PANEL_REMOVE = "church_drive/panel/remove"
WS_PANEL_PAIR = "church_drive/panel/pair"
WS_PANEL_RESET = "church_drive/panel/reset"
WS_PANEL_STATE = "church_drive/panel/state"
WS_PANEL_SUBSCRIBE = "church_drive/panel/subscribe"
WS_PANEL_SPOKEN = "church_drive/panel/spoken"
WS_PIN_KEY = "church_drive/pin/key"
WS_COMPAT = "church_drive/compat"
WS_TRACKS = "church_drive/tracks"
WS_DESIGN = "church_drive/design"
SERVICE_PANEL_ADD = "panel_add"
SERVICE_PANEL_PAIR = "panel_pair"
SERVICE_PANEL_RESET = "panel_reset"
SERVICE_PANEL_REMOVE = "panel_remove"
EVENT_ACTIVITY = "church_drive_activity_changed"
