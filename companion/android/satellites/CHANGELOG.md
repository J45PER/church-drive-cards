# Church Drive Satellites: changelog








## 2.13.0

- An off TV now offers its sources for a quick turn-on by itself. The house keeps each TV's input list and its own names for the inputs (HDMI1 is "XBOX") whenever the TV is on, so an off TV shows them all, not only ones linked in TV setup. Tapping one starts its Xbox or Google TV (told by the name), or turns the TV on and picks that input.

## 2.12.0

- Music Assistant's copies of the house's devices no longer crowd the Media page: a copy of a TV or the Xbox in the same room is folded into that device (its card says "Playing · Music Assistant" while the copy plays), and the TV's built-in receiver that Music Assistant calls "Bedroom" is folded into its TV.
- A player that is in no room is left out of the Media page (unless the card's settings name it). What is left over, speakers only Music Assistant knows, sits in a Speakers card, with unavailable ones folded into one row.

## 2.11.0

- A TV that is off now shows its inputs on the card itself (the Xbox, Google TV and anything else linked in TV setup), not only once the card is opened. One tap starts the device and the TV follows.
- While an input or the Xbox is turning on, the card says "Turning on…" and the tapped tile, or the Xbox power button, glows softly in its own colour with two tones drifting round it, until Home Assistant reports it on.

## 2.10.5

- The Xbox card's power button now goes through the console's own remote (the one the TV's Sources tiles use), so it turns the Xbox on and off.
- A TV that keeps saying it is on plain "TV" while its Xbox is on is shown on the Xbox: "On Xbox", the Xbox tile lit and the Xbox keys. A TV that reports a real HDMI input is still trusted.

## 2.10.2

- A room panel's Preview matches the panel's new page buttons and bigger page counter.

## 2.10.4

- A slider now sets the light it is showing: after using it on one light, moving to another light's slider no longer changed the first light instead.
- A slider keeps the level you set until the light reaches it, so it no longer jumps back to the old level and then forward again.

## 2.10.3

Shared code only: the Xbox card on the Media page changed.

## 2.10.2

Shared code only: the TV remote's Xbox lookup changed.

## 2.10.1

- A room panel's Customise is a full page again, so it has the screen's width and scrolls to the end.

## 2.10.0

- A room panel's Customise opens straight into a floating card, with a Preview of what the panel shows.
- Add entities lists what the room has by type: lights, cleaning, climate and device health.
- Scenes are chosen from a drop-down.
- A panel's Settings can check for an update and apply it.

## 2.9.0

- A panel's card shows its software, with an Update button when newer software is ready.

## 2.8.0

- A room panel's Home page has one "Add entities" button: tick lights to make a slider and name it, or add the airer.
- Sliders show their lights and have a pencil to rename them.

## 2.7.2

- **Choosing a room:** the rooms are now listed as soon as they are read, and are read again if the list is empty, with the reason shown if Home Assistant refuses.
- **Scanning a satellite's or panel's QR code with the phone's camera opens its setup in the app.**

## 2.7.1

The TV card now trusts the streamer: when the Google TV is in use, the card shows the TV on and on the Google TV even while the TV itself says Off or is still on the channel input. The TV settings from the Admin app (input names and devices) are read again each time the Media page opens and the app comes back to the front, so a change shows in the main app without restarting it.

## 2.7.0

Cards that open and close now slide to their new height, and a card that changes layout (the alarm, climate, Gregg, cars, charger and Security page cards) fades the new layout in. In Tasks, the Done and in-the-basket rows show an eye (to show the list) and an eye with a line through it (to hide it) in place of an arrow.

## 2.6.9

The card arrow now moves (V to ^) on every card, including the ones that redraw themselves when they open and close (the alarm, climate, Gregg, cars, charger and the Security page cards). Before, it jumped.

## 2.6.8

Every card that opens and closes now has the same arrow in the same place: the top-right corner of the card. It morphs from a V to a ^ as the card opens, with no circle or ripple, and only the arrow opens the card.

## 2.6.7

- Nothing changes on screen: shared code.

## 2.6.6

- Nothing changes on screen: shared code for the TV setup.

## 2.6.5

- **Header icons are white**, as in the other apps.
- **Panels use the proper indigo**, not a lilac shade.

## 2.6.4

- Nothing changes on screen: shared code for the TV cards.

## 2.6.3

- **The add button moves like the other apps' round button**: the same drifting, breathing cloud, in aqua, indigo and brass.

## 2.6.2

- Nothing changes on screen: shared code for the TV cards.

## 2.6.1

- **Adding a device: "Can't scan?" is back on the screen.** The card at the foot of the scanner was cut off. It now sits above the navigation bar, which stays in view.

## 2.6.0

- **Three pages: Satellites, Panels and Status.** Devices are grouped by floor, as on the Lighting page, each on its own card with its room, and Customise and Settings buttons. Status shows software versions (with Update), each connection and the room temperatures.
- **One add button for every device.** It opens the scanner; "Can't scan?" gives six boxes for the code. Then its name and room, then what that kind of device needs.
- **Pairing codes start with a letter:** S for a satellite, P for a panel. Older six-digit codes still work.
- Needs Home Assistant 1.56.0 for the rooms and the Panels page. A satellite shows S codes once its software is updated.

## 2.5.1

- **Panels has a new icon**, four tiles.

## 2.5.0

- The setup steps carry the Clive name and the Satellites mark.
- **Set up a room panel**: scan the code on its screen from the Add tab, choose its room and colour, and send it the Wi-Fi over Bluetooth if it is new. Or type the code under Room panels. Needs Home Assistant 1.55.0.

## 2.4.0

- **Room panels** on the Panels tab (needs Home Assistant 1.54.0): add a small wall panel for a room, choose what its Home page shows, its colour (or make a new one), the room's scenes, its screen and its alerts. The panel itself can't be paired yet.

## 2.3.0

- Nothing changes on screen in this app (shared code for the new TV cards).

## 2.2.19

- Sliders no longer have the white handle. The fill alone shows the level, and its end turns lighter while you drag. The light Colour temperature bar shades the part past your setting instead.

## 2.2.18

- Shared update: the Calendar's category list and event fields (the same change as the Tasks app 2.11.0).

## 2.2.17

- Shared update: the media panel's Source is now a pop-up with inputs and apps apart (the same change as the Clive app 2.11.0).

## 2.2.16

- Shared code update (no visible change here).

## 2.2.15

- Shared code update (no visible change here).

## 2.2.14

- Shared code update (no visible change here).

## 2.2.13

- Shared code update: the Media panel and the Personal devices category (no visible change here).

## 2.2.12

- Shared code update: restricted devices stay visible after a restart (no visible change here).

## 2.2.11

- Shared code update: four more premade avatars in the shared pictures (no visible change here).

## 2.2.10

- Shared code update: the more reliable background cache and the colour fix (no visible change otherwise).

## 2.2.9

- **Updates download in the background.** Tapping Update on a Play update now downloads it while you carry on (a blue "Downloading update..." card), then a pop-up says "Update complete, press to relaunch app" with only a Relaunch button. A required update still uses Play's full-screen update; if Play refuses a background update the app falls back to that, then to the Play page.

## 2.2.8

- **Top bar icons.** The icon is on the left of the title in the title colour, and each page shows its own icon (Satellites keeps the app icon).

## 2.2.7

- Shared parts changed (the Background setting knows the walkthrough, sheets can have no dimming); nothing visible changes here.

## 2.2.6

The top bar is now the same acrylic as the bottom bar (the page blurs behind it through a 70% tint, with a faint line under it) and the page scrolls under it. "Clive" and your name are in bold in the title, and the app's icon sits to the right of it.

## 2.2.5

The top bar is now the slim one with its scrolled colour on every screen (it started tall and black before a scroll). Background opacity levels.

## 2.2.4

Fix: the Background now shows behind the main screens (their base colour hid it).

Back on the first page now asks "Leave?" (Stay or Leave) instead of closing the app, and Back on a page goes to the page you were on before, not straight to the first page.

## 2.2.3

Shows the Background chosen in the Clive app behind every page. Nothing changes until one is chosen.

## 2.2.2

- The shared parts changed (the Calendar page in the Tasks app); nothing changes in this app.

## 2.2.1

- Adding a satellite with no screen: the steps and the "isn't accepting Wi-Fi" message now say to hold its button for 3 seconds until it chimes. The firmware side is `satellite/pairing_button.yaml` (an ESPHome package with `example-screenless.yaml`); the round satellite also says "can't reach the house" in place of the date after a minute without Home Assistant. Satellite firmware is not versioned here.

## 2.2.0

- The shared parts changed (logos served by the house, used in the phone app); nothing changes in this app.

## 2.1.4

- The shared parts changed (the car logo fix in the phone app); nothing changes in this app.

## 2.1.3

- The shared parts changed (a new Vauxhall logo and the car logo size in the phone app); nothing changes in this app.

## 2.1.1

- An icon set on a device's entity in Home Assistant, in the Manager's device pop-up, is used for that device in Device Health: one of Church Drive's own icons (`cd:`) as well as a brand icon (`phu:`), which was all it read before. Which prefixes count is in the shared rules (`entity_icon_prefixes`).

## 2.1.0

- Device Health shows each device's overall health score (0 to 100: a weighted average of its battery, filter, signal and how recently it was heard, held down by the weakest) instead of the battery percentage: on the Home card, and in the list with the score top right, a wheel round the device's icon and a short bar for each reading. The numbers come from the house's shared rules, so the website shows the same scores.

## 2.0.3

- "Jarvis" is gone from the app: the assistant answers to Clive (and the house's own name), and the what's-new note about his rename no longer says he can still be woken with "Hey Jarvis". The two old what's-new entries that still carried his old name (on your watch, and the bottom bar) are gone. Nothing else changes.

## 2.0.2

- The status pill says **Refreshing** instead of Updating when the page or screen you are on is reloading, so it is not mistaken for a Home Assistant update. Nothing else changes.

## 2.0.1

- Nothing you will see changes here (the shared code behind Clive Admin's devices card was fixed).

## 2.0.0

- The apps now follow Home Assistant for the things that change: the icon drawings, the rules for which icon a device gets, Device health's levels and labels, and which Home Assistant entities they look for (Gregg, the car charger, the to-do lists, the thermostat and overnight heating controls). Each is kept on the phone and refreshed only when it changes, so nothing is lost offline or while Home Assistant restarts, and the built-in copy is used before the first download and against an older Home Assistant (1.17.0 and newer serve the rules and icons, 1.19.0 the entities). Nothing you see changes.

## 1.19.0

- The house's own icons (`cd:`) are now read from Home Assistant, kept on the phone and refreshed only when they change there, so an icon can change without an app update. The built-in drawings stay for any icon Home Assistant does not have. Two icons look slightly different, as agreed: the fan that is off shows a power symbol, and the charging battery has a new bolt.

## 1.18.0

- Nothing you will see changes: the rules for which icon a device gets and Device health's levels and labels now come from Home Assistant (1.17.0 and newer), kept on the phone so they are there offline and while the house restarts. Against an older house the built-in rules are used.

## 1.17.4

- Nothing you will see changes: the connection to Home Assistant is now its own module inside the app.

## 1.17.3

- Device health: a device is drawn as what it is (door, smoke alarm, motion, window, camera...) instead of a tick; a device you said is off reads Off and does not need attention; Clive Admin now shows the brand icons (Hue Go).

## 1.17.2

- Hue Go lamps show their own icon in every list of lights; Clive's mark on Admin's Home is still; a card whose answer from the house failed asks again every half minute.

## 1.17.1
- Device health page: each device is one short row (icon, name and area, the percent with a thin bar); an air purifier has the air purifier icon.

- Brand icons (Hue Go and the other `phu:` ones) draw again after the icon pack's new format was being refused; an air purifier is no longer drawn as a bulb; the Device health page shows each device's own icon.

## 1.17.0

- Shared code only (the Tasks card colours and the brand icon pack reader); nothing else changes here.

## 1.16.0

- No change for Satellites (shared code only).

## 1.15.0

- No change for Satellites (shared code only).

## 1.14.0

- No change for Satellites (shared code only).

## 1.13.5

- The "Home Assistant restarting" pill no longer goes before Clive itself is back: it waits for Clive's own sensor to return, as well as the unavailable count staying steady, so it stays up until everything has loaded (the cap still ends it after three minutes).

## 1.13.4

- The Tasks app's Steps section title uses the new steps icon.

## 1.13.3

- Steps lists have their own icon (a tick, and boxes for the step you are on and the next) on the Tasks card, the New steps list tile and in the To-Do app.

## 1.13.2

- Steps lists: with a place or time per step, each step is a row you tap to edit its place, day and time in a bottom sheet. The long place menu and the loose Place and Time tiles are gone.

## 1.13.1

- Clive Tasks: **Edit the bin days.** In the bin days editor each day now shows the bins going out with a pencil; it opens a sheet to move the day to another date (Thursday 24th collected on the 23rd) and change its bins, or remove it. Nothing is kept until Save. The three buttons under "Fill in or change the days" are one per row now, so the text and icons no longer spill over.

## 1.13.0

- Clive Tasks: **Substitute purchased.** In shopping mode, after you mark an item Not available, Clive asks if you bought something else instead (scan or type it, with the quantity starting at what the original needed). It goes in the trolley saying what it replaced, and the original stays in Not available last time. Next trip, when the original is in Not available last time, Clive offers the substitute as a one-tap chip. He only suggests. Needs Home Assistant 1.12.0.
- Clive Tasks: **A place or time on each step, and a saved-places drop-down.** On a new steps list, "Remind me" is now either one place for the list, chosen from a drop-down of your saved places (Home Assistant zones, without the shops) with "Other" to search Google Maps, or a place and/or time on each step. A step's reminder waits until it is the current step on an In order list; if a later step's time passes while an earlier one is not done, the list asks if you want to change the reminders. The Google Maps search map now carries its own map code, so it shows even when the phone could not fetch it. Needs Home Assistant 1.12.0.
- Clive Tasks and the Cleaning page: the cleaning tasks now use the sparkles icon (the same as the Cleaning tab) instead of Gregg's icon and the broom.

## 1.12.0

- Clive Tasks: a **Scan barcode to update** button in an item's edit sheet. A typed item can take the scanned product's name, pack and size; an item that came from a product photo is linked to the barcode, so the next scan of it adds the product at once. Nothing changes until you say yes. Needs Home Assistant 1.11.0.

## 1.11.1

- The restarting pill now waits until the number of unavailable items has been steady for 30 seconds (was 10), so it stays up while slow integrations such as Ring finish loading. If the app missed the restart (it was asleep), it reads the house's `restarted` flag and says restarting anyway (needs Home Assistant 1.10.1).

## 1.11.0

- Clive Tasks, Clive Satellites and Clive Admin: the update pop-up now has Later. Later shows an Update available card at the top of the app and the pop-up comes back the next day. An update is only required (no Later) when Home Assistant needs it for that app.

## 1.10.0

- A "Home Assistant updating" pill (blue) while the house is down for an announced update, instead of "No connection". The restart pill stays until the entities have settled. About shows the Home Assistant Core and Supervisor versions.

## 1.9.0

- Shopping: the quantity in an item's edit sheet is a box you can type in, with rounded square − and + buttons and a warning above 10. The Tasks page makes room for the keyboard so the add-item box stays in view. Scanned product names keep their numbers instead of reading them as a quantity.

## 1.8.1

**Shorter, plainer wording.** Descriptions under settings and cards are gone where the title says it (titles only), dialogs and errors are one short line saying what happened and what to do, and placeholders sit inside the boxes. Names are Clive and Tasks everywhere (no more Church Drive or To-Do). Some titles are clearer: Task counter, Notifications Manager, People Manager, Heating access, Entrance PIN, Push alerts, Battery use, Wake word. A failed save now reads "Couldn't save. Try again."

## 1.8.0

No change in this app.

## 1.7.2

No change in this app.

## 1.7.1

No change in this app.

## 1.7.0

No change in this app (the phone app's Clive chat shows timers and alarms as cards).

## 1.6.1

- No change (version moves with the apps).

## 1.6.0

- Anyone signed in can add a satellite or panel and set its name and room (needs the house on Home Assistant 1.6.0; an older house keeps administrators only). Non-administrators see Status and Name and room on a satellite; the other sections and the Panels tab are for administrators.

## 1.5.2

- Scan a wall panel's QR code on the Add tab to add and pair it. The Panels tab only manages existing panels (status, pair by code, reset, remove) in the satellite list's cards, and says why when the house refuses (it used to always say the house needed the 0.222.0 update).

## 1.5.1

- No change (version moves with the apps).

## 1.5.0

- No change (version moves with the apps).

## 1.4.1

- No change (version moves with the apps).

## 1.4.0

- Coming up card on Home: Clive's actions for the next day and this phone's timers and alarms. A blind's card shows Next action and the next 24 hours as full-width pills (More opens the blind's page). Timers and alarms: ask Clive on the phone; they ring from the phone itself, with or without the house, and the Upcoming page lists them with where each is set. Needs Home Assistant 1.4.0 for the shared list.

## 1.3.0

- A Panels tab (administrators only): scan the QR code a wall panel shows, like any other Clive device, and it is added and paired, or type its 6 digits. A panel's QR scanned on the Add tab points you to the Panels tab.

## 1.2.2

- About page: separate App, Clive and Home Assistant OS versions; the signing certificate is copied by tapping it and is not shown; the build and repository are only in a Developer info card in Clive Admin.

## 1.2.1

- No changes to this app; the version moves with the shared apps track.

## 1.2.0

- A notice (that you can close) if this app and the house's Home Assistant versions are too far apart.

## 1.1.1

- No changes to this app; the version moves with the shared apps track.

## 1.1.0

- Shared Clive icons: wheelie bin, food caddy and sparkles added.

## 1.0.0

- Version 1.0: feature complete. The apps now have their own version, separate from Home Assistant's. No change to how this app works.

## 0.226.0

- No change to this app (shared code).

## 0.225.0

- No change in this app (Clive Admin's House PIN page can now show the PIN for 15 seconds).

## 0.224.0

- No change in this app (Clive Admin's House PIN page is now behind the phone's fingerprint or screen lock).

## 0.223.0

- No change to this app (shared code).

## 0.222.0

- No change to this app.

## 0.221.1

- No change to this app (shared code).

## 0.221.0

- No change to this app (shared code).

## 0.220.0

- No change to this app (shared code).

## 0.219.1

- No change to this app (shared code; the fix is in Clive Admin).

## 0.219.0

- The update notice is now an acrylic pop-up over everything that stays until the app is updated: no Later, and neither Back nor a tap outside closes it. It replaces the banner and the once-a-day question.

## 0.218.2

- No change to this app (shared code).

## 0.218.1

- No change to this app (shared code).

## 0.218.0

- No change to this app. A test for Shopping mode clearing when someone leaves the shop.

## 0.217.0

- No change to this app.

## 0.216.0

- No change to this app. Shopping days: reminders, shop-arrival alert and Shopping mode.

## 0.215.0

- No change to this app. Shopping list items can now have a pack size.

## 0.214.0

- No change to this app. Snap to Shop gets a settings page on the website, and photos can be kept for 1, 3, 7 or 14 days.

## 0.213.0

- New colours for the Gifts, Clothes, Wish list, Home and DIY, Garden and Pets shopping lists, and new icons for them (person with an outline head, star, paw print, house with a spanner). The To-Do app's Snap sheets show them.

## 0.212.0

- No change to this app.

## 0.211.1

- Shared code updated; nothing changes on a satellite.

## 0.211.0

- Shared code updated (steps lists and projects get their own page); nothing changes on a satellite.

## 0.210.5

- No change to this app.

## 0.210.4

- No change to this app.

## 0.210.3

- No change to this app.

## 0.210.2

- No change to this app. The Home Assistant integration no longer puts a fan back on an old setting (see the main changelog).

## 0.210.1

- Shared code changed (when the It's off button shows); nothing else new here.

## 0.210.0

- Shared code changed (the house jobs card gains an It's off button); nothing else new here.

## 0.209.1

- A place nobody has named now shows once, as the place's own name ("Jamie's", "Frasers Group"), where it showed the name twice ("Jamie's · Jamie's"). A place the person has named still reads "Work · Frasers Group".

## 0.209.0

- Clive's pictures and links, and the nudges that refresh pages, now reach phones signed in as someone who is not an administrator (they were refused before). The house needs its Church Drive update and a restart for this; until then the app asks the old way.

## 0.208.0

- The app stops at a **Set up this phone** page while location, precise, "all the time", battery use or notifications is missing; it can be put off for 1 or 8 hours three times, then stays until fixed.
- A Hue room or zone reads off when only unreachable lights are holding it on.

## 0.207.0

- People cards in Clive Admin: **Main device (where they are)** is a drop-down of the person's Church Drive phones (the Home Assistant app's phones are no longer shown), and the Notifications page no longer lists phones.

## 0.206.0

- **My main phone** in Settings: makes this phone the only one that says where you are, so a tablet left somewhere else can't put you there (shown when you have more than one phone or tablet with the app).

## 0.205.2

- The presence countdown on a light's card starts the moment the sensor clears (the app follows the sensors live instead of waiting to ask the house).

## 0.205.1

- The presence countdown on a light's card shows from its start: the app now asks the house every second while someone is in or a countdown runs (it was every 3 seconds).

## 0.205.0

- No change you will notice (shared code gained the house check's request; the check itself is in Clive Admin).

## 0.204.0

- Pull down also asks the house to re-check its devices and sweep the automatic to-do tasks, so a "Check ... (not responding)" task for a device that is back clears at once and not at the next quarter-hour sweep. A repeat pull within 20 seconds does nothing.

## 0.203.3

- No change in this app.

## 0.203.2

- No change in this app.

## 0.203.1

- No change in this app.

## 0.203.0

- No change in this app.

## 0.202.2

- No change in this app.

## 0.202.1

- No change in this app.

## 0.202.0

- No change in this app.

## 0.201.2

- No change in this app.

## 0.201.1

- No change in this app.

## 0.201.0

- No change in this app.

## 0.200.3

- No change in this app.

## 0.200.2

- No change in this app.

## 0.200.1

- No change in this app.

## 0.200.0

- No change in this app.

## 0.199.6

- No change in this app.

## 0.199.5

- No change in this app.

## 0.199.4

- No change in this app.

## 0.199.3

- The sidebar's rows are straight on the acrylic cards again (shared code).

## 0.199.2

- No change in this app.

## 0.199.1

- No change in this app.

## 0.199.0

- No change in this app.

## 0.198.10

- No change in this app.

## 0.198.9

- **Section headers and rows match.** A section's summary is a pill, headings use the icon in a tinted circle, and rows on cards are on the soft tint with rounded corners.

## 0.198.8

- **Pop-ups are acrylic.** Dialogs, pickers and menus blur the page behind them (Android 12 and later) and the card is translucent, as on the bars and sheets.

## 0.198.7

- No change in this app (the review-only Reference app got its start-up animation; the shared splash code gained a new logo kind).

## 0.198.6

- No change in this app (the review-only Reference app got a card-fan icon in the Clive gradient).

## 0.198.5

- **Switches, sliders and menus are the same everywhere.** One switch, one slider (the bar the lights use, now also on the blind, the camera scrub, the speaker volume and Satellites), and one pop-up menu; choosing a value from a list is a picker.

## 0.198.4

- **Same boxes and dialogs everywhere.** Text boxes are the tinted ones with no outline, and questions and notices use the same grey card as the pickers. (Satellites: its Wi-Fi and pairing boxes and its rename and preset dialogs.)

## 0.198.3

- **Activity log:** easier to read. A plain line is just its time (the name pill says who; Clive's pill says it was him; an "External" pill marks a change made outside Home Assistant), and rows wrap to two lines instead of cutting off.

## 0.198.2

- **Fan card:** asks a silent fan to report again every 30 seconds, and keeps the last speed or mode it reported lit for up to ten minutes.

## 0.198.1

- **Shopping list form:** items are one box each (Enter adds the next box), and the Maps box says "Search Google Maps".

## 0.198.0

- **Forms and pickers are consistent.** The new shopping list form uses the same wash boxes, day tiles, "Pick a date" tile and clock time tile as the edit-task page, and the calendar picker looks like the clock picker.

## 0.197.0

- No change; the version moves with the house.

## 0.196.0

- No change; the version moves with the house.

## 0.195.3

- No change; the version moves with the house.

## 0.195.2

- No change; the version moves with the house.

## 0.195.1

- No change; the version moves with the house.

## 0.195.0

- No change; the version moves with the house.

## 0.194.2

- No change; version kept in step with the other apps.

## 0.194.1

- No change; version kept in step with the other apps.

## 0.194.0

- No change; version kept in step with the other apps.

## 0.193.5

- No change; version kept in step with the other apps.

## 0.193.4

- No change; version kept in step with the other apps.

## 0.193.3

- No change; version kept in step with the other apps.

## 0.193.2

- No change; version kept in step with the other apps.

## 0.193.1

- Every icon from the full Material Design set now draws here too.

## 0.193.0

- No change; version kept in step with the other apps.

## 0.192.0

- No change; version kept in step with the other apps.

## 0.191.3

- No change; version kept in step with the other apps.

## 0.191.2

- No change; version kept in step with the other apps.

## 0.191.1

- No change; version kept in step with the other apps.

## 0.191.0

- No change; version kept in step with the other apps.

## 0.190.2

No change to this app; it ships with the shared version.

## 0.190.1

No change to this app; it ships with the shared version.

## 0.190.0

No change to this app; it ships with the shared version.

## 0.189.0

No change to this app; it ships with the shared version.

## 0.188.2

No change to this app; it ships with the shared version.

## 0.188.1

No change to this app; it ships with the shared version.

## 0.188.0

No change to this app; it ships with the shared version.

## 0.187.1

No change to this app; it ships with the shared version.

## 0.187.0

No change to this app; it ships with the shared version.

## 0.186.3

No change to this app; it ships with the shared version.

## 0.186.2

No change to this app; it ships with the shared version.

## 0.186.1

No change to this app; it ships with the shared version.

## 0.186.0

No change to this app; it ships with the shared version (the house now dims sensor-controlled lights before they go off).

## 0.185.0

- Same version as the phone app.

## 0.184.2

- Same version as the phone app.

## 0.184.1

- Same version as the phone app.

## 0.184.0

- Same version as the phone app.

## 0.183.3

- Same version as the phone app.

## 0.183.2

- Same version as the phone app.

## 0.183.1

- Same version as the phone app.

## 0.183.0

- Same version as the phone app.

## 0.182.1

- Same version as the phone app.

## 0.182.0

- **No change to this app.** The phone app's Cloakroom is one light again.

## 0.181.5

- **No change to this app.** The phone app asks again for the Govee fitting after a restart.

## 0.181.4

- **No change to this app.** The Govee fitting's dial is in the phone app.

## 0.181.3

- **No change to this app.** Integration fix only: a presence sensor's lights now switch off.

## 0.181.2

- **No change to this app.** Light controls in the phone app answer at once.

## 0.181.1

- **No change to this app.** The Govee down light is white only in the phone app's light settings.

## 0.181.0

- **Light cards and light settings reworked.** No change to this app; a power button beside every light's slider, press and hold on a room card for its details, a Govee dial of one circle, tap a light in a room to show its settings under the list, and administrators can make their own scenes. See the phone app's notes.

## 0.180.0

- **Time slots for a sensor, and no more duplicate sensors.** A sensor's action can have different looks at different times of day (day bright, evening a scene, night dim): add time slots in the sensor's editor, the first one that covers the time decides, and any other time uses the sensor's own look, which can now set a brightness. A Hue sensor's own switches (Motion sensor enabled, Light sensor enabled) show in its settings. The Sensor actions list no longer includes Ring cameras' motion or Hue rooms, only the sensors themselves.

## 0.179.0

- **A light's settings page follows the approved design.** A room's lights are listed in one card ("LIGHTS"), each with its type as well as its level and a chevron. A room with a ring of segments, like the Cloakroom, shows the dial: the main light in the middle and a piece of the ring per segment, each in its colour; tap the middle or a piece to edit it. The ring (Up light) opens as one light with the colour controls. In the hybrid scene editor, Gradient is only offered to lights that can do one, and Dynamic only to Hue lights.

## 0.178.0

- **Sensor actions, and the Lights page's Automations section.** The Routines section on the Lights page is now **Automations**, and under Light routines it has a Sensor actions card: one row per motion or presence sensor (the Cloakroom's, and the Hue ones), showing what it does and who runs it. Open one to choose what its lights do when someone's there and when the room empties, with "only when it's dark" and "between set times", and to set the sensor's own hold time and sensitivity. A Hue sensor keeps its lights on the Hue bridge until you set it up here, which asks you to switch its Hue automation off first.

## 0.177.0

- **A room's settings show its scenes.** Press and hold a room (the Cloakroom, say) and its settings now list the room's own scenes, the same list as on its card, above its hybrid scenes. The long effects list on the Govee light is gone from a light's settings.

## 0.176.0

- **Light effects.** A light that has effects (the Govee Cloakroom light's sunrise, candlelight, twinkle and the rest) now shows an Effects row in its settings, with None to stop one. The Cloakroom light is linked to the Cloakroom room and the Ground Floor summary.

## 0.175.1

- **Upcoming heating items open Heating details.** Tapping a heating item in Upcoming now opens the Heating details page (Back returns to Upcoming), instead of doing nothing.
- **Slide-up sheets start above the bottom bar.** The thermostat's Clive settings, the room range and the To-Do assistant now rise from above the app's bottom bar (or the phone's navigation bar), not from the very bottom of the screen. Every app's sheets use the one `BarSheet`.

## 0.175.0

- No changes here; version kept in step with the other apps.

## 0.174.1

- No changes here; version kept in step with the other apps.

## 0.174.0

- No changes here; version kept in step with the other apps.

## 0.173.1

- No changes here; version kept in step with the other apps.

## 0.173.0

- No changes here; version kept in step with the other apps.

## 0.172.1

- No changes here; version kept in step with the other apps.

## 0.172.0

- No changes here; version kept in step with the other apps.

## 0.171.0

- No changes here; version kept in step with the other apps.

## 0.170.0

- **Add to the house's sections.** Open a section in Customise this page and choose Add to this section: cards of the same kind from the house's pages, or any single light or device of that kind (more rooms, zones or lights in Lights; other locks, sensors and cameras in Security; and so on), found by name. What you add shows under the section's own cards and can be taken out again; the house's own cards can still only be hidden.

## 0.169.0

- **Your own layout.** A Customise this page button on Home, Security, Climate, Cleaning and To-do lets you order the sections, switch them on or off, and (where the cards come from the dashboard) hide and reorder a section's cards. On Home you can make your own sections with cards from any page, with an icon and a colour (Auto, Dynamic or a palette). It is kept in the house against your Home Assistant user, so a new phone looks the same; Reset puts a page, or every page, back as the house has it. Lighting, Devices and Energy keep the house's layout for now.

## 0.168.0

- **Saved colours live in the house.** The colours kept for a light's colour settings (up to eight) are the same on every phone. Clive Admin has a Saved colours page in the account panel to take them out or add one with a colour wheel. Colours already saved on a phone are sent up the first time the house has none.

## 0.167.0

- **Hybrid scenes.** One tap gives each light in a room its own look (leave it, off, a white scene, a colour, a gradient or a dynamic scene). A room's card shows them as split-colour tiles under its scenes; the room's page has a Hybrid scenes section where an administrator makes one, picks its icon from a short list and presses and holds a tile to change it. They are kept in the house, so every phone sees the same ones.

## 0.166.0

- **A new look for a light's settings.** A power bar at the top switches the light; brightness comes first and moves in 5% steps; the white tone, colour and scenes are sections that open when you edit them. Colour lights have presets, saved colours (up to eight, kept on the phone) and an eyedropper button that opens the colour wheel; white lights have the white scenes under the temperature bar. A room, zone or group opens to a list of just its lights.

## 0.165.3

- **A new eyedropper icon.** `cd:eyedropper`, drawn for the light colour picker, joins the Clive icon set (nothing in the app shows it yet).

## 0.165.2

- No change you will notice.

## 0.165.1

- No change you will notice.

## 0.165.0

- No change you will notice.

## 0.164.5

- No change you will notice.

## 0.164.4

- No change you will notice.

## 0.164.3

- No change you will notice.

## 0.164.2

- No change you will notice.

## 0.164.1

- No change you will notice.

## 0.164.0

- No change you will notice.

## 0.163.0

- No change you will notice.

## 0.162.2

- No change you will notice.

## 0.162.1

- No change you will notice.

## 0.162.0

- No change you will notice.

## 0.161.1

- No change you will notice.

## 0.161.0

- No change you will notice.

## 0.160.1

- No change you will notice.

## 0.160.0

- No change you will notice.

## 0.159.0

- The sidebar is shut again when you come back to the app from another one, and swiping from left to right closes it (or goes back a page), as swiping the other way opens it.
- While the sidebar is open, no page is shown as selected on the bottom bar.

## 0.158.2

- No change you will notice.

## 0.158.1

- The About page shows the app's own logo, drawn like the other rows' icons.

## 0.158.0

- The About page, the sign-out row, the "Open Church Drive" row and the on/off switch rows are now the same pieces as the phone app's, shared by all four apps. They look and work as before.

## 0.157.2

- No app change (Home Assistant: Clive no longer fails follow-up questions after he has used a tool).

## 0.157.1

- Moving between the sidebar list and its pages is a quick fade with a short slide, not two see-through pages sliding over each other, so it is less laggy.
- The sidebar's icons and text use the theme's colour, not white.
- The sidebar's list (the close button, your card, then the app's own cards) and its pages (a back arrow and a title) are one shared template based on the phone app's, so every app's sidebar has the same layout and behaviour.

## 0.157.0

- The sidebar and the bottom bar are now the same piece as in the phone app. Back from Settings and About returns to the sidebar list (it used to close the sidebar), and the list runs down to the bottom bar.

## 0.156.3

- Fixed: the bottom bar filled the whole screen since 0.156.2 (the sidebar button was stretching it); it is back to its normal height.

## 0.156.2

- The selected page on the bottom bar (and the tablet side rail) is a white pill with its icon knocked out, in light and dark.
- The sidebar has a button at the right end of the bottom bar (a chevron, out to open and in to close) and is acrylic: full width, stopping above the bar, with the page blurring behind it. Choosing a page closes it.

## 0.156.1

- No change you will notice.

## 0.156.0

- No change you will notice (the phone app's sidebar and bar changed; nothing in this app's shared code changed for it).

## 0.155.0

- No app change.

## 0.154.0

- No app change.

## 0.153.1

- No change you will notice (shared code: a switched-off PC or TV is not "not responding", and an unreadable router is not "down").

## 0.153.0

- No change you will notice (the to-do highlights moved to the shared module so Clive Admin's Home can show them).

## 0.152.0

- Back from a page of the side panel (Settings, About and the rest) goes straight back to the app, not to the panel's list.
- Pressing a button on the bottom bar (or the side rail) shows that page from its top, also the page that is already open.
- The bottom bar is acrylic, as on the Manager website: the page scrolls and blurs behind it (Android 12 and later; older phones get a nearly solid bar).

## 0.151.0

- No app change.

## 0.150.3

- No app change.

## 0.150.2

- No app change.

## 0.150.1

- No app change.

## 0.150.0

- No app change (Clive in the phone app: the wake word, a misheard name and moving card icons).

## 0.149.6

- No app change (the dashboard's Auto Layout now also holds the order of its panels, and settles on its own a few seconds after loading).

## 0.149.5

- No app change (the dashboard's Auto Layout now stops a flip-flop at once).

## 0.149.4

- No app change (the dashboard's Auto Layout no longer flickers between two arrangements).

## 0.149.3

- No app change.

## 0.149.2

- No app change.

## 0.149.1

- No app change.

## 0.148.0

- No change to this app (version moves with the rest of the house).

## 0.147.1

- No change you will notice (a shared heading was fixed).

## 0.147.0

- No change you will notice (shared code for the other apps changed).

## 0.146.0

- No change you will notice (the Manager website's header got its shield back).

## 0.145.0

- No change you will notice (the Manager website got its status capsule and a light/dark button).

## 0.144.0

- No change you will notice (the Manager website was reworked).

## 0.143.0

- No change you will notice (notification defaults in the Home Assistant integration).

## 0.142.0

- No change you will notice (Home Assistant 2026.11 fixes in the integration and cards).

## 0.141.0

- No change you will notice (the Home Assistant integration's price notifications now start off for everyone except Jame).

## 0.140.0

- No change you will notice (the Manager website has a new layout and pages).

## 0.139.0

- The status pill and its colour cloud now widen and narrow together: the cloud used to jump to the final width at once, so it shrank before the pill did.
- The status pill closes by running its opening backwards: the words go, it narrows back into the circle, then the circle shrinks, rises and fades away.
- Pulling down grows the circle with your finger instead of popping up, and it widens into the pill at "Release to refresh".
- The status pill uses the house's own icons from the Clive set (cd:wifi-off, cd:update-arrow, cd:check) and Clive's mark, not drawn shapes or Material ones.
- The apps read the whole house again by themselves so nothing stays stale: coming back after a minute or more away (with the Updating pill), and every five minutes while open (quietly: the pill only shows if it found something that had gone stale).
- Pulling down no longer fights the page's collapsing title bar: the title bar opens first, and the pull only starts once it is fully open.

## 0.138.0

- No change you will notice (the Manager website was restyled to match the apps).

## 0.137.0

- No change (shared code gained the TVs and speakers card, used by Clive Admin).

## 0.136.0

- No change (shared code gained the Manager's Who's home, Watch settings and Device health cards, used by Clive Admin).

## 0.135.0

- Satellites has the same status pill as the Church Drive app at the top of the page: "Connecting", "Updating", "No connection" (tap to try again) and "Home Assistant restarting". Pull down on any page to refresh the connection. The pill at the top of the page shows it: "Pull to refresh", "Release to refresh", "Updating" and then "Up to date". 

## 0.134.0

- No change (this release adds the cards, icons and layouts editors to the Manager website and Home Assistant).

## 0.133.0

- No change (shared code gained the Energy page's cards and the Octopus logo, used by the phone app and Clive Admin).

## 0.132.0

- No change (shared code gained a tab version of Device health, used by Clive Admin).

## 0.131.0

- The launcher icon is moved up and to the right so the phone and its rings sit in the middle of the circle, instead of the ripples looking further out than the bottom-left, and sized to sit evenly beside the other Clive apps.

## 0.130.0

- No change to this app: Clive Admin's new pages and the phone app's Open Clive Admin button are in the shared version.

## 0.129.0

- No change to this app: the trusted list of Church Drive apps has Clive Admin's Play certificate, and the splash code has Clive Admin's logo, in the shared version.

## 0.128.0

- No change to this app: Clive Admin, a new app for administrators, and the phone app fitting phones on their side and tablets are in the shared version.

## 0.125.0

- No change to this app: the card fixes in the phone app are in the shared version.

## 0.124.0

- No change to this app: the card fixes in the phone app are in the shared version.

## 0.123.0

- No change to this app: the card layout work in the phone app is in the shared version.

## 0.122.0

- No change to this app: the card layout work in the phone app is in the shared version.

## 0.121.1

- Reverts 0.121.0: section titles are back to 22 regular, as in 0.120.0.

## 0.121.0

- Section titles are a step bigger and bolder, as in the main app.

## 0.120.0

- Every text is now Instrument Sans, Clive's own typeface, as in the main app.

## 0.119.0

- No change to this app; version kept equal.

## 0.118.0

- No change to this app; version kept equal.

## 0.117.0

- No change to this app; version kept equal.

## 0.116.0

- No change to this app; version kept equal.

## 0.115.0

- No change to this app; version kept equal.

## 0.114.0

- No change to this app; version kept equal.

## 0.113.2

- No change to this app (dashboard cards only); version kept equal.

## 0.113.1

- No change to this app; version kept equal.

## 0.113.0

- The update banner is the main app's: a blue card with the glow.

## 0.112.0

- Cards have the same glow as the phone app's cards.

## 0.111.2

- Unselected buttons are a faint wash, not an outline (see the phone app).

## 0.111.1

- No change to this app (a dashboard light card change); version kept equal.

## 0.111.0

- Light text and icons on the dark cards (see the phone app).

## 0.110.0

- No change to this app; version kept equal.

## 0.109.0

- The Syncing wording, the states retry and the house icons (see the phone app).

## 0.108.0

- No change to this app; version kept equal.

## 0.107.0

- The card glow (see the phone app).

## 0.106.0

- The new colours (see the phone app).

## 0.105.1

- Built-in colours updated (see the phone app); the update banner is neutral.

## 0.105.0

- Live colours (see the phone app).

## 0.104.3

- Readable colours in the dark (see the phone app).

## 0.104.2

- No change to this app; version kept equal to the others.

## 0.104.1

- No change to this app; version kept equal to the others.

## 0.104.0

- **Update notice.** A banner and a once-a-day question when a newer version is out (a Play install uses Google Play's update screen; a test build asks GitHub). The house's own colours replace Material You (see the phone app).

## 0.103.0

- No change to this app; version kept equal to the others.

## 0.102.0

- No change to this app; version kept equal to the others.

## 0.101.0

- No change in this app. Icons and cards are now also available as files from Home Assistant (docs/CLIVE-ASSETS.md); the app does not read them yet.

## 0.100.1

- No change to the Satellites app; version kept in step.

## 0.100.0

- Satellite device icons redrawn in the Clive set.

## 0.99.0

- No change to the Satellites app; the version number moves with the other apps.

## 0.98.0

- No change to the Satellites app; the version number moves with the other apps.

## 0.97.0

- Every icon signed off in the icon audit up to #37 is now built in. New in this version: the climate set (thermometer, thermostat and its auto form with Clive's mark, the leaf, a house with a thermometer), Gregg's status icons rebuilt from the common house, !, bolt and pause bars (and the standard Gregg now replaces the plain robot on the Cleaning tab, the home panel and the watch), our own broom, the Devices icons by type (server or hub, phone or tablet, network, screen), people (a person, a group, an administrator), the shopping cart (empty and all bought), the calendar (today, done, a time, cancelled, moved on), the Send arrow, volume (low, medium, high, max, off and mute, with the speaker, subwoofer and the two smart speakers), the Wi-Fi cone (rounded, with empty and unknown) and the whole weather set.
- The satellite volume badge and the Satellites app's Wi-Fi icons use the new shapes. Where a screen used a Material icon for any of these (To-Do's Mine and Shared, shopping, date, Send, the Cleaning tab and the Devices page), it now draws the house's own, and so does any Home Assistant icon name that means the same thing (for example `mdi:weather-partly-cloudy`, `mdi:cart`, `mdi:account-group`, `mdi:wifi-strength-2`).
- In Home Assistant the same shapes are an icon set of their own, `cd:` (for example `cd:weather-rainy`, `cd:cart`, `cd:thermostat`), so any dashboard card can use them.

## 0.96.0

- The signed-off icon audit (#1 to #26) is built in. Everywhere the apps drew a Material icon for one of these, they now draw the house's own: add, minus, close, back, the chevrons, info, sign out and in, check for updates, the eye (and its crossed-out form), the location pin, history, the whole battery (every 10%, charging, low, unknown), the shield family for the alarm (home, away, night, disarmed, arming, triggered, signing key), the padlock and key, the lightbulb (on, off, lit, group), the lightning bolt, the light scenes (sun, half sun, flower, moon, palette), the settings cog, the notifications chat, the House, the To-Do logo and the play, pause and stop controls at one size. Any Home Assistant icon name that means one of these (for example `mdi:lightbulb`, `mdi:battery-60`, `mdi:shield-home`, `mdi:map-marker`) is drawn the same way, so the dashboards and cards match. Lights with their own icon from the Hue pack keep it.
- The satellite badges (add, settings, voice, location, updates, history), the widgets and the Satellites app's own buttons use the new shapes too.

## 0.95.6

- No change to this app.

## 0.95.5

- No change to this app.

## 0.95.4

- Fix the app crashing the moment it opened (since 0.95.0): the new "is this person an administrator" setting was created after the line that first set it, so starting the app failed every time. It is created first now. The crash screen added in 0.95.3 also no longer starts the app's main part behind it, which is why it never showed.

## 0.95.3

- If the app crashes, the next time it opens it shows what went wrong on a plain screen (with Copy and Try again), so a crash on launch can be read and sent instead of just seen as the app closing.

## 0.95.2

- Fix the app crashing: the satellite icons with a badge (and the To-Do logo) had path data of 10 to 19 thousand characters, too long for Android to read back safely, so opening a satellite could crash the app, and it then reopened on that satellite. They are redrawn from the same shapes in under 4 thousand characters.

## 0.95.1

- No change to this app; the icons in the phone and To-Do apps were updated.

## 0.95.0

- A scanner of the app's own replaces Google's: the camera is dimmed and shows clearly only through the overlap of two squares in Clive's glow colours (the cut in Clive's logo). When a code is read the frame turns teal and a card confirms it (the six digits, or the ID on a sticker) to check against the satellite. The app now asks for the camera.
- Satellites have a permanent ID, `RND1-000123-4`: a model (RND round screen, SPK speaker, DSP small display), the hardware generation, a running number and a check character, so a typing mistake is told from a code that doesn't exist. You can type the ID instead of the name when you can't scan.
- A sticker QR code carries the satellite's own API key, so nothing shared is typed to add it; the shared key is only asked for with a screen QR code that has none.
- Only an administrator can add a satellite; other people are told so on the Add tab.

## 0.94.2

- No change to this app; the To-Do splash was fixed.

## 0.94.1

- Fixed the crash when opening the settings sidebar: the new cog icons' drawing data was too long for Android to read, so it is now simplified (same look).

## 0.94.0

- The app is now called **Clive Satellite Manager**. Its splash reads "Clive" large, and "Satellite Manager" slides in beside it as the logo changes.
- The splash screen starts on Clive's idle logo; the squares slide to the bottom left, the top-right one turns into the circle and the ripples go out. Plays once, then stays.
- New icons throughout, from the approved icon sheet: the satellite speaker icon for the Satellites tab and list, with a small badge for what each section does (plus, sound, Clive's mic, update, pin, tap, copy, cog, history); Material Design icons for design, temperatures, glances, backlight, back, close and the signing certificate.
- The Status icon follows the Wi-Fi signal (four bars down to one, crossed out when offline).
- Account panel: Open Church Drive shows the Church Drive logo, About shows the Satellites logo, and Settings uses the new rounded cog.

## 0.93.0

- The launcher icon (and the themed icon) is smaller inside its circle, so the outer ripple is no longer cut off at the edge on round icon masks.

## 0.92.0

Shared code change only: the connection to the house (in `core`) asks the house whether Google push can reach the phone. No visible change in this app.

## 0.91.0

No app changes. The People card's old-location warning now points to the Church Drive app (Share my location, then Allow all the time and Unrestricted battery) instead of the Home Assistant app.

## 0.90.0

- The sign-in page (with the new mark above it), the cards, section headings, pills, tiles and the round initial button now come from the shared code in `core` (the same as To-Do uses) instead of private copies. They look the same.

## 0.89.0

- New app icon, themed icon and splash: Clive's mark with its top-right square turned into a circle and three ripples going out of it, every gap as thick as the ripples. On the splash only the ripples move: they appear one after another. Designed in `satellite/design/app-icons.html`. The mark is also on the sign-in screen and the empty list.

## 0.88.0

- Version moves with the shared number. No other change.

## 0.87.0

No app changes. The Home Assistant integration now removes a phone's old duplicate Church Drive app registrations, locates people from this app only and sends notices only to this app.

## 0.86.0

- Version moves with the shared number. No other change.

## 0.85.0

- Version moves with the shared number. No other change.

## 0.84.0

- No change to this app; version kept equal to the others.

## 0.83.0

- Version moves with the shared number. No other change.

## 0.82.0

- Pairing (Phase 3): the Add tab scans the QR code on a satellite's screen or sticker (or takes its name and six digits by hand), sends it the home Wi-Fi over Bluetooth (Improv), adds it to Home Assistant's ESPHome integration, waits for it to appear and opens it to set up. Remove from Home Assistant and Reset pairing are under Actions. Not yet tried on a real satellite.
- Whole-house management (Phase 2): presets (save a satellite's design, glances, backlight, night hours, volume and switches under a name; apply to any satellites), copying one satellite's settings to others, a Voice section with Home Assistant's own assistant, wake-word and finished-speaking choices, and warnings on the list ("Weak Wi-Fi", "Offline for 30 min"). A satellite with no screen is listed too, without the design, glance and backlight sections. `satellite/ha/clive-satellite-health.yaml` sends a Home Assistant notification when one is offline or weak for a while.
- Day-to-day control (Phase 1): a Status card (Wi-Fi in words and dBm, network, address, firmware, running time, when it went offline), a Sound section (speaker volume and "Say hello"), Name and room (rename, move to a room), Actions (flash the screen, clean screen, restart with a confirmation) and a Firmware card with Install when Home Assistant offers an update. Each shows only what the satellite has, so older firmware still works. Renaming and rooms need a Home Assistant administrator.
- Signs in automatically through the Church Drive app (0.82.0 or later) now that its Play signing certificate is trusted.

## 0.81.0

- Account side panel like the other apps: tap the initial or swipe left for Open Church Drive, Settings, About and Sign out.
- About shows the app's signing certificate (SHA-256), tap to copy. The Church Drive app has to list the Play-signed copy's certificate before it will share its sign-in, which is why auto sign-in did not work yet.
- Settings: open on the satellite last looked at.

## 0.80.0

- Starts at the shared version number (see docs/VERSIONING.md).
- First version. Lists the house's voice satellites (found from their Design setting in Home Assistant), shows a live preview of each design and its flow, and sets each satellite's design, glances, backlight, night hours and switches.
- Not yet: adding a new satellite by scanning its QR code (see docs/SATELLITE-PAIRING.md).
