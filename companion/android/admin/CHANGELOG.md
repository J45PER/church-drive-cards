# Clive Admin: changelog






## 2.13.0

- An off TV now offers its sources for a quick turn-on by itself. The house keeps each TV's input list and its own names for the inputs (HDMI1 is "XBOX") whenever the TV is on, so an off TV shows them all, not only ones linked in TV setup. Tapping one starts its Xbox or Google TV (told by the name), or turns the TV on and picks that input.

## 2.12.0

- Music Assistant's copies of the house's devices no longer crowd the Media page: a copy of a TV or the Xbox in the same room is folded into that device (its card says "Playing · Music Assistant" while the copy plays), and the TV's built-in receiver that Music Assistant calls "Bedroom" is folded into its TV.
- A player that is in no room is left out of the Media page (unless the card's settings name it). What is left over, speakers only Music Assistant knows, sits in a Speakers card, with unavailable ones folded into one row.

## 2.11.0

- A TV that is off now shows its inputs on the card itself (the Xbox, Google TV and anything else linked in TV setup), not only once the card is opened. One tap starts the device and the TV follows.
- While an input or the Xbox is turning on, the card says "Turning on…" and the tapped tile, or the Xbox power button, glows softly in its own colour with two tones drifting round it, until Home Assistant reports it on.

## 2.10.15

- The Xbox card's power button now goes through the console's own remote (the one the TV's Sources tiles use), so it turns the Xbox on and off.
- A TV that keeps saying it is on plain "TV" while its Xbox is on is shown on the Xbox: "On Xbox", the Xbox tile lit and the Xbox keys. A TV that reports a real HDMI input is still trusted.

## 2.10.14

- The car cards match the Clive app: buttons show progress, and no alarm row.

## 2.10.13

- The Car cards match the Clive app: one for each car, press and hold to choose what it shows.

## 2.10.12

- A slider now sets the light it is showing: after using it on one light, moving to another light's slider no longer changed the first light instead.
- A slider keeps the level you set until the light reaches it, so it no longer jumps back to the old level and then forward again.

## 2.10.11

- Same shared TV fix: the open app is shown as selected on an LG TV.

## 2.10.10

Shared code only: the TV card's current source changed.

## 2.10.9

Shared code only: the Xbox card on the Media page changed.

## 2.10.8

Shared code only: the TV card for a TV that is off changed.

## 2.10.7

Shared code only: the TV card's Apps row changed.

## 2.10.6

Shared code only: the TV remote's Xbox lookup changed.

## 2.10.5

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.10.4

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.10.3

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.10.2

Opening a project, steps list or shopping list no longer gets stuck on "Couldn't read the shopping lists" if the line to the house drops for a moment: the page tries again every few seconds, and says it can't reach the house while the line is down.

## 2.10.1

The TV card now trusts the streamer: when the Google TV is in use, the card shows the TV on and on the Google TV even while the TV itself says Off or is still on the channel input. The TV settings from the Admin app (input names and devices) are read again each time the Media page opens and the app comes back to the front, so a change shows in the main app without restarting it.

## 2.10.0

Cards that open and close now slide to their new height, and a card that changes layout (the alarm, climate, Gregg, cars, charger and Security page cards) fades the new layout in. In Tasks, the Done and in-the-basket rows show an eye (to show the list) and an eye with a line through it (to hide it) in place of an arrow.

## 2.9.4

The card arrow now moves (V to ^) on every card, including the ones that redraw themselves when they open and close (the alarm, climate, Gregg, cars, charger and the Security page cards). Before, it jumped.

## 2.9.3

Every card that opens and closes now has the same arrow in the same place: the top-right corner of the card. It morphs from a V to a ^ as the card opens, with no circle or ripple, and only the arrow opens the card.

## 2.9.2

- **TV setup expands inside the TV's card** instead of a pop-up sheet: tap a TV and its card opens with Devices, Inputs and Quick apps, with Cancel and Save at the bottom.
- **Quick apps come from the TV.** The list to choose from is what the TV says is installed (an LG lists its own apps, such as Freeview Play, Pluto TV and BBC Sounds). A TV that does not list its apps shows the usual list.

## 2.9.1

- **Fix: the TV setup's pick lists no longer crash.** Choosing an input's icon or device, a quick app or the streamer opened a list that could not be measured; it now scrolls inside a set height.

## 2.9.0

- **Set up each TV.** Devices lists each TV as one row; tapping it opens its setup: a name, icon and device for every input (a searchable list of devices), which inputs show, the four quick apps and the joined streamer. Power, volume and the remote are no longer here: they are on the Media page.

## 2.8.6

- Nothing changes on screen: shared code for the room panel pages.

## 2.8.5

- **TV remote and card fixes.** The open TV card shows only the volume slider (the level box above it mutes). The remote now follows what the Google TV is playing: the play key shows pause while a video plays, there is a timeline you can drag, and the title and channel show above it. The round keys beside the direction pad sit at the edges of the card with even gaps. The inputs leave out AV, TV opens the VIDAA home page, the apps are one row without Subtitles, and Disney+ shows its logo.

## 2.8.4

- **A TV and the streamer plugged into it are one card.** The Master bedroom's Hisense TV and its Google TV now share a card: power, volume and inputs come from the TV, and what's playing, the apps and the remote keys from the Google TV while it's on screen (a Xbox input shows the Xbox keys). Inputs use the names set on the TV. Each TV card also has the expand arrow like the other cards.

## 2.8.3

- Nothing changes on screen: shared code for the new Satellites app.

## 2.8.2

- Wall panels show the new panel icon (four tiles) in the device list.

## 2.8.1

- **Add a room panel** by typing the code on its screen, then choosing its room and colour (Panels tab). Needs Home Assistant 1.55.0.

## 2.8.0

- Each TV has its own card in Media, with the new remote (as in the Clive app).

## 2.7.4

- Sliders no longer have the white handle. The fill alone shows the level, and its end turns lighter while you drag. The light Colour temperature bar shades the part past your setting instead.

## 2.7.3

- Calendar events from Clive's tasks carry the task, ready for the Tasks app. Nothing changes on screen in this app.

## 2.7.2

- Calendar events now carry the repeating series they belong to (no visible change here; the Tasks app uses it).

## 2.7.1

- Shared update: the Calendar's category list and event fields (the same change as the Tasks app 2.11.0).

## 2.7.0

- **Inputs and apps on the media panel.** Source opens a pop-up window with inputs first, a line, then apps; press and hold to move one between the two.

## 2.6.2

- **The source drop-down on the media panel is now as wide as the box it opens from.**

## 2.6.1

- Shared code update (no visible change here).

## 2.6.0

- **Media panel:** the TV and speaker panel opens at the top of the screen, so the remote is always on screen. **Source** is a drop-down with a name and icon for each source. **Back** and **Home** are icon buttons at the top left and right of the direction pad. The **volume** shows its level, the speaker icon follows the level (and a crossed-out speaker when muted, a speaker with an X at nothing), and tapping it mutes.

## 2.5.2

- The TV and speaker panel now shows the logo or artwork of what is playing (BBC iPlayer and so on), as the main app does.

## 2.5.1

- Shared code update: a car's make is looked up safely, so a failure reading the served logo list can no longer close the app (fixes a crash on the Energy page in Admin).

## 2.5.0

- **Personal devices** under Devices: laptops and PCs an administrator marked (press and hold a device under TVs and speakers) get a plain status row each (online, or when last seen, and battery), and are left out of Media. The Media panel is redesigned too.

## 2.4.2

- Shared code update: the app keeps who is signed in so restricted devices stay visible while the house answers (no visible change here).

## 2.4.1

- Who's-home rows show *Unknown · not on Wi-Fi* and keep their *since* time through a Home Assistant restart (needs HA 1.44.0).

## 2.4.0

- **House calendar page** (administrators): sign the house's Outlook account in (church-drive-63@outlook.com) or out. It gives everyone one shared Church Drive calendar. Needs HA 1.43.0.

## 2.3.1

- **Four more avatars:** Missile Toad, Spark, Robot and Ghost join the premade pictures on the Personalisation page (sixteen now). Needs HA 1.41.1 to be chosen.

## 2.3.0

- **Send a message: choose anyone.** The people list was loaded once with no retry, so it often offered only Everyone; it now retries and says when it cannot load. The quick starts are gone.
- **Background pattern stays.** The design and your colour are cached and replayed until changed, and refresh when the app returns to the front.
- **Profile picture** in the round profile button (set in the Clive app's Personalisation page). Needs HA 1.41.0.

## 2.2.15

- **Send a message.** A round button (Clive's, in Admin purples) on every page opens a sheet: pick people (or Everyone), a title (default "Home Manager"), quick starts and the message. It arrives on their phones as a notice from Home Manager with the Admin shield. Needs HA 1.39.0.

## 2.2.14

- **Updates download in the background.** Tapping Update on a Play update now downloads it while you carry on (a blue "Downloading update..." card), then a pop-up says "Update complete, press to relaunch app" with only a Relaunch button. A required update still uses Play's full-screen update; if Play refuses a background update the app falls back to that, then to the Play page.

## 2.2.13

- Shared code for the new Tasks-app notice deep link (no change to what Admin does).

## 2.2.12

- Shared calendar code learned about bin days (no change you can see here).

## 2.2.11

- Shared calendar code learned about the Clive calendar (no change you can see here). Needs HA 1.36.0 for the Tasks app feature.

## 2.2.10

- **Back.** Back on any page goes to Home, and Device health opened from the sidebar goes back to the sidebar (from Home's card it still goes to Home).

## 2.2.9

- A section's long summary wraps in a narrow pill so it cannot squeeze the title.

## 2.2.8

- **Top bar icons.** The icon is on the left of the title in the title colour, and each page shows its own icon (Home keeps the app icon).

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

- The shared Calendar code changed (a Tasks setting on each calendar, thirty colours); nothing else changes in this app.

## 2.2.1

- The shared parts changed (the Calendar page in the Tasks app); nothing changes in this app.

## 2.2.0

- The shared parts changed (logos served by the house, used in the phone app); nothing changes in this app.

## 2.1.4

- The shared parts changed (the car logo fix in the phone app); nothing changes in this app.

## 2.1.3

- The shared parts changed (a new Vauxhall logo and the car logo size in the phone app); nothing changes in this app.

## 2.1.2

- Device Health: each group (Needs attention, All fine) now runs from the lowest health score to the highest, and the small icons beside a reading (battery, filter, signal, heard) take the colour of that reading's bar instead of grey.

## 2.1.1

- An icon set on a device's entity in Home Assistant, in the Manager's device pop-up, is used for that device in Device Health: one of Church Drive's own icons (`cd:`) as well as a brand icon (`phu:`), which was all it read before. Which prefixes count is in the shared rules (`entity_icon_prefixes`).

## 2.1.0

- Device Health shows each device's overall health score (0 to 100: a weighted average of its battery, filter, signal and how recently it was heard, held down by the weakest) instead of the battery percentage: on the Home card, and in the list with the score top right, a wheel round the device's icon and a short bar for each reading. The numbers come from the house's shared rules, so the website shows the same scores.

## 2.0.3

- "Jarvis" is gone from the app: the assistant answers to Clive (and the house's own name), and the what's-new note about his rename no longer says he can still be woken with "Hey Jarvis". The two old what's-new entries that still carried his old name (on your watch, and the bottom bar) are gone. Nothing else changes.

## 2.0.2

- The status pill says **Refreshing** instead of Updating when the page or screen you are on is reloading, so it is not mistaken for a Home Assistant update. Nothing else changes.

## 2.0.1

- Clive's devices on the Admin Home now refreshes every minute, so phones heard since the screen opened no longer show red "Not heard".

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

- **Cards in new colours.** Tasks is a neutral card with each list's pill in its own stronger colour (the shared list teal-blue); Coming up and Clive's devices wear Clive's three colours, each pill in its own colour; Device health and Updates and backups are neutral with the ring, icons and figures on a green to red scale, and View details is a plain neutral button. Clive Admin shows every kind of Clive device (phone, tablet, watch, satellite, wall panel) with its own icon.
- **Brand icons keep drawing.** The Custom brand icons pack changed to a loader plus chunk files; the apps now read both formats, and a light row takes the icon the dashboard sets for it (Jamie, 2026-12-12).

## 1.16.0

- No change for Admin (shared code only).

## 1.15.0

- No change for Admin (shared code only).

## 1.14.0

- No change for Admin (shared code only).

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

- No change (version moves with the apps).

## 1.5.2

- No change (version moves with the apps); the Panels page lives in the Satellites app.

## 1.5.1

- No change (version moves with the apps).

## 1.5.0

- No change (version moves with the apps).

## 1.4.1

- No change (version moves with the apps).

## 1.4.0

- Coming up card on Home: Clive's actions for the next day and this phone's timers and alarms. A blind's card shows Next action and the next 24 hours as full-width pills (More opens the blind's page). Timers and alarms: ask Clive on the phone; they ring from the phone itself, with or without the house, and the Upcoming page lists them with where each is set. Needs Home Assistant 1.4.0 for the shared list.

## 1.3.0

- The Panels page moved to the Satellites app (Panels tab). The House PIN page stays here.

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

- **House PIN reminder.** The House PIN page shows the current PIN as dots, with a button at the side to show it for 15 seconds (screenshots are blocked while it shows). It is behind the same fingerprint / face / screen lock. Any administrator's phone can show it: Home Assistant holds the PIN only encrypted, and gives the key to administrators only. A PIN set before this update has no reminder until you set it again. Needs the 0.225.0 integration and `input_text.house_pin_reminder`.

## 0.224.0

- The **House PIN** page is behind the phone's own check: fingerprint or face, or the screen lock. Needed to open the page and again to save a new PIN, and it locks again when the app goes to the background. A phone with no screen lock set can't open it.

## 0.223.0

- New **House PIN** page in the account panel (administrators only): set or change the 6 digit PIN the entrance panel asks for. Only a PBKDF2 hash is written to Home Assistant, never the PIN.
- New **Panels** page in the account panel (administrators only): add the entrance panel, pair it with the 6 digits it shows, see whether it is paired and connected, reset or remove it. Needs the 0.222.0 integration.

## 0.222.0

- No change to this app.

## 0.221.1

- No change to this app (shared code).

## 0.221.0

- No change to this app (shared code).

## 0.220.0

- No change to this app (shared code).

## 0.219.1

- Fix: the to-do card on Home is a fixed height (room for three rows), so nothing below it jumps whether it shows no task, one, two or three.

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

- Shared code updated; nothing changes in this app.

## 0.211.0

- Shared code updated (steps lists and projects get their own page, steps are orchid in the top box).

## 0.210.5

- No change to this app.

## 0.210.4

- No change to this app.

## 0.210.3

- The top box on Home (in the phone app, Clive Admin and the To-Do app) now includes the Cleaning list: a chore for you, or for everyone, shows there when it is due (or overdue), with a tick, like the other lists. A repeating chore still waits until it is due within 2 days.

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

- The house is checked against its schedules on the hour (1am, 2am and so on), and the account panel has a **Check the house now** row for an extra check by hand. It shows when the last check ran and what it put right or left alone.

## 0.204.0

- Pull down also asks the house to re-check its devices and sweep the automatic to-do tasks, so a "Check ... (not responding)" task for a device that is back clears at once and not at the next quarter-hour sweep. A repeat pull within 20 seconds does nothing.

## 0.203.3

- No change in this app.

## 0.203.2

- No change in this app.

## 0.203.1

- Heating page in the account panel: who can turn the heating off (tap a name to hide or allow the Off button; administrators always can) and the reasons people gave when they changed it by hand.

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

- Brightness tuning in a sensor's editor: "Dark is below" is a bar slider with the room's live brightness behind it and a "Use this reading" button.

## 0.200.3

- No change in this app.

## 0.200.2

- The Scene Manager's rows have the scene's button on the right (its colours with its icon on them, the height of the row).
- Pick a scene's icon and the icon's colour (Automatic, White, Black); built-in scenes open a Scene look page for just those.

## 0.200.1

- New **Scene Manager** in the side panel: every scene in the library, make and change your own (name, colours, a default brightness bar, animated), delete them.

## 0.200.0

- The Manager has an Approvals section: which controls need an Admin's approval when a person is away, and how long a request lasts.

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

- The to-do highlights use the house's own icons by list (person, group, cart, checklist).

## 0.193.1

- **The to-do highlights no longer stay on Loading...** after a Home Assistant restart, and their icons are the right ones.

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

The Tasks card no longer lists a website edit waiting as a separate line: it is now a real task on your own list, so it is in the main app and the To-Do app too.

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

- **Tasks match the other apps.** The Tasks card on Home shows your own tasks, the shared list and the house's jobs for you, as the Church Drive app does (it showed only the house's jobs). The To-do button and each task open Church Drive To-Do, on that task; if the To-Do app isn't installed it opens the Manager as before.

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

- No changes for the Admin app in this release.

## 0.181.5

- No changes for the Admin app in this release.

## 0.181.4

- No changes for the Admin app in this release.

## 0.181.3

- No changes for the Admin app in this release.

## 0.181.2

- No changes for the Admin app in this release.

## 0.181.1

- No changes for the Admin app in this release.

## 0.181.0

- No changes for the Admin app in this release.

## 0.180.0

- No changes for the Admin app in this release.

## 0.179.0

- No changes for the Admin app in this release.

## 0.178.0

- No changes for the Admin app in this release.

## 0.177.0

- No changes for the Admin app in this release.

## 0.176.0

- No changes for the Admin app in this release.

## 0.175.1

- No changes for the Admin app in this release.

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

- Device health (Home, and the Device health page) no longer lists cars, and leaves out any device labelled "Hide from Device health" in Home Assistant, so a Ring camera that Home Assistant has twice is listed once.

## 0.160.0

- No change you will notice.

## 0.159.0

- The sidebar is shut again when you come back to the app from another one, and swiping from left to right closes it (or goes back a page), as swiping the other way opens it.
- On Home, a card no longer opens a page when you tap it. A heading with a page is the link: House and Security opens the Church Drive app's Security page, and Energy Summary (Energy now has its own heading) opens Energy. Device health and Updates and backups have a View details button instead. The Tasks block's To-do button is its way in.

## 0.158.2

- On Home, Clive's section shows his own mark instead of the notification bubble, and the section and his devices card are in his purple.

## 0.158.1

- Fixed: the Home page could go blank for a moment while the app reconnected or refreshed. The last page now stays on screen, and a first load says it is loading.
- The House, Clive and System headings on Home are the phone app's section headings: an icon and a larger title in the section's colour.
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

- Home has three titles over its cards: House (Security, Who's home, Energy), Clive (his devices) and System (Device health, Updates and backups), under Tasks.

## 0.154.0

- Clive Admin's TVs and speakers list follows the same rule (administrators see all).

## 0.153.1

- Device health no longer lists a PC or TV that is switched off as "Not responding": a device that is only a media player is unavailable whenever it is off, which is not a fault.
- The Internet line on Devices and Home says "Data not available" when the router's sensor cannot be read, instead of "Down".

## 0.153.0

- The Home page has a new layout, on the Church Drive app's card grid: a Tasks block at the top (the house's jobs for you and the edits waiting on the website), then Security, Device health (its colour follows the worst device), Who's home, Energy, Clive's devices, and Updates and backups. Each card folds to a short strip and opens to its details; tapping a card opens its page.
- Who's home moved from the Manager page to Home, and no longer folds.
- Energy on Home shows today's cost, the rate, when the cheap rate runs, yesterday, and the last seven days with a bar for the split between electricity and gas.

## 0.152.0

- Fixed: Notifications, People, Camera links and Watch in the side panel were blank and said they couldn't be read from the house. The side panel had no line to the house; it has now, so each page shows the same cards and controls as the Church Drive app.
- Manager, Automatic to-dos: each person's own list, the shared list and the jobs from the house are now in Clive Admin, with ticking off, adding and editing tasks, as in the Church Drive app. They showed nothing before.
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

## 0.149.0

- The Activity list is redrawn like the Manager website: a row per change coloured by what was done, what happened on top, the time and context below, and who did it in a pill on the right. A new **Devices not answering** filter lists devices that stopped responding.

## 0.148.0

- No change to this app (version moves with the rest of the house).

## 0.147.1

- The "Device health" heading on Home no longer turns into one letter per line when its summary text is long; the summary wraps beside it instead.

## 0.147.0

- Manager is now a page on the bottom bar, in place of Health. It shows every section in a panel that folds away (To-do settings, Who's home, Automatic to-dos, which shows the jobs the house made).
- Device health, Notifications and Watch moved to the side panel, each as its own page (the Home page's Device health card opens it).
- Camera links and People are their own pages in the side panel. Alarm lights is not in the app: it stays on the Manager website and in Home Assistant.
- "When to make a house job" and other settings numbers now say what they count: 30 %, 24 hours, 60 mins.
- The automatic to-dos ("From the house") are sorted: Everyone's first, then each person's under their own name, each by urgency (safety alarms, devices not responding, batteries, the vacuum, filters and parts, then updates).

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

- Devices: a new page on the bottom bar (and a card on Home) with the TVs and speakers (power, play and pause, volume, the remote) and how the house's systems are (internet, remote access, backups, updates), as in the Church Drive app.
- The Manager no longer lists People, Locations or Icons: People stays on the Manager website, and Locations and Icons are not needed in the app for now.

## 0.136.0

- Manager: Who's home, Watch settings and the Device health list are in Clive Admin now. The sections it still cannot draw (People, Alarm lights, the automatic to-dos) say they are on the Manager website and tapping opens it.

## 0.135.0

- The "A newer version of Clive Admin is ready" banner (with its Update button) now shows on every page, as in the other apps; it was missing on the Health tab.
- Clive Admin has the same status pill as the Church Drive app at the top of the page: "Connecting", "Updating", "No connection" (tap to try again) and "Home Assistant restarting". Pull down on any page to refresh the connection. The pill at the top of the page shows it: "Pull to refresh", "Release to refresh", "Updating" and then "Up to date". 

## 0.134.0

- No change (this release adds the cards, icons and layouts editors to the Manager website and Home Assistant).

## 0.133.0

- The Energy page is the same as the Church Drive app's: the header lines (cheap or peak now, live use, today so far), then Octopus Electricity, Octopus Gas, Last 7 days, Car charging and Octoplus in that order, each with its icon, colour and summary, read from the house's dashboard.
- The Octopus Energy logo shows beside Octopus Electricity and Octopus Gas.

## 0.132.0

- The bottom bar is now Home, Health, Energy and Activity, so Device health and Energy are one tap away; Home keeps a card for each.
- Colour palettes moved to the side panel (swipe left, or the person's button), under Open Church Drive.
- Manager, in the side panel: the Manager's sections as the house's Manager dashboard lists them. Notifications, Locations, Camera links, Icons, the To-do settings and the house jobs are in Clive Admin now; People, Who's home, Device health list, Alarm lights, Watch and the automatic to-dos say they are still in the Church Drive app and open it. Nothing is removed from the Church Drive app yet.

## 0.131.0

- The launcher icon's shield is smaller and centred, so it no longer looks oversized next to the other Clive apps.

## 0.130.0

- Activity log: what people and the assistant did, and who came and went, as in the phone app (it is in both apps).
- Device health: batteries, filters and devices that stopped answering, from a card on Home.
- Energy: electricity and the cheap times, the last seven days, gas and Octoplus, from a card on Home.
- Home now has a card for each; the bottom bar is Home, Activity and Colours.

## 0.129.0

- The Google Play version uses the Church Drive app's sign-in when it is on the phone and signed in (the phone app now trusts this app's Play signing certificate), so it no longer asks to sign in.
- Its own logo and splash: the house's shield with Clive's mark cut out of its middle. On the splash Clive's two squares turn into the shield and its cut-out, then the second square pops in. The launcher icon, the sign-in screen and About use it too.

## 0.128.0

- The first version of Clive Admin, the app for the house's administrators.
- Signs in with the Home Assistant login, or uses the Church Drive app's sign-in if it is on the phone and signed in. Anyone who is not an administrator is told so.
- Laid out like the other Church Drive apps: a title bar with the person's button, Home and Colours along the bottom, tinted cards with the Clive glow, and the account panel sliding in from the right (from the person's button or a swipe left) with Open Church Drive, About and Sign out.
- Colour palettes, view only: each palette is a card in its own colours with its five colours named under it, and the ones changed in Home Assistant are marked. Palettes are changed on the website.
- About (in the account panel): the version and build, where updates come from, and this app's signing certificate (SHA-256) with a Copy button, so it can be added to the trusted list for the Church Drive app's shared sign-in.
- Placeholder logo and splash until Clive Admin's own are chosen.
- Manager, Energy and Device Health are still in the Church Drive phone app; they move here one at a time once this app is proven.
