# Church Drive Android: changes by version

The version is set in `version.properties` and shown in the app (top bar for administrators, and Account > About). Each CI build
also has a build number, shown beside it. The first build of each version is kept as its own release, `android-v<version>`,
with the APK, so there is a record of what shipped. Newest first.

## 2.21.0

- An off TV now offers its sources for a quick turn-on by itself. The house keeps each TV's input list and its own names for the inputs (HDMI1 is "XBOX") whenever the TV is on, so an off TV shows them all, not only ones linked in TV setup. Tapping one starts its Xbox or Google TV (told by the name), or turns the TV on and picks that input.

## 2.20.0

- Music Assistant's copies of the house's devices no longer crowd the Media page: a copy of a TV or the Xbox in the same room is folded into that device (its card says "Playing · Music Assistant" while the copy plays), and the TV's built-in receiver that Music Assistant calls "Bedroom" is folded into its TV.
- A player that is in no room is left out of the Media page (unless the card's settings name it). What is left over, speakers only Music Assistant knows, sits in a Speakers card, with unavailable ones folded into one row.

## 2.19.0

- A TV that is off now shows its inputs on the card itself (the Xbox, Google TV and anything else linked in TV setup), not only once the card is opened. One tap starts the device and the TV follows.
- While an input or the Xbox is turning on, the card says "Turning on…" and the tapped tile, or the Xbox power button, glows softly in its own colour with two tones drifting round it, until Home Assistant reports it on.

## 2.18.2

- The Xbox card's power button now goes through the console's own remote (the one the TV's Sources tiles use), so it turns the Xbox on and off.
- A TV that keeps saying it is on plain "TV" while its Xbox is on is shown on the Xbox: "On Xbox", the Xbox tile lit and the Xbox keys. A TV that reports a real HDMI input is still trusted.

## 2.18.1

- A car card button now shows Sending, Done, Failed or No answer.
- Removed the car's alarm row, which wrongly said "Sounding" when the alarm was only set.

## 2.18.0

- Each car has its own card under Car charging, collapsed to start with. Press and hold it to choose what it shows.
- Astra: preconditioning, lock, lights, horn, slide to unlock, doors, boot, alarm, last trip and 12 V battery.
- VW ID.5: charge target and ready-by time.

## 2.17.5

- A slider now sets the light it is showing: after using it on one light, moving to another light's slider no longer changed the first light instead.
- A slider keeps the level you set until the light reaches it, so it no longer jumps back to the old level and then forward again.

## 2.17.4

- On an LG TV the app that is open is now shown as selected in the Apps row and the remote. Before, one that the TV names by a package (BBC iPlayer) was missed.

## 2.17.3

- A ringing alarm or timer now stops when you swipe its notification away. Before, on newer Android the sound carried on with nothing left to stop it.

## 2.17.2

On a TV that runs its own apps (YouTube, Netflix on a Hisense), the TV tile in Sources now shows as the current source instead of nothing being picked.


## 2.17.1

The Xbox has its own card: the Xbox logo instead of the cast icon, on the app's grey, turning Xbox green with a green power button while it is on.


## 2.17.0

A TV that is off now lists the inputs that have a device linked to them (an Xbox, a Google TV streamer). Tap one and that device is powered on, which wakes the TV through HDMI-CEC. If the TV has not woken about six seconds later, the card turns it on and picks that input itself.


## 2.16.4

The TV card no longer shows the TV's apps (YouTube, Netflix and so on) while the TV is on the Xbox. They come back on any other input.


## 2.16.3

The Xbox remote now works when the Xbox in Home Assistant is named XSX or XSS (as the Xbox integration names a Series X or S), not only "Xbox".


## 2.16.2

A timer you cancelled could still ring. If you added a minute and then cancelled before the phone had told the house, the house kept its older copy and the phone copied it back, so it rang at the old time. Cancel is now always sent to the house, and sent again if the change was still on its way when you cancelled.

## 2.16.1

Timers that Clive sets for your phone (typed or spoken in his chat) are now on the phone as soon as the Coming up card shows them. Before, Cancel took the timer off the card but the phone still rang it, and there was no Add a minute button, because the timer was only the house's copy. Now Cancel stops it from ringing, and a timer opens with Add a minute and Cancel.

## 2.16.0

Timers on the Coming up card have a new design, as signed off in the mock-up. One timer is a half-height card: a ring that empties with the time inside, its name and its length. Tap it and it opens to Add a minute and Cancel (the arrow turns from V to ^). With two or more timers, each is a one-line pill with a small ring; tap one to open it. When a timer runs out it shows a solid "Time's up" card with Stop and 1 minute until you stop it.

## 2.15.5

A timer that has run out no longer sits on the Coming up card as "0:00 left". Cancel timer (and Cancel alarm) now takes the row off the card at once, and a timer or alarm you cancel on this phone is no longer brought back by the house's list before the house has heard about the cancel.

## 2.15.4

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.15.3

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.15.2

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.15.1

Opening a project, steps list or shopping list no longer gets stuck on "Couldn't read the shopping lists" if the line to the house drops for a moment: the page tries again every few seconds, and says it can't reach the house while the line is down.

## 2.15.0

Timers and alarms now behave like the Clock app's. A running timer has a countdown in your notifications with +1 min and Cancel, and on Android 16 the time left shows beside the clock. A finished timer or an alarm rings until you press Stop (or for ten minutes), with +1 min for a timer and Snooze 10 min for an alarm. Adding a minute to a timer or changing an alarm's time is no longer undone at the next sync with the house.

## 2.14.2

Timers asked for after "Hey Clive" now work. Home Assistant's own timer handler was answering first and saying timers are not supported on this device; the phone now sets the timer itself, as it does for a typed one, and it shows on Coming up.

## 2.14.1

The TV card now trusts the streamer: when the Google TV is in use, the card shows the TV on and on the Google TV even while the TV itself says Off or is still on the channel input. The TV settings from the Admin app (input names and devices) are read again each time the Media page opens and the app comes back to the front, so a change shows in the main app without restarting it.

## 2.14.0

Cards that open and close now slide to their new height, and a card that changes layout (the alarm, climate, Gregg, cars, charger and Security page cards) fades the new layout in. In Tasks, the Done and in-the-basket rows show an eye (to show the list) and an eye with a line through it (to hide it) in place of an arrow.

## 2.13.5

The card arrow now moves (V to ^) on every card, including the ones that redraw themselves when they open and close (the alarm, climate, Gregg, cars, charger and the Security page cards). Before, it jumped.

## 2.13.4

The Time left pill on the Parts card no longer overlaps the card's arrow.

## 2.13.3

Every card that opens and closes now has the same arrow in the same place: the top-right corner of the card. It morphs from a V to a ^ as the card opens, with no circle or ripple, and only the arrow opens the card.

## 2.13.2

- Shared code: the TV setup now lives in the card and lists the apps a TV has installed (Admin app).

## 2.13.1

- Shared code fix for the TV setup's pick lists (no change on screen here).

## 2.13.0

- **The Media card uses each TV's setup.** Input names, icons, hidden inputs, the quick apps and the joined streamer come from the TV's setup in the Admin app (an older house keeps what the TV says).

## 2.12.6

- Nothing changes on screen: shared code for the room panel pages.

## 2.12.5

- **TV remote and card fixes.** The open TV card shows only the volume slider (the level box above it mutes). The remote now follows what the Google TV is playing: the play key shows pause while a video plays, there is a timeline you can drag, and the title and channel show above it. The round keys beside the direction pad sit at the edges of the card with even gaps. The inputs leave out AV, TV opens the VIDAA home page, the apps are one row without Subtitles, and Disney+ shows its logo.

## 2.12.4

- **A TV and the streamer plugged into it are one card.** The Master bedroom's Hisense TV and its Google TV now share a card: power, volume and inputs come from the TV, and what's playing, the apps and the remote keys from the Google TV while it's on screen (a Xbox input shows the Xbox keys). Inputs use the names set on the TV. Each TV card also has the expand arrow like the other cards.

## 2.12.3

- Nothing changes on screen: shared code for the new Satellites app.

## 2.12.2

- Nothing changes on screen for most people: shared code for the new room panel and board icons.

## 2.12.1

- **Add a room panel** by typing the code on its screen, then choosing its room and colour (Panels tab). Needs Home Assistant 1.55.0.

## 2.12.0

- Each TV has its own card in Media: power, volume down and up, the volume (tap to mute) and a Remote button; open it for the volume slider, apps, inputs and the TV lift. The new TV remote is built from blocks that follow the TV: Back, Home and four keys by the direction pad, apps, a timeline with skip keys that follow the playing app, colour keys and number pad on a TV channel, and a keyboard and microphone to type on the TV. TVs are violet.

## 2.11.6

- Sliders no longer have the white handle. The fill alone shows the level, and its end turns lighter while you drag. The light Colour temperature bar shades the part past your setting instead.

## 2.11.5

- Calendar events from Clive's tasks carry the task, ready for the Tasks app to tick or open it. Nothing changes on screen in this app.

## 2.11.4

- Only administrators can change a thermostat's heating range. The two numbers are now "Target" and "Upper limit"; everyone else sees them greyed out with "Only administrators can change this." The line above them now reads "Lower limit 17°. Heats below it."

## 2.11.3

- If the app stopped abnormally last time (a crash, a crash in native code, not responding, killed, or failed to start), it now says so on a plain screen (the error, with Copy) before starting anything else, for everyone and even when the crash is on the splash screen. "Try the app again" carries on as normal. Before, the report only showed to administrators once the app had finished starting, so a crash on start could never be read.

## 2.11.2

- Calendar events now carry the repeating series they belong to (no visible change here; the Tasks app uses it).

## 2.11.1

- Shared update: the Calendar's category list and event fields (the same change as the Tasks app 2.11.0).

## 2.11.0

- **Inputs and apps on the media panel.** Source opens a pop-up window: a TV's inputs (HDMI 1, Live TV) first, a line, then its apps. Press and hold a source (a renamed HDMI input like Apple TV) to move it between the two; the house remembers, so every phone agrees. Needs Home Assistant 1.48.0 to remember moves (names alone work without).

## 2.10.1

- **The source drop-down on the media panel is now as wide as the box it opens from.**

## 2.10.0

- **House connection and Battery use in Settings:** administrators see a new **House connection** row (a coloured dot and a plain sentence: connected and listening since a time, connected but the house refused the push channel and why, not connected, or signed out); tap it to connect again. **Battery use** now says whether it is **Unrestricted** or **Restricted**. This shows why a phone cannot be asked for its location.

## 2.9.0

- **Media panel:** the TV and speaker panel opens at the top of the screen, so the remote is always on screen. **Source** is a drop-down with a name and icon for each source. **Back** and **Home** are icon buttons at the top left and right of the direction pad. The **volume** shows its level, the speaker icon follows the level (and a crossed-out speaker when muted, a speaker with an X at nothing), and tapping it mutes.

## 2.8.1

- Shared code update: a car's make is looked up safely, so a failure reading the served logo list can no longer close the app (fixes a crash on the Energy page in Admin).

## 2.8.0

- **A better Media panel.** Pressing a TV or speaker shows what is playing (the picture, the title and what it is from; for a Google TV, the app that is open, named properly), a position bar to move along where the player allows it, big play/pause with previous and next, volume with mute (a slider, or Quieter and Louder for a TV that only steps), and the remote folded under its own heading with a round direction pad, OK, Back and Home.
- **Personal devices.** A laptop or PC that shows up as a media player no longer appears in Media. An administrator presses and holds a TV or speaker and chooses Personal device / computer.

## 2.7.1

- **TVs and other restricted devices no longer vanish after a restart.** The app keeps who is signed in on the phone, so the Media page (and blinds) stay in place while the house is still answering.

## 2.7.0

- **Home needs the home Wi-Fi too.** The app tells the house whether the phone is on the home Wi-Fi beside each position and the moment it joins or leaves a network; the house shows *Unknown · not on Wi-Fi* when the location says Home but the Wi-Fi doesn't (needs HA 1.44.0). Who's-home rows keep their *since* time through a Home Assistant restart.

## 2.6.3

- **The Lights page's Automations cards no longer go missing while the house answers.** The Automations title, Light routines and Sensor actions are remembered from the last time and shown at once (a "Loading…" card stands in until the first ever answer); the live answer replaces them. They used to wait for the house to say you are an administrator and then to answer each list, so on a slow load the whole panel could be absent.

## 2.6.2

- Calendar events carry who was invited, and calendar accounts say whether they are the house's (shared code, used by Tasks). Nothing changes on screen.

## 2.6.1

- **Four more avatars:** Missile Toad, Spark, Robot and Ghost join the premade pictures on the Personalisation page (sixteen now). Needs HA 1.41.1 to be chosen.

## 2.6.0

- **Personalisation (was Background).** The page now also holds your profile picture: twelve premade avatars drawn in your own five colours (four cats, six home, two gaming), a photo from your phone, or just your initial. It shows in the round profile button and the sidebar card. The design tiles show the chosen design as a soft wash with a clearer pattern. Needs HA 1.41.0 (older houses keep the initial).
- **My colour is your colour.** The colour bar and wash used the wrong person key, so everyone got the same teal; fixed.
- **Backgrounds no longer go missing.** The design and your setting are kept and replayed to pages that open late, the design download retries, and everything refreshes when the app comes back to the front.

## 2.5.10

- **Air purifier mode stays lit.** When the purifier is on but reports no mode for a long time, the card lights the last mode it reported or was given (the house remembers it), instead of no button. Needs HA 1.40.0.

## 2.5.9

- **Home Manager notices** carry Clive Admin's shield as their icon. Needs HA 1.39.0 to receive them.

## 2.5.8

- **Page titles in regular weight.** The title in the top bar (Lights, Climate, Hello Jamie...) is no longer all bold.

## 2.5.7

- **Updates download in the background.** Tapping Update on a Play update now downloads it while you carry on (a blue "Downloading update..." card), then a pop-up says "Update complete, press to relaunch app" with only a Relaunch button. A required update still uses Play's full-screen update; if Play refuses a background update the app falls back to that, then to the Play page.

## 2.5.6

- **Task notices come from Clive Tasks.** Notices about tasks, bins, shopping and calendar events are labelled "Clive Tasks" in the Tasks colour, and a tap (or a Link button) always opens the Tasks app on that task, the Shopping tab or the Calendar tab, unless it is not installed or "open the To-Do app" is off. Needs Tasks 2.6.3.

## 2.5.5

- Shared calendar code learned about bin days (no change you can see here).

## 2.5.4

- Shared calendar code learned about the Clive calendar (no change you can see here). Needs HA 1.36.0 for the Tasks app feature.

## 2.5.3

- **Back.** Back on a main page now goes to Home (then asks before leaving), not to the page you looked at before.

## 2.5.2

- A section's long summary wraps in a narrow pill so it cannot squeeze the title (the Manager's "Approvals").

## 2.5.1

- **Top bar icons.** The icon moves to the left of the title and follows the title colour (it was black in dark mode). Each page shows its own icon, Home the app icon. Every page title is bold.

## 2.5.0

- **Background walkthrough.** The first open after the update shows a short walkthrough (design, colour, opacity, All set) as a sheet over the real page, with Skip on every step. Shown once per person (kept in the house; needs Home Assistant 1.35.0).

## 2.4.1

The top bar is now the same acrylic as the bottom bar (the page blurs behind it through a 70% tint, with a faint line under it) and the page scrolls under it. "Clive" and your name are in bold in the title, and the app's icon sits to the right of it.

## 2.4.0

The top bar is now the slim one with its scrolled colour on every screen (it started tall and black before a scroll).

Background: the design's opacity is a level from 1 to 10 (10 is 5%, 1 is 0.5%), and App colours follow each page's own tone and live state (Lights amber, Security and Home the alarm, Climate heating or cooling). Needs Home Assistant 1.34.0 for the opacity levels.

## 2.3.1

Fix: the Background now shows behind the main screens (their base colour hid it).

Back on the first page now asks "Leave?" (Stay or Leave) instead of closing the app, and Back on a page goes to the page you were on before, not straight to the first page.

## 2.3.0

**Background.** A new Background item in the sidebar: pick one of eleven page designs (or Off), where the wash of colour comes from (App colours, My colour, a sample) and how strong each is. It is kept in the house against you, so it follows you into the other apps and the dashboard. Needs Home Assistant 1.33.0; off until chosen.

## 2.2.3

- The shared Calendar code changed (a Tasks setting on each calendar, thirty colours); nothing else changes in this app.

## 2.2.2

- The shared parts changed (the Calendar page in the Tasks app, its lime colour and the calendar tasks on the Home highlights); nothing else changes in this app.

## 2.2.1

- The Climate card opens complete: the Off button (for the people who may have it) and the temperature graph are there at once when the app opens, from what the phone kept last time, and the live answer replaces them within moments. Before, Off waited for the house every time and the graph was only kept while the app stayed open.

## 2.2.0

- Logos now come from the house. Our own logos (Vauxhall and the others Simple Icons doesn't have) and which make a model name belongs to (the Astra GSe is a Vauxhall) are in a file Home Assistant serves; the app keeps the last copy on the phone and downloads again only when it changes. So a new or changed logo needs no app update any more. The built-in copy stays as the fallback.

## 2.1.4

- A car named by its model alone (the Astra GSe) now shows its maker's logo, the new Vauxhall badge, in the Cars card and on the car answer card. Before, "Astra" matched another brand's logo.

## 2.1.3

- The Vauxhall logo is the new badge (the circle with the griffin, no lettering), drawn as one of Clive's own logos so it replaces the older one. In the Cars card the car logo now fills the whole circle it sits in instead of a small icon inside it, and the car answer card shows the new badge at its full size.

## 2.1.2

- Device Health: each group (Needs attention, All fine) now runs from the lowest health score to the highest, and the small icons beside a reading (battery, filter, signal, heard) take the colour of that reading's bar instead of grey.

## 2.1.1

- An icon set on a device's entity in Home Assistant, in the Manager's device pop-up, is used for that device in Device Health: one of Church Drive's own icons (`cd:`) as well as a brand icon (`phu:`), which was all it read before. Which prefixes count is in the shared rules (`entity_icon_prefixes`).

## 2.1.0

- Device Health shows each device's overall health score (0 to 100: a weighted average of its battery, filter, signal and how recently it was heard, held down by the weakest) instead of the battery percentage: on the Home card, and in the list with the score top right, a wheel round the device's icon and a short bar for each reading. The numbers come from the house's shared rules, so the website shows the same scores.

## 2.0.4

- Fixed the app closing when you open a thermostat card's Clive settings (also the room range and heating guard pop-ups).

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

- **Cards in new colours.** Tasks is a neutral card with each list's pill in its own stronger colour (the shared list teal-blue); Coming up and Clive's devices wear Clive's three colours, each pill in its own colour; Device health and Updates and backups are neutral with the ring, icons and figures on a green to red scale, and View details is a plain neutral button. Clive Admin shows every kind of Clive device (phone, tablet, watch, satellite, wall panel) with its own icon.
- **Brand icons keep drawing.** The Custom brand icons pack changed to a loader plus chunk files; the apps now read both formats, and a light row takes the icon the dashboard sets for it (Jamie, 2026-12-12).

## 1.16.0

- **Scene card.** When Clive applies a scene (HA 1.15.0 sends it), his logo turns into a bulb, the bulb shrinks to its lit shape, then the rays and the scene's icon on a squircle badge pop in together; the scene's name and its room or zone fade in underneath. An older house shows the usual receipt.
- **Lights and padlock, drawn not crossfaded.** Light on: the ring fills in and shrinks into the lit bulb, then the rays pop out. Light off: the rays go, the glass grows a little and its centre knocks out. Lock and Unlock: the padlock's shackle pops down onto a fixed base or lifts off it (the shorter end slides into the base instead of appearing).

## 1.15.0

- **Shared tasks can be for named people.** On a shared task's Edit page a new **For** drop-down (Everyone by default; tick one or more people) makes it only visible to them (and to whoever made it), and only they are reminded. **Remind me at a place** on the shared list reminds the people it is for. Needs Home Assistant 1.14.0; on an older house the sections stay hidden.

## 1.14.0

- **Disarm before you update.** When the alarm is on and Clive needs an update, the update pop-up now has the alarm card under it (ring, who armed it and when, the countdown, Disarm / Home / Away and who is home) in the pop-up's own grey, so you can disarm the house first instead of waiting on the phone to update. A triggered alarm still shows red. The other apps' update pop-ups are unchanged.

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

The shared shopping code now reads the aisles and remembered products (the aisle choosing itself is in the To-Do app). Clive's log tells you about it.

## 1.7.2

A timer or alarm asked for by voice no longer leaves a second, faded speech bubble from you (the last words Clive was still hearing).

## 1.7.1

A cancelled timer or alarm now stops in Clive's chat: its card turns to Cancelled, and a minute added to a timer moves the card's end.

## 1.7.0

Timers and alarms show in Clive's chat as a card: his logo morphs into a clock (an alarm's "!" pops in), a timer counts down live and turns to Done. Ask "how long is left?" or "what alarms do I have?" to see what is set.

## 1.6.1

- Timers: a request the recogniser runs together ("Minute timer. Set a one minute timer.") is understood.

## 1.6.0

- Satellites: anyone signed in can add, pair, name and give a room to a satellite or panel; everything else stays for administrators.

## 1.5.2

- Satellites: panels are added from the Add tab; the Panels tab only manages existing ones, with clear reasons when the house refuses.

## 1.5.1

- Bins: the black bin is a soft black (it was a pale blue-grey that nearly disappeared on the card).

## 1.5.0

- Coming up is now a permanent card above Security (timers, alarms and things asked of Clive; three single-height rows, "+N more" opens Timers and alarms). Tap a row to add a minute, change a time or cancel.

## 1.4.1

- Timers: "set a 2-minute timer" (with a hyphen) and "timer for two minutes" are understood.

## 1.4.0

- Coming up card on Home: Clive's actions for the next day and this phone's timers and alarms. A blind's card shows Next action and the next 24 hours as full-width pills (More opens the blind's page). Timers and alarms: ask Clive on the phone; they ring from the phone itself, with or without the house, and the Upcoming page lists them with where each is set. Needs Home Assistant 1.4.0 for the shared list.

## 1.3.0

- Satellites: a Panels tab (administrators) to scan a wall panel's QR code and pair it; Clive Admin's Panels page moved there.

## 1.2.2

- About page: separate App, Clive and Home Assistant OS versions; the signing certificate is copied by tapping it and is not shown; the build and repository are only in a Developer info card in Clive Admin.

## 1.2.1

- The Bins card has a bold "Next collection" with its date, each bin as a coloured pill (type on the left, colour on the right), and the later days as pills with larger icon dots.

## 1.2.0

- A notice (that you can close) if this app and the house's Home Assistant versions are too far apart.

## 1.1.1

- Bins are named by type with the colour beside them (General Waste (Black), Recycling Bin (Burgundy), Garden Waste (Green), Food Caddy (Brown)).

## 1.1.0

- Bins are on the Cleaning tab in Blinds sky blue, with new wheelie bin and food caddy icons; the Cleaning tab shows the sparkles and Chores is now "Cleaning Tasks" with the broom.

## 1.0.0

- Version 1.0: feature complete. The apps now have their own version, separate from Home Assistant's. No change to how this app works.

## 0.226.0

- No change to this app (shared code).

## 0.225.0

- Clive Admin: the House PIN page can show the current PIN for 15 seconds (see the Clive Admin changelog). No change to this app.

## 0.224.0

- Clive Admin: the House PIN page is behind the phone's fingerprint, face or screen lock (see the Clive Admin changelog). No change to this app.

## 0.223.0

- No change to this app (shared code).

## 0.222.0

- No change to the phone app. An unknown barcode in Snap to Shop can be photographed instead of typed.

## 0.221.1

- No change to this app (shared code).

## 0.221.0

- No change to this app (the walk-through is in the To-Do app; shared code).

## 0.220.0

- Samsung phones get a new step in the phone set-up ("Keep the app out of Samsung's sleeping apps"). Samsung keeps its own list of apps it puts to sleep, which can stop the phone reporting where you are even with battery use set to Unrestricted. The step opens Samsung's battery screen; you tell the app when you have been through it. Other phones don't see it.
- The house can ask this phone where it is right now (when the alarm is turned off by someone it thinks is away). The phone answers with a fresh position, and says "home" at once if it is on the home Wi-Fi. Nothing shows.

## 0.219.1

- No change to this app (shared code; the fix is in Clive Admin).

## 0.219.0

- The update notice is now an acrylic pop-up over everything that stays until the app is updated: no Later, and neither Back nor a tap outside closes it. The banner on Home and the once-a-day question are gone.
- The to-do card on Home is a fixed height (room for three rows), so nothing below it jumps whether it shows no task, one, two or three.

## 0.218.2

- Fix: the heating's Off button is also left out of the thermostat and heating widgets, the air widget (for a thermostat) and the watch for a person it is hidden from. They now ask the house, as the thermostat card does, and show Off only once it says that person may.
- A person the heating's Off button is hidden from who turns a thermostat off anyway (from the Home Assistant app, say) has it turned back on within seconds and is told why. Home Assistant needs a restart.

## 0.218.1

- Fix: a person the heating's Off button is hidden from could still see it. The thermostat card showed Off until the house had answered whether that person may have it, and if the answer was lost (the house restarting, the line dropping) it never asked again, so Off stayed on show (Ian turned Upstairs off this way). Off now stays hidden until the house says yes, and the card keeps asking until it gets an answer.

## 0.218.0

- No change to this app. A test for Shopping mode clearing when someone leaves the shop.

## 0.217.0

- No change to the phone app. The To-Do app loses the "I'm shopping" button.

## 0.216.0

- **Shopping day reminders.** Thursday and Friday at 6pm everyone is nudged to add to the shopping list, and arriving at a shop opens Shopping mode. Tapping the arrival alert opens the To-Do app straight on Shopping mode.

## 0.215.0

- No change to this app. Shopping list items can now have a pack size.

## 0.214.0

- No change to this app. Snap to Shop gets a settings page on the website, and photos can be kept for 1, 3, 7 or 14 days.

## 0.213.0

- New colours for the Gifts, Clothes, Wish list, Home and DIY, Garden and Pets shopping lists, and new icons for them (person with an outline head, star, paw print, house with a spanner). The To-Do app's Snap sheets show them.

## 0.212.0

- Shared code only (no change to this app's screens); the To-Do app gains Snap to Shop.

## 0.211.1

- Shared code updated (the To-Do app's top card loses its To-do button); nothing changes in this app.

## 0.211.0

- **Steps lists and projects** open on their own page (the main app's Shopping page for them): the next step and a big **Done** (or, for a list in any order, a suggested step and **Another**), a progress bar, and the steps below. A steps list or project can be **In order** or **Any order** (chosen when you make or edit it). Steps are drawn in orchid so they stand apart from your ordinary lists.

## 0.210.5

- No change to this app.

## 0.210.4

- No change to this app.

## 0.210.3

- The top box on Home (in the phone app, Clive Admin and the To-Do app) now includes the Cleaning list: a chore for you, or for everyone, shows there when it is due (or overdue), with a tick, like the other lists. A repeating chore still waits until it is due within 2 days.

## 0.210.2

- No change to this app. The Home Assistant integration no longer puts a fan back on an old setting (see the main changelog).

## 0.210.1

- The **It's off** button now shows only on a not-responding task that says "offline since" (a device that has been offline for a while, such as My Boy Hugo), not on one the device check flagged (the Bedroom Fan or Air Purifier after a restart), which clears itself.

## 0.210.0

- A "Check <device> (not responding)" task in the house jobs now has an **It's off** button. Press it for a device that is simply switched off (My Boy Hugo's battery light): the task goes, and the device stays out of the house jobs until it has been reporting again for more than 2 minutes. If it then stops responding again, a new task is made, so a device never fills the list for good.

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

- Heating guard: turning a thermostat the assistant looks after down, off or to Eco asks first, explains why the heating is idle, that a hand change switches off the smart features that help him learn, and when the house goes on Eco by itself. Change it anyway asks why (Too cold, Too hot, Just checking). The Off button is hidden when an administrator has switched it off for you in Manager.

## 0.202.2

- Cleaning: Gregg comes first after the tasks, with the Heated Airer after him, and the page has Customise this page (order and hide each section). While the airer cools down, its Start tile shows a not-available power icon instead of a clock; admins get a Reset cool-down (two taps) in Plug and safety while it cools down. The Heated Airer card says where tonight stands: waiting for your answer, confirmed (and for how long) or skipped, with Skip, 1, 2 and 3 hour tiles inside the card to change your mind until it starts.

## 0.202.1

- Fix: the Heated Airer's Start at the normal rate now shows its "Normal rate" question (Start anyway or Wait for cheap); it never appeared. The cool-down now only follows a run of 1½ hours or more within 2 hours.

## 0.202.0

- Heated Airer: two cards on the Cleaning page (the control and the plug with its safety), an icon with a ring that is the timer, and the evening, normal-rate and protection pop-ups. Gregg's cards: the dock buttons are on his main card when it is open, the two settings cards are one, and Settings and Parts fold to a one-line summary.

## 0.201.2

- Light cards: the fold arrow is in the top-right corner like the other cards, and everything on the card ends at the same right edge; the brightness bar keeps its width when the card opens.

## 0.201.1

- No change in this app.

## 0.201.0

- Brightness tuning: a sensor's "Dark is below" is a bar slider with the room's live brightness behind it and a "Use this reading" button. A light's card shows the room's brightness as a mini 24-hour histogram under "No motion", which opens into the full graph with the card.

## 0.200.3

- No change in this app.

## 0.200.2

- A scene tile uses the icon and icon colour chosen for it in the Scene Manager.

## 0.200.1

- Scenes are made and changed in the Scene Manager in Clive Admin. A light's settings no longer have a New scene tile or hold-to-edit; a light only chooses which scenes to play, and its brightness bar overrides a scene's.

## 0.200.0

- Approval requests: when you are away and are not an Admin, changing the heating or a fan asks first (an acrylic pop-up), then shows Waiting for approval and the answer. An Admin gets the request as a pop-up (and a notification with Approve and Deny).
- The Manager has an Approvals section (heating, fans and air purifiers, lights, doors and alarm, other devices; how long a request lasts).

## 0.199.6

- No change in this app.

## 0.199.5

- A thermostat's settings, and a room's comfortable range, open as an acrylic pop-up in the middle of the screen, not a sheet from the bottom (no gap where the bar was, nothing to swipe up).
- The words under Clive controlled describe the new rule: the target is brought back when it is above the top of the range.
- Pause after a change goes down to 5 minutes (the house's own limits), in 5-minute steps.

## 0.199.4

- No change in this app.

## 0.199.3

- The sidebar's rows are straight on the acrylic cards again, with no extra box on top.
- The air purifier card holds the last mode it reported (up to ten minutes) and asks it to report again every 30 seconds when it reports none.
- Watch: the car charger's four buttons sit inside the ring, clear of its edge.

## 0.199.2

- No change in this app.

## 0.199.1

- **Watch app:** polish (soft tint instead of outlines, more room, swiping to a page starts at its top, the crown works again, fans and purifiers keep and refresh their mode, the heating is changed only with minus and plus) and less battery use. The phone app is unchanged.

## 0.199.0

- **Choose which scenes show on each light.** A light's Scenes card has a Choose scenes tile with the library to tick; each light keeps its own choice. **Light routines can play a scene:** the Do row is Off, On or Scene.

## 0.198.10

- **Fix:** an animated scene's tile shows a small animation icon in its corner instead of the word "Animated".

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

- **Clive offers the weekly grocery shop.** On the To-Do app's Shopping tab a Clive card offers the usual shopping day, time and shop as a trip (Make a trip, or Not now), and the notification for it has Clive's badge on the cart.

## 0.196.0

- **A proper Shopping tab (To-Do app).** The main shopping list (items by aisle, quantities and notes, Bought or Not available, "not available last time" with Add back, "In the basket"), Clive's suggestions above it, a "Going shopping?" button so the others see who is in the shop, and trips below it that open into the full-page list. The full-page list groups items by aisle and shows quantities and notes.

## 0.195.3

- **Fan speed shows as chosen.** On a fan that reports its speed as a percentage (or only after a preset was used), the speed tile you picked now stays highlighted; before, none looked selected. Also in the widget and on the watch.

## 0.195.2

- No change to the app; "Heating: Manual" now arrives with the plain thermostat icon from the house.

## 0.195.1

- **Gregg's notices show his status.** The picture is his status icon (the disc with the ring) for what he is doing: needs help, heading home, paused, cleaning or finished. Internet down uses the network-off icon.

## 0.195.0

- **Notification icons chosen in Manager.** A notification's icon comes from the house (chosen per kind in the Manager website) and can carry a solid circle badge bottom-right, drawn like the To-Do clock's, or the off slash. New icons: the Octopus logo with a power or pound badge, a globe with the off slash or a link badge, a server with a restore badge, a car with the EV plug, and the To-Do logo with a pin, a ! or its clock. Clive's heating notices show the heating icon with his badge.

## 0.194.2

- **A picture for each notification.** The card shows the area's own icon (safety, security, car, energy, house, person, device health, to-do, shopping) on a transparent ground, light on a dark shade and dark on a light one, in place of the empty space. Clive's keep his logo.

## 0.194.1

- No change in this app; version kept in step with the others.

## 0.194.0

- **Notifications have an icon for their area, not an emoji.** The small icon in the status bar and shade is the house's own: fire alert (safety), shield (security), doorbell, car, bolt (energy), house, person, device health, checklist (to-dos) or cart (shopping). Clive's notices keep his mark; a notice with no area keeps the Manager's.

## 0.193.5

- No change in this app; version kept in step with the others.

## 0.193.4

- No change in this app; version kept in step with the others.

## 0.193.3

- **Animated scenes say so.** A dynamic Hue scene's tile has a small "Animated" tag in its corner.

## 0.193.2

- The to-do highlights on Home use the house's own icons by list (person, group, cart, checklist) in place of the flag.

## 0.193.1

- Shared code: every app reads the full icon set when an icon outside the small built-in set is drawn; a to-do list that cannot be read keeps being asked for until the house answers.

## 0.193.0

- Tapping a to-do notice opens the task in the To-Do app when it is on the phone (and the To-do page when it isn't).

## 0.192.0

- No change in this app.

## 0.191.3

- Every full page (Edit task, Light routines, scene and sensor editors, Notifications and the rest) has the acrylic title bar that the page blurs behind, and Edit task has the coloured ground of its list.

## 0.191.2

- Edit task: the time is picked on the clock (a time tile) instead of typed, and the text boxes are on a faint wash like the rest of the app.

## 0.191.1

- Shared code: a failed request now records why (no line, no answer, or the house's refusal and its words). Nothing changes in this app.

## 0.191.0

- Shared code for the new To-Do pages (the to-do highlights card can be used by the To-Do app; a list can be a project). Nothing changes in this app.

## 0.190.2

No change to this app; it ships with the shared version.

## 0.190.1

- **The countdown says what comes next.** A light a sensor looks after says "Off in 7 s", or "Returning in 7 s" when it will go back to how it was, or "Dimming in 7 s".

## 0.190.0

- **Overnight heating times on the clock.** From and Until are picked on the clock, with the Earlier and Later buttons gone.
- **Hue effects.** A Hue light's details page has an Effect section: candle, fire, prism and the other effects the light offers, and None to stop one.
- **Sunset in the routine editor.** A light routine can happen at sunset or sunrise (at, or 15 to 120 minutes before or after) as well as at a clock time. A routine that plays a scene or theme (made from the house) is kept as it is when you open and save it.
No change you will see in this app beyond tasks: a website edit waiting ("Colours edit waiting") is now a task on the administrator's own list, so it shows here.

## 0.189.0

- **A receipt card for commands the house handles itself.** "Turn on the kitchen lights" is answered instantly by the house's own rules, which gave no card. The phone now makes the receipt (the device, what was done, the moving bulb, fan or blind) from what the house reports it did. Commands that go through Clive keep his own card.
- **Activity log without the sensor lines.** The phone's Activity log keeps to people, Clive, coming and going, overruled settings and devices that stopped answering. The sensor actions' own lines (a light switched on or put back by a sensor) are in Home Assistant's log and on the website, and the Sensor actions filter is gone from the phone.

## 0.188.2

- **Single-light cards show the light's colour.** A card for one light (the Front Garden's front light) now tints its pill and brightness bar with that light's colour, as a room card does. It had only shown the colour on its details page.

## 0.188.1

No change to this app. In the house, a light routine now waits for a sensor action to finish with the light.

## 0.188.0

No change to this app. In the house, a light routine can now follow sunrise or sunset and play a scene or theme (set from the house for now).

## 0.187.1

No change to this app. In the house, a sensor's light no longer misses the next person just after it went off.

## 0.187.0

No change to this app. In the house, Clive now sends plain commands to a faster model.

## 0.186.3

No change to this app. Clive's done card now goes out with the action instead of after it (a change to his instructions and the show-card script in the house).

## 0.186.2

No change you will see in this app; Clive Admin's Home now shows the same tasks as this app and opens the To-Do app.

## 0.186.1

- **No more "needs updating" box after a restart.** After Home Assistant restarts, the app no longer says Church Drive needs updating to 0.39.0. The quiet check for waiting tasks stays silent when the house isn't ready, and a task sent from text or voice waits up to a minute for Church Drive to load before giving up. The pill at the top keeps saying Home Assistant is restarting until Church Drive itself has loaded, not only until the entities are back (the cards no longer sit on "Loading…" with no pill). The Front Garden card now shows the Front sensor's presence line and countdown: a card for one light takes the presence of the Hue room made only of that light.

## 0.186.0

- **Dim before it goes off.** A sensor action that switches lights off now dims them to half at the middle of the countdown, as a warning, then switches them off at the end. There is a switch for it on each action (on by default), under "After".

## 0.185.0

- **Sensor action editor and themed pickers.** The sensor action editor is rebuilt as a card for each area that you can fold (Sensors, When someone is there, When the room is empty, Only when, Sensor settings), in the app's grey acrylic instead of the bright light colour, with the right icons on its buttons. Scenes and themes are chosen from their coloured tiles, a time slot shows a bar in its scene's colour, and the switches take the app's colours. Pickers are themed to the app: the role and choice dialogs, a clock dialog for times (also on routines and one-off actions) and a new length-of-time picker for \"After\", which takes any time from 1 second to 60 minutes, with quick choices. The house now accepts a countdown as short as 1 second (it was 10). The last of the old grey Android pickers are now the app's own: the Activity filters and date range (a date dialog, then the clock), the Manager's choice lists and times, and the date picker on one-off actions.

## 0.184.2

- **Fan off card.** A fan that Clive turns off ends its card on the crossed-out fan, as a light goes out. A sensor action can now go back to how the lights were when someone came in (the new Go back choice for when the room is empty): the house notes each light and the Hue scene its room or zone was showing, and puts it back after the countdown, so a front light returns to its night scene.

## 0.184.1

- **Presence on room cards.** A room's card and page show the presence line and countdown bar for a sensor that looks after a light or zone inside the room (the landings' Main zone, say), not only the room's own light. A motion sensor counts down from the last movement it saw. A room card's pill and slider take the colour most of the room's lights on show (not only a light called ceiling), as the details page does. Brightness sliders on the room cards now snap like the light's own page (1%, then 5% steps), and 1% is available on both. The built-in Nightlight scene is now 5% (it was 1%), and a scene you make can go down to 1% or 5% in the editor for a night light. Sensor time slots always cover the whole day like the Hue app: changing when one ends changes when the next begins, and times are picked on the clock (also for a routine's and a one-off's time, and a sensor's "between set times"). The activity log lists what a sensor action does ("Cloakroom sensor: switched on Cloakroom Down Light with late glow", "switched off"), with its own Sensor actions filter in the app and the website, no longer lists the thirteen ring segments of a Govee fitting, and shows a scene or theme you apply as one line instead of two. A motion detector (the Hue ones) says "Motion detected" and "No motion" where a presence sensor (the FP300) says "Someone's in" and "Nobody in".

## 0.184.0

- **Sensor groups and a standard picker.** Sensors can be grouped: one sensor action can list several sensors (the two Hue landing sensors, say). Someone seen by any of them counts as someone there, the lights go off after all have seen nobody, and the daylight check uses the brightest light reading of the group. Add sensors to a group from the sensor's page, and a group shows as one card. Drop-downs (a light's role, the cleaning settings) now open Android's standard picker in the middle of the screen with large rows.

## 0.183.3

- **Cloakroom shows off when it is off.** Fix: the Cloakroom card's colour and the floor's "rooms on" count follow the Govee light's own state, not the room group's (which keeps the last ring segment's state), so an off Cloakroom no longer shows lit. The home screen widgets do the same. Back from setting up a sensor or editing a routine goes back to the list, not out to the Lights page.

## 0.183.2

- **Automation cards and the already-on setting.** The Lights page's Light routines and Sensor actions cards are a fixed size, with no fold arrow and no hint: each shows its title and count and the next two (routines by time, sensors by name with a short note). A sensor action can play a theme as well as a scene, at any time of day. New setting on a sensor action: Switch off even if it was already on. With it off, a light that was already on when someone came in is left on when they go; it is on for the Cloakroom.

## 0.183.1

- **Presence bar, room icon and scenes.** The presence bar now runs the full width of the card from the start of the slider to the end of the power button, thicker, with the status ("Someone's in", "Off in 12 s", "Nobody in") written inside it, and the same on the light's settings page. The Cloakroom card shows its room icon again, not the Govee light's. A room's settings show exactly the scenes its expanded card shows (the room's, then the ones you made), not every scene in the library.

## 0.183.0

- **Roles in themes and presence on lights.** Lights have a role in themes, and a presence-triggered light shows who's in. Each light has a role (Primary, Ambient or Tertiary) on its settings page (administrators; a light with no role is Primary). A theme now gives each role its own look: Primary lights a white or colour, Ambient lights a colour, gradient or dynamic scene, Tertiary lights a colour or gradient, and each light does what it can. Sensor time slots can play a theme. A light a presence sensor looks after shows "Someone's in", "Off in 12 s" with a draining bar, or "Nobody in" on its card and settings page; the bar is always there so the card keeps its size. Existing themes with a look for each named light are rebuilt by editing them.

## 0.182.1

- **Themes can split the main light and the ring.** In a hybrid scene a Govee fitting's ring is one light, not 13: it takes Leave, Off, one colour or a gradient, and the main light beside it takes white or a colour. The ring takes about 15 to 25 seconds to change because Govee needs one command per segment.

## 0.182.0

- **The Cloakroom is one light again.** The ring dial and the fitting model from 0.181.4 are removed (a cloakroom doesn't need a coloured ring and a separate white main light, and Home Assistant can't tell what each part is doing). The Cloakroom card and its settings now follow the Govee's own light: one command to switch it, dim it or set its white tone or colour, where the room group sent a command to each of the 13 ring segments, and its room scenes (Bright, Dimmed, Relax, Nightlight and your own) go to that light. Its Down light and Up light rows are no longer on the card. In the house the Cloakroom's presence sensor now switches that same light, so it goes off after its delay at once. The page for it still has brightness, white or colour, scenes, hybrid scenes and New scene.

## 0.181.5

- **Fix: the fitting's first record.** When the house first sees the Cloakroom light it now takes the ring as off if the device is off (Home Assistant keeps reporting the segments as on from the last command sent), and the app asks again for the fitting if the house answers before the Govee lights are back after a restart, so the dial uses the record without waiting for a change.

## 0.181.4

- **The Govee fitting is kept as one thing.** The house now keeps its own record of the Cloakroom light's main light and each ring segment (`church_drive/fitting`, `church_drive.set_fitting`), because Home Assistant only reports one colour for the whole device and the segments' colours are only the last thing sent. The dial in a light's settings draws that record (so the middle is no longer blue with the ring off when the light is white under a coloured ring) and its taps, drags and bars change it. A white tone on the main light keeps a coloured ring (the white goes as RGB and the ring's colours are put back), a colour on the main light paints the whole fitting (or keeps the ring's colours, as a switch), and hybrid scenes and the sensor action set the fitting through the same record, so everything is switched off with one device command instead of 13 segment commands first. Segments are still sent to Govee one at a time, which is slow.

## 0.181.3

- **Fix: a presence sensor's lights now switch off.** No app change; the Cloakroom light turned on with the FP300 but never off after its delay, because the off timer ran where Home Assistant refuses to start the off action. Fixed in the integration.

## 0.181.2

- **Light controls answer at once.** A slider or power button now shows what you asked for straight away and keeps it until the light reports back, instead of jumping back and then forward a second later (light cards, a light's settings and the Govee level bar; other sliders and buttons follow). A Govee fitting's room bar and pill take their colour from the main light, not from whichever segment reported last (it showed red). The Govee dial has a Whole ring button to pick every segment at once, and an All segments on button. A scene that can't be saved now says why. The hybrid scenes list tries again until the house answers and refreshes at once after a save or delete (it could stay empty).

## 0.181.1

- **Fix: the Govee down light is white only.** A colour sent to the down light lights the whole fitting, ring included, and a later white command switches the ring off, so the down light now offers only white tones (and its scenes) in the light's settings and in hybrid scenes. Colour the ring or its segments for colour. In the house, a hybrid scene with a white down light and a coloured ring now plays the down light first, as the same white in RGB, so it no longer shows green.

## 0.181.0

- **Light cards and light settings, reworked.** Every light on a card has its own power button beside its slider (the slider only works while the light is on), and pressing and holding a room card opens the room's light details, like the slider does. The details page follows the approved mockups: sections are always open, the top bar is a status bar with its own power squircle, tapping a light in a room shows its settings under the list (tap the bar to close them), and a light with parts is one light on its card. The Govee Cloakroom's parts are one circle: the main light in the middle (tap to pick, press and hold to switch, drag round it for brightness) and a rounded wedge for each segment, with unpicked parts dimmed and off parts plain; a level bar and the picked part's colours sit under it. Administrators can make their own scenes from a room's Scenes (New scene: name, up to five colours, brightness, Hue animation), and press and hold one to change or delete it. Hybrid scenes can use custom colours and gradients, a gradient light has a Gradient tab, and Sensor actions and Light routines open their own pages.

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

- **Heating details.** Press and hold a thermostat to open each thermostat's status and the overnight schedule (moved from the Climate page). The Clive settings pane is now acrylic.

## 0.174.1

- **Fix.** Upcoming works again after 0.174.0 (car charging times could not be read, which stopped the whole list).

## 0.174.0

- **Car charging and the battery report in Upcoming.** Upcoming now lists when the car will charge (Octopus's planned slots, or the cheap rate for a plugged-in car) and the weekly battery report. There is a Car choice under Show.

## 0.173.1

- **Back goes back to Upcoming.** A device, or the Security, Climate or To-do page, opened from Upcoming returns to Upcoming when you go Back, instead of the app's pages.

## 0.173.0

- **Upcoming.** A new page in the account panel lists everything the house does at a set time, in time order, with who set each one. Tap a one-off to change or remove it, or add one with the button (administrators). Anything that repeats opens where it is set. The Lights page has a Routines card for lights that switch themselves on or off at a set time.

## 0.172.1

- **Fixes.** Clive's schedules now always go to the real device, and the Schedules page's switch and Remove work. Deleting a hybrid scene works again.

## 0.172.0

- **Clive can schedule, and waits for your message.** Ask him to do something later or on repeat and the house does it at the time. The sidebar has a new Schedules page that lists everything scheduled: Clive's, and the schedules set from device cards. And if you pause after "Hey ...", he now listens again straight away instead of giving up.

## 0.171.0

- **A fuller weather week.** On Climate's This week page, Today and Tomorrow are always open, with Morning, Afternoon, Evening and Night each showing the weather, temperatures, wind and direction, rain, humidity, cloud and UV, and the whole day's figures underneath. Later days now say in a sentence what the day will be like and list high, low, rain, wind, humidity and UV.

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

- **The thermostat's status pill stays when the card is folded.** It sits on the title row in both states, so folded cards still say Heating, Idle or Cooling (the small word under the temperature is gone, as the pill says it).

## 0.165.1

- **Thermostat cards say what they're doing.** A pill on the card's title row says Heating, Idle or Cooling (with Eco in front when it's on: "Eco · Idle", "Eco · Heating"), and the folded card says the same. While it's idle the card sits on a flatter ground; it takes its full colour only while it's actually heating or cooling, as the dashboard's card does.

## 0.165.0

- **Open a day on the weather's Details page** (press and hold the weather on the Climate page, then tap a day) for its Morning, Afternoon, Evening and Night: the weather, temperatures, rain and wind (with its direction) for each. The forecast only has hours for about the next two days; a day further ahead opens to its rain, wind direction, humidity and UV instead.

## 0.164.5

- **Graphs show at once again.** Opening a card that has a graph (a thermostat, a room, the purifier, a security zone) drew a blank space until the history arrived from Home Assistant, every time. The app now keeps each graph's last history while it's open, so a graph that comes back is drawn straight away and updated behind it when it's more than five minutes old.

## 0.164.4

- The air purifier's device page has Display by mode: for each mode, Leave, Off, Dim or Bright (Sleep turns the display off until you change it).

## 0.164.3

- The air purifier's Display Off button has its own icon, the sun with a line through it.

## 0.164.2

- The air purifier's Display control is three buttons: Off, Dim and Bright.

## 0.164.1

- The air purifier card has a Display control: Off, a slider with a notch for each brightness (Dim, Bright) and On.
- An air purifier is no longer counted as something left on when everyone is out.

## 0.164.0

- **The Security page is calmer.** The status lines at the top (doors, last movement, who's home, smoke and CO, batteries) are gone from the page; press and hold the alarm card for its Details page, where they stay.
- **Who's home** is on the alarm card on the Home page too, for administrators, as on the Security page.
- **Smoke & CO alarms have a Details page.** Press and hold the card: each alarm with its state, battery, last check-in, end of life and whether it's silenced, then the base station's Security Mode and Alarm Volume (moved off the Security page).
- **Monthly alarm tests.** Administrators can schedule three tests, each on a day of the month at a time: the house alarm (its indoor siren, the Ring Chime, sounds for about 10 seconds; on the alarm's Details page), the smoke and heat alarms and the CO alarm (each one's own test; on the Smoke & CO Details page). Everyone who's home is told 15 and 5 minutes before. Needs Home Assistant 0.164.0.

## 0.163.0

- **Schedules open in place.** On a device's page, tapping Schedule opens the schedules right there under it, instead of on another page. Tap a schedule to change its days and times; Save or Cancel closes it again.
- **The purifier's schedule moved.** Press and hold the air purifier's card for its device page, where its Schedule is. The purifier card itself now shows its schedule and when it next changes, so the separate Purifier Schedule card is gone.
- **The bedroom fan can have a schedule.** Press and hold the fan's card: its device page has a Schedule to turn it on (at a speed you choose, or as it was) and off at set times. Any other fan or humidifier gets one the same way. The fan card says when it next turns on or off. Needs Home Assistant 0.163.0.
- **Overnight heating** is now inside the Heating section.
- **The week's forecast.** Press and hold the weather at the top of the Climate page for the next seven days: each day's weather, high and low, chance of rain and wind.

## 0.162.2

- No change you will notice.

## 0.162.1

- No change you will notice.

## 0.162.0

- No change you will notice.

## 0.161.1

- No change you will notice.

## 0.161.0

- **Schedules open on a page of their own.** The blind's and the purifier's schedules used to be edited inside the card, which was cramped. Now a page opens over the app: the switch, then a row per schedule ("Mon-Fri · Open 07:30 · Close 20:00"). Tap a row to change it on its own, with large M T W T F S S day buttons, Weekdays, Weekend and Every day picks, and the two times as big tiles. Back from a schedule returns to the list; leaving with unsaved changes asks first. Save sends it all to the house.
- **Holding a blind's card goes straight to its device page**, as every other card does: no menu. An administrator finds a Schedule row on that page, with when the blind next moves; it opens the schedule page. The purifier schedule card's Edit opens the same page.
- Day buttons no longer show a stray ⓘ and "…" in place of the day.

## 0.160.1

- **Device health no longer lists cars.** A car's charge level (the Astra at 6%, the ID.5) was shown as a flat battery to replace, and its service battery with it. A car is now left out, the same way the Cars card finds one (a device of a car integration with a charge level).
- **A device can be hidden from Device health.** Put the Home Assistant label "Hide from Device health" on any one of its entities. Ring comes through both its own integration and the Ring-MQTT add-on, so the Front Doorbell and the Driveway and Garden cameras showed twice; the Ring-MQTT copies now carry the label and only the Ring ones are listed.

## 0.160.0

- An administrator can press and hold a blind's card (the Bedroom Blind) for a menu with Device page and Schedule. Schedule opens an editor like the purifier schedule's: a switch, a block per schedule with its days and a time to open and a time to close (either can be left out), Add schedule, Cancel and Save. The card says when the blind next moves. The house runs the schedules, so they work with the apps closed. Needs Home Assistant 0.160.0 or newer; with an older house the card is as before.

## 0.159.0

- The sidebar is shut again when you come back to the app from another one, and swiping from left to right closes it (or goes back a page), as swiping the other way opens it.
- While the sidebar is open, no page is shown as selected on the bottom bar.

## 0.158.2

- No change you will notice.

## 0.158.1

- The About page shows the app's own logo, drawn like the other rows' icons.

## 0.158.0

- The About page, the sign-out row and the page frames are shared with the other apps and taken from this one. On the About page an administrator can now tap the signing certificate to copy it.

## 0.157.2

- No app change (Home Assistant: Clive no longer fails follow-up questions after he has used a tool).

## 0.157.1

- Moving between the sidebar list and its pages is a quick fade with a short slide, not two see-through pages sliding over each other, so it is less laggy.
- The sidebar's icons and text use the theme's colour, not white.
- The sidebar's list (the close button, your card, then the app's own cards) and its pages (a back arrow and a title) are one shared template based on the phone app's, so every app's sidebar has the same layout and behaviour.

## 0.157.0

- No change you will notice: the sidebar and the bottom bar are now one shared piece used by all four apps, so they look and behave the same everywhere.

## 0.156.3

- Fixed: the open page's icon on the white bottom bar pill is dark, so it can be seen (it was drawn in its light colour). The same for the tablet side rail and for Clive's Type button.

## 0.156.2

- The selected page on the bottom bar (and the tablet side rail) is a white pill with its icon knocked out, in light and dark.

## 0.156.1

- The sidebar's cards and sub-pages are acrylic: the page blurs through them, as the bottom bar does.
- The list runs down to the bottom bar, so the last items are no longer cut off early.
- Pressing a page on the bottom bar closes the sidebar and opens that page.
- Back from Device health returns to the sidebar list.
- The sidebar's button on the bottom bar uses the bar's light icon colour.
- Manager is in Clive Admin only; it has left the phone app's sidebar.

## 0.156.0

- Back from a page opened from the sidebar (Settings, About, To-do, Manager and the rest) goes back to the sidebar list, and back on the list closes it. This undoes the 0.152.0 change for those pages.
- The bottom bar has a thin divider and, at its right end, a button with a chevron (out to open the sidebar, in to close it). It has no name.
- The sidebar is full width and stops above the bottom bar, so the bar stays in reach. It is acrylic: the page blurs behind it, as the bar does.

## 0.155.0

- A **Media** page on the bottom bar (Home, Lights, Security, Climate, Cleaning, Media) for everyone: the TVs and speakers they may use. It replaces the administrators' Devices page in the side panel.
- Energy is no longer in this app (it is in Clive Admin), and the side panel no longer lists Energy and Devices. The Car charger stays on Home.

## 0.154.0

- The Devices page (TVs and speakers) shows only the ones the signed-in person may use; administrators see all. Which ones are decided on the Manager website under Settings, Devices.

## 0.153.1

- Opening the app no longer shows a black or empty first screen. The window behind the app was Material's dark default in every mode (it flashed whenever the app had not drawn yet, on opening and coming back); it is now the app's own background. The start-up screen also stays up (at most a second and a half) until the pages kept from last time are on the screen.
- The cards look the same at once when you open the app, instead of filling in a moment later: each panel's summary, colour and header lines, the device list, the mode icons and the scene looks are now kept on the phone with the rest and shown straight away, then replaced by the live ones.
- Device health no longer lists a PC or TV that is switched off as "Not responding": a device that is only a media player is unavailable whenever it is off, which is not a fault.
- The Internet line on Devices and Home says "Data not available" when the router's sensor cannot be read, instead of "Down".

## 0.153.0

- No change you will notice (the to-do highlights moved to the shared module so Clive Admin's Home can show them).

## 0.152.0

- Back from a page of the side panel (Settings, About and the rest) goes straight back to the app, not to the panel's list.
- Pressing a button on the bottom bar (or the side rail) shows that page from its top, also the page that is already open.
- The bottom bar is acrylic, as on the Manager website: the page scrolls and blurs behind it (Android 12 and later; older phones get a nearly solid bar).
- The to-do lists, task form and shopping page moved to the shared module so Clive Admin can show them.

## 0.151.0

- No app change (the Manager website's Chats and His devices, and the house recording chats).

## 0.150.3

- No app change (the Manager website's Settings).

## 0.150.2

- No app change (the Manager website's Design pages).

## 0.150.1

- No app change (the Manager website's new layout).

## 0.150.0

- **Clive hears his wake word every time.** With "listen for the wake word" on, the app was listening in runs of about three seconds with a gap between each, so a wake word said across a gap was missed. It now listens without the gaps.
- Closing Clive while he was still thinking could leave the wake word switched off until the app was restarted, and a late answer from the phone's own speech recogniser could disturb it. Both are fixed.
- A misheard name is put right in what Clive shows you said and in what he is asked (Hayley was being written as another name entirely), and the phone's recogniser is told the family's names to expect.
- When Clive opens or closes a blind, switches a light, starts a fan, locks a door or changes the volume, the card shows it happening (the blind comes down or goes up, the bulb lights or goes out) instead of a tick.
- The list of misheard names and the rules for those card motions now come from the house, so a fix to either no longer needs a new app.

## 0.149.6

- No app change (the dashboard's Auto Layout now also holds the order of its panels, and settles on its own a few seconds after loading).

## 0.149.5

- No app change (the dashboard's Auto Layout now stops a flip-flop at once).

## 0.149.4

- No app change (the dashboard's Auto Layout no longer flickers between two arrangements).

## 0.149.3

- No app change (the Manager website's Energy page).

## 0.149.2

- No app change (the Manager website's Home page).

## 0.149.1

- No app change (the Manager website's Device health and Activity layout fixes).

## 0.149.0

- Clive Admin's Activity list is redrawn like the Manager website: a row per change coloured by what was done (a light shows its own look), what happened on top, the time and who below, and who did it in a pill on the right. A new **Devices not answering** filter lists devices that stopped responding.

## 0.148.0

- The Activity log's Dates filter has a new **Last 24 hours** option: a rolling window ending now, beside Today and Yesterday. It is in the phone app and on the Manager website.

## 0.147.1

- Section headings no longer squeeze the title into a narrow column when the line beside them is long: the title keeps its width and the summary wraps beside it.

## 0.147.0

- Settings numbers (such as in the Manager) now say what they count (30 %, 24 hours, 60 mins), and the house's automatic to-dos are sorted by person (Everyone first), then by how urgent they are.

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

- No change you will notice (the TVs and speakers card moved to the shared module so Clive Admin can show it).

## 0.136.0

- No change you will notice (the Who's home, Watch settings and Device health cards moved to the shared module so Clive Admin can show them).

## 0.135.0

- Pull down on any page to refresh the connection. The pill at the top of the page shows it: "Pull to refresh", "Release to refresh", "Updating" and then "Up to date". The pill now also says "No connection" when Home Assistant can't be reached for a few seconds (tap it to try again), and "Home Assistant restarting" while Home Assistant restarts and its items load back in.

## 0.134.0

- No change (this release adds the cards, icons and layouts editors to the Manager website and Home Assistant).

## 0.133.0

- The Octopus Energy logo shows beside Octopus Electricity and Octopus Gas on the Energy page (it was blank).
- The Energy page no longer has a separate Cheap rate card: the same information is on the Octopus Electricity card.

## 0.132.0

- No change to this app (Device health gains a tab version in shared code, used by Clive Admin).

## 0.131.0

- The launcher icons are sized and centred to match each other: the solid shapes (house, Clive Admin's shield, To-Do's clipboard) are a little smaller, and each mark is centred on its visual weight rather than its bounding box, so the house and Satellites no longer sit low and Admin no longer looks oversized next to the thin-lined Satellites mark. The icon on the watch is unchanged.

## 0.130.0

- New for administrators: an **Open Clive Admin** button in the account panel, under To-do. It opens Clive Admin, or its Google Play page if it is not installed yet.
- The Activity log, Device health, Energy and the icon drawing now live in the shared code that Clive Admin uses too, so the two apps show the same pages. Nothing changes in how they look here.
- On a phone on its side, the page keeps clear of the camera hole or notch, so it no longer sits over buttons and text.
- Wide screens: the groups of cards are shared between the columns in order so the columns end at about the same height, instead of one long and one short. Cards fill their column again (the 0.125.0 width cap is removed, as the columns already set the width).

## 0.129.0

- Clive Admin from Google Play can use this app's sign-in: its signing certificate is on the trusted list. Update this app first, then Clive Admin.
- The splash can turn Clive into Clive Admin's logo (the house's shield with Clive's mark in it), which Clive Admin uses.

## 0.128.0

- Clive Admin, a new app for administrators, is in this version. Manager, Energy and Device Health stay here for now.
- The app lets Clive Admin use its sign-in, as To-Do and Satellites do.
- The app fits the screen it is on. A phone upright is as before.
- A phone on its side, or a tablet in either direction (600dp wide or more), has the pages down the left as a rail, which scrolls, instead of the bar along the bottom. While Clive is open his buttons still take the bottom bar's place.
- A phone on its side has a slim title bar instead of the tall one, so there is room for the cards.
- The cards go in as many columns as fit, each about a phone's width, instead of one narrow column with empty sides: two on a phone on its side, two or three on a tablet and up to four on a big one. Each card goes under the shortest column. A page's header (the weather, the lines of what is happening) takes the whole width.

## 0.125.0

- Tablets and landscape: cards keep a phone's width (at most 520 dp) and sit centred, so the grid keeps its proportions instead of stretching.
- The fan's Off button is the power icon again.
- Light cards are smaller: the pills are one cell tall. A light only switches if the touch lasts a moment, so a finger landing to stop a scroll no longer turns one on.
- Cards remember whether they were folded after the app is closed, not only while it is open.
- The shield (and the icons in the other rings) is bigger inside its ring.
- The room and air purifier graphs are no longer clipped by rounded corners, so their text is not cut off.

## 0.124.0

- The thermostat on the Home screen shows the humidity and the outside temperature, as it does on the Climate page.
- The cars card is tighter: the range line, the "last reported" line and the next car follow each other closely, with no big gaps.
- Who's home on the alarm card has its names closer together.
- The Carbon Monoxide alarm's "All clear" pill is no longer cut off.
- The room graphs and the thermostat graph are multi-coloured again, as on the dashboard: the line is blue or teal when cool, green in the comfortable range, then amber and red as it gets warm. The graphs fill their boxes.
- The air purifier has less space between its graph and its buttons, and its two filter lines are closer together.
- A card remembers whether you folded it, however you move between pages, for as long as the app is open.

## 0.123.0

- The camera card is on the card grid: the picture is 8 by 4.5 cells, and the name and the status chip sit on the footer's grid lines (the name's baseline on the line between rows 4 and 5, the chip half a cell tall), with the same corners as the other cards.
- Gregg is the same card on the Home screen as on the Cleaning page, including the last clean and any error.
- The graphs in the cards (the rooms, the air purifier and the thermostat's) are taller: two cells, with the rooms spaced to fit.
- The to-do, shopping and other task cards are unchanged for now.

## 0.122.0

- Every card now follows the layout agreed on the card review page: an 8 column grid, so a card is a whole or half number of rows tall, with the title on the first row (each word capitalised, in the card's text colour) and the expand and collapse arrow in the right hand column. Buttons, text, rings and bars sit on the grid's lines, all boxes share the same rounded corners, and cards have a folded version again (two and a half rows, with small buttons). Colours and the background animation are unchanged.
- Done so far: Home Security (state shown by colour and mode, ring, 2 cell mode buttons), the thermostat (a dial with the target inside, the room temperature, humidity and outside, Lower and Raise, the modes), Gregg (the same card on Home and the Cleaning page: Start, Stop and Home, and a battery bar that fades from blue to red), the lights rooms and their scenes (all the same width, at most three to a row), the cars (a state pill: Home, Away, Charging, Plugged in), the car charger and the Octopus charging plan, smoke and CO alarms, the security zone, the rooms, fan, air purifier, carbon monoxide, blind, purifier schedule and overnight heating, and the Cleaning page's settings, dock, parts and switches.
- The camera, the to-do and shopping cards, the widgets and the Clive screens are as before and follow in later versions.

## 0.122.0

- Every card now follows the layout agreed on the card review page: an 8 column grid, so a card is a whole or half number of rows tall, with the title on the first row (each word capitalised, in the card's text colour) and the expand and collapse arrow in the right hand column. Buttons, text, rings and bars sit on the grid's lines, all boxes share the same rounded corners, and cards have a folded version again (two and a half rows, with small buttons). Colours and the background animation are unchanged.
- Done so far: Home Security (state shown by colour and mode, ring, 2 cell mode buttons), the thermostat (a dial with the target inside, the room temperature, humidity and outside, Lower and Raise, the modes), Gregg (the same card on Home and the Cleaning page: Start, Stop and Home, and a battery bar that fades from blue to red), the lights rooms and their scenes (all the same width, at most three to a row), the cars (a state pill: Home, Away, Charging, Plugged in), the car charger and the Octopus charging plan, smoke and CO alarms, the security zone, the rooms, fan, air purifier, carbon monoxide, blind, purifier schedule and overnight heating, and the Cleaning page's settings, dock, parts and switches.
- The camera, the to-do and shopping cards, the widgets and the Clive screens are as before and follow in later versions.

## 0.121.1

- Reverts 0.121.0: the app is as it was in 0.120.0. Section titles are back to 22 regular and the unused blank card layout (`AppCard`) is removed. Instrument Sans stays as the typeface. The card layout work continues on the card review page, with no app changes for now.

## 0.121.0

- A blank common layout for cards (`AppCard`), the base the card types will be built on: a title row in the size of the alarm card's title, with the expand and collapse button in the top right corner, then the body. Folded, the title row stays put and a card shows just its summary. Nothing uses it yet, so no card changes.
- Section titles (the headings above groups of cards, in all three apps) are a step bigger and bolder, so they read above the card titles: 28 SemiBold instead of 22 regular.

## 0.120.0

- Every text in the app is now Instrument Sans, Clive's own typeface (it was the phone's system font, with Instrument Sans only on the splash screen). It is set once, as the theme's typography, so every card, page and panel follows, with the same sizes and weights as before. The letter shapes are a little different, so check that nothing is cut off.

## 0.119.0

- Card folding is switched off for now, while the folded look and the card title areas are revised. Every card is full size again, with no fold chevron. The Overnight heating Edit, Save and Cancel, and the Cleaning page changes, stay.

## 0.118.0

- The fold chevron is now in the header row at the right, where the graph cards on Climate have theirs, and stays there when folded. Values at the end of a first row (the fan's temperature, the purifier's PM2.5, the CO reading) make room for it.
- Folded cards keep their title size. A folded card shows every level bar it has: both purifier filters, each battery on a security zone, the CO battery.
- Simple cards fold to one row (alarm, fan with Off and 1, 2, 3, blinds, who's home, device health, the purifier schedule, smoke alarms, Overnight heating); richer ones (thermostat, purifier, CO, zones, cars, the charger) fold to a small card.
- Overnight heating folds to its mode and times instead of nothing. Like the purifier schedule it now shows the mode and times with an Edit button, and Edit opens the mode and the times with Save and Cancel.

## 0.117.0

- A folded card is now a smaller card, about as tall as Gregg's on Home, not a single line: the name with its key figure, a status line, a detail line, and the card's main buttons as tiles. The fold chevron stays in the same top-right corner open or folded, so it no longer moves.
- Folded cards keep their key info: the car's battery bar for each car, the door and sensor batteries on a security zone, the carbon monoxide battery, the purifier's filters, the thermostat's climate score and humidity, the alarm's who and when, the schedule's lines, and who is where.
- The car charger keeps its charge modes as buttons when folded, with the session total and rate.

## 0.116.0

- Folding is now per card, not per section. Each card has a small chevron at its top right that folds it to a one-row strip; tap the strip to open it again. Sections no longer fold.
- A strip shows the name, a key figure, a short status and, where it helps, small buttons: alarm modes, thermostat modes, fan (Off and speeds 1, 2, 3), air purifier modes, blind. Who's home, device health, security zones, cars and smoke and CO alarms show text only, and any other card folds to its name.
- The Cleaning page has a Cleaning tasks section (the cleaning to-do list) above Gregg, and everything about Gregg (what he is doing, his settings, the dock, parts and switches) is one section, with each still its own card.
- Not folded: cameras (they keep the full picture), lights, the room and zone thermostats (they already open and close), Gregg, the Octopus plan, plain tiles, headings and the manager pages.

## 0.115.0

- Folding a section now shows each card as a one-row strip, as the dashboard's compact cards do: the name in the card's colour, a key figure, a short status and, where it helps, small buttons. Alarm (modes), thermostat (Off, Heat, Eco), fan (Off and speeds 1, 2, 3), air purifier (modes), blind (Open, Stop, Close) and Gregg (Start, Dock) keep buttons; carbon monoxide (Mute only while sounding), the purifier schedule, the Octopus plan and the car charger show text only. The graphs, sliders and extra rows are left out until the section is opened.
- A folded stack of cameras shows its first camera at full size with "+N more cameras", not every feed. Light rooms keep their own expand and collapse.

## 0.114.0

- Folding a section now minimises its cards to short strips instead of hiding them.
- The purifier schedule's Edit button shows on every page it appears on (it only showed on Security), and its "Next:" line is easier to read.

## 0.113.2

- No change to this app (dashboard cards only); version kept equal.
- The account button no longer shows a "?" now and then: the name remembered from last time is used until the live one arrives, and a name that never arrived is asked for again.
- Opening the app after it has been away checks that the connection is still alive (it can look connected when the phone dropped it) and connects afresh if not, so it refreshes without closing and reopening.
- While the app checks its connection after being away, the same pill as "Syncing" shows at the top (it says "Syncing").
- Climate card: the "Home climate 94/100" line is now above the − and + buttons, not below.

## 0.113.1

- An icon that is not in the app's copy of the icon pack makes it fetch the pack again (at most every half hour), so icons added since the last download show up.

## 0.113.0

- A room shows its ceiling light's colour, else the Lights colour (not the Ambience strip's). The away security-mode lights show a steady Armed Home blue bar with "Security mode" instead of flickering through colours.

## 0.112.0

- Temperature colour-coded again; Lower and Raise are two wide buttons above the modes; the to-do highlights card has light text and icons; the EV charger card is always the car's colour and the Octopus plan the electricity colour; a blind keeps the blinds colour; Gregg's settings no longer list washing the mop by itself or the child lock; the card glow is shared with the To-Do and Satellites apps.

## 0.111.2

- Buttons that are not selected are a faint wash of the text colour like the tiles, not an outline (the alarm modes, Gregg's controls and the choice buttons).

## 0.111.1

- Text on the dark cards is white, with colour kept for status pills, selected buttons, gauges and lines, and for temperatures, alarm status and section titles. Gregg's state and each section's summary are pills like the car's.
- The card glow loops without a jump: its second blob used to snap back at the end of each turn.

## 0.111.0

- The air purifier graph is coloured by value (green, yellow, orange, red along the PM2.5 bands) like the dashboard's. On the dark cards, text and icons use the palette's light colour rather than each card's own colour; the colour stays on selected buttons, gauges and lines.

## 0.110.0

- The Doors & Motion card says "Door closed" or "Door open 4 min", with one status under the title instead of two.
- The air purifier card keeps the button you pressed highlighted until the purifier confirms the change (up to half a minute) instead of jumping back.

## 0.109.0

- The loading pill says Syncing. If the house's first answer is lost the app asks again every ten seconds (and reconnects after three tries) instead of sitting logged in with nothing showing. The Cleaning page and any Material icon the house set has under the same name use the house's own icons.

## 0.108.0

- No app change in this version (dashboard cards only); the version is kept equal across the apps.

## 0.107.0

- The Clive glow behind every entity card: two soft blobs of the card's colour turning slowly, as on the watch and satellite. Grey cards (off, unavailable) have none.

## 0.106.0

- The new colours (phase 1 of the colour overhaul): brighter pastel palettes, new names for eco, humidity, air quality (Good, Fair, Poor), partly cloudy, cloudy, fog, wind, hail and unavailable. The weather card keeps a neutral ground and its icons take the colour of the condition; the humidity graph uses the Humidity purple.

## 0.105.1

- The built-in colours match the ones set on the review page (they were already live from Home Assistant). The update banner and the phone set-up banner use the neutral colours.

## 0.105.0

- **Live colours.** The app fetches the palettes from Home Assistant (`church_drive/colours`) when it connects and whenever `sensor.church_drive_colours` changes, uses them at once and keeps the last ones on the phone; a palette changed in Home Assistant needs no app update. Palettes it does not know by name show on the dashboards and in the app after a release. Colours named directly in code (a few hard references to a palette's Colour) still change only with a release.
- Tasks and My to-do are one palette, and Shopping and Shopping lists.

## 0.104.3

- **Readable colours.** In dark mode, text and the strong colour of a palette set that was too dim for its ground are lifted just enough to reach 4.5:1 (`readableOn`); sets that already read are unchanged. This fixes the washed-out to-do pills on Home and the zone cards. The light row on a zone card (Front light) no longer takes the zone's purple for its text over the light's colour.
- **Gregg and Cleaning are one palette.** The Cleaning to-do list used a copy of Gregg's blue; it uses `gregg` now (the name `todo_cleaning` still works and means `gregg`).

## 0.104.2

- **One list of colour names.** A dashboard card's `color` is a name from `docs/CLIVE-COLOURS.md`; Home Assistant's own colour names (`deep-orange`, `blue-grey`, `pink`…) mean the same palette name in the app as on the dashboards (they used to differ). New `neutral` name.
- **Cleaning is one blue.** Gregg's status card, the vacuum widgets and the Clive Gregg card used the generic blue while the rest of the Cleaning page used Gregg's set; they all use Gregg's now. Cooling uses the Cooling blue, the forecast card the weather set and the camera-links card the alarm set.

## 0.104.1

- **No more "clear_notification" notifications.** A notice whose message is `clear_notification` is Home Assistant's order to remove the notification with that tag, so the app cancels it and shows nothing (it showed the word itself, usually after Home Assistant restarted).
- **Colours.** Cleaning (Gregg) is the bright blue and the car the mint. A dashboard card's `color` can be a palette name (`lights`, `gregg`, `alarm_home`…); the pages and nav bar are coloured by kind of thing, and the generic blue is the alarm's Armed Home blue.
- **To-do types and people** have palettes of their own (My to-do, Shared, Cleaning, From the house, Shopping; Jamie, Hayley, Ian, Diane). The house tasks card, the Home highlights and the shopping page use them, and the EV charger card is the car's colour.
- **Lighting page** shows each floor's icon from the dashboard (`cd:floor-0`, `cd:room-garden`…) and its colour, not a bulb on every floor.

## 0.104.0

- **The house's own colours.** Material You is gone: the app's colours are Clive's palette (neutral backgrounds, text and an indigo accent; entity colours from `cards.json`), not the phone's wallpaper or Google's. Lights are yellow, heating orange, electricity and gas Octopus pink and violet, the car blue, security indigo, media pink, Gregg mint, shopping coral; green, amber and red keep their fixed meaning. The watch's weather, sport and air-quality colours, the car and climate rings, and the widgets follow. Written without an Android SDK, so CI is its first compile.
- The shared update banner and daily question moved to `core` (Google Play's update screen is there too).

## 0.103.0

- **Purifier schedule.** The Climate page can show a Purifier schedule card under the air purifier: one line per schedule (for example `Mon-Fri Auto: 07:00-23:30`) and the next change. Administrators tap Edit to change the days (Mon to Sun), the Auto and Sleep times, add or remove a schedule, and switch the schedule on or off; nothing changes until Save. An on/off row in a settings list is now a switch. Needs Church Drive 0.103.0 or later in Home Assistant.

## 0.102.0

- **Overnight heating.** On the Climate page, administrators see a new Overnight heating panel: Off, Eco or Smart for the whole house between two times (midnight to 6am to begin with, moved half an hour at a time). Smart leaves the heating to the assistant; Eco puts it on Eco and Off turns it off, and the assistant puts it back in the morning. Nobody else sees the panel. A card the dashboard marks `admin_only` is now hidden from everyone but administrators, and a panel with only such cards is hidden. Needs Church Drive 0.102.0 or later in Home Assistant.

## 0.101.0

- No change in this app. Icons and cards are now also available as files from Home Assistant (docs/CLIVE-ASSETS.md); the app does not read them yet.

## 0.100.1

- The update, calendar-clock and to-do clock icons use the same clock hands as every other clock, centred on the circle; the message-alert icon, and Home Assistant's own water, tune and message-alert names, are drawn from the house's set.

## 0.100.0

- The house's own Clive icons replace Material icons across the phone and watch apps, with larger badge circles, plus a sports-logo request log.

## 0.99.0

- The app checks that this phone allows what the house needs to know who is home and to reach you: notifications, location sharing, **precise** location, location **all the time** and unrestricted battery use. Android quietly stops a phone's location updating without them, which leaves the house showing someone as home long after they have left. Whatever is missing shows as a banner at the top of Home, and a question walks through each one in turn. It opens by itself once for each new version of the app, so it is part of updating; the banner stays until everything is allowed.
- When a newer version is out, a question ("A new version is ready") opens by itself at most once a day as well as the banner at the top of Home. The build installed from Google Play asks Google Play for this, like other Play apps: Update runs Play's own update screen and the app restarts on the new version. A test build from GitHub downloads the APK as before.
- The house sends a notification ("The Church Drive app has an update") to anyone whose app is older than the house's version: once, in the day, and again after three days if the app is still out of date. It can be switched off per person under System in Manager's Notifications table, and is on for everyone to begin with.
- Home Wi-Fi helps decide who is home. The app learns which network is the home one by itself (a name seen three times, well apart, while GPS says the phone is inside the home zone), and a phone on it near home reports the house's own position instead of a wandering GPS fix. Joining the home Wi-Fi says "home" at once; leaving it asks for a fresh position straight away, so a departure is seen when it happens. This needs the location permission and Android's location switched on, because Android hides the network name otherwise.
- A position less certain than 200 m is no longer reported (was 500 m). The house counts a position's uncertainty as room to be inside the home zone, so a coarse fix near home read as home.
- The location and Wi-Fi requests are made again after the app is updated (an update ended them, so a phone could stop reporting until the app was next opened).
- The app tells the house its version every time it changes (it used to say it only when it first registered), and reports the phone's set-up as a "Church Drive phone setup" sensor on the phone's device in Home Assistant, on when something is missing, with each setting as an attribute.

## 0.98.0

- The two cars are called by name: the Zappi's car choice (notification buttons, the Home page question, the charger card's tiles) says VW ID5 and Astra GSe instead of Primary and Additional.
- The house remembers the last car plugged in: plugging in the same car again confirms it straight away and says so, with a button for the other car; the question is asked only the first time.

## 0.97.0

- Every icon signed off in the icon audit up to #37 is now built in. New in this version: the climate set (thermometer, thermostat and its auto form with Clive's mark, the leaf, a house with a thermometer), Gregg's status icons rebuilt from the common house, !, bolt and pause bars (and the standard Gregg now replaces the plain robot on the Cleaning tab, the home panel and the watch), our own broom, the Devices icons by type (server or hub, phone or tablet, network, screen), people (a person, a group, an administrator), the shopping cart (empty and all bought), the calendar (today, done, a time, cancelled, moved on), the Send arrow, volume (low, medium, high, max, off and mute, with the speaker, subwoofer and the two smart speakers), the Wi-Fi cone (rounded, with empty and unknown) and the whole weather set.
- The satellite volume badge and the Satellites app's Wi-Fi icons use the new shapes. Where a screen used a Material icon for any of these (To-Do's Mine and Shared, shopping, date, Send, the Cleaning tab and the Devices page), it now draws the house's own, and so does any Home Assistant icon name that means the same thing (for example `mdi:weather-partly-cloudy`, `mdi:cart`, `mdi:account-group`, `mdi:wifi-strength-2`).
- In Home Assistant the same shapes are an icon set of their own, `cd:` (for example `cd:weather-rainy`, `cd:cart`, `cd:thermostat`), so any dashboard card can use them.

## 0.96.0

- The signed-off icon audit (#1 to #26) is built in. Everywhere the apps drew a Material icon for one of these, they now draw the house's own: add, minus, close, back, the chevrons, info, sign out and in, check for updates, the eye (and its crossed-out form), the location pin, history, the whole battery (every 10%, charging, low, unknown), the shield family for the alarm (home, away, night, disarmed, arming, triggered, signing key), the padlock and key, the lightbulb (on, off, lit, group), the lightning bolt, the light scenes (sun, half sun, flower, moon, palette), the settings cog, the notifications chat, the House, the To-Do logo and the play, pause and stop controls at one size. Any Home Assistant icon name that means one of these (for example `mdi:lightbulb`, `mdi:battery-60`, `mdi:shield-home`, `mdi:map-marker`) is drawn the same way, so the dashboards and cards match. Lights with their own icon from the Hue pack keep it.
- The satellite badges (add, settings, voice, location, updates, history), the widgets and the Satellites app's own buttons use the new shapes too.

## 0.95.6

- Clive's microphone: the capsule is 72 tall instead of 64, so it reaches closer to the bar. Same in the Ready pose of his mark (phone and watch) and in the mic icon on the settings rows and the top bar. Every other microphone is now Clive's too (the camera's talk button, the "turn on the wake word" tiles with a bubble, the watch), and the satellite mic badge has the longer capsule.

## 0.95.5

- Fixed the wake-word row in Settings (and the small microphone in the top bar) flicking between "Listening" and "On, but not listening yet (last: ...)": the house's quiet timeouts are now restarted without leaving the waiting state. The Google G on Google push is one colour like the other icons. Notifications and Notification styles use Clive's own chat icon (his two squircles with a tail) instead of the Material bell, and his microphone is drawn 30% larger.

## 0.95.4

No app changes.

## 0.95.3

No app changes.

## 0.95.2

- The To-Do logo drawable (used for the To-do rows in Settings) is simplified so it loads safely.

## 0.95.1

- Settings: Clive's own microphone (the capsule over a bar his mark turns into) replaces Material's on his four rows and on the small "listening" mark in the top bar. Google push shows the Google G in its colours. The sidebar's To-do row uses the To-Do logo. The Manager row uses the solid cog, and the camera clip play and pause buttons use the house's own play and pause. The house's own icons (`CdIcons`) moved into the shared module so the other apps can draw them; the watch now shows the house's house wherever it showed Material's home.

## 0.95.0

No app changes.

## 0.94.2

- No change to this app; the To-Do splash was fixed.

## 0.94.1

- Fixed the crash when opening the settings sidebar: the new cog icons' drawing data was too long for Android to read, so it is now simplified (same look).

## 0.94.0

- The app now carries Instrument Sans in all four weights (Regular, Medium, SemiBold, Bold), for splash screens and wordmark text.
- The app is now called **Clive Home Manager** (the app name on the phone and the watch). Its splash reads "Clive" large, and "Home Manager" slides in beside it as the logo changes. The house changes slowest, and the words always finish with their logo.
- The splash screen starts on Clive's idle logo, which changes shape into the Church Drive logo (the two squares become the house and its window), then stays. Plays once.
- The account panel's Settings row uses the new rounded cog, and the To-do rows ("Open To-do in Church Drive To-Do", "Get Church Drive To Do") use the To-Do logo in one colour.

## 0.93.0

No app changes.

## 0.92.0

- The app only stops its own connection (and its "connected" notice) once the house says it can reach this phone through Google push. Before, it stopped as soon as the house accepted the phone's Google token, so a house that couldn't use the token (no Google key, or the phone's name changed and Home Assistant hadn't restarted yet) left the phone with no notifications at all. If the house can't use it, the app keeps its own connection, and Settings > Google push says so. Needs Church Drive 0.92.0 in Home Assistant.

## 0.91.0

No app changes. The People card's old-location warning now points to the Church Drive app (Share my location, then Allow all the time and Unrestricted battery) instead of the Home Assistant app.

## 0.90.0

- No visible change to the phone and watch apps. The sign-in page, the Satellites-style cards and the initial button are now shared code in `core`, used by To-Do and Satellites.

## 0.89.0

- No change to the phone and watch apps. The shared splash screen can now show an app's own animated mark (used by Satellites).

## 0.88.0

- **Octopus's charging plan is its own card.** It now sits under the Cars and the charger instead of inside the charger card (the next planned charges for the car Octopus controls, "Now:" for one in progress), on the Home page and the Energy page. It needs the dashboard's Car charging panel to list the new Octopus charging plan card (Home Assistant side, `custom:octopus-plan-card`); until then the Home page shows it under the charger by itself.
- **The Boost (Octopus) switch is gone from the charger card.** Boost is billed at the standard rate, and Charge Cap stops the car before that rate anyway.

## 0.87.0

No app changes. The Home Assistant integration now removes a phone's old duplicate Church Drive app registrations, locates people from this app only and sends notices only to this app.

## 0.86.0

- **"Which car is plugged in?"** replaces "Confirm car to charge tonight": the Home page card and the notification now have **Primary** (the car on the Octopus app, today the ID.5: charges in the 23:30 to 05:30 cheap window and whenever Octopus schedules it), **Additional** (any other car: cheap window only) and **No**. The old Yes button still works and counts as Primary. Needs the Home Assistant changes described in `ha/zappi-octopus-intelligent.md`.
- **The car charger card has the dashboard card's choice of car.** While a car is plugged in, Primary / Additional shows under Smart charge (picking one on a car nobody has answered for also confirms it), and the card says the Octopus rate now.
- **Octopus's charging plan on the charger card.** Under Smart charge the card lists the next planned charges for the car Octopus controls ("02:30 to 04:30 · 15.6 kWh · Smart", or Boost while Boost is on), "Now:" for one in progress. The Energy page shows the same card.
- **Boost (Octopus) on the charger card.** For the Primary car while it is plugged in, a Boost tile turns Octopus's bump charge on or off. Boost charges now, but Octopus bills it at the standard rate, not the cheap one, and the card says so.
- **The Car card lists the ID.5.** Its battery % and Octopus's charging plan ("Octopus charging until 05:30", "Next Octopus charge 02:30 to 04:30") come from the Octopus integration; it shows as plugged in and charging when it is the Primary car on the Zappi. Octopus gives no range or place for it.

## 0.85.0

- **Camera pictures are refreshed by Home Assistant, not by opening the app.** The camera cards no longer press each camera's Take Snapshot button when you open the page (that woke battery cameras and, with several cameras, put five "pressed Take Snapshot" lines in the Activity log under your name). Church Drive in Home Assistant now asks each camera itself: every 60 minutes for a camera on mains power and 180 for one with a battery, counted from the camera's last picture, event (motion or ring) or button press, so a busy camera is never asked. The orange "old" badge stays, and the pop-up's **New snapshot** button still works. Needs Church Drive 0.85.0 or later in Home Assistant.
- **Activity log:** a camera's Take Snapshot button is never listed, and Clive's heating presets read naturally ("set Downstairs to no preset", "set Downstairs to Eco").

## 0.84.0

- **Pause after a change.** A thermostat's settings sheet has a new row, Pause after a change, to set how long the assistant leaves a thermostat alone after somebody changes it (15 minutes to 12 hours, a quarter of an hour at a time; both thermostats use it). It is now 30 minutes instead of 2 hours. Needs Church Drive 0.84.0 or later for the web sheet; the number already exists in Home Assistant.

## 0.83.0

- **Activity log: "overruled" instead of every device change.** The general lines for devices turning on or off outside Home Assistant (0.54.3) were too many, so they are gone. The log now lists only when something **Clive set** (the heating target or mode, a light, a switch or a fan) is **changed again from outside the app**: the thermostat's own dial or app, a wall switch, a remote or a schedule in the device. Each line names the device, what changed and when he had set it. Pick **Overruled Clive** in the Actions list to see just those. Needs Church Drive 0.83.0 or later in Home Assistant.

## 0.82.0

- Shares its sign-in with the Play-signed Church Drive Satellites app (its signing certificate is added to the trusted list), so Satellites signs in automatically.

## 0.81.0

- Version moves with the shared number. No other change to the phone and watch apps.

## 0.80.0

- One version number for every Church Drive app and the Home Assistant integration from here (`node tools/versions.mjs`, docs/VERSIONING.md). The phone app and the watch app move from 0.54.4 to 0.80.0 with no other change.
- `core` now lets the new Church Drive Satellites app take this app's sign-in, like To-Do does.

## 0.54.5

- The assistant takes the heating off Eco by himself when somebody comes home (the Clive log said he would ask).

## 0.54.4

- The assistant's away rule now puts the heating on Eco instead of turning it off (Home Assistant side, noted here for the Clive log).
- The Home page reminder when Clive has paused on a thermostat says "Heating changed" instead of "Heating set by hand": the change may have come from the Nest's own schedule or away handling rather than a person.

## 0.54.3

- **Activity log shows devices turned on or off outside Home Assistant.** When a light, switch, fan, humidifier or thermostat turns on or off with nothing in Home Assistant asking (its own app, a wall switch, a remote, a schedule in the device), it is listed under the device's name, marked "outside Home Assistant". Pick **Devices (own app or switch)** in the Actions list to see just those. Home Assistant can't tell an app from a switch, so they share one label. Needs Church Drive 0.72.0 or later in Home Assistant.

## 0.54.2

- Asking Clive about tomorrow's weather (or the day after, up to five days) now shows that day's card, with its high, low and hours, instead of only speaking. Today's weather card also shows today's high and low (after midnight it was showing yesterday's). Listening: the phone now asks its own noise suppression to quieten a television or a fan behind your voice, and Clive decides you have finished speaking after 0.9 seconds of quiet instead of 1.2, so he moves from listening to thinking sooner.
- Time zones everywhere: when the phone is not in the home's time zone, every time in the app (cards, graphs, camera events, car, alarm, widgets, notifications and the hours on Clive's cards) shows the phone's time with the home's after it, "14:05 (12:05 home)". In the same zone it shows one time, as before.
- Time zones: the phone now tells the house which time zone it is in. When it is not the home's, Clive gives the time where you are as well as the home time ("It's 14:05 here, which is 12:05 at home"), says which times are home times, and treats "here" as where you are. Between midnight and 03:30 (your time) when you say tomorrow, he first asks whether you mean today or tomorrow, naming both days, in case you have not been to bed yet.

## 0.54.1

- **Activity log filters are drop-down lists.** Dates (today, yesterday, last 7 days, last 30 days, all dates, or **pick a range** with an exact start and end date and time), Actions (**all actions**, people, the assistant's asked or automatic changes, or both, coming and going), Time of day and Who. A range has its own times, so the time-of-day list is hidden while it is used.
- **Says why it is empty.** If Home Assistant is running a Church Drive older than 0.71.0 (which has no activity log, so nothing is recorded), the page now says to update it in HACS and restart, instead of looking blank. An empty log explains that actions are recorded only from when 0.71.0 started running.

## 0.54.0

- **Activity log (administrators).** A new row in the account panel (the side panel) opens a page of what people and the assistant did in the house and who came and went: a person's own switching from the app or a dashboard, what the assistant did, and arrivals and departures. The assistant's lines say whether someone **asked** him (and who) or an **automation** ran his script (and which). Filter by day (today, yesterday, 7 or 30 days), time of day (morning, afternoon, evening, night), kind and person; new lines appear by themselves. Needs Church Drive 0.71.0 or later in Home Assistant.

## 0.53.1

- **Leaving a landscape camera no longer locks the app sideways.** Closing full screen on a camera (or the camera itself) turns the screen back to portrait even with auto-rotate off, then lets it rotate normally again; before, the app stayed in landscape until you closed and reopened it.

## 0.53.0

- **Climate ranges follow the numbers.** A thermostat's graph now shows the comfortable range the assistant uses (set in its Settings sheet), not the room type's, so a lowered living room shows 18 to 21 instead of 19 to 22. The Climate page's rooms can have their own range too: tap a room that has its range numbers (the entrance, the landings and the master bedroom) to change it.
- **Blinds work again.** A blind that doesn't report where it is (an RF blind, state unknown) had its Open, Stop and Close greyed out; they now work, and the card says "Last: Open" after you use them.
- The assistant's heating rules (off when the alarm is away, never on by himself, asks to take over when you disarm, turn on or off and set a temperature on request) are in the Clive log.

## 0.52.9

- Watch: swiping sideways between pages is smoother. The next page is already built when you start the swipe, and turning a page no longer rebuilds every face on the watch (only the glass behind them follows).

## 0.52.8

- Each thermostat's card now has a line at the bottom saying who looks after it ("Clive controlled", "Clive controlled · paused until 12:24" or "Manual"). Tapping it opens that thermostat's settings: Clive controlled or Manual, the comfortable range (a half degree at a time, with what he waits for before acting), the pause with a button to end it now, and the last thing he did. The two thermostat switches are gone from Settings.

## 0.52.7

- Clive's cards now show the right crest for Europe's big clubs (Barcelona, Paris Saint-Germain, Bayern, Inter, Real Madrid and the like): they come from a fixed list instead of a name search that missed some and found another sport's club for others (Bayern's basketball team, "Intercity" for Inter).

## 0.52.6

- Clive's league fixtures card could come up with dates and times but no teams or competition logo when he sent the games in a different shape: the house now accepts either shape, and the card also takes team names given as plain text and finds the competition's logo from its title. Clive no longer leaves a gap between himself and the keyboard (the page showed through above the keys): he now measures where the screen really ends instead of guessing.

## 0.52.5

- Clive's automatic heating is slower to act and aims 1°C cooler: downstairs 18 to 21°C and upstairs 15 to 19°C, with the heating target only raised once a room is more than 1.5°C below the bottom of its range, and lowered once it is 1°C above the top. Each thermostat now has its own switch in Settings (Downstairs heating, Upstairs heating): Controlled by Clive, or Manual so he leaves it alone. This replaces the single house-wide switch.

## 0.52.4

- The Security page's Alarm heading and icon now take the alarm's own colour (blue when armed home, red away), as on Home, instead of sometimes showing green.

## 0.52.3

- Clive's automatic heating now only adjusts the target temperature of a zone that is already heating, and never turns the heating on, off or to eco by himself. A new switch in Settings ("Clive adjusts the heating") turns his automatic adjusting off for the whole house.

## 0.52.2

- Clive's cards (fixtures, scores and the rest) were lost after the phone's line to the house had dropped and come back, because the house forgets what the app is listening for; the app now starts listening again at every question. The keyboard now folds away as soon as a question is sent and again when the answer arrives.

## 0.52.1

- Cleaning: "How he cleans" is now "Cleaning settings", each setting a line with a drop-down (the mode, suction and water show the house's icons) instead of rows of cramped buttons. Every group on the page is in the cleaning blue. The dock keeps its four actions (empty the dust bin, wash the mop, dry the mop, find Gregg), two to a row, and drops the dry time and empty-the-bin choices. Each part shows a bar for the life it has left, fading smoothly from blue through green and yellow to red as it nears the end, like the battery bars on the Security page.

## 0.52.0

- Cleaning: a new page, drawn by the app from Gregg's own entities so it all looks the same. At the top his status icon, the battery and the last clean with the Start, Stop and Dock buttons; then how he cleans (mode, suction and water as the house's icons, with cleaning and mop intensity), the dock (empty the bin, wash and dry the mop and find him, with the house's icons, and how long to dry and when to empty), his parts with the time left on each and a Reset (tap twice), and his switches. The Home page's Cleaning title carries the same resting icon as the tab.
- Clive: a long list on a card (scores, fixtures, tasks) shows its first seven rows and a Show more button for the rest; the keyboard folds away when you send a question and when the answer arrives; the orb is smaller while there is a conversation, so more of the answer shows.
- Cars: a car's logo (Vauxhall, Tesla and the rest, from the first word of its name) replaces the plain car symbol on the charging card.

## 0.51.4

- Watch: the loading ring is one arc that fades smoothly from bright at its head to nothing at its tail (it was three steps of brightness).
- Watch: the crown moves one page for each turn of a notch and carries on smoothly through a quick turn (before, each notch started from the page you had left, so quick turns stuck or jumped), and a half turn that was never finished is forgotten.
- Watch: smoother and lighter. The ring and background are drawn without redrawing the whole screen on every frame, the air quality gradient is one arc instead of ninety-six, and a state change that changes nothing (the house sends the same list again) no longer redraws every page.
- Watch: Clive's answer and card never scroll; what does not fit under the mark is made smaller until it does, and a long plain answer stops at six lines. What you said stays above it in one small line. Long car and air quality names are cut with an ellipsis.
- Phone: a list card (scores, fixtures, tasks and the rest) shows at most seven rows and says how many more, so the card fits the screen and needs no scrolling.

## 0.51.3

- Clive: ask for the games of a league ("What are the Championship games this weekend?") and he shows them as a list: each club's badge, the date and the kick off time, under the league's logo, on the phone and the watch. It needs the house's new league fixtures script (already live).

## 0.51.2

- Home Assistant's house icons (home, home outline, out and away, in) everywhere in the app now draw the house's own house, including the page bar's Home tab and the people in the alarm panel.
- Watch: what you said stays under Clive's mark, where it was while you spoke, instead of jumping above it (once the answer is in it is the first small line of the answer). A card for a football or other competition shows the competition's logo in place of the symbol (Premier League, EFL, the cups and the European competitions).
- Phone: the Clive page scrolls up to the newest answer on its own, and again when its card arrives a moment later.
- Clive (house prompt): questions about a league's or competition's next games call the next game script, and any answer to a question, including a simple fact, goes through the answer script so it shows a card instead of only words.

## 0.51.1

- Gregg: the vacuum, vacuum and mop, empty dust bin and dry mop icons are redrawn in the disc-and-ring style with the outline of the glyph cut out (the vacuum's pinwheel is the one from the status icon, and the vacuum and mop pinwheel is drawn small with a thinner line to match). The cleaning mode choice shows them as tiles, and the dock buttons and Find Gregg carry their own icons on his card. Dry mop is a water drop with a line through it (Home Assistant's water-off icon, adapted).
- Security: the house inside the Armed Home shield is the house's own house shape (the app house without its chimney, with a notched door), on the phone and the watch. The outlined one (the Manager's alarm modes) and the home and away marks beside each person in the alarm panel use the same house.
- Cleaning: the tab in the page bar and the title of the Cleaning page show Gregg's resting icon, which never changes, instead of his status (or the older vacuum symbol).

## 0.51.0

- Gregg: suction level (Quiet, Standard, Turbo, Max, Boost IQ) and water level (Low, Medium, High) show as icon tiles on his card, drawn like the Eufy app's icons: a pinwheel of curved blades (three, four, five; Max and Boost IQ carry a badge) and a drop that fills. They are `cd:suction-*` and `cd:water-*` in the house's own icon set.

## 0.50.1

- Clive: cards carry the logo of the competition (Premier League, EFL Championship, League One and Two with one shared mark, Carabao Cup, FA Cup, Scottish Premiership, Champions, Europa and Conference Leagues, Nations League), of Disney+, Octopus Energy and Cupra, and the new Simple Icons logos (Prime Video, BBC iPlayer, Amazon Music, Mercedes-Benz, Land Rover), instead of the plain sport or car icon. Our own logos are in `assets/own-logos.json` and show through `ol:` icons.
- 279 more brand logos in the Simple Icons set. AirPlay, Mercedes-Benz and Prime Video now find their logos by name.

## 0.50.0

- Clive: every card has its icon in the same place at the same size. The thinking mark turns into it (a crossfade, not yet a shape morph) and the figures open out underneath, on the phone, and the watch's mark no longer shifts when the card arrives.
- Clive: sports cards (score, scores, fixture) show their sport's icon (a tennis ball for tennis, a golf club for golf, a football by default). A competition's one-colour logo, a music service's logo (Spotify) and a car's make (Vauxhall) replace the icon when the app has the logo.
- Clive: twelve new card layouts the house can send (energy, secure, doors, tasks, devices, lights, heat, shop, event, reminder, media, answer), all drawn by one shared layout, on the phone and the watch. The house sends them with `clive_show_card`.

## 0.49.0

- Clive: a card appears the moment you ask, empty with his thinking mark in the middle, and the answer's card takes its place. The weather card's icon is now in the middle.
- Clive: cards for Gregg's status and for the air quality (they need the house's scripts, which are already live).
- Clive's title shows the name set in Home Assistant, not the old wake word's name.
- The Home page's Security icon follows the alarm's colour (green off, blue home, red away), and Cleaning (on Home and in the bar) uses Gregg's own status icon.
- Gregg's icon has his front bumper.
- Watch: a few seconds after an answer the screen clears, ready for a new question; if Clive is listening for a follow-up he goes to listening instead.

## 0.48.3

- Gregg's status icon: a disc with his lidar turret and a ring round it, replacing the plain vacuum icon on the Cleaning card and the vacuum tile. The ring turns in three parts while he cleans, backwards in two parts while he heads home, fills to the battery level while he charges, and blinks closed on an error. Once he is docked and charged it shows the house.
- Start, Pause, Stop and Home buttons on the vacuum are plain icons with no disc or ring. Gregg's rolling brush and side brush rows use the house's own icons.
- The beginnings of the house's own icon set (`cd:` names): the buttons, Gregg's status marks, dock jobs, cleaning modes and parts. Only the status, the buttons and the two brushes show anywhere yet.

## 0.48.2

- A rebuild of 0.48.1 with a new version number, to put the app on Google Play's internal testing track automatically for the first time. No change to the app.

## 0.48.1

- Clive's climate card: asked about the temperature in the house, he shows each heating zone with its temperature, target, humidity and state (heating, idle, Eco, off), and the outside temperature.
- The keyboard no longer comes back over the page when you leave the app and return with Clive's typing box open.

## 0.48.0

- Home page: a reminder below the to-do highlights when somebody has changed the heating by hand and Clive has stepped back from that zone for a while. It says when he takes over again and has a button to hand it back at once.
- Clive's notifications can be answered from the notification: Resume Clive hands the heating back without opening the app.
- Clive's own notifications (what he did in the house) show his mark, small and in colour; everyone else's still show the Manager's.

## 0.47.2

- Listening now shows a stop button: a rounded square that breathes and swells with your voice, with a ripple spreading from it. Tap it to stop.
- Typing a question (or tapping a suggestion) no longer makes Clive start listening after his answer: only a spoken question gets the follow-up listening.
- Names on Clive's cards are always the real spelling (Diane), never the way the voice is told to say it.

## 0.47.1

- Brand logos: the app now carries the Simple Icons set (3,466 logos, CC0): any icon written `si:spotify`, `si:netflix` and so on (the same names as the HACS Simple Icons pack) draws as a single-colour vector, and a music card shows the service's logo. The watch carries about 35 of the common ones for its music card.

## 0.47.0

- Clive's cards no longer have a background of their own: they sit straight in his speech bubble.
- Answers with club badges wait (a short thinking pause) until the badges have been found and downloaded, so the card appears finished and a crest never pops in after a flash of letters. The letters only show for a club that has no badge.

## 0.46.9

- Watch: the crown scrolls (down and up the faces of a page, and between Clive's Talk, Prompts and Settings) and no longer changes temperatures, brightness or other values. Use the ring or the plus and minus buttons for values.

## 0.46.8

- A new Scores card: several results at once (Champions League night, the weekend's games) as a table with the club badges, on the phone and the watch.
- When Clive answers with a card, the phone shows just the card (no repeat of his words in a bubble); he can still say more aloud.
- New cards for the house: who's home (each person in their place colour: home green, a named place teal, away grey, unknown amber), how the car is charging (a ring coloured by the dashboard's battery bands: red under 20%, orange under 40%) and a receipt for what Clive has just done (a light shows its own colour).

## 0.46.7

- Google Play installs no longer look at GitHub for updates: Account > About says Google Play keeps the app up to date, and its row opens the app's Play page. Test builds from GitHub update as before.

## 0.46.6

- Clive's cards: on the phone the card is see-through (a faint wash and a hairline edge) instead of a solid colour; the weather card shows where, the next hours and the day's high and low; club crests come from a built-in list of Premier League clubs first, then a search by name, and show without a white disc (the watch too, which also shows the next four hours).

## 0.46.5

- Watch: the loading arc round the edge is white (brightest at its head, fading along its tail).

## 0.46.4

- The big "Reading…" / "Adding…" box is gone: it no longer appears when the app opens (it was the check for tasks waiting from earlier, which waits for the connection), and when you share text to be read the same small pill as "Updating" shows at the top (tap it to cancel).

## 0.46.3

- Loading: the phone app shows "Updating" (or "Connecting") as a pill under the title, with Clive's mark drifting beside it, over what it remembered from last time, instead of a line that pushed the page down. On the watch, both apps remember the last answer from the house and show it at once, with an arc of Clive's colours circling the edge and a small "Updating" pill (his mark trading size) until the live answer arrives.
- The build number and version are only in About (not on the main pages), and the signing certificate there is for administrators only.
- The To-do row in the account panel uses a single-colour icon like the other rows.

## 0.46.2

- Manager > Watch is built (it said Coming soon): pages on or off and in order, what is shown on each (alarm modes, climate devices, rooms and zones, cleaning and charger faces, cars), how Lights starts, and Clive's toggles. The same settings as the Watch panel on the web Manager.
- Clive's cards: club badges are found by the screen itself from the team's name (a model can't find a real picture address); the phone's cards have the weather icon and the weather's or sport's colours, like the watch.
- The typing box starts a sentence with a capital, and Clive's round button has the same outline as the typing box.
- The gap above the keyboard after leaving the app and coming back: the window is set to resize again every time the app comes back.
- Watch: the crown only turns a value (temperature, brightness), a firmer turn is needed for each step, and it never scrolls pages or faces.

## 0.46.1

- Clive's cards (a score or fixture with club badges, the weather, what is playing) now show in the app's chat too, not only on the watch. Typing no longer ends with "Allow the microphone to talk to the house": a follow-up listen that can't start because the microphone isn't allowed is dropped quietly.
- Watch: Clive's mark is no longer clipped at its edges; his glow runs smoother (it redraws each frame without rebuilding the screen); the glass stays lit while the app is in use and while Clive thinks (the companion lets it sleep two minutes after the last touch); the crown turns temperature and brightness, otherwise moves between faces and pages (in Clive, between Talk, Prompts and Settings); Clive and To-Do open in their own tasks, so the Church Drive icon always opens the companion; all three watch icons are adaptive and the same size.
- Signing in is now shared between the Google Play Church Drive and Church Drive To Do apps: both Play signing certificates are in the allowed list (`TrustedApps`).

## 0.46.0

- Watch: a new companion app (Church Drive) with pages you swipe across: Alarm, Climate, Lights, Cleaning and Car charger, on a ring and background that stay put while the content slides. Which pages, their order and the items on each are chosen in the Manager's Watch panel. Clive is a separate watch app with Talk, Prompts and Settings, a glow background, and visual answers (weather, scores with club badges, fixtures, music) that change the glow. Both watch icons are now the same size.
- Shared code: moved the scene looks into `core`, and Clive's answers can carry a card (`watch-cards` in the Clive log).

## 0.45.0

- Signing in no longer asks for the Home Assistant address: it is the house's cloud address, built in. Press and hold the "Church Drive" title on the sign-in screen to type a different one (administrators).
- Sharing the sign-in with Church Drive To Do now works between the Google Play apps. The sign-in is offered only to Church Drive apps whose signing certificate is in the allowed list (`TrustedApps`); until the Play certificates are added there, To Do asks for the username and password itself. About shows this app's signing certificate (SHA-256) to copy into the list.

## 0.44.2

- Code comment only (the To-Do app no longer declares the `SHARE_SESSION` permission; see its changelog). No change to the app.

## 0.44.1

- First Google Play fixes. Clive keeps his original indigo, purple and green by default; Settings now has "Use phone theme colours for Clive" (off) to give him the phone's colours instead.
- A room's pill on Home and Lights takes its colour from a light in the room that is on and showing a colour, not the group's last colour; with only plain white lights or switches on it follows the theme.
- To-do in the account panel always shows the Church Drive To-Do icon, and its text is one line so the icon lines up with the others.
- Experimental is hidden for now (nothing is being tried out).
- Clive's round button is the colour of the bottom bar.
- Settings > "Get Church Drive To Do" opens the To-Do app's Google Play listing (`com.churchdrive.todo`) when it isn't installed; once it is, To-do opens the app as before.

## 0.44.0

- Ready for Google Play: CI now also builds the signed app bundles (`church-drive-manager.aab` for the phone, `church-drive-manager-wear.aab` for the watch), attached to each version's release. Built for Android 16 (target API 36; the watch stays on 35). The Play build does not check GitHub for test builds.

## 0.43.0

- The app is now **Church Drive Manager**, with the Google Play package name `com.churchdrive.manager` (the phone app and the watch app share it). It installs as a new app beside the old Church Drive: sign in again, then remove the old one. The To-Do app keeps `com.churchdrive.todo` and is named Church Drive To Do.

## 0.42.0

- New colours for the app icons (Church Drive, Church Drive To-Do, the watch tiles): a soft three-point glow of indigo, purple and green on white, like the assistant's orb. The status-bar icon stays plain white.
- New start-up screen: the app's mark, its name ("Home Manager") and "Powered by Home Assistant" with the Home Assistant logo, for a moment before the app opens. In dark mode it is all white on the app's own dark colour; in light mode the mark keeps its colours and the text is dark. Tap it to skip. The phone's own start-up screen is now just that background.

## 0.41.0

- The assistant's name comes from the house (Church Drive > Configure > Assistant name in Home Assistant), so the phone app, watch and To-Do app all follow a rename without an update. The last name heard is kept on the device. Earlier names (Jarvis, Clive) are still understood when spoken to him.
- Code for the assistant is named `Assistant*` throughout (Clive* and Jarvis* are gone).

## 0.40.0

- Internal: code is no longer named after the assistant (Jarvis* became Assistant*), and the house's scripts are now clive_*; nothing changes on screen.
- Clive can show a picture or a link under his answer in the assistant screen when it helps (the house's new `jarvis_show` script). Only https addresses are shown, and only to the person who asked. Nothing changes when he has nothing to show, and his spoken answer never depends on it.

## 0.39.2

- The coloured glow is back behind the white mark on the assistant's round button (0.39.0 had taken it away). It moves with what he is doing, and the white mark moves on top of it.

## 0.39.1

- Settings no longer names the old wake word as an example. The screens still show the real wake word, whatever the house's Assist uses (today "Hey Jarvis", until a "Hey Clive" one is added).

## 0.39.0

- New icons use the Church Drive colours: the house (and the watch's Clive and To-do tiles) is now drawn in the indigo, purple and green gradient on white, not white on teal. The status-bar icon stays plain white, as Android needs.
- In Account, To-do and its setting show the Church Drive To-Do app's own clipboard icon when To-do opens that app.
- The assistant's round button is now a still circle with Clive's white mark moving on it: it drifts when he is shut, becomes a microphone (the capsule slowly breathing) when he waits, the same microphone wobbling like a level meter while he listens, two squircles trading size while he thinks, and two equaliser bars while he speaks.
- Shared code change for Clive To Do (see Church Drive To-Do's notes).

## 0.38.2

- The assistant is now called Clive everywhere in the app and on the watch (labels, buttons, settings, the watch tile). The wake word is still "Hey Jarvis" until a "Hey Clive" one is trained in Home Assistant. Everyone is told about the new name once.

## 0.38.1

- New look for the app icon: the Church Drive house with a rounded square tucked into its roof, cut out where they overlap, in white on the teal of the logo. The launcher icon, the splash screen, the notification icon in the status bar and the watch app's icon all use it. (The themed-icon version is kept in the project, still switched off.)
- The assistant's round button shows the new Clive mark (two rounded squares, cut out where they overlap) when it is shut, and the watch app's Jarvis and To-do tiles have new icons to match.
- The mark is drawn from exact shapes now, not pictures, so it stays sharp at every size.

## 0.38.0

- Tasks on the Home page open that task in Church Drive To-Do (its edit page) when the To-Do app is installed. Settings has a new "Open To-do in Church Drive To-Do" switch (shown when the app is installed): turn it off and To-do, and the tasks on Home, open this app's own To-do page instead. Shopping and steps lists always open in this app.
- Tapping a job the house spotted ("From the house") on Home goes to what it is about: the device's page (found by its name in the job, such as a battery or filter), the Cleaning page for the vacuum's messages, the Security page for a safety alarm, or Device Health when no device fits.
- A job only Home Assistant can do, such as an update waiting, opens Home Assistant at Settings > Updates (in its app if it is on the phone, else the browser).
- The To-Do app can ask this app to open a house job's device the same way.

## 0.37.0

- To-do moved from the bar along the bottom into the account panel (the panel that slides in from the right, from your initial). Where Church Drive To-Do is installed, tapping To-do (there, on the Home highlights, from a widget or from a notification) opens that app instead; where it isn't, the To-do page opens inside this app as before.
- The bottom bar is now Home, Lights, Security, Climate and Cleaning.
- Under the bonnet: the update check moved into the shared `core` module so Church Drive To-Do can use it.

## 0.36.1

- The house's own tasks ("From the house") are coral instead of purple: the To-do page's house card, the Home highlights, the To-do widget and Church Drive To-Do's House page. Purple stays for your own tasks, indigo for shopping, teal for steps and red for overdue.

## 0.36.0

- Change the date of a repeating task's next time by hand: in a task's edit page, "Pick a date" opens a calendar (the heading is "Next due" for a repeating task). The repeat carries on from the day you pick, so a fortnightly or every-30-days task moves its whole cycle. It works for any task's day too, not just the next few days.
- Under the bonnet: the task-editing rules and the calendar moved into the shared `core` module, so Church Drive To-Do uses them too.

## 0.35.2

- Church Drive To-Do now looks like the main app: the same Material You colours, the large collapsing title with your initial (tap it for your name and Sign out), and your tasks on a coloured card with the same tick boxes, "Add a task" box and Done section.
- The pages are along the bottom, as in the main app: My to-do, Shared, Cleaning and House (the jobs the house has spotted for you or everyone), each with a count of what is open. A shopping or steps list shows with its cart or tick-list icon and is worked through in the main app.
- My to-do is only ever your own list. The app used to list every to-do list in the house, other people's included; it now asks only for yours, the shared list, cleaning and the house's jobs for you.
- Under the bonnet: the app's colours and theme moved into the shared `core` module.

## 0.35.1

- Church Drive To-Do signs in by itself when the Church Drive app is on the phone and signed in: open it and your lists are there, with no address or password to type. It follows the main app (signing out or in as someone else there does the same in To-Do, which has no Sign out button of its own while it is using that sign-in). Both apps must come from the same build source (same signing key); otherwise To-Do shows its normal sign-in.
- Church Drive To-Do has its own icon (the main app's purple-blue-green gradient house with a tick).
- The "update available" notice no longer appears when you are already on the latest version. The app used to offer an update whenever the newest test build came from a different commit than its own, which a build installed from a branch preview always was. It now offers one only when the newest build number is higher than the one you are running.

## 0.35.0

- Pixel Watch (Wear OS) app, in the same Play listing as the phone app: it is signed in by the phone (open Church Drive on the phone once and the watch has the same sign-in; signing out on the phone signs the watch out). On the watch, Church Drive has the key actions (alarm Home, Away, Night and Disarm, scenes, all lights off, the vacuum), Jarvis (speak or tap a sentence; he answers on screen and aloud, with a Voice on/off button) and a tile with Jarvis, To-Do and Actions.
- To-Do on the watch is a mini app of its own with its own icon: your to-do list, the shared list and the cleaning jobs, tap a task to tick it off, "Add a task" by voice.
- Church Drive To-Do: a phone app with just the to-do lists (its own install and sign-in), made from the same code.
- Under the bonnet: the Home Assistant connection, sign-in storage and to-do and Jarvis data moved into a shared `core` module, so the phone, watch and to-do apps use one copy.

## 0.34.3

- Account > Settings shows how long Jarvis took over his last answer, step by step: hearing you, thinking, making the voice and starting to speak. It is for finding out which part is slow.

## 0.34.2

- Jarvis no longer closes after asking "anything else?": he listens as soon as he finishes speaking (also when the house says the conversation continues), and if the phone's listener gives up before you have started to answer, he listens once more before closing. Only "no thanks", "that's it" and the like end the conversation.
- Jarvis answers sooner: he waits 1.2 seconds of quiet (was 1.7) before deciding you have finished, the phone's listener waits less too, and the follow-up listen starts 0.2 seconds after he stops speaking.

## 0.34.1

- Jarvis's round button: the ground behind his avatar is the same dark grey as the ring round it, and the avatar is a little smaller so the ring no longer clips its edge.

## 0.34.0

- Thermostat target no longer jumps back (to 12.1, say). The Nest ignores a new target while Eco is on, so a tap on − or + now takes the thermostat out of Eco first, then sets the target. While Eco is on the card says "Eco target … (tap to heat)".
- Targets land on the thermostat's steps (12, 12.5, 13) instead of drifting from an odd starting value (12.1, 12.6, 13.1), and a run of quick taps sends one change when you stop tapping.

## 0.33.9

- The glow at the bottom of Jarvis fades out completely at its top, so it has no hard edge there (clipping it to stop it covering the bar had left one).
- The Type button works every time: after the keyboard was folded away with the keyboard's own button, the typing box still held focus, so asking again did nothing. The focus is now let go first and the keyboard asked for again. Jarvis no longer opens with the keyboard up because of the last time (the request was remembered between openings), and the Type button is only lit while the keyboard is up.

## 0.33.8

- Jarvis's round button has his avatar back as its background (the moving orb, following what he is doing) with a dark grey ring and a white logo or microphone over it.
- The glow at the bottom of Jarvis no longer spills over the bottom bar, and flickers much less: it stays on a moment longer between the voice steps and follows the voice more smoothly (and a little softer).
- The keyboard no longer counts twice in Jarvis: the phone was panning the whole window up to show the typing box as well as Jarvis moving it, so the page showed between his box and the keyboard (and the top of him was cut off). While he is open the window no longer pans.

## 0.33.7

- Fixes 0.33.6, where the bottom bar was drawn at the top of the screen and the page was empty: the bar's row now has a fixed height instead of filling all the room it is offered.

## 0.33.6

- Jarvis and the bottom bar: the app's own bar now changes into his five buttons while he is open (and back), instead of a second bar appearing. The keyboard goes over the bar, as everywhere else, and the typing box (with his round button) sits just above the keyboard instead of leaving the page showing in between.

## 0.33.5

- Jarvis's bottom bar has five buttons, Type in the middle: Close, New chat (starts a fresh conversation), Type, Voice (silences his spoken answers, so he only writes them; remembered) and Settings (takes you to the app's settings). Jarvis log: "New chat, Voice and Settings".
- Jarvis's round button now has his three colours behind it, a grey ring round it and a white symbol: his logo when he is shut, a microphone (a stop square while he listens) when he is open. While he is open he always listens for the wake word, whatever the setting says: the Settings switch (now "Open Jarvis with the wake word") is for opening him by voice when he is shut.
- Jarvis opens from his button instead of sliding up over the page: he fades and swells in from the bottom right, and the round button is the one button throughout (his logo when he is shut, his microphone when he is open), always on top of him. With "Open Jarvis ready to type" on he opens quietly, not listening and without the keyboard; tap Type to bring it up or the microphone to talk.

## 0.33.4

- Jarvis: the round button at the bottom right of every page now shows his logo, and opens him ready to talk or ready to type: Settings has "Open Jarvis ready to type" next to the wake word switch. Inside Jarvis the bottom bar stays, with his own buttons (Close and Type), and the microphone is the same round button in the same place. Jarvis log: "Type or talk".

## 0.33.3

- Jarvis's microphone is now a round button at the bottom right of every page, just above the page bar, instead of a small icon in the top corner. The green "listening for the wake word" dot stays at the top. Inside Jarvis, the microphone is now at the bottom right too (with the keyboard button on the left), so opening him and talking are the same thumb spot.
- Jarvis's introduction ("Hi Jamie, I'm Jarvis" and "What's new") now comes once: it counts as seen the moment it is shown, however it is closed and a new app version no longer brings it back. Jarvis now has his own log (`ASSIST_FEATURES`): the full hello is for the first time ever, and after that a person is told, once, only about log entries they have not heard (a new feature, change or fix), and just those.
- Security page notices (doors open, last movement, who is home, smoke and CO, batteries): an "all is well" notice shows once after each app update, then stays away on later visits; it only comes back when it turns amber or red. When they go, they slide off to the side one after another instead of fading. The notices now sit above the alarm card, as on the dashboard. Who's home is no longer a notice: the Security page's alarm card lists each person on a line of their own (administrators only), and the old line only appears, for administrators, when everyone is out and the alarm is off.

## 0.33.2

- Home to-do highlights: each task's text now takes its colour too (shopping indigo, overdue red), and a steps task is teal so it no longer looks like a shopping list. The steps icon on the To-do page is teal as well.

## 0.33.1

- Home page to-do highlights: the button on the right ("+N more" or "To-do") now fills the full height of the task rows, so there is no blank space under it when three tasks show. Shopping and steps tasks use the shopping indigo instead of purple (overdue ones stay red).

## 0.33.0

- Security zone cards can name the camera whose events they show (the card's `camera` setting): Back Garden now shows the garden camera's events and Back Door the living room's.
- The camera viewer's bigger/smaller and full screen buttons (and the call and + buttons) now sit clear of the status and navigation bars when the picture is made bigger or full screen, so they can always be tapped to go back.

## 0.32.0

- The alarm card (Home, Security, and the Security widget) names who really armed or disarmed it. It used to say "by Hayley" (the Ring account Home Assistant uses) even when Jamie did it from the app; now it names the person Home Assistant recorded, and still names Ring's person for the keypad or the Ring app. Needs Church Drive 0.63.0 in Home Assistant.

## 0.31.0

- **Confirm the car**: each time a car is plugged in, or unplugged and plugged in again, the house asks "Confirm car to charge tonight" and nothing unlocks or starts it until someone says Yes. The question comes as a notification with **Yes** and **No** buttons (they need the phone unlocked), and as a card on the Home page, between the to-do highlights and Security, with the same two buttons. It is asked again an hour later if nobody answers, never while the car is already charging, and a pause in a charge never clears the answer.

## 0.30.1

- Fixed a crash on opening the app ("Reading a state that was created after the snapshot was taken"): the icon pack's state is now created at start-up, not in the middle of drawing the bottom bar.
- Device health is simpler: a device's page (tap it, or press and hold its card) shows just its battery and filter as a coloured bar, whether it is answering, and when it was last heard. The long list of every entity, and the battery graph, are gone.
- Device health now uses bars and colours on the list too. A battery at 40% or less is amber ("needs attention") and at 20% or less is red; a filter at 30% or less is amber and at 10% or less is red. So 28% is no longer "all fine".

## 0.30.0

- Notification sounds: each kind of pop-up has its own default sound instead of the phone's one: a doorbell ding-dong, a soft ping for movement, rising notes for energy and the car, a blip for to-dos, low beats for device and system problems. Safety alarms still ring through silent. Each sound family is its own Android channel (Settings > Notifications > Church Drive), so you can change or silence one in Android's settings. Anything else keeps the old pop-up sound.
- Tapping a notification now goes to the right place: a page, a camera (answering for the doorbell), a shopping list, or a device. A battery alert opens that device's page; other device and battery alerts open Device Health.
- Device Health: a new full-page view for everyone, from the account panel (Device health) or by pressing and holding a device's card (fans, purifiers, covers, lights, CO alarms, sensors, the vacuum). It lists devices with a battery, a filter or that stopped answering, those needing attention first; a device opens its own page with its status, last heard, a week of battery history and all its entities.
- Google push is shown in Settings to administrators only. Phones still register by themselves.
- Needs Church Drive 0.62.0 or later in Home Assistant for the device and Device Health links.

## 0.29.0

- No more "Church Drive is connected" notice. Once the house has this phone's Google push token, notifications come through Google and the app's own connection (the thing that needed that notice) is stopped. If Google push isn't working on a phone, the connection still runs as before, but its notice is created blocked so it doesn't show or leave a dot. The "Hide the connected notice" row in Settings is gone because it is no longer needed.
- Needs Church Drive 0.61.0 or later in Home Assistant and a `church_drive_fcm.json` key there.

## 0.28.0

- The phone is registered with Home Assistant under its own name with "-CDA" after it (for example XITOL-J45PER-P10PXL-CDA) instead of "Jamie Pixel 10 Pro XL", so it is plainly the same phone as the Home Assistant app on it. A phone registered under the old name is renamed in Home Assistant the next time the app connects. Its notify service name changes with it (Home Assistant picks that up on its next restart).
- Settings > Google push now shows each step Google push needs (Google Play services, this app's install ID, the token) and which one is stuck or failed, with Google's own message, and updates while the page is open.

## 0.27.0

- Settings > Google push: says where Google push has got to on this phone (asking Google, token sent to the house, or what went wrong), and tapping it tries again.

## 0.26.0

- Google push: the app registers with Google's push service and tells the house its token. When the house has its key (Church Drive 0.58.0 and a `church_drive_fcm.json` in Home Assistant's config folder), notifications arrive through Google, even when Android has put the app to sleep. Until then nothing changes.

## 0.25.0

- Settings > Hide the connected notice: opens Android's settings for the small "connected" notice, where its switch can be turned off. The connection and notifications carry on without it.
- Needs Church Drive 0.57.0 in Home Assistant, which sends one copy per phone (the Church Drive app's when it's connected, else the Home Assistant app's).

## 0.24.0

- Notification styles: the preview and "Send me a test" now simulate each kind properly. The preview shows that kind's own words, a camera picture box for the ones that have a picture (doorbell, movement, door, smoke), and its buttons (Answer, View, Mute and so on). "Send me a test" asks the house to send a pretend one of that kind to this phone, so it comes the real way: the real buttons and picture, in the style you chose for that kind (an Alert rings through silent). Its title starts with "Test:". Needs Church Drive 0.56.0 in Home Assistant; without it you get the old plain test.

## 0.23.0

- The new camera live view is now the main one: on the Security page, in the Cameras cards and when opened from a notification or widget. It has the bigger and full-screen pictures, Talk, Events, and Answer on the doorbell (a green outline and an Answer button on its tile while it rings). The old live view is no longer used, and the Experimental page no longer lists the cameras.

## 0.22.0

- Doorbell and movement notifications show the camera's picture above their buttons, like Ring's own app. The words and buttons appear straight away and the picture follows a second or two later (fetched again a few seconds after in case the first was the previous snapshot). Pull the notification down, or expand it, to see the picture.

## 0.21.0

- Notification buttons: notifications from the house can carry buttons that open a camera (answering a doorbell) or a page, turn lights on, send the vacuum home, charge or pause the car, run a backup, mute that kind for a while on this phone, or snooze it. Buttons that change the house need the phone unlocked. There are no calling buttons, and nothing can disarm the alarm.
- Catching up: if the phone was offline or asleep when the house sent something, the app asks for what it missed (the last few hours, up to 8) when it reconnects and shows it, without repeating ones it already showed.
- Notification styles page: if the house isn't sending notifications to this phone (its switch is off in Manager), a card at the top says so, and administrators can turn it on there.

## 0.20.0

- New: Account > Settings > Notification styles. It lists every kind of notification the house sends, grouped like Manager's table. For each one you can turn it on or off for yourself, and choose how it appears on this phone: Alert (a pop-up with sound that rings through silent mode and Do Not Disturb, for safety alarms only), Pop up (a banner with sound), Pop up quietly (a banner, no sound or buzz), Quiet (only in the notification shade) or Off on this phone. "Send me a test" shows how it will look, and "Android settings" opens Android's own settings for it.
- Notifications now use proper Android channels, so banners really pop up. Before, every one used a normal channel, which Android shows only in the shade, which is why few seemed to arrive. Safety alarms keep ringing loudly unless you change them.
- Needs Church Drive 0.53.0 in Home Assistant.

## 0.19.9

- A test: the Android 13 "themed icon" layer is switched off, to see whether the Files app's Downloads list then shows the logo instead of a white circle for the downloaded app files. The home-screen icon is the full-colour logo as before. (The themed-icon pictures are still in the project, so it is easy to put back.)

## 0.19.8

- Notifications no longer carry the extra logo picture on the right of the card: the app icon on the left (now the right logo) is all they show.

## 0.19.7

- Fixed the app icon showing as a plain white circle (in the notification, the downloads list and on phones with a medium-density icon set): the new logo had only been added for the sharpest screens, so most phones were still using the old artwork, which disappears on the white background. The logo (and the themed icon) is now provided for every screen density.

## 0.19.6

- Notifications show the Church Drive logo in the card itself (the round picture beside the title), and the accent colour matches the logo. The single-colour house stays in the status bar until you have a separate top-bar icon.

## 0.19.5

- The little icon in notifications (such as "Church Drive is connected") is now the house instead of a plain white circle. It is a simple outline, because Android draws that icon in a single colour and the number is too small to read there.

## 0.19.4

- New app logo: the gradient house with "63", on a white background, in the app icon, the Android 13 themed icon (a plain outline with the number cut out) and the splash screen.

## 0.19.3

- **Car card**: the old-figures line says whose time it is and how old it is: "Car last reported 00:46 · 23h ago" (it was "Updated 00:46"). The time is when the car last sent figures, not when Home Assistant last checked.

## 0.19.2

- The icon keeps the artwork's own vertical position (the whole picture is scaled down as it was drawn, not re-centred on the house), in the app icon, the themed icon and the splash screen.

## 0.19.1

- The app icon is on a white background again, and the house is smaller inside the icon so it isn't cut or crowded by round and rounded-square icon shapes. The splash screen matches (white, with the same house).

## 0.19.0

- Steps lists show only as tasks on the to-do page, never in the Shopping section. "New steps list" is now beside "Add a task" on the to-do list, not on the Shopping card.

## 0.18.1

- The app has a new icon (the Church Drive house with its glow) and a matching splash screen. The icon sits on a dark background and, on Android 13 and newer, has a themed version that takes your wallpaper's colours.

## 0.18.0

- Steps lists replace steps inside a to-do task. A steps list works like a shopping list: it is one task on the to-do page (no tick of its own, and no steps shown under it), and you work through its steps on its own page, one tick each. The task finishes itself when the last step is done. Make one from the Shopping card's "New steps list"; it can remind you at Home.
- The inline steps of 0.17.0 are gone.

## 0.17.0

- To-do tasks can have steps. Edit a task and use "Add a step"; each step is ticked on its own in the list, and the line under the task says how many are done ("2 of 5"). The steps are kept in the task's notes, so the dashboard's task list shows and ticks the same ones.

## 0.16.3

- Live view: "LIVE" now means a picture has actually arrived, not just that the connection is up. A camera slow to start sending (a battery camera) shows "Connecting…" until its first picture. If go2rtc sends no picture within 15 seconds the view falls back to Home Assistant's connection (listen-only), and says so.

## 0.16.2

- Experimental camera view: expanded and full screen are drawn a different way. The picture is no longer a view bigger than the screen that is moved and scaled (that left black areas and showed the wrong part); it is exactly the box, and the video is cropped to the part in view. Dragging and pinching still move and zoom it, and the doorbell's tall picture is still cropped to 16:9 and can be dragged up and down.
- Talk through go2rtc now also uses the relay server Home Assistant gives for its own live view, so it can work on mobile data and not only on the home Wi-Fi.
- When go2rtc can't connect, the view now says why (for any camera) before carrying on listen-only.

## 0.16.1

- Experimental camera view: every camera now tries the go2rtc stream named after it (`driveway`, `entrance`, `garden`, `living_room`, `front_door`) for Talk, not just the doorbell. A camera with no such stream just listens, as before.

## 0.16.0

- Experimental camera view, Talk through go2rtc: for a doorbell (or a camera whose card sets `talk_stream`) the live view now connects to the go2rtc stream of that name (a doorbell uses its own name, e.g. `front_door`) through Home Assistant's WebRTC Camera integration, and sends the phone's microphone to it. Home Assistant's own WebRTC could only listen to a Ring camera. If there is no such go2rtc stream the view says so and carries on, listen-only, through Home Assistant.
- A doorbell notification can open the live view answering: give the notification the link `church-drive-camera:camera.front_door_live_view?answer`.

## 0.15.1

- Experimental camera view: the picture no longer stops at half the screen with a black bar on the right when expanded or full screen. It now fills the box and starts centred, and dragging and zooming work (the live picture is drawn on a surface that scales properly).
- Talk: if the camera's answer shows it won't take audio from the phone (as Ring's connection through Home Assistant may not), the view now says so and drops back to listening, instead of looking as though it is working.

## 0.15.0

- A new Experimental page in the panel that opens from your name, with every camera as a tile that opens the new live view (the cameras elsewhere in the app are unchanged):
  - The video is a 16:9 box for every camera; the doorbell's tall picture is cropped to it and can be dragged up and down.
  - Normal: two small icons on the picture (bigger, full screen); under it a timer and Hang up / Talk / Sound, then Light, Snapshot and Events.
  - Bigger (remembered for each camera) and full screen (the phone turns to landscape): tap the picture to show or hide the buttons, which hide after 3 seconds. Battery and signal stay on the picture. In full screen the call buttons are bottom left, + (Light, Snapshot, Events) bottom right, exit top right.
  - Talk sends the phone's microphone to the camera over the live connection; it needs the camera or Home Assistant to accept audio from the app. A crash when switching Talk on or off is fixed.
  - When the doorbell rings its tile has Answer, and the live view opens with a big Answer button that turns on the sound and the microphone.

## 0.14.1

- Back to the 0.13.0 camera view. The 0.14.0 camera changes (Answer, Talk, bigger and full-screen views, status icons, timeline) are taken out for now: the buttons overlapped, disappeared in full screen, and Talk crashed (a disposed WebRTC audio track). They will come back with a new design.

## 0.13.0

- Jarvis is full screen only. The small sheet is gone (it kept sliding and was a second layout to keep matching), along with the "Voice opens full screen" setting. He opens and closes the same way as every other pop-up.

## 0.12.9

- Opening Jarvis from the microphone button, the widget or the Quick Settings tile no longer lets Android slide his screen up and down: the system's own open, close and task animations are switched off for it (it runs as its own screen), so only the card slides and the backdrop fades.

## 0.12.8

- A new setting, Classic Jarvis colours (Account > Settings), keeps his original indigo, purple and green instead of following the phone's theme.

## 0.12.7

- Jarvis now uses your phone's own theme colours (the Material You accent colours from your wallpaper) instead of fixed indigo, purple and green: the cloud, the glow behind the microphone, the thinking dots, your message bubbles and the status text all follow the phone.

## 0.12.6

- Every pop-up now opens and closes the same way: the page behind fades dark in place, and the pop-up rises from below and fades in (and leaves the same way backwards). This covers the task editors, the shopping list, light settings, the camera viewers, the media remote and Jarvis. (Small yes/no boxes keep Android's own look.)
- When Jarvis closes himself after "that's it", his screen now leaves with the same exit instead of vanishing.

## 0.12.5

- The dimmed, frosted backdrop behind the small assistant now fades in and out in place. Before, it was part of the window, so it slid up and down with the card. Now only the card slides, and the backdrop (and its blur) fades by itself.

## 0.12.4

- Jarvis says Diane's name properly ("Die Ann"): the house is told to spell it that way for the voice, and the app shows it as "Diane" on screen and speaks it that way in his own welcome.

## 0.12.3

- Jarvis's spoken welcome says "Welcome back Jamie" with no comma, which the voice turned into a long pause before the name.

## 0.12.2

- When you dismiss Jarvis ("that's it", "no thanks", "nothing else", "bye", "thanks"), he answers and then closes instead of listening again.

## 0.12.1

- Jarvis waits longer before deciding you have finished speaking (about 1.7 seconds of quiet after "Hey Jarvis", and a longer pause on the phone's own listening when you tap the microphone), so he cuts you off less.

## 0.12.0

- Press and hold a light, zone or room to open its settings full screen. What it shows follows the light: brightness (with 10 to 100% shortcuts) for a dimmable light, a warm-to-cool slider with Candle, Warm, Neutral, Daylight and Cool shortcuts for a white one, a colour wheel with swatches (and a White tab if it can do white too) for a colour one, and On/Off for a light that only switches.
- A room, zone or group has All lights (one set of controls for the whole group) and Each light (a switch per light; tap one to open its own settings), so rooms that only expose a group can still set each bulb.
- The first time a light with settings is on screen, a one-line "Hold for colours" hint shows under it, until you have held one.

## 0.11.8

- The bottom of a shopping list (and the other full-screen editors) is no longer cut off: there is now room to scroll the last buttons clear of the phone's gesture bar.

## 0.11.7

- Jarvis's cloud now loops smoothly: the colours used to reach the end of their drift and jump back to the start, and also jumped when the state changed.

## 0.11.6

- The small Jarvis cloud in the minimised sheet is no longer cut off in a square: its glow has room to fade out.

## 0.11.5

- Jarvis's cloud is now drawn exactly like the approved design: the same colour positions, soft edges and sizes (the earlier version had the three colours piled on top of each other, with an extra halo and white centre).
- The listening rings follow the design too: small, soft and fading.

## 0.11.4

- Jarvis's cloud is livelier (between the old calm and lively): the colours drift further and a little faster.
- Each action has its own movement: listening blooms outwards in soft rings that grow with your voice, thinking beats like a heart, speaking sends a wave of swelling through the colours, and idle breathes slowly.

## 0.11.3

- The dimmed background behind the small assistant fades in and out instead of sliding down with the sheet, and is frosted (blurred) on Android 12 and newer.
- Jarvis's replies are speech bubbles, in the small sheet and in the conversation.
- In the full-screen conversation the larger Jarvis cloud and his status stay at the top and the chat starts below it.

## 0.11.2

- The glow behind the thinking dots is much smaller and softer: it hugs the three dots.

## 0.11.1

- **Thinking dots:** darker grey, and the colour glow is now exactly behind all three dots (it had been drawn off to the side).
- The small cloud beside his name keeps its indigo, purple and green instead of washing out to white.

## 0.11.0

- **A calmer, cleaner Jarvis.** The small sheet has no coloured bar and uses a small living cloud beside his name; what you said and his answer are
  plain words, with one scrolling row of suggestions and the controls underneath (keyboard, a grey microphone with a soft glow behind it, close).
- **Full screen:** a big, slow cloud while you talk; a Gemini-style colour glow along the bottom edge that strengthens while he listens, thinks or
  speaks; in a conversation your words are a soft gradient pill and his are plain text, with a typing box and the glowing microphone.
- **Thinking:** three small grey dots, each moving in its own time, with one soft glow of all three colours behind them.
- **The microphone's glow is at the very back**, behind the typing box, buttons and suggestions, never over them.
- The cloud moves much more slowly than before.

## 0.10.4

- **Fix: the full-screen assistant is solid again** (it faded to see-through at the bottom, showing the app behind it), and tapping the microphone
  again no longer stacks a second copy on top of the first.
- The microphone button is a plain grey button with the glow clearly behind it, and the orb keeps its indigo, purple and green instead of washing out to white.

## 0.10.3

- **Fix: asking a question no longer starts streaming the microphone to the house.** Home Assistant says "no audio handler" for a text question with a
  null, and the app read that as handler 0, so every question sent audio nobody was listening for (the "non-existing handler 0" errors in Home
  Assistant). Only the wake word listening streams audio now.
- **The voice stays live.** After Jarvis answers (and finishes speaking) the app listens again for your follow-up, and stops by itself after a moment
  of silence; if the house asks you something it listens at once.
- **Jarvis looks more like part of the app:** the glow stays with the conversation, three pulsing dots while he thinks, bubbles sized to their words,
  a tinted background, and the microphone's glow no longer runs off the screen edge.
- **"Hey Jarvis" is easier to find and diagnose:** the first-time and what's-new screens offer to turn it on; Settings shows, when it is on but not
  listening, the last things the voice pipeline did.

## 0.10.2

- **The assistant speaks its introduction.** The first time ever it introduces itself (name, what it can do, what is new), out loud in the house's
  voice as well as on screen; after each update it just says what is new. It plays when you open the assistant (the widget, the microphone, or the
  wake word) after installing a new version.
- **Climate:** the floors' graphs now look like the thermostat cards': the comfort band for the room, humidity limits, smoothed. The floor cards are grey
  again (they had taken the panel's colour, which turned amber whenever one room was warm), and the Home page's Climate icon follows the home's
  climate score (green for a good score).

## 0.10.1

- The assistant looks more like Siri or Gemini: a soft glow of indigo, purple and green clouds that blend and drift, and swell with your voice.
  The text in it is readable again, and it is named from the house's wake word (Jarvis) wherever it appears. A green microphone shows in the
  top bar while it is listening for the wake word, and Settings says why if it isn't. (Needs Church Drive 0.46 in Home Assistant for the name.)

## 0.10.0

- **A wake word for the assistant.** With "Listen for the wake word" switched on (Account > Settings, asks for the microphone), say the wake word
  of the house's Assist pipeline, such as "Hey Jarvis", while the app is open and the assistant opens by itself. The microphone goes to Home
  Assistant, which listens for the wake word and then does the speech-to-text, the answer and the voice, exactly as a Voice Assistant satellite does. It listens
  only while the app is on screen. The assistant is named after its wake word (Jarvis) in its introduction and its title; with no wake word it is
  "your house assistant". Needs a wake word engine (the openWakeWord add-on) and a wake word on the pipeline.

## 0.9.0

- **A voice assistant that looks like part of the app.** The widget, the microphone in the app, the Quick Settings tile and the long-press
  shortcut open it as a sheet over whatever you are doing (over the home screen from the widget, without opening the app); swipe it up for the
  full screen (an orb, then the conversation) and down to close. A turning indigo, purple and green gradient shows when it is listening. What you say
  goes to Home Assistant's own Assist, so lights, heating, the alarm, lists and your own automations all work, and the answer is spoken in the
  house's voice. If the house doesn't understand a sentence it offers to add it as a task. The first time after each update it introduces itself
  and what is new. Account > Settings > "Voice opens full screen" makes the full screen the default. The microphone is asked for the first time.
- **Easier to reach the account and settings:** a round button with your initial, and a left swipe anywhere that doesn't scroll sideways opens it.
- **Manager is one button** in the account panel, opening a page of its sections (people, cameras, reminders...), each its own page; Back goes one step at a time.
- **Security:** the green messages under the alarm fade away after a few seconds, or swipe off sooner; amber and red ones stay (and a green one comes back if it starts to warn). Panels such as Safety fold away when you tap their heading.
- **Climate:** tap a floor (ground, middle, top) to see each room's temperature and humidity graph for the last day.
- **To-do editors are full-screen pages** (edit a task; the tasks to check from shared text), like the shopping list, with Cancel, Save and Delete as the app's own buttons.
- **Consistent colours:** cards inside a dashboard panel (Safety, the climate floors, cleaning, energy, the manager's cards) take their panel's colour, as on the dashboard, instead of grey.

## 0.8.2

- The shopping list page scrolls up and down again, and its bottom buttons are no longer hidden by the navigation bar.

## 0.8.1

- Searching for a shopping-list place shows the results as red pins on a satellite map: tap the right one, then "Use this place".

## 0.8.0

- **Shopping lists: places from a Google Maps search.** Search for a shop anywhere (for example "Lidl Protaras Cyprus") instead of picking a zone, and
  give the list a time as well as a date. A list with a place has a **Navigate** button that opens Google Maps with directions to it. Needs
  Church Drive 0.45 in Home Assistant and a Google Places key in its options for the search.

## 0.7.0

- **Octopus: Last 7 days** replaces Last full day on the Energy page (needs nothing new in Home Assistant). A stacked bar per day in the
  electricity and gas colours, the week's electricity/gas balance as a colour bar, and tap a day for its cost, kWh and cheap-rate share.
  Days Octopus hasn't sent show as gaps with a note saying how far behind each fuel is. It reads the long-term statistics Home
  Assistant keeps, so late days fill in by themselves.

## 0.6.1

- **Shopping is a section of the To-do page**, not a button of its own in the bottom bar (it showed as "Shoppin" and crowded the
  bar). The section comes from the dashboard's To-do page, like the others.
- Shopping uses an indigo blue instead of green.

## 0.6.0

- **Shopping lists** (needs Church Drive 0.43.0 or later in Home Assistant): a **Shopping** page of its own in the bottom bar. Each
  list opens as a full page you can scroll and leave with Back: tick items Bought or Not available, add several at once with commas,
  and change the list's name, people, date and shop places from Edit. A new list can start with what wasn't available last time.
- **A shopping list is one task.** On a to-do list it shows a cart instead of a tick and opens the list when tapped. It is finished
  by finishing its items, never by ticking it. On Home it shows with a cart and no tick too.
- **Sharing shopping**: when shared or spoken text has shopping in it, the check box asks whether it goes on a list you already have
  or a new one.
- A shopping reminder (the list's date, or arriving at a shop) opens that list when tapped.

## 0.5.1

- **Connection fix**: the app no longer sends anything to the house before the sign-in has finished. Sent early, Home Assistant
  took it for a failed sign-in and dropped the connection, which showed as "Can't sign in just now. Trying again…" and made
  voice and share fail. It waits for the connection first.
- **The right message when the house says no**: "Church Drive in Home Assistant needs updating" now shows only when Home Assistant
  really doesn't have the command. Any other refusal says "The house couldn't do that" and what Home Assistant said.

## 0.5.0

- **Smart charge** on the car charger: a **Smart charge** switch under the Start charge button, saying what it's doing
  ("Waiting for the cheap rate, 00:30"). It charges a plugged-in car at the cheapest Octopus rate by itself, and anyone
  picking a mode takes over. Needs the smart charge set up in Home Assistant.
- **A question before charging at the normal rate**: pressing **Start charge** (or **Fast**) when the rate is high and the cheap
  rate is coming up asks **Charge at 00:30** or **Charge now at 25.3p**. The charger widget's Start charge opens the same
  question in the app.
- **Stop shows "Stopping…"** until the charger's readings catch up (they refresh about once a minute; the house now asks for
  fresh ones every few seconds after a mode change), instead of saying "Charging" for up to a minute.

## 0.4.1

- **Update prompts**: the app now checks for a newer version each time it comes to the front, not only when it starts afresh,
  so the update banner shows up without closing the app first. It checks at most every ten minutes.

## 0.4.0

- **Reminders at a place**: in a task's edit box, **Remind me at a place** (Home, or any place the house knows). You're reminded
  each time you arrive there, until the task is done.
- **Done and Snooze on task reminders**, for both place and time reminders. **Done** ticks the task off; **Snooze** asks for
  5, 10, 20, 30 minutes or 1 hour. A time reminder comes back after the snooze; a place reminder comes back after it only if
  you're still there (if you've left, it waits for your next arrival). Needs Church Drive v0.40.0.
- Setting a place is on a task you edit; a brand-new task from the app gets its place when you edit it (the dashboard can
  set it when adding).

## 0.3.1

- **Tasks from text and voice, quicker and clearer**: no waiting box for a quick answer (a small "Adding…" or "Reading…"
  only shows if it takes more than a moment). If the house doesn't have the task inbox yet it now says so straight away
  ("Church Drive in Home Assistant needs updating to 0.39.0 or later"), instead of waiting several seconds and giving a vague
  error. Waiting for the connection still lasts up to about eight seconds.

## 0.3.0

- **Tasks from messages**: highlight text in any app and choose **Church Drive to-do** in the menu, or use **Share** >
  **Church Drive to-do**. The house reads it with AI and splits it into tasks, each on the list it belongs on (shopping,
  cleaning, a person's own, everyone's) with a day if the text gives one. Check them first: untick any, change the words,
  pick a different list, then **Add**. Tasks waiting to be checked (from a voice request, or if you closed the box) show
  when you next open the app. Needs Church Drive v0.39.0 and an AI Task in Home Assistant.
- **Tasks by voice** without Gemini or Assistant: a microphone in the top bar, an **Add task** Quick Settings tile (add it
  from the tile editor), and **Add task** in the app icon's long-press menu. It uses the phone's own speech box, listens only
  when you tap (never in the background), and the tasks go straight onto the right lists; the app shows where each went. There is also an **Add task** widget
  (one cell, just the microphone), and the **To-do** widget has the same microphone beside its heading.

## 0.2.3

- **Car charger**: one button instead of Unlock / Charge now / Pause, always shown on the card. Grey **No car connected**,
  tappable **Start charge** (unlocks if needed, then Fast) while a car's plugged in, and a teal **Charging** while it
  charges (including the 0 W gaps between bursts). The lock isn't shown: the charger reports it as locked even mid-charge.
  The widget has Start charge (and Stop) while a car's plugged in and not charging.

## 0.2.2

- **Car charger widget**: while a car's plugged in, **Unlock** (when the charger's locked) and **Charge now** (Fast; the
  house unlocks the charger) come first, and Charge now becomes **Pause** while charging. A one-row widget keeps them and
  Stop.

## 0.2.1

- **Car charger**: while a car's plugged in, two buttons above the modes, as on the dashboard: the lock ("Locked · Unlock"
  unlocks the charger; "Unlocked" is greyed out, as it locks itself again next time a car's plugged in) and **Charge now**
  (unlocks if needed, then Fast), which becomes **Pause** while charging.
- **Car**: when a plugged-in car's figures are over 20 minutes old, "Updated 20:41" and **Refresh** (wakes the car so it
  sends them now).

## 0.2.0

The first numbered version: everything in the app up to the widgets.

- **Widgets** (Material You, light and dark, see-through, follow the phone's colours; state colours stay):
  Alarm, Lights (one room with all its scenes in their colours, or several rooms), Thermostat, Scenes, Shortcuts, Fan and air
  (any fan, air purifier or air conditioner), Blinds, Vacuum, Car charger, Weather, People, Security summary (up to four rows),
  To-do (the signed-in person's tasks from every To-do category, in their colours), Jobs, Camera, Gauge and Gauge cluster.
  Every size from one row to tall; one-row cards show the buttons that fit and you choose which; tapping opens the right page
  (a camera opens its live view). Long-press a widget, then its settings, to change what it shows.
- **Account panel** sliding from the right: Settings (notifications, location), About (version, update check), and for
  administrators Energy and Devices.
- **Notifications and location from the app**, with no Home Assistant app needed; no permanent notice for location.
- **Sign in** with a Home Assistant username and password (refresh tokens, so it stays signed in).
- **Climate**: graphs matching the dashboard, weather in the Climate section, thermostat Eco switches Heat on first.
- **Security**: alarm above the notices with its countdown, camera events and clips.
- **To-do**: edit, delete and tick off tasks.
- **Icon**: the Church Drive logo as an adaptive, themed icon.

## 0.1.x

Test builds numbered by CI run (0.1.1, 0.1.2 ...) while the app was being built.
