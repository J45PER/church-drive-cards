# Church Drive

A Home Assistant integration for the Church Drive house. Today it delivers the house's custom Lovelace cards: it serves the cards bundle and loads it on every dashboard, so there's no Lovelace resource to manage. It also keeps a library of **universal scenes** that any Light Control card can use in any room or zone:

- **White scenes** (Bright, Cool bright, Dimmed, Read, Concentrate, Energise, Relax, Rest, Nightlight, using the Hue app's own values). They're set with one `light.turn_on`, so nothing is stored on the Hue bridge.
- **Colour scenes**: Hue's animated ones (Soho, Magneto, Ruby glow, Emerald isle, Lake Placid and others). They're played through one hidden working scene per Hue room or zone called "Church Drive", so they can animate like Hue's dynamic scenes, and gradient strips show several colours. Tap a playing scene to pause it, and tap again to play.
- **Your own scenes**, from the **Scene Builder card**: white (colour temperature + brightness) or up to nine colours, optionally animated at a chosen speed, with an optional icon. "Try in" plays an unsaved scene on a real room.

Pick them in a light card's Scenes list, once for the room and once for each of its zones (e.g. "Bright · Kitchen Spotlights" sets only the spotlights). Each Hue room and zone also gets a **scene select** entity (e.g. `select.kitchen_scene`). It shows the universal scene the room is on, choosing an option applies it, and it's handy for automations. The `church_drive.apply_scene` action does the same for any lights. Optionally the white scenes can also be created as real Hue scenes in chosen rooms (Settings → Devices & services → Church Drive → Configure). That's useful for Hue switches and the Hue app. It runs at startup, on options change and on the `church_drive.sync_scenes` action.

The cards share one bundle and one look: no border, drop shadow, rounded top/bottom corners only, hover tints on interactive elements.

## Tasks from messages and voice

Turn text into to-do tasks without typing them out. The text goes to Home Assistant's **AI Task** (any provider; the first AI Task entity is used, or pass `ai_task_entity`), which splits it into separate tasks and picks the list each belongs on: shopping, cleaning, a named person's own list, everyone's, or the sender's own if it isn't clear. A day or time in the text becomes the due date. **Nothing goes on a list until it's checked**: the tasks wait in the inbox, the sender gets a "Tasks to check" notice, and in the app they tick the ones to keep, change the words or the list, and add them. If no AI Task is set up or it fails, the whole text is kept as one task on the sender's list, so nothing is lost. The house's automatic list is never offered.

- **Android app**: highlight text in any app and choose **Church Drive to-do** (Copy/Share menu), or **Share** > **Church Drive to-do**.
- **Voice in the app**: the microphone in the top bar, the Add task Quick Settings tile and the icon menu add by voice straight to the lists (the phone only listens when tapped).
- **Voice assistant**: `ha/voice-tasks.yaml` is an automation that lets Assist (phone, watch or a Voice speaker) say "add task …" or "remind me to …".
- **Clive (what he can reach)**: `ha/clive.md` lists the scripts Clive uses (scenes, arming the alarm, the car charger, home safety and batteries, Gregg), what is deliberately kept away from him and why, and the traps found building it. The scripts are copied in `ha/clive-*.yaml`.
- **Anything else**: the `church_drive.add_tasks` action (`text`, optional `person`, `source`, `auto_add`, `ai_task_entity`) returns the tasks it found. `auto_add: true` skips the check. Websocket commands `church_drive/inbox`, `/submit`, `/confirm` and `/dismiss` serve the app, and `church_drive_inbox_changed` fires when the inbox changes.

## Shopping lists

**The main list and trips (v0.196.0).** The To-Do app's Shopping tab has one **main list** that is always there: shared by everyone, never finished, with no task on anyone's to-do list. Shared text, the check screen, Clive and Home Assistant's own `todo.shopping_list` (a voice assistant adds to it; it is moved onto the main list as soon as anything lands there) all add to it. Named **trips** are the lists below. Each item has a **quantity**, a **note** and an **aisle** (Fruit and veg, Meat and fish, Dairy, Bakery, Cupboard, Snacks, Drinks, Household, Other): type "milk 2", "2x milk", "milk x2", "milk (semi-skimmed)" or "bread - seeded" and the house reads them; the aisle is guessed from the words and can be changed (`church_drive/shopping/fields`). On the main list "Not available" sends the item straight to "not available last time" (with an **Add back** button) and bought items stay in "In the basket" for a day. What is bought is remembered, and `church_drive/shopping` returns `suggestions` (things usually bought that are due again and are not on the list, with why: "most weeks", "every 3 weeks"; turn one down with `church_drive/shopping/dismiss` and it stays out for four weeks), the `categories` in shop order and `now` (who is in a shop: set with `church_drive/shopping/now` or by arriving at a shop zone with items open; it lapses after three hours).

A shopping list is one task, not a pile of items. It has a **name**, the **people** it is for, an optional **date** and **time**, optional **places** (shops found with a Google Maps search, so any shop anywhere, kept with their map position) and its **items**, each of which ends up *bought* or *unavailable*.

- **One task per person.** The list shows on each person's to-do list as "Shopping: Weekly (3 of 8)", due on its date. Opening it shows the items. The task is ticked off by itself when no item is left open.
- **Not available.** Items marked unavailable are remembered. When the next list is made they are added to it and the people on it are told ("Eggs was not available on your last shop"). Arriving at a shop with no list also reminds you of them.
- **Dates and times.** On a list's date, at 08:00, the people on it are reminded to go shopping; if the list has a **time** they are reminded at that time instead (and the to-do task is due then). A time needs a date.
- **Places.** Search Google Maps (needs the Google Places key in the integration options, the same one the zone map uses) and pick the shop on the map that comes up (tap a red pin, then "Use this place"), up to five per list; the search covers the whole world, so a holiday Lidl works. When someone on the list gets within about 150 m of a place, they are told the list (once every 3 hours per place). A list with a place has a **Navigate** button in the app that opens Google Maps directions (and a link on the web page). Lists with no place still come up when someone arrives at a zone named like a shop. Lists made earlier with zones are converted to places automatically.
- **Places and supermarkets.** Arriving at a zone a list names, or any zone whose name looks like a shop (Tesco, Aldi, Co-op, shop, market…), brings up your open lists (a list that names places only comes up at those places).
- **Shared text.** Shopping items found in shared or spoken text no longer go to Home Assistant's own shopping list. The check screen asks whether to add them to an existing list or make a new one (the person's soonest list is the default; voice and Auto add use it too).
- **Tidy.** A finished list, and its tasks, are deleted a day later.
- **Actions and commands.** `church_drive.shopping_add` (`items`, optional `list`, `person`, `name`, `date`) for automations; websocket commands `church_drive/shopping`, `/create`, `/update`, `/add`, `/item` (status `open`, `bought`, `unavailable` or `remove`), `/delete` and `/import` (moves Home Assistant's `todo.shopping_list` onto a list here) serve the cards and app; `church_drive_shopping_changed` fires when lists change.

**Clive and the weekly shop (v0.197.0).** Each time someone arrives at a shop with items on the main list (or says they are shopping), the house notes the weekday, time (to the half hour) and shop. Three visits to the same shop on the same weekday make it the usual shop. From 18:00 the evening before, until that time, Clive offers it on the Shopping tab as "Weekly grocery shop?" (`church_drive/shopping` returns `offer`; `church_drive/shopping/offer` with `accept` true makes the trip for the signed-in person, with the usual date, time and shop and the open items moved onto it, false turns it down for that date), and sends the notification kind `shopping_offer` ("Weekly Grocery Shop", once for each shop). `church_drive.shopping_read` returns the open items, what was not available last time and the suggestions (Clive's shopping scripts read it out).

**Shopping is a section of the To-do page**: a **Shopping** panel (indigo blue) on the Mobile dashboard's To-do view, holding the Shopping card; the app shows it from the dashboard like the other To-do sections. A shopping list's task on a to-do list shows a cart, not a tick: ticking it in Home Assistant switches it back, because it is finished by finishing its items.

The rules are in `shopping_logic.py` (tested in `test/shopping_logic_test.py`) and the lists in `shopping.py`.

**Steps lists** work the same way for a checklist (a list with `kind: steps`): one task on each person's to-do list ("Steps: Ring Talk (2 of 6)"), no tick of its own and nothing shown under it; you work through its steps on its own page, one tick each (no "Not available"), and the task finishes itself when the last step is done. A steps list can remind at a **place** (the house as **Home**, or any place from a Google Maps search): each time you arrive there, until it's done. Steps never go on a shopping list, and shared shopping text never goes on a steps list. Make one from the task list card's **New steps list** button (beside "Add a task"; the same button is in the Android app's to-do list). It shows only as a task on the to-do page, never on the Shopping card, or with the `church_drive.steps_create` service (`name`, `steps`, optional `people`, `date`, `time`, `at_home`). The task's description ends with `church-drive-shopping:<id> steps`.

**Shopping card** (`custom:shopping-card`, options `title` and `all`): your open lists with how many items are left, a **New shopping list** button and a line for anything not available last time. Tapping a list (or its task on any Task List card, or a reminder) opens the **full-page list**: tick each item **Bought** or **Not available**, add items (several at once with commas), edit the name, people, date, time and places, navigate to a place, delete the list. The arrow, Escape or the phone's back button closes it. A page address ending `?list=<id>` opens that list (reminders link there; the card lives on the Tasks dashboard's Shopping view, `/dashboard-tasks/shopping`).

## Place reminders and snoozing

A task can remind people when they **arrive at a place** instead of at a time. In the Task List card's form (or the app's task box), choose **Remind at a place**: Home, or any zone. Everyone it reminds gets a notification each time they arrive there, until the task is ticked off. Both place and time reminders come with **Done** and **Snooze** buttons on the phone: Done ticks the task off, and Snooze offers 5, 10, 20, 30 minutes or an hour. A time reminder comes back after the snooze; a place reminder comes back only if the person is still at that place (if they've left, it waits for their next arrival).

How it works: the place and who it's for are kept by the integration (`reminders.py`), keyed by the to-do list and the item, so the task's description is unchanged. Arriving is a person's state changing to the zone's name, so it relies on the person's phone reporting location (the app's Location switch). Each phone's button press comes back as the `church_drive_task_action` event. Websocket commands `church_drive/reminders` and `church_drive/reminders/set` serve the card and app. For a time reminder, pass `task_list` and `task_uid` to `church_drive.notify` (with one person) to add the buttons; "Church Drive: repeating tasks" does (see `ha/repeating-tasks.jinja`, which now carries each task's uid).

## Zappi smart charge

When a car is plugged in and nobody has picked a charge mode, the Zappi waits for the cheapest Octopus rate and charges then. The automation "Church Drive: Zappi smart charge" (a copy is in `ha/zappi-smart-charge.yaml`) reads the half-hourly rates from the Octopus Energy integration. A half-hour counts as cheap when its rate is within 10% of the cheapest rate between now and **ready by** (07:00 by default) and no more than **max price** (15p by default). On Octopus Go that is the 00:30 to 05:30 window. At the start of it, it picks **Fast** (the "Zappi starts when a mode is picked" automation unlocks the charger); when the window ends it picks **Stopped**. The car stops itself when it's full.

- **Anyone choosing a mode wins.** Picking Fast, Eco or Eco+ (or Stopped) from the Church Drive app, the card or the myenergi app takes over for that plug-in, and smart charge leaves the car alone until it's unplugged.
- **Settings** (Settings > Devices & services > Helpers): `input_boolean.zappi_smart_charge` turns it on or off (off stops it starting new charges), `input_number.zappi_smart_charge_max_price`, `input_datetime.zappi_smart_charge_ready_by`.
- **State** is in `input_select.zappi_smart_charge_state`: Idle (no car), Waiting (plugged in, waiting for a cheap rate), Charging (we started it), Done (the window ended or the car's full), Manual (someone took over).
- **Card and app.** The charger card (and the Android app's) has a **Smart charge** switch under the Start charge button, saying what it's doing ("Waiting for the cheap rate, 00:30"). Pressing **Start charge** (or **Fast**) at the normal rate with the cheap rate coming up asks first: **Charge at 00:30 (cheap rate)** runs `script.zappi_charge_later` (`ha/zappi-charge-later.yaml`: it puts smart charge in Waiting, switches it on and holds the Zappi on Stopped), or **Charge now at 25.3p** starts as before. No prompt when the rate is cheap already, or when smart charge isn't set up.
- **Stop.** The Zappi's readings only refresh about once a minute, so the card used to say "Charging" for up to a minute after Stop. It now says **Stopping…** until the readings catch up, and "Church Drive: Zappi catches up after a mode change" (`ha/zappi-catches-up.yaml`) asks for fresh readings every few seconds after any mode change, and sends Stop again if the Zappi is still charging 30 seconds later.
- If the Octopus rates aren't available, it doesn't start, and it leaves a charge it has started running rather than stopping it blind.
- It doesn't know how full the car is or how long it needs: it charges through the whole cheap window and the car stops when it's full. A car plugged in after the cheap rates have started charges straight away; one plugged in when the only rate left before ready-by is dearer than the max price waits for the next cheap window (use **Start charge** to override).

## Alarm lights

The lights answer an alarm, and answer differently for each kind. It's set up and tested on the **Alarm lights card** (`custom:alarm-lights-card`, on the Manager page) and runs inside the integration (`alarm_lights.py`, rules in `alarm_lights_logic.py`, tested in `test/alarm_lights_logic_test.py` and `test/alarm_lights_test.py`). It reacts to every smoke, heat and carbon monoxide alarm (binary sensors of those classes) and every alarm control panel, so nothing is named in YAML.

Each light, room or zone is a **Strobe** light (it pulses), a **Constant** light (it just comes on bright white, like Hue's Energise) or neither. A light is never both.

| What goes off | Strobe lights | Constant lights |
|---|---|---|
| Fire, smoke, heat or CO, by day | alternate red and amber | left alone |
| Fire, smoke, heat or CO, at night | alternate red and amber | bright white |
| House alarm, set to **home** or night | alternate red and blue | bright white |
| House alarm, set to **away** | flash red | left alone |

- **How the strobes flash.** Hue lights are flashed by the **Hue bridge itself** (Hue's "signaling": one command per light, which the bridge then repeats on its own for the whole alarm, renewed every 5 minutes). Sending the bridge a stream of on/off commands doesn't strobe, because it throttles them. Any light that isn't Hue, or every light if you pick "Home Assistant pulses" on the card, is pulsed by Home Assistant instead: quick on/off pulses (250 ms lit and 250 ms dark by default, a setting), each waiting for the last, so they can't queue up. The bridge's own flashing speed is fixed.
- **Fire wins** if both are going; when the fire stops and the house alarm still goes, it goes back to the house alarm.
- **When it's over** the strobe lights show **green** for a minute after a fire, or **blue** for 10 seconds when the house alarm is turned off (both lengths are settings), then every light goes back to how it was before the first alarm (saved as `scene.church_drive_before_alarm`, one entry per single light, never per room). The bridge is told to stop flashing first and the lights are put back twice (a second time a couple of seconds later) in case a slow one missed the first. An alarm that times out back to armed puts the lights back with no blue.
- **Day or night** is for the whole house. Tick the light sensors to use, how bright counts as day (50 lx by default) and how many must agree (any, at least half, or all). It's read once, when the alarm starts, because the alarm's own lights would otherwise change the readings. With no readings it counts as night, which lights more.
- **Test (lights only).** The card's buttons play Fire, Alarm home, Alarm away, Fire over and Alarm off on the lights alone, pretending it is day, night or as it is now, for 5 to 120 seconds, then put the lights back. No alarm, no notification, nothing else. A test is refused while a real alarm is going, a real alarm ends a test, and **Stop** ends one at once.
- **Off switch.** Turning it off on the card leaves the lights alone in an alarm (and puts them back if one is going).
- Hue only takes about ten commands a second, which is why Hue lights flash on the bridge. If you choose Home Assistant pulses, many strobe rooms will lag.

Settings are kept in `.storage/church_drive.alarm_lights`. Websocket commands `church_drive/alarm_lights` (read), `/set`, `/test` and `/stop` (administrators) serve the card, and `church_drive_alarm_lights_changed` fires when anything changes. Later ideas: lights only in rooms where someone is (people and pets) during a fire, and green lights marking the safest way out.

## Cards

Every card is set up like a built-in one: **Add Card** → search for it, pick it from the preview, and configure it in the visual editor. No YAML is needed. The YAML examples below are for reference or copy-paste only.

### `battery-zone-card` / `gauge-zone-card`
A zone/room card listing measurable values (battery %, storage used, signal strength, anything with a value and a max) as gradient-filled rows, sorted worst-first, colour-coded red/orange/green. `battery-zone-card` is `gauge-zone-card` with battery-friendly defaults (auto battery-icon stepping, low-value-is-bad colouring, Battery Notes `battery_last_replaced` integration).

```yaml
type: custom:battery-zone-card
title: Entrance
entities:
  - entity: sensor.example_battery_plus
    name: Ring Alarm Keypad
    word: replaced
```

```yaml
type: custom:gauge-zone-card
title: Storage Used
direction: high
entities:
  - entity: sensor.backup_drive_used_percent
    name: Backup Drive
    icon: mdi:harddisk
```

### `alarm-panel-card`
The status as the card title in its colour; a ring round the shield that empties during an entry or exit delay, with what to do and the timer on the same line; then Disarm / Home / Away / Night buttons (only the modes the entity supports). The card is the same size in every state, and fades towards the state colour as a delay runs out.

```yaml
type: custom:alarm-panel-card
entity: alarm_control_panel.church_drive_alarm
```

### `light-control-card`
Mode-aware light control. Has a real visual editor (Add Card → search "Light Control"). Rows are a combined toggle + brightness drag control, tinted (never literally painted) with the light's live colour so white/bright lights stay readable. Tapping a light opens Home Assistant's native more-info dialog for full colour/effects control.

- `mode: light`: one row for a single light.
- `mode: group`: the group's row, with its member lights indented underneath.
- `mode: room`: the area name as a title, then that area's Hue room/zone groups as top rows, with the individual lights indented underneath. Lights are found through the entity **or** device area, as Hue assigns areas to devices. Hidden entities and settings/diagnostic entities (e.g. an air purifier's display backlight) are skipped.

**Choosing what's shown:** in `room` and `group` (zone) modes, the editor's **Show** list picks which rows appear and in what order, each with an optional name override. A room offers its lights, its Hue room group, and any Hue zones made up only of its lights, even zones with no area. A zone offers its member lights. Leave the list empty to show everything. Each entry can also set a **Level**: `0` top, `1` child or `2` grandchild, indented 16px per level. Without one, a Hue room sits at the top, zones become its children, and lights sit one level under the deepest group.

```yaml
type: custom:light-control-card
mode: room
area: living_room
entities:
  - light.living_room
  - entity: light.living_room_ambience
    level: 1
  - entity: light.tv_table_lamp
    name: Reading lamp
    level: 2
```

Each row says its state on the right (**Off**, a brightness like **45%**, or **On** for on/off-only lamps). Off rows are dimmed, and lit rows are tinted with the light's colour (white lights get a clearly warm or cool tint). Tap a row to toggle, drag across it to set brightness, and tap the tune icon for the native more-info dialog. Rows can have an **icon override**: per Show-list entry, or the card's *Icon override* for single-light and zone cards.

**Demo mode** (`demo: true`, in the editor's *Demo mode* section) swaps Home Assistant for a built-in pretend home, so the card can be tried without touching real lights. `demo_room` picks `living_room` (a room plus a zone of animated scenes, including a white-only lamp and an on/off-only lamp) or `bedroom` (two groups plus a hidden settings light the card should skip). Every tap, drag, scene, pause and hold works on the pretend lights, and nothing is sent to Home Assistant. The Design Presets dashboard uses only demo cards.

**Scenes** show as tiles under the lights, as tall as a light row, up to four per row and always filling the width. Names sit on one line (cut short with … if needed) and by default hide on tiles under about 100px wide, leaving just the icon; the editor's *Scene names* option can set them to always or never show, up to `max_scenes` (default 8; `0` hides them). Every card starts with the same four: Bright, Dimmed, Relax and Nightlight for its room. They're in the editor's Scenes list (shown by name and place, e.g. "Bright · Kitchen"), where you can remove, reorder or add others in the editor with an optional name, icon and uploaded picture per scene. Without a picture, a tile gets a gradient in that scene's colours. The most recently activated scene glows in its own colour while its lights are on, and the other tiles are dimmed. Animated (dynamic) Hue scenes start animating when tapped and show a pulsing ▶ while they're playing; tap a playing scene again to stop the animation and hold its colours (it then shows ⏸, and another tap plays it again). **Press and hold** any scene tile to turn off all of the card's lights. Icons follow whatever is set in Home Assistant, including custom icon packs such as `phu:` Hue icons.

**Choosing the scenes on an individual light (v0.199.0).** A light's own settings (the page you open from a light in a room) offer the whole scene library, so most of it is clutter on any one light. Its Scenes card ends with a **Choose scenes** tile that opens a list of the whole library with a tick on each scene that shows on that light (Show all and Hide all are there too). Each light keeps its own choice, the same on every phone: the house stores the scenes *hidden* per light (`church_drive/light_scenes`, set with `church_drive/light_scenes/set`, in `.storage/church_drive.light_scenes`), so a light nobody has chosen for shows everything and a scene added to the library later shows until someone hides it. The room card's own scenes are unchanged.

**Light routines can play a scene (v0.199.0).** A light routine's Do row is Off, On or **Scene**; Scene opens a list of the library to pick from, and the routine then plays that scene on its lights at its time (or at sunset/sunrise). The scene routine Clive or the house made before can now be edited the same way.

```yaml
type: custom:light-control-card
mode: room
area: living_room
```

```yaml
type: custom:light-control-card
mode: group
entity: light.living_room
name: Living Room (group)
```

### `mirror-card`
Shows another page's card here, so a card that's on two pages (the Kitchen lights on Home and on Lighting) is set up once. Edit the original and every mirror of it follows: its rows, scenes, names and anything else, within a moment of the dashboard being saved. Everything is picked in the visual editor: the **dashboard** (default "This dashboard"), then the **page**, then the **card to mirror**. The card list shows each card by its panel and name ("Ground Floor › Kitchen (Light control)"); layout cards (Auto Layout, Section Panel, Nav Bar, stacks) and other mirrors aren't listed.

A card is found again by what it's about: its area, else its entity, else its name, so moving cards around or adding others doesn't break a mirror. Rename the area, entity or name on the original and the mirror says it can't be found; pick it again. A mirror shrinks with its Section Panel exactly as the original would, and waits for the panel to open if the original has no one-row version. The Android app follows mirrors too.

```yaml
type: custom:mirror-card
dashboard: this
view: lighting
source: area:kitchen
```

### `scene-builder-card`
Make your own universal scenes: a name, white or colours, brightness, animated or still with a speed, and an icon. Try them on a room before saving. Saved scenes appear in every light card's scene list. It lives on the Design Presets dashboard's **Scene builder** tab. Saving needs an admin user.

### `scene-styles-card`
The central place to style scene tiles. It sits on the Design Presets dashboard's **Scene styles** tab and previews every scene name in the house with its current look. In its visual editor, each entry picks a scene **name** and sets an icon, up to three background colours, or a picture. That style then applies to that scene in every room, on every Light Control card, on every dashboard. A light card's own per-scene overrides still win, and unstyled scenes use built-in colours matched to the Hue scene names.

Light cards read the styles from the `design-presets` dashboard once per page load, so reload other dashboards to pick up changes.

### `climate-card`

One thermostat, radiator valve or air conditioner, laid out like the alarm card. The title is in the status colour (heating orange, cooling blue, Eco green, off grey) with a one-word status beside it. A gauge from the device's min to max shows the target (a tick, with the number in the middle) and the room temperature (a white dot); it's for reading, not dragging. Humidity and the outside temperature sit beside it, and the room temperature is big on the right. The card tints towards its colour while heating or cooling.

Every row below can be switched on or off in the editor (*Rows to show*):
- **Temperature history** and **Humidity history** (24 hours; off by default). With both on they share one graph: temperature in the status colour with the target dashed, humidity in purple, each on its own scale.
- **− and +**: two wide buttons; taps are gathered and sent once you stop.
- **Mode**, **Preset**, **Fan speed** and **Swing** dropdowns, full width. Fan speed and swing only appear on devices that have them.
- **Quick settings**: one row of up to 5 tiles, each setting a mode, a preset and/or a temperature. The one that matches glows. The defaults are favourite temperatures (cooling ones on air con) plus Eco; **Reset** in the editor puts them back.

*Other sensors* (optional): an outdoor temperature (a weather entity or sensor), a window or door sensor (shows a "window open" warning), a humidity sensor for devices without one, and extra readings shown as small chips. `demo: true` uses a pretend thermostat.

```yaml
type: custom:climate-card
entity: climate.downstairs
outdoor_entity: weather.forecast_home
window_entity: binary_sensor.lounge_window
show_temperature_history: true
show_humidity_history: true
```

### `climate-zone-card`

One floor or zone, with a block per room or sensor. Each room has a **type** that sets its comfortable range (living room 19–22°, bedroom 16–20°, office 19–22°, hall/landing 16–21°, bathroom 20–24°, kitchen 17–21°; guessed from the name if not set, and overridable per room). The temperature is coloured on a smooth scale around that range: teal to green to lime inside it, cyan to deep blue below, amber to deep red above, and ice-white with a "Freezing: pipes at risk" warning at 0° and below. Humidity stays purple, paler when dry and deeper above 60%.

A room can follow two number helpers for its range (`low_entity` and `high_entity`, such as Clive's `input_number.clive_climate_downstairs_low` and `_high`, or helpers made just for the room): the graph, colours and legend follow them, and a tune button on the room opens a sheet to change them. On the **climate card**, a thermostat that Clive looks after (it has an `input_boolean.clive_climate_<zone>_auto`) shows a "Clive controlled" / "Manual" line at the bottom, and tapping it opens the thermostat's settings: who looks after it, the comfortable range, how long Clive pauses after somebody changes a thermostat (one setting for the whole house, 30 minutes by default), and the current pause with a Resume button.

Each room's 24-hour graph shades its comfortable range, colours the temperature line by the same scale and draws humidity with dotted 40–60% limits (changeable per card). The card title takes the colour of the room furthest outside its range.

```yaml
type: custom:climate-zone-card
title: Ground Floor
rooms:
  - name: Living Room
    type: living
    temperature: sensor.downstairs_temperature
    humidity: sensor.downstairs_humidity
    icon: mdi:sofa
    low_entity: input_number.clive_climate_downstairs_low   # optional: the range follows these numbers
    high_entity: input_number.clive_climate_downstairs_high
  - name: Entrance
    temperature: sensor.entrance_sensor_temperature
```

### `overnight-heating-card` (the Overnight heating panel on the Climate page)

**For administrators only.** One setting for the whole house: what the heating does at night to save energy, and between which times (midnight to 6am to begin with, changed on the card). **Smart** leaves it to Clive, as in the day. **Eco** puts the heating on Eco for the night and **Off** turns it off; either way Clive stops adjusting it overnight, and in the morning he takes it back to normal. A thermostat set to Manual, or one that somebody changes in the night, is left alone until the morning. The mode and the times are Home Assistant helpers (`input_select.clive_overnight_mode`, `input_datetime.clive_overnight_start` and `_end`); Clive's zone script does the work (see `ha/clive.md`). The card has an `admin_only: true` option, and so does any card: a card marked `admin_only` is hidden from everyone but administrators, on the dashboard and in the phone app, and a panel whose cards are all hidden goes too. The phone app has the same panel (Settings are in `OvernightHeating.kt`).

```yaml
type: custom:section-panel-card
title: Overnight heating
icon: mdi:weather-night
cards:
  - type: custom:overnight-heating-card
    admin_only: true
```

### `fan-card`

A fan with a speed gauge, then two rows of tiles: Off and the speeds (1, 2, 3…), then the other presets (Natural, Sleep…) and Oscillate. Tiles are grey until selected, like the alarm card. Speeds come from presets named `speed_1`… (Philips) or from the fan's percentage steps. Each row can be switched off.

### `air-purifier-card`

An air purifier: a PM2.5 gauge in air-quality colours (good ≤35, fair ≤75, poor ≤115, very poor above: the Chinese standard Philips purifiers use, changeable per card), the allergen index, a 24-hour PM2.5 graph, mode tiles and filter life bars ("Clean soon" / "Replace soon" under 25%). Every extra can be switched off. Picking the purifier finds its PM2.5, allergen and filter sensors from the same entity name prefix. The 24-hour PM2.5 graph is coloured by level, blending from green through amber and orange to red as the air gets worse, using the card's air-quality bands.

### `purifier-schedule-card` (the air purifier's Auto and Sleep times)

When the purifier goes to Auto and when it goes to Sleep, for as many sets of days as you like. Each schedule is shown on one line, e.g. `Mon-Fri Auto: 07:00-23:30` (Auto from 07:00, Sleep from 23:30, Monday to Friday) and `Sat & Sun Auto: 09:00-23:59`, with the next change in the title. The card can't change anything by itself: **Edit** (administrators) opens the editor with a chip for each day, the two times, **Add schedule**, a remove button, a **Schedule on** switch and Save / Cancel, so a stray tap on the dashboard does nothing. The Android app has the same card (`custom:purifier-schedule-card`).

The integration runs the schedules (`purifier_schedule.py`, rules in `purifier_schedule_logic.py`): every minute it sends the change that is due with `fan.set_preset_mode`, then checks the purifier really changed mode and tries again (up to five times, a minute apart) if it didn't. A change missed while Home Assistant was off (up to 30 minutes ago) is sent when it starts. A purifier that is switched off is left off; a day no schedule covers is left alone; if two schedules want different modes in the same minute, Auto wins. Settings are in `.storage/church_drive.purifier_schedule` and are read with `church_drive/purifier_schedule` and set (administrators) with `church_drive/purifier_schedule/set`. The purifier defaults to `fan.hayleys_bedroom_air_purifier`; `entity` in the set message changes it.

### `co-alarm-card`

A carbon monoxide alarm (e.g. X-Sense): the CO reading on a gauge, status, battery and last report, with **Hold to test** (a 1.5-second press, as it sounds the real alarm) and Mute. The card turns red with a warning when CO is found. Picking the CO reading sensor fills in the alarm's other entities.

### `cover-card` (Blind Card)

A blind, curtain or other cover: Open / Stop / Close tiles and a position bar when the cover reports one. A cover that only assumes its state (e.g. an RF blind) shows the last command instead.

All five have `demo: true` for the Design Presets page.

**Pop-ups** open only where Home Assistant's pop-up adds controls the card lacks: the thermostat gauge, the fan gauge, and a blind that can go to a position. Readings (floor rooms, PM2.5, filters, carbon monoxide) don't open one.

The **climate card** graph also shows the comfortable range and 40–60% humidity lines: pick a room type (`room_type`) or set `comfort_low`/`comfort_high` (or `comfort_low_entity`/`comfort_high_entity`, number helpers such as Clive's `input_number.clive_climate_downstairs_low`/`_high`, which win and follow changes), `humidity_low`/`humidity_high`; `show_limits: false` hides them.

**Graphs** (climate, climate zone and air purifier cards): press and hold, or hover with a mouse, to read a point in time (a line, dots and a label with the time and the real readings; drag to move). Jumpy sensors are smoothed (15-minute averages, then a gentle moving average, drawn as a curve); each editor has a *Smooth the graphs* switch.

### `device-health-card`

Lists every device Church Drive watches, with whether it's responding, when it was last heard from and how often it usually reports. Stale devices show why, their last real reading and the fixes tried, with a **Fix now** button (fixes also run automatically).

**Device health** (in the integration): choose devices in Settings → Devices & services → Church Drive → Configure → Device health. Church Drive remembers each device's last real reading and spots when its state has gone stale:
- **old readings**: a counter such as `runtime` went backwards (e.g. the Philips fan after a restart);
- **stopped updating**: a device with a counter says it's on but hasn't updated for 3× its usual gap;
- **unavailable** for more than 5 minutes.

It then fixes it automatically: a refresh, then re-sending the last real state (fans and thermostats). If a fan still doesn't respond, it nudges it (a few seconds in its quietest other mode, then back) after 1.5, 10 and 30 minutes. It never reloads an integration on its own, because reloading the Philips integration gets it stuck. `sensor.church_drive_device_health` counts devices needing attention; the fan, air purifier, carbon monoxide, blind and climate cards show a "Not responding" banner on their own; `church_drive.health_fix` runs a fix on demand.

### `octopus-card`

Octopus Energy at a glance, from the Octopus Energy integration. It finds your meters by itself. `show` picks one of four views:
- `electricity`: the rate this half-hour, marked Cheap or Peak, and live use from a Home Mini. It also shows today's running cost and a 24-hour strip of today's rates with the cheap window and how long until it starts.
- `week` (**Last 7 days**, was `last_day`, which still works): the last seven finished days, read from the long-term statistics the Octopus Energy integration keeps in Home Assistant (the ones the Energy dashboard uses), so a day Octopus sends late fills in by itself and nothing extra is stored. A stacked bar per day in the electricity (pink) and gas (violet) colours, the week's electricity/gas balance as a colour bar, and tap a day for its cost, kWh and the share used at the cheap rate. Days Octopus hasn't sent show as gaps, with a note saying how far behind electricity and gas are (Octopus can run several days behind on one fuel).
- `gas`: the rate, standing charge and today so far.
- `octoplus`: points, weekend happy hours and saving sessions.

### `ev-charger-card`

A myenergi Zappi car charger: whether it's charging, the power, this charge's energy (and roughly what it's costing at the Octopus rate), and Stop / Eco / Eco+ / Fast buttons. It finds the Zappi by itself once the myenergi integration is set up, and until then says it isn't connected yet.

### `house-tasks-card`

The jobs the house has spotted, such as a low battery, a filter due, a device not responding or a vacuum message. It reads them from the automatic to-do list (`entity`, default `todo.priorities_automatic`). There's nothing to tick: each job goes by itself once the device reports it's done.

Items carry the description "Automatic · <kind> · <detail> · for <names>", where the names are "Everyone" or one or more first names ("Jamie, Hayley"); an automation keeps the list up to date. `show: mine` (the default) lists the jobs that name the signed-in person (tagged "You, Hayley" when shared) and everyone's. `show: all` lists every job with a name tag. `title` is optional, `color` defaults to purple (#ab47bc), and `demo: true` shows pretend jobs for Design Presets.

### `task-list-card`

A to-do list (`entity`, any to-do list) you can tick off, add to and change, where tasks can repeat and remind people. Tap a task, or "Add a task", to set:
- its name and notes;
- **Repeats**: Never (with an optional due date and time), Daily (every N days), Weekly (every week, fortnightly, or every 3 or 4 weeks, on chosen days with a time for each), Monthly (every N months on a day of the month or the last day), Yearly (on a date), or After it's done (N days, weeks or months after it's ticked off). Repeats can start on a chosen date;
- **Reminds**: anyone with a person entity, Everyone, or No one (`remind_default` sets it for new tasks).
- **The signed-in person's own list** (`entity: mine`): each person sees their own "Priorities <first name>" list, so one card serves everyone.
  For a personal list, set **Who tasks are for** (`assign: me`) to *Just the signed-in person*: the people
  chips become a simple **Remind me** Yes / No (`remind_me` sets it for new tasks).

The repeat and who it reminds are kept as plain words in the task's description, e.g. `Every 2 weeks: Mon 09:00 · for Hayley · use the blue mop` (see `src/repeat.js`). The "Church Drive: repeating tasks" automation reads the same words. It reminds people when a task comes due, and when a repeating task is ticked off it's due again at its next time. Ticked-off one-off tasks sit under "Show done", with "Clear done tasks". `icons: true` gives each task an icon from its name (hoover, bathroom and so on). `demo: true` shows pretend tasks.

### `notifications-card`

Who gets each kind of notification and house job (a table: kinds down the side, people
across, plus **All** for everyone including people added later), and which of each
person's phones they go to. People come from Home Assistant (Settings > People) and their
phones from the companion app, so a new person appears by themselves. Kinds whose devices
aren't set up yet show as waiting. Only administrators can change it. Options: `title`,
`show` (`all`, `notifications`, `jobs`, `phones`), `color`, `demo`.

When **All** is ticked, each person's box shows a grey tick (they get it through All);
tapping one unticks that person and All, leaving the others ticked. Turning All off unticks
everyone, and ticking the last unticked person turns All on.

Automations send with **`church_drive.notify`** (`kind`, `title`, `message`, optional
`admin_message`, `people`, `tag`, `link`, `image`, `critical`). `sensor.church_drive_people`
lists the people and who's assigned to each kind (`assign`), for templates.

### `alarm-lights-card`

What the lights do when an alarm goes off (see **Alarm lights** above): a Strobe / Constant / Off choice for each room and zone, the light sensors that decide day or night (with their live readings), how the strobes flash (Hue bridge or Home Assistant pulses, and the pulse length), how long the green and blue "all clear" colours last, an on/off switch, and a **lights-only test** with Stop. Only administrators can change it. Options: `title`, `color`, `demo`.

### Activity log (Android app, administrators)

An **Activity log** row in the Android app's side panel (administrators only) opens a log of what people and Clive did in the house, and when people came and went. There is no dashboard card for it. Five kinds of line:

- **People**: what someone switched from the app, a dashboard or Home Assistant (a light, the heating, a blind, the alarm, a scene, a script...). Only their own request is listed; what an automation or a script they ran did afterwards is not listed again. A slider drag is one line.
- **Clive asked** (named from Church Drive's Assistant name setting): changes his scripts (`script.clive_*`) made because someone asked him, by voice or text or by running his script, with who asked ("asked by Hayley"; just "asked" when a device had nobody signed in).
- **Clive automatic**: changes his scripts made because one of the house's automations ran them (the heating rules, taking over when a pause ends), with that automation's name. Which is which comes from the automation's run: a script started inside it counts as automatic, anything else as asked.
- **Coming and going**: a person arrived at or left home, or another zone.
- **Overruled Clive**: something Clive set (a thermostat's mode or target, or a light, switch or fan on or off) was changed again from outside the app within 6 hours, with nothing in Home Assistant asking: the thermostat's own dial or app, the device's own app, a wall switch, a remote, or a schedule in the device. Home Assistant can't tell which of those it was, so they share one line: the device, what changed ("target changed from 18° to 22°", "turned off") and when he had set it. Devices he hasn't touched are not listed, whatever changes them. A change counts as Home Assistant's own, and is left out, when it belongs to a service call (from a person, an automation, a script, Clive or Church Drive), or follows one in the same kind of device within 6 seconds (a Hue room's lights follow the room); a device going back to what he set, or through unavailable, never counts; a room and its lights are one line; and a device is listed once per override, not again until he sets it again. If anyone else sets the device after him (from the app, a dashboard or an automation) it is no longer his to be overruled. The first 90 seconds after Church Drive starts are skipped.

A script of his that changes nothing (a lookup, a card on a screen) leaves no line. Filters: **Day** (today, yesterday, 7 or 30 days), **Time** (morning 06-12, afternoon 12-18, evening 18-22, night 22-06), **Show** (any mix of the kinds) and **Who** (a person, which also matches what Clive did when they asked). New lines appear by themselves. The integration keeps 30 days (`.storage/church_drive.activity`) and serves them through `church_drive/activity`, which only administrators may call (it also takes `start`/`end` times and `since`/`until` for other clients).

### `media-card`

TVs and speakers, a row each (playing first) with play/pause or power; tap one for our
pop-up remote: play/pause and skip, volume, source, a direction pad and power. The pad
finds its own way to each TV: a `remote.*` on the same device (Google TV) or an LG's
`webostv.button`. Options: `title`, `entities` (empty for all), `color`, `demo`.

### `system-card` (Devices & services)

Internet (everyone), and for admins remote access, backups, updates and how long Home
Assistant has been running. Finds the eero, Home Assistant Cloud, backup and uptime
sensors by itself; each can be chosen instead (`internet`, `remote`, `backup_last`,
`backup_next`, `uptime`).

### `safety-card`

Every smoke, heat and CO alarm (found by device class, or `entities`): all clear or ALARM,
battery, last check-in and the CO reading, with any alarm going off at the top in red.

### `people-card` (Who's home)

Everyone in Home Assistant's people, home / away / unknown (or their zone), and their
companion-app phones' batteries. New people appear by themselves.

### `camera-card`

One camera, one card each (several sit side by side in a panel). The tile shows the
newer of ring-mqtt's snapshot and the Ring integration's recording frame, with why and
how long ago it was taken ("Doorbell · 4 min"). An orange badge means the picture is
older than `refresh_after` (default 60 min). The card never asks for a new snapshot itself:
the Church Drive integration presses each camera's Take Snapshot button on a timer (every 60 min for a
camera on mains power, 180 for one with a battery, counted from the camera's last picture, event or
button press, so a busy camera is never asked; `snapshot_minutes` and `snapshot_battery_minutes` in
`church_drive/camera/settings`, 0 = never), so opening a dashboard or the app wakes no cameras. A battery icon shows below 25%. Tap for a pop-up with live
video, Events (the events viewer), Snapshot and the light in the camera's area (or
`light`). With `talk_stream` (a go2rtc stream with two-way audio) it also has
Talk. The snapshot, button, battery and events are found from the camera's name
(`camera.front_door_live_view` → `camera.front_door_snapshot`, and so on).

### `camera-experimental-card`

The camera card with a new live view, for trying out before it replaces `camera-card` (same options, plus `ring_popup`). The video is always a 16:9 box (the doorbell's tall picture is cropped to it: drag up and down). Normal: only two small icons on the picture (bigger, full screen); under it a timer, **Hang up / Talk / Sound**, then Light, Snapshot and Events (which leaves the live view; there is no timeline in it). **Bigger** fills the pop-up and is remembered per camera. **Full screen** turns the video landscape. In both, tap the picture to show or hide the buttons (they hide after 3 s); battery and signal stay on the picture. In full screen, Hang up / Talk / Sound are bottom left and **+** (Light, Snapshot, Events) bottom right. While the doorbell rings the tile has **Answer**, and Answer opens the live view with sound on and, with `talk_stream`, the microphone.

### Camera events viewer

Tap **Events** in a camera's pop-up, or tap a zone card, to see that camera's
doorbell presses and motion from the last 5 days, as pictures by day. Tap one to play
its recording, or **Live** for the camera now. The Church Drive integration saves a
picture of every event and downloads Ring's recording when it's ready (Ring Protect).
These go in `/media/church_drive/events/<camera>/`, are kept 5 days and capped at
3 GB (the oldest go first). They're not in backups. The time kept, the space and the
folder (e.g. a NAS share) are set over `church_drive/camera/settings`.

### `camera-links-card` (Manager's Camera links)

Which cameras record when something happens, like Ring's Linked Devices but for any
motion sensor, door or doorbell, and set separately for **Disarmed**, **Home** (and
night) and **Away** (and while the alarm's going off). The current mode is marked "now".
Rows are triggers (each camera's motion and doorbell, plus any you add); tick the
cameras that should record, and for how long. The integration turns on ring-mqtt's live
stream for those cameras (Ring saves it as a recording) and they show in the events
viewer as "Linked · from …". Each camera records a linked clip at most once every 2
minutes (changeable). It starts with what Ring did: Front Door motion and the doorbell
also record the Driveway for 30 s, in every mode.

**Alarm recordings.** Whenever the alarm goes off (the panel goes to *triggered*), every
camera records for as long as the alarm stays triggered plus 60 s after (at most 30 minutes),
whatever the links or the 2-minute rule say, and the clips show in
the events viewer under their own **Alarm** filter ("Alarm · from Church Drive Alarm").
This needs each camera's live-stream switch (ring-mqtt, `switch.<camera>_live_stream`) and
Ring Protect, like linked clips, and does not depend on a camera's motion detection being on.

### `zone-map-card` (Manager's Locations) and satellite maps everywhere

Home Assistant's zones on a satellite map (Esri imagery with road and place names), or
a street map. Search an address, postcode or place (OpenStreetMap), **+ Add zone** then
tap the map, or tap a zone to rename it, drag its centre to move it, drag the white dot
on its edge to resize it, and **Save** or **Delete**. It changes Home Assistant's own
zones (Home included). The **Satellite / Street** buttons also set every other map in
Home Assistant on that device: the Zones page, map cards and person maps all use the
same satellite or street map instead of Home Assistant's own (`cd-map-style` in the
browser; `ha` would put Home Assistant's back).

**Google maps (optional):** in Church Drive's settings (**Configure › Google maps**), a
Google **Map Tiles API** key switches these maps to Google's satellite (with shop, road
and place names) and road maps; lock that key to Home Assistant's web addresses. Home
Assistant fetches the tiles (giving its own address), so the key never reaches a browser,
and Home Assistant's own maps (MapLibre or Leaflet) get them too. A Google **Places API (New)** key makes the search find shops and
businesses; Home Assistant does the searching, so that key never reaches a browser.
Without keys (or if Google refuses one) it uses Esri and OpenStreetMap. A search drops a
pin; tap the pin to start a zone there, named after the place.

### `places-card` (Manager's Locations)

A card for each person: Home (automatic), then the places they go. Each place is a
Home Assistant zone with their own name for it (Work, Gym, anything). **Edit** shows the
zone and name boxes, ✕ to delete one and **+ Add a place**; nothing changes until
**Save** (or **Cancel**). Zones are made and named in Settings › Areas, labels & zones;
adding or moving one asks everyone's phones for their location, so it applies straight
away. Who's home
then says "At work · Ashfield School", and `sensor.church_drive_people` gives each
person's `place` and `zone` for templates.

### `security-zone-card`

One outside or entry zone (Front Garden, Entrance, Driveway…), one card each. It has:
- **Title:** the zone name with its state: "Motion just now", "Closed", "Quiet", "Open 4 min".
- **Activity strip:** the last 6, 12 (default) or 24 hours, as bars (busy periods, the default) or ticks. Motion is indigo, door open amber, doorbell pink and tamper red, with a faint yellow band while the zone's light was on. Press and hold (or hover) and drag to read a moment in the title line.
- **Last events:** e.g. "Closed since 20:25 · motion 20:25 · rang yesterday 17:34".
- **Batteries:** each on its own row with its name (e.g. Doorbell, Hue sensor) and a level bar. Below 25% turns amber.
- **Light tile:** optional, for the zone's light.

Colours: indigo normally, amber while the door is open, red with a warning line when a tamper sensor trips or a door opens while the alarm (optional) is set. Motion can come from motion sensors (on/off) and camera motion events. `demo: true` with `demo_state` (quiet / motion / open / tamper) for Design Presets.

### `nav-bar-card`

A floating capsule pinned to the bottom of the screen, with every page of a dashboard one tap away. Each page has a name, an icon, a page path and a colour. The colour and the icon can come live from templates (`color_template`, `icon_template`), for example following the alarm: a shield that's off when disarmed and locked when armed away. The current page shows as a filled capsule with its name, or just a filled circle with `icons_only: true`. A page marked "Only admins see this page" (`admin_only`) is hidden from everyone else. When there are too many pages for the width (six on most phones), the bar tightens up and the current page shows as its coloured capsule without the name. A small dot marks a page whose "needs attention" template gives something other than 0, off or empty. Put the same card on every page; it takes no room in the layout. Tapping the current page scrolls back to the top, and so does the round button to the right of the bar, whose three strokes fold from a dash (at the top of the page) into an ↑ once you scroll down (`back_to_top: false` hides it). While the bar is on screen it hides the dashboard's own tabs at the top (`hide_tabs: false` keeps them); the menu, search and edit buttons stay, and the tabs come back in edit mode. `demo: true` shows it in place for Design Presets.

### `section-panel-card`

A group of cards on a faint panel in the section's colour, headed by a large title with a coloured icon and an optional live summary on the right (any Home Assistant template, e.g. `1 room on`). Several panels can share one dashboard section, so they stack without gaps. `color_template` (optional) takes a template that gives a colour, so a panel can follow a state, e.g. the alarm. The editor has the title, icon, colour and summary, then Home Assistant's own card list for the cards inside.

```yaml
type: custom:section-panel-card
title: Lights
icon: mdi:lightbulb-group
color: amber
summary: "{{ states('light.kitchen') | title }}"
cards:
  - type: custom:light-control-card
    mode: room
    area: kitchen
```

**Open or compact** (section panels): the ⌄ on a panel's title switches it between open and **compact**. In compact, every Church Drive card inside shrinks to one row with its key reading and main buttons: a thermostat's temperature with its quick settings, the fan's Off/1/2/3, the purifier's PM2.5 with Off/Auto/Sleep, a blind's Up/Stop/Down, the alarm's state with its arm buttons, a light room's brightness with on/off, a floor's rooms as coloured chips, and a zone's state with its light. Other cards wait until the panel opens. Tapping a compact card's name opens the panel. Phones (under 600px wide) start as `phone_start` (default `compact`), and bigger screens as `tablet_start` (default `open`). Each device then remembers what each signed-in person last chose. `open_when` is a template: while it's true the panel opens by itself (e.g. a door open or CO found), then it goes back to how you left it. `collapsible: false` removes the ⌄.

**Layout on wider screens** (section panels): a panel's cards sit side by side whenever each can be at least `card_width` wide (default 300px; `0` keeps one per row), so cameras fill a tablet and stack on a phone. When sections sit side by side, their panels line up row by row: the first panels share a height, then the second, and so on, and the last panel in each section fills to a common bottom (`match_height: false` turns this off; never on phones).

### `auto-layout-card`

Holds a page's panels in one list and arranges them itself, so adding a panel needs no rearranging. It uses as many columns as fit (`column_width`, default 340px; `max_columns`, default 3), splits the panels into columns of about equal height while keeping their order (down the first column, then the next), and stretches each column's last open panel so the columns end level. Full-width panels sit across the page below the columns: a panel goes full width by itself when it holds 3 or more small cards (zones, cameras, tiles) that won't fit side by side in one column, or set `full_width: yes` / `no` on the panel. A panel with no `card_width` picks one from its cards (zones 200px, cameras 220px, others 300px). Panels with buttons and sliders (lights, alarm, thermostats, fan, purifier, blinds, tiles with controls) go above ones that only show information, like cameras and room temperatures (`controls_first: false` turns this off; a panel's `priority: controls` or `priority: info` overrides). Phones (under 600px) get one column in that order. On phones, pages get **jump-to chips** in a capsule that floats under the header, one per panel in its colour: tapping one brings that panel up to just under the chips (opening it if it's compact, for that visit only), and the chip for the panel you're looking at is filled in while that panel is open (`jump_chips: auto | always | never`). The chips stretch to fill the capsule, which runs the full width of the page. For panels near the end of the page, a chip adds blank space at the bottom so they can still reach the top; it goes again once you scroll back up. Jumping to another chip closes the panel the last jump opened (unless you've changed it). There's always enough room at the end of the page for the last panel to scroll up under the chips too, just as its chip would put it. The chips capsule, like the nav bar and its back-to-top circle, has a frosted acrylic finish with no outline. Once the page has settled, panels keep their columns: opening or closing one re-levels the bottoms (smoothly) but never moves panels between columns. It rebalances when the page loads and when a tablet turns. `title` shows the page's name large at the top, above the chips (`{user}` is replaced with the signed-in person's first name, e.g. `Hello {user}`). The header is the same height on every page: a title line and a three-row widget (blank rows when there's less to show). With `priorities: true` the widget also lists the signed-in person's to-dos from the to-do list named "Priorities <first name>" (e.g. `todo.priorities_jamie`), then the shared "Priorities Everyone" list (`todo.priorities_everyone`) if there is one, overdue and due-soonest first, each with a ✓ (ticking a shared one clears it for everyone). It also shows the person's jobs and everyone's from "Priorities Automatic" (see `house-tasks-card`) with no ✓ and an icon for their kind, since they clear when the device reports it's sorted. What the widget shows is `header_content`, picked in the visual editor:
- `priorities` (the same as `priorities: true`): the to-dos above.
- `todo_summary`: three lines about the signed-in person's lists: what's due today, what's overdue, and the house's jobs for them.
- `lines`: up to three live lines (`header_lines`). Each has a `text` template (`<b>…</b>` makes part bold; empty text hides the line), an `icon`, a `color`, an optional `alert_when` template with `alert_color` (default amber) and `alert_icon`, and `panel`: a panel title on the page, or a page path, to open when tapped. They're snapshots only and never make tasks or send notifications.
- `forecast`: a weather forecast for `forecast_entity`, either `forecast_type: hourly` (every other hour, with rain) or `daily` (the week, with highs and lows). `forecast_panel` is what tapping it opens.
- `list`: one to-do list (`header_list`, e.g. the cleaning schedule), soonest due first, each with when it's due and a ✓. Overdue items are red. `list_color` and `list_icon` style it, and tapping a row (or the To-do button) opens `priorities_page`.

A page address ending in `#<panel title>`, e.g. `/dashboard-mobile/todo#cleaning`, jumps to that panel when the page opens.

On the Home to-dos, a repeating task only shows when it's due in the next two days.

The widget is at most `widget_width` wide (default 520px) and is centred; `priorities_page` adds a To-do › button down its right side (with "+N" when there are more). Any panel that has opened by itself (its `open_when` is true, e.g. a door open) shows under it as an alert pill with its live summary, and tapping one goes to that panel. Put it alone in a section that spans the whole page.

```yaml
type: custom:auto-layout-card
cards:
  - type: custom:section-panel-card
    title: Heating
    cards: [...]
  - type: custom:section-panel-card
    title: Doors & Motion
    full_width: true
    cards: [...]
```

### `section-title-card`

Both the panel and the title take an optional `link` (a page). On a panel, it becomes a full-width **Go to …** button at the bottom while the panel is open (`link_label` changes the name), so tapping the title only opens and closes the panel. On a title on its own (or a panel with `collapsible: false`), tapping the title row, which shows a ›, opens the page. Quick Actions uses this to jump to each full page.

The open/compact toggle is a ring in the panel's colour with a minus that turns into a plus as the panel closes; the whole title row toggles too, and the panel slides between its heights.


Just the panel's heading (title, coloured icon, live summary), for use on its own.

### Car card

`custom:car-card` draws one card for each car (Stellantis, VW group, or Octopus Intelligent), collapsed to start with, showing only the
signed-in person's cars (Manager › People). Press and hold a card to choose what it shows collapsed and expanded; the choice is kept per
person (`church_drive.car_view`). `only_mine: false` shows every car.

## Development

`npm test` runs the unit tests for the repeat rules (`src/repeat.js`) in UK time.
`node tools/editors-smoke.mjs` (after `npm run build`, with Playwright) checks every card's visual editor opens. `ha/repeating-tasks.jinja` is the Home Assistant side of the repeat rules, and `tools/repeat-cases.mjs` gives cases to cross-check it.

```bash
npm install
npm run build      # writes custom_components/church_drive/frontend/church-drive-cards.js and church-drive-cards-beta.js
```

Always commit both rebuilt bundles with any `src/` change. The build also copies the `package.json` version into `custom_components/church_drive/manifest.json`. The **Build check** GitHub Action fails a PR if any of that doesn't match a fresh build.

New or changed cards are tested on the **Design Presets** dashboard in Home Assistant before being used anywhere else.

### Beta testing

`church-drive-cards-beta.js` is the same code with every card renamed to `…-beta` (e.g. `custom:light-control-card-beta`, shown as "(beta)" in the card picker). It can load alongside the released cards without clashing.

- Home Assistant loads it as a separate dashboard resource from jsDelivr, pinned to one commit:
  `https://cdn.jsdelivr.net/gh/J45PER/church-drive-cards@<commit>/church-drive-cards-beta.js`
- The **Design Presets** dashboard has a **Beta** tab with `-beta` copies of the example cards. Nothing else uses beta cards.

To test a change before release: push the branch, point the beta resource's URL at the new commit, hard-refresh, and try it on the Beta tab. When it works, bump the version and merge as below.

### Releasing

1. Bump `version` in `package.json`, run `npm install --package-lock-only` and `npm run build` in the PR.
2. Merge to `main`. The **Release** GitHub Action sees an unreleased version, checks that the bundle is up to date, and publishes release `vX.Y.Z` (with the cards bundle attached for reference). Merges that don't change the version don't produce a release.
3. HACS lists the release as an update in Home Assistant (Settings → Updates).

## Installing in Home Assistant

Via HACS: add this repository as a custom repository (category: **Integration**), download "Church Drive", restart Home Assistant, then add it under Settings → Devices & services → Add integration → Church Drive. There's nothing to fill in.

The integration serves the cards at `/church_drive/church-drive-cards.js`, adds them to every page itself and keeps a matching dashboard resource so they load even while HA is starting. Don't add another resource for them.

Or manually: copy `custom_components/church_drive` into `/config/custom_components/`, restart, and add the integration the same way.
