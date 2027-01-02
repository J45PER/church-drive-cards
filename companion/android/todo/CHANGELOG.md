# Church Drive To-Do: changes by version

Its own versions and releases (`todo-v<version>`, and `todo-latest` for the newest test build), separate from the phone app's. The version is set in
`version.properties` here. A change to `core` (shared code) is a change to both apps, so bump both. Newest first.

## 2.19.0

- An off TV now offers its sources for a quick turn-on by itself. The house keeps each TV's input list and its own names for the inputs (HDMI1 is "XBOX") whenever the TV is on, so an off TV shows them all, not only ones linked in TV setup. Tapping one starts its Xbox or Google TV (told by the name), or turns the TV on and picks that input.

## 2.18.0

- Music Assistant's copies of the house's devices no longer crowd the Media page: a copy of a TV or the Xbox in the same room is folded into that device (its card says "Playing · Music Assistant" while the copy plays), and the TV's built-in receiver that Music Assistant calls "Bedroom" is folded into its TV.
- A player that is in no room is left out of the Media page (unless the card's settings name it). What is left over, speakers only Music Assistant knows, sits in a Speakers card, with unavailable ones folded into one row.

## 2.17.0

- A TV that is off now shows its inputs on the card itself (the Xbox, Google TV and anything else linked in TV setup), not only once the card is opened. One tap starts the device and the TV follows.
- While an input or the Xbox is turning on, the card says "Turning on…" and the tapped tile, or the Xbox power button, glows softly in its own colour with two tones drifting round it, until Home Assistant reports it on.

## 2.16.7

- The Xbox card's power button now goes through the console's own remote (the one the TV's Sources tiles use), so it turns the Xbox on and off.
- A TV that keeps saying it is on plain "TV" while its Xbox is on is shown on the Xbox: "On Xbox", the Xbox tile lit and the Xbox keys. A TV that reports a real HDMI input is still trusted.

## 2.16.6

- A slider now sets the light it is showing: after using it on one light, moving to another light's slider no longer changed the first light instead.
- A slider keeps the level you set until the light reaches it, so it no longer jumps back to the old level and then forward again.

## 2.16.5

Shared code only: the Xbox card on the Media page changed.


## 2.16.4

Shared code only: the TV remote's Xbox lookup changed.


## 2.16.3

- Shared code only: the room panel editor in Clive Satellites changed.

## 2.16.2

Opening a project, steps list or shopping list no longer gets stuck on "Couldn't read the shopping lists" if the line to the house drops for a moment: the page tries again every few seconds, and says it can't reach the house while the line is down.

## 2.16.1

The TV card now trusts the streamer: when the Google TV is in use, the card shows the TV on and on the Google TV even while the TV itself says Off or is still on the channel input. The TV settings from the Admin app (input names and devices) are read again each time the Media page opens and the app comes back to the front, so a change shows in the main app without restarting it.

## 2.16.0

Cards that open and close now slide to their new height, and a card that changes layout (the alarm, climate, Gregg, cars, charger and Security page cards) fades the new layout in. In Tasks, the Done and in-the-basket rows show an eye (to show the list) and an eye with a line through it (to hide it) in place of an arrow.

## 2.15.7

The card arrow now moves (V to ^) on every card, including the ones that redraw themselves when they open and close (the alarm, climate, Gregg, cars, charger and the Security page cards). Before, it jumped.

## 2.15.6

Every card that opens and closes now has the same arrow in the same place: the top-right corner of the card. It morphs from a V to a ^ as the card opens, with no circle or ripple, and only the arrow opens the card.

## 2.15.5

- Nothing changes on screen: shared code.

## 2.15.4

- Nothing changes on screen: shared code for the TV setup.

## 2.15.3

- Nothing changes on screen: shared code for the TV cards.

## 2.15.2

- Nothing changes on screen: shared code for the TV cards.

## 2.15.1

- **Projects has a new icon**, a board with columns.

## 2.15.0

- Nothing changes on screen in this app (shared code for the new TV cards).

## 2.14.1

- Sliders no longer have the white handle. The fill alone shows the level, and its end turns lighter while you drag. The light Colour temperature bar shades the part past your setting instead.

## 2.14.0

- The Today button on the Calendar page is dressed for special days (England), with a different animation inside the circle for each: snowfall at Christmas (24, 25 Dec); rockets and bursts at New Year (31 Dec, 1 Jan); colour-changing stripes with a white number at Easter (Saturday, Sunday); an orb web and a swinging spider at Halloween; a fire under a night sky on Bonfire Night; a glowing poppy on Remembrance Sunday; floating hearts on Valentine's Day; confetti and balloons on Mother's Day and Father's Day (in different colours); a stack of pancakes with an orange wedge on Pancake Day; and a Tudor rose on Union flag blue on St George's Day. Dates that move (Easter, Mother's Day, Pancake Day, Father's Day, Remembrance Sunday) are worked out in the app. Still when the phone's animations are off.

## 2.13.1

- Calendar page: an item Clive wrote reads "Task From (logo) Clive" when it is a task and "Reminder From (logo) Clive" when it is not (bins, shopping steps).
- "Not a task" is no longer written under an event: its icon already says it.

## 2.13.0

- Calendars sheet: a **Reorder** button shows a grip on each account so you can drag them into your order (the + form lists them so). The accounts are no longer split under Google and Outlook headings.
- A **Default Tasks Calendar** drop-down at the foot of the sheet picks the calendar the + form starts on. It wears a soft blue pill across its row.

## 2.12.2

- A task ticked (or unticked) on the Calendar page stays that way when you come back to it. The tick written into other calendar apps is now ✅ (older ✓ ticks are still read, and rewritten the next time the house syncs).

## 2.12.1

- Calendars sheet: the heading symbols (tasks, show, reminders) are centred over their switches; before, only the reminders one was.

## 2.12.0

- Calendars sheet: each account has one row of symbols above its switches (tasks, show, reminders) in place of a task symbol on every line.
- New third switch (teal, with the Clive notification symbol) for each calendar: reminders for its events that are not tasks. It starts on. A task always reminds.

## 2.11.4

- A task Clive wrote to the calendar wears the task icon (the checklist), not Clive's logo, and goes lime with a tick when it is ticked, like the other tasks.
- Editing a task you opened from the Calendar now takes you back to the Calendar when you save, delete or close it, instead of leaving you on the Home page.

## 2.11.3

- On the Calendar, a task Clive wrote there (yours, shared or cleaning) ticks and unticks when you tap its circle, and pressing and holding opens it in the task editor. Before, holding gave a message at the bottom that never went away.
- Messages at the bottom of the Calendar page now clear themselves after a few seconds.

## 2.11.2

- Marking a repeating event (like Payday) as not a task, or giving it a category, now updates every date of it straight away instead of only the one you tapped.

## 2.11.1

- Two more categories in the list for calendar items that are not tasks: Garden and Catch-up (the Home Assistant release 1.50.0 guesses them).

## 2.11.0

- **Categories for items that are not tasks.** On the Calendar, an item that is not a task (marked "Not a task", or on a calendar with tasks switched off) now wears a category in its right-hand circle: Payday, Birthday, Anniversary, Visit, Holiday, Appointment, Bills, School, Work, Travel, Bins, Medical, Meeting, Call, Exercise, Shopping, Car, Pet and vet, Repairs, Music, Film and TV, Meal, Delivery, or Event. Clive guesses it from the title. Tap the circle to pick another from a list (his guess is marked); the same choice is a Category row straight under Calendar in Manage event and New event. When you change one, Clive remembers it for the whole house.

## 2.10.6

- Shared update: the media panel's Source is now a pop-up with inputs and apps apart (the same change as the Clive app 2.11.0).

## 2.10.5

- Shared code update (no visible change here).

## 2.10.4

- Shared code update (no visible change here).

## 2.10.3

- Shared code update (no visible change here).

## 2.10.2

- Shared code update: the Media panel and the Personal devices category (no visible change here).

## 2.10.1

- Shared code update: the app keeps who is signed in so restricted devices stay visible while the house answers (no visible change here).

## 2.10.0

- **Church Drive calendar and Manage event.** Press and hold an event card to manage it: change its calendar, title, date and times, reminder and people, mark it a task or not a task, or delete it (with a confirmation). The house's shared **Church Drive** calendar appears for everyone once an administrator signs it in (Clive Admin → House calendar); it cannot be removed or made primary here.
- **New event** picks the calendar from a drop-down (colour dot and name, Church Drive first), the reminder from hours and minutes wheels (with Default and No reminder), and can invite people (house people or any email).

## 2.9.2

- **Outlook sign-in never shows the code box behind your back.** Tapping Outlook opens Microsoft's page and returns you to the app; if the house is slow to answer it says so instead of starting the old code sign-in, and any code sign-in left waiting is dropped. (The calendar switches and colours that did not respond are fixed in the house, HA 1.42.1.)
- **Swiping the agenda no longer swipes the months behind it.** The whole agenda panel takes the touch, including its header and empty space.
- **The Calendars and New event sheets stop short of the top.** They no longer cover the top and bottom bars; the dimmed page above them closes them when tapped, and the handle drags them down.
- **Calendar switches and colours change at once.** They no longer wait for the house to answer before moving (they go back, with a note, if it can't be saved).

## 2.9.1

- **Removing a calendar account takes a press and hold.** The X on each account is gone. Press and hold the account's email for "Remove account", then confirm "Remove this account?". Nothing is removed by one tap.

## 2.9.0

- **Rename and hide calendars.** Press and hold a calendar in the Calendars sheet for Rename or Hide. A name of your own (to tell two accounts' "Calendar" apart) shows everywhere in the app and stays on this phone only. Hidden calendars leave the sheet and the New event form; the "Hidden calendars" row at the foot of the sheet shows them again. Their events still follow their switches.

## 2.8.0

- **Outlook sign-in sends you back to the app.** Tapping Outlook opens Microsoft's page and, once you have signed in, returns you to Tasks with the account already added (like Google). Needs HA 1.42.0 and the house's address added as a redirect in the Microsoft app (docs/CALENDAR.md); an older house still uses the code.
- The code sign-in's three buttons (Cancel, Open the page, I've signed in) are on one row.

## 2.7.2

- **Calendar swipe moves only the dates.** The month name and the arrows stay still while the grid slides.

## 2.7.1

- **Four more avatars:** Missile Toad, Spark, Robot and Ghost join the premade pictures on the Personalisation page (sixteen now). Needs HA 1.41.1 to be chosen.

## 2.7.0

- **Calendar: swipe up or down to change month.** The month follows your finger, then slides out and the next slides in.
- **Profile picture** in the round profile button, the colour fix and the more reliable background cache (shared with the Clive app 2.6.0). Needs HA 1.41.0 for avatars.

## 2.6.4

- **Updates download in the background.** Tapping Update on a Play update now downloads it while you carry on (a blue "Downloading update..." card), then a pop-up says "Update complete, press to relaunch app" with only a Relaunch button. A required update still uses Play's full-screen update; if Play refuses a background update the app falls back to that, then to the Play page.

## 2.6.3

- **Notices open the Tasks app.** Tapping a notice about a task, a bin day, shopping or a calendar event opens this app on it (the task, the Shopping tab, the Calendar tab). Needs Clive 2.5.6.

## 2.6.2

- **Calendar rows.** Bin days wear the Bins colour with the bin's own circle and icon (one row per bin); cleaning tasks the Cleaning colour and icon. Each row says "09:00 | From Family Calendar" or "All Day | From (Clive's logo) Clive". Needs HA 1.37.2.

## 2.6.1

- **Cleaning and bins in the calendar.** Bin days show a chip for each bin going out; cleaning tasks wear the Cleaning colour. Needs HA 1.37.0.

## 2.6.0

- **Clive calendar.** Make an account primary in the Calendars sheet; it gets a Clive calendar (his logo, always on) holding your dated tasks and steps. Clive's events show his logo in your list's colour. Needs HA 1.36.0.

## 2.5.5

- **Back.** Back on any page goes to Home (then asks before leaving), not to the page before.

## 2.5.4

- **Clive Tasks.** The Home title is "Clive Tasks", with Clive in bold.

## 2.5.3

- **Top bar icons.** The icon is on the left of the title in the title colour, and each tab shows its own icon (Home keeps the app icon).

## 2.5.2

- Shared parts changed (the Background setting knows the walkthrough, sheets can have no dimming); nothing visible changes here.

## 2.5.1

The top bar is now the same acrylic as the bottom bar (the page blurs behind it through a 70% tint, with a faint line under it) and the page scrolls under it. "Clive" and your name are in bold in the title, and the app's icon sits to the right of it.

## 2.5.0

The top bar is now the slim one with its scrolled colour on every screen (it started tall and black before a scroll).

Background: the design's opacity is a level from 1 to 10 (10 is 5%, 1 is 0.5%), and App colours follow each page's own tone and live state (Lights amber, Security and Home the alarm, Climate heating or cooling). Each tab uses its own tone (Tasks, Calendar, Shopping, Cleaning, Projects).

## 2.4.4

Calendar: previous and next day arrows either side of the date in the agenda, to move between days (a swipe opens the sidebar).

## 2.4.3

Fix: the + button on the Calendar no longer crashes the app (the calendar chips in the New event sheet were set to scroll up and down inside a sheet that already scrolls; they now scroll sideways).

## 2.4.2

Fix: the Background now shows behind the main screens (their base colour hid it).

Back on the first page now asks "Leave?" (Stay or Leave) instead of closing the app, and Back on a page goes to the page you were on before, not straight to the first page.

## 2.4.1

Shows the Background chosen in the Clive app behind every page (the Calendar uses lime, green and amber for App colours). Nothing changes until one is chosen.

## 2.4.0

- **A Tasks switch on each calendar.** In the Calendars sheet, turn Tasks off for a calendar (Holidays, a family calendar) and Clive never offers or marks its events as tasks; they lose their circle. Needs Home Assistant 1.32.0.
- **Thirty calendar colours** (each of the ten with a lighter and a darker shade).
- **The agenda follows your finger.** Drag the handle up or down and the panel moves with it, then settles; the panel is acrylic like the other panels.

## 2.3.1

- **Outlook code copies with a tap.** Tap anywhere on the code row in the Outlook sign-in to copy it; it says Copied for a moment.
- **Outlook sign-in no longer gets stuck.** Coming back to the app checks the sign-in at once, and the code window has an "I've signed in" button that checks on demand. If the sign-in ended while the app was in the background, the new account is shown rather than asking for the code again.
- **Back to the app after Google.** The "Google connected" page opens the app again by itself and the new account shows at once. Needs Home Assistant 1.31.2 or newer.

## 2.3.0

- **A Calendar page.** Your Google and Outlook calendars on a new page on the bar: a month, and the day's agenda sliding up on an acrylic panel (pull it up to see more; the date button goes back to today, the calendar button shows or hides each calendar and gives it a colour). Add an event from the plus in the agenda; it is written to the real calendar. Clive picks out the clear to-dos; press and hold the circle on an event to say it is a task or not a task (he learns from each answer), and tap a task's circle to tick it off, which puts a tick in front of its title in the real calendar. Tasks from your calendar are on the Home card too, due at the event's time. Needs Home Assistant 1.31.0 or newer with the calendars set up (docs/CALENDAR.md).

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

- The Tasks card on Home takes its new look (neutral card, a colour for each list) from shared code; nothing else changes here.

## 1.16.0

- No change for Tasks (shared code only).

## 1.15.0

- **Shared tasks can be for named people, and tasks can remind at a place.** The Edit task page has a **For** drop-down on the shared list (Everyone by default; tick people; only they see it and are reminded) and **Remind me at a place** on every list (My List too), as the Clive app has. Needs Home Assistant 1.14.0.

## 1.14.0

- No change for Tasks (shared code only).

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
- Clive Tasks: shopping shows Frequently purchased items on the list (Clive adds what you buy often; the cross takes one off), labels for items added from Last shop or that were not available last time, and a Last shop button under the card. Finish now clears the basket. Needs Home Assistant 1.10.0 or newer.

## 1.10.0

- A "Home Assistant updating" pill (blue) while the house is down for an announced update, instead of "No connection". The restart pill stays until the entities have settled. About shows the Home Assistant Core and Supervisor versions.

## 1.9.0

- Shopping: the quantity in an item's edit sheet is a box you can type in, with rounded square − and + buttons and a warning above 10. The Tasks page makes room for the keyboard so the add-item box stays in view. Scanned product names keep their numbers instead of reading them as a quantity.

## 1.8.1

**Shorter, plainer wording.** Descriptions under settings and cards are gone where the title says it (titles only), dialogs and errors are one short line saying what happened and what to do, and placeholders sit inside the boxes. Names are Clive and Tasks everywhere (no more Church Drive or To-Do). Some titles are clearer: Task counter, Notifications Manager, People Manager, Heating access, Entrance PIN, Push alerts, Battery use, Wake word. A failed save now reads "Couldn't save. Try again."

## 1.8.0

**Choose a shopping item's aisle, and add your own.** The edit sheet has an Aisle drop-down (Other… adds an aisle), and the product is put in that aisle every time, by barcode or by name ignoring size. The pack size is a box to type in, asked once (or when Clive is not sure) with an Update pack size button after. Boxes have their title above them. Shopping aisles is in the menu: reorder, rename, remove, and Forget a remembered product. What Clive could not place is now Unsorted, not Other.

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

- No change (version moves with the apps).

## 1.5.1

- Bins: the black bin is a soft black (it was a pale blue-grey that nearly disappeared on the card).

## 1.5.0

- No change (version moves with the apps).

## 1.4.1

- No change (version moves with the apps).

## 1.4.0

- Coming up card on Home: Clive's actions for the next day and this phone's timers and alarms. A blind's card shows Next action and the next 24 hours as full-width pills (More opens the blind's page). Timers and alarms: ask Clive on the phone; they ring from the phone itself, with or without the house, and the Upcoming page lists them with where each is set. Needs Home Assistant 1.4.0 for the shared list.

## 1.3.0

- No change (version moves with the apps).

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

- New: Bin days. A Bins card on Home shows which bins go out next in the council's colours, and opens a Bins page where you fill the schedule from a photo of the council's calendar, from Bolsover's own lookup (your address number) or by hand, checking it before it is kept. Everyone gets a "Bin day" notice the evening before, a nudge when the dates are running low, and a nudge before each bank holiday to photograph the council's holiday calendar.

## 0.225.0

- No change in this app (Clive Admin's House PIN page can now show the PIN for 15 seconds).

## 0.224.0

- No change in this app (Clive Admin's House PIN page is now behind the phone's fingerprint or screen lock).

## 0.223.0

- No change to this app (shared code).

## 0.222.0

- **Unknown barcode: take a photo first.** When Clive doesn't know a barcode, the sheet now offers **Take a photo of it** (the camera opens on Product mode) with **Type the name instead** underneath. Clive reads the product from the photo and remembers it under that barcode, so the next scan is instant. If the photo can't be read, the same choice comes back.
- **Ticking is for Shopping mode.** The Shopping tab's main list no longer has tick boxes or Bought / Not available: it is for adding and editing (the pencil). Items are ticked off in Shopping mode, started by the new always-there **Shopping mode** button at the top of the tab (or from Home when someone is at a shop). The walk-through says so.

## 0.221.1

- The Shopping walk-through's card stays in one place (the top, below the status bar). It also explains the camera: it lights the Snap button, then shows a picture of the camera screen with a barcode and the "Added" message. Nothing is added by it.

## 0.221.0

- New: a walk-through of the Shopping list. A spotlight tour on the real page (open Shopping, add an item, tick it off, Clive's suggestions, plan a trip): one control stays lit and tappable, and the tour moves on when you do the step. It starts by itself once, with Skip, and Settings > Shopping walk-through plays it again.

## 0.220.0

- No change to this app (shared code).

## 0.219.1

- No change to this app (shared code; the fix is in Clive Admin).

## 0.219.0

- The update notice is now an acrylic pop-up over everything that stays until the app is updated: no Later, and neither Back nor a tap outside closes it. It replaces the banner and the once-a-day question.
- The to-do card on To-Do Home is a fixed height (room for three rows), so nothing below it jumps whether it shows no task, one, two or three.

## 0.218.2

- No change to this app (shared code).

## 0.218.1

- No change to this app (shared code).

## 0.218.0

- No change to this app. A test for Shopping mode clearing when someone leaves the shop.

## 0.217.0

- **No "I'm shopping" button.** The Shopping tab no longer asks "Going shopping?". The banner only appears when someone has arrived at a shop, saying who is there, with Done for you.
- **Shopping mode row on Home only while someone is at or near a shop.** It disappears again once they leave.

## 0.216.0

- **Shopping mode.** A page for the shop: the list grouped by aisle, with In trolley, Not available and Found it on each item. Items you need more than one of get a stepper (2/3) and a Confirm button; the part you could not get carries over to next week (never added together). Finish asks about anything left over: keep it for next week or not needed. Home shows a 2-high Shopping mode row.

## 0.215.0

- **Edit and delete shopping items.** A pencil on each Shopping list item opens an edit sheet: its words, a note, the **pack size** (Single, 4, 6, 8, 12, 24 or your own number, shown as "Pack of 8"), how many to buy, and Delete. Tapping the item itself now opens Bought / Not available (the cross is gone).
- **Snap says the pack size.** When Snap adds an item it guesses the pack size (from the barcode, what you set before, or the photo) and the toast reads "pack of 8, on Shopping".

## 0.214.0

- No change to this app. Snap to Shop gets a settings page on the website, and photos can be kept for 1, 3, 7 or 14 days.

## 0.214.0

- **Snap to Shop camera:** a new **Auto** mode, on by default (a barcode in view is read at once; tap the shutter and Clive decides whether the photo is one product or a list or receipt), with small Barcode, Product and List buttons when you want to choose. A **torch** button on phones that have one. The camera button now has Clive's own drifting-cloud look in the shopping coral instead of a plain circle.

## 0.213.0

- New colours for the Gifts, Clothes, Wish list, Home and DIY, Garden and Pets shopping lists, and new icons for them (person with an outline head, star, paw print, house with a spanner). The To-Do app's Snap sheets show them.

## 0.212.0

- **Snap to Shop.** A camera button above the Clive button, on every tab. Scan a barcode, photograph a product, or photograph a list or receipt; the items go on the right shopping list, with Undo. Clive asks which list when he is not sure, and to make a new one (Gifts, Clothes) when none fits. The first use asks to use the camera.

## 0.211.1

- The top card on Home no longer has the **To-do** button (it only led to the page you are on).

## 0.211.0

- **Steps** and **Projects** are now buttons (a progress ring, the name, what is next) that open the list's own page, instead of expanding in the card. A steps task in My list can be tapped to open it. Steps are orchid. Lists can be in order or any order.

## 0.210.5

- The **Steps** section on Home has a **New steps list** button, so a steps list can be made in the To-Do app (it was only possible from the main app).

## 0.210.4

- The **Steps** section is on the Home page even when you have no steps lists (it says so), instead of vanishing.

## 0.210.3

- The top box on Home (in the phone app, Clive Admin and the To-Do app) now includes the Cleaning list: a chore for you, or for everyone, shows there when it is due (or overdue), with a tick, like the other lists. A repeating chore still waits until it is due within 2 days.
- The **From the house** section is on the Home page even when there is nothing from the house (it says so), instead of vanishing.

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

- **Clive offers the weekly grocery shop** as a trip, from the evening before, on the Shopping tab.

## 0.196.0

- **A proper Shopping tab.** The main list by aisle with quantities and notes, Clive's suggestions, who is shopping now, and trips that open into the full-page list.

## 0.195.3

- No change; the version moves with the house.

## 0.195.2

- No change; the version moves with the house.

## 0.195.1

- No change; the version moves with the house.

## 0.195.0

- No change; the version moves with the house.

## 0.194.2

- No change in this app; version kept in step with the others.

## 0.194.1

- No change in this app; version kept in step with the others.

## 0.194.0

- No change in this app; version kept in step with the others.

## 0.193.5

- No change in this app; version kept in step with the others.

## 0.193.4

- No change in this app; version kept in step with the others.

## 0.193.3

- No change in this app; version kept in step with the others.

## 0.193.2

- **Task icons are the house's own.** The summary at the top shows a person for your list, a group for shared, the cart for shopping and the checklist for steps, in place of a flag.

## 0.193.1

- **Task icons are right again.** The flag, people and cart icons show as in the phone app, in place of the (i) on every task.

## 0.193.0

- **Reminders on a task.** On Edit task, a task with a due time can remind you at the time or 5, 15 or 30 minutes, 1 or 2 hours or 1 day before. The house sends it to your phone (through the Church Drive app); tapping it opens the task here. Needs the Home Assistant integration 0.193.0.
- **Overdue tasks** are announced when they pass due and then each morning at 09:00 until done, with Done and Snooze. Choose who gets them in Manager's Notifications (To-do reminders, Overdue to-dos).
- **No counts on the page buttons**; the summary at the top says what is waiting.
- **Number on the app icon** (Settings, off by default): how many tasks are due today or overdue. It updates when the app reads your lists.

## 0.192.0

- **Rename a step.** On Edit project each step is a box you can change, with a cross to take it out; Save keeps what you changed and whether it was done. Needs the Home Assistant integration 0.192.0.

## 0.191.3

- **Edit a project.** Open a project and tap Edit project: its name, Mine or Shared, aim-to-finish date and steps (take one out), or delete it. New project is made on the same kind of page, and can have a date.
- **Acrylic pages.** Edit task and New or Edit project have the coloured ground of their list and a title bar the page blurs behind.

## 0.191.2

- **Edit task looks like the app.** It is the full page in the list's colour, with text boxes on a faint wash (no outline), tile choices for the day, repeat and who is reminded, the calendar and the clock to pick a date and a time, and tile Cancel, Save and Delete buttons.

## 0.191.1

- **A task that can't be saved says why.** "Couldn't save ..." now adds the reason: there is no line to the house, the house didn't answer, or what the house said when it refused. A task added while the line is down stays on screen and is sent as soon as the line is back.

## 0.191.0

- **Four pages, like the main app.** Home (My list, Shared, Steps and From the house), Shopping (the house's shopping list, which was missing here), Cleaning and Projects. The to-do highlights from the main app's Home page sit at the top of every page, page titles are white, and each section has its heading outside its cards.
- **Steps lists** assigned to you or shared with you show on Home, each as a card that opens to its steps; tick them off or add one.
- **Projects.** A longer checklist, Mine or Shared, with a progress bar. Start one with New project, add and tick steps, delete it when it is no longer wanted; finished projects are kept under Finished.

## 0.190.2

- **A task you add is no longer lost.** It shows in the list at once and is kept once the house confirms it has it. If the house doesn't answer, the app says "Couldn't save ..." under the list and takes the task off, so you can try again. Before, a task sent while the connection was down vanished without a word.

## 0.190.1

No change to this app; it ships with the shared version.

## 0.190.0

A website edit waiting to be checked now shows as a task on an administrator's own list ("Colours edit waiting").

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

No change to this app; Clive Admin now opens it, on a task, from its Home page.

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

- The air purifier's device page has Display by mode: for each mode, Leave, Off, Dim or Bright (Sleep turns the display off until you change it).

## 0.164.3

- The air purifier's Display Off button has its own icon, the sun with a line through it.

## 0.164.2

- The air purifier's Display control is three buttons: Off, Dim and Bright.

## 0.164.1

- The air purifier card has a Display control: Off, a slider with a notch for each brightness (Dim, Bright) and On.
- An air purifier is no longer counted as something left on when everyone is out.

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

- The house jobs list is sorted by person (Everyone first), then by how urgent they are (safety alarms first, updates last) instead of in the order they were made.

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

- To-Do has the same status pill as the Church Drive app at the top of the page: "Connecting", "Updating", "No connection" (tap to try again) and "Home Assistant restarting". Pull down on any page to refresh the connection. The pill at the top of the page shows it: "Pull to refresh", "Release to refresh", "Updating" and then "Up to date". 

## 0.134.0

- No change (this release adds the cards, icons and layouts editors to the Manager website and Home Assistant).

## 0.133.0

- No change (shared code gained the Energy page's cards and the Octopus logo, used by the phone app and Clive Admin).

## 0.132.0

- No change (shared code gained a tab version of Device health, used by Clive Admin).

## 0.131.0

- The launcher icon is a little smaller and centred on its visual weight, so it sits evenly beside the other Clive apps.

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

- The main app's look: coloured page title, each task on a faint wash with light icons and text, a washed add-a-task field.

## 0.113.0

- The update banner is the main app's: a blue card with the glow.

## 0.112.0

- The task card has the same glow as the phone app's cards.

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

- Live colours (see the phone app): the tab colours follow Home Assistant.

## 0.104.3

- Readable colours in the dark (see the phone app): the tab colours that were too dim for their ground are lifted just enough to read. The Cleaning tab uses Gregg's palette.

## 0.104.2

- No change to this app; version kept equal to the others.

## 0.104.1

- No change to this app; version kept equal to the others.

## 0.104.0

- **Update notice.** A newer version shows a banner at the top and a question that opens by itself once a day, as in the main app; a Play install uses Google Play's own update screen (before, only test builds from GitHub got a banner). The house's own colours replace Material You (see the phone app), and each tab (My to-do, Shared, Cleaning, From the house) has a palette of its own.

## 0.103.0

- No change to this app; version kept equal to the others.

## 0.102.0

- No change to this app; version kept equal to the others (the assistant's feature log has a new entry about overnight heating).

## 0.101.0

- No change in this app. Icons and cards are now also available as files from Home Assistant (docs/CLIVE-ASSETS.md); the app does not read them yet.

## 0.100.1

- The to-do clock icon uses the common clock hands.

## 0.100.0

- Clive icons throughout.

## 0.99.0

- No change to the To-Do app; the version number moves with the other apps.

## 0.98.0

- No change to the To-Do app; the version number moves with the other apps.

## 0.97.0

- Every icon signed off in the icon audit up to #37 is now built in. New in this version: the climate set (thermometer, thermostat and its auto form with Clive's mark, the leaf, a house with a thermometer), Gregg's status icons rebuilt from the common house, !, bolt and pause bars (and the standard Gregg now replaces the plain robot on the Cleaning tab, the home panel and the watch), our own broom, the Devices icons by type (server or hub, phone or tablet, network, screen), people (a person, a group, an administrator), the shopping cart (empty and all bought), the calendar (today, done, a time, cancelled, moved on), the Send arrow, volume (low, medium, high, max, off and mute, with the speaker, subwoofer and the two smart speakers), the Wi-Fi cone (rounded, with empty and unknown) and the whole weather set.
- The satellite volume badge and the Satellites app's Wi-Fi icons use the new shapes. Where a screen used a Material icon for any of these (To-Do's Mine and Shared, shopping, date, Send, the Cleaning tab and the Devices page), it now draws the house's own, and so does any Home Assistant icon name that means the same thing (for example `mdi:weather-partly-cloudy`, `mdi:cart`, `mdi:account-group`, `mdi:wifi-strength-2`).
- In Home Assistant the same shapes are an icon set of their own, `cd:` (for example `cd:weather-rainy`, `cd:cart`, `cd:thermostat`), so any dashboard card can use them.

## 0.96.0

- The signed-off icon audit (#1 to #26) is built in. Everywhere the apps drew a Material icon for one of these, they now draw the house's own: add, minus, close, back, the chevrons, info, sign out and in, check for updates, the eye (and its crossed-out form), the location pin, history, the whole battery (every 10%, charging, low, unknown), the shield family for the alarm (home, away, night, disarmed, arming, triggered, signing key), the padlock and key, the lightbulb (on, off, lit, group), the lightning bolt, the light scenes (sun, half sun, flower, moon, palette), the settings cog, the notifications chat, the House, the To-Do logo and the play, pause and stop controls at one size. Any Home Assistant icon name that means one of these (for example `mdi:lightbulb`, `mdi:battery-60`, `mdi:shield-home`, `mdi:map-marker`) is drawn the same way, so the dashboards and cards match. Lights with their own icon from the Hue pack keep it.
- The satellite badges (add, settings, voice, location, updates, history), the widgets and the Satellites app's own buttons use the new shapes too.

## 0.95.6

- Clive's microphone has a longer capsule (72 tall, was 64), in his mark and on the speak button.

## 0.95.5

- The Notifications row uses Clive's own chat icon instead of the Material bell.

## 0.95.4

No app changes.

## 0.95.3

No app changes.

## 0.95.2

- The To-Do logo drawable is simplified so it loads safely.

## 0.95.1

- Clive's own microphone replaces Material's on the button that speaks to him. The House tab and its jobs use the house's own house, and the Cleaning tab shows Gregg.

## 0.95.0

No app changes.

## 0.94.2

- Fixed the To-Do splash: the clip is solid white again, with a clean gap cut round it, instead of half hollow where it overlaps the board.

## 0.94.1

- Fixed the crash when opening the settings sidebar: the new cog icons' drawing data was too long for Android to read, so it is now simplified (same look).

## 0.94.0

- The app is now called **Clive Tasks**. Its splash reads "Clive" large, and "Tasks" slides in beside it as the logo changes.
- The splash screen starts on Clive's idle logo, whose two squares become the clipboard's edges, then the clip grows in and the tick lines are drawn. Plays once.
- The account panel's "Open Church Drive" row uses the Church Drive logo (one colour) and Settings uses the new rounded cog.

## 0.93.0

No app changes.

## 0.92.0

Shared code change only: the connection to the house (in `core`) asks the house whether Google push can reach the phone. No visible change in this app.

## 0.91.0

No app changes. The People card's old-location warning now points to the Church Drive app (Share my location, then Allow all the time and Unrestricted battery) instead of the Home Assistant app.

## 0.90.0

- The sign-in page and the round initial button are the shared ones (the same code as Satellites). No other change; the Clive button already matches the main app's (0.88.0).

## 0.89.0

- No change. The shared splash screen can now show an app's own animated mark (used by Satellites).

## 0.88.0

- The Clive button is the main app's (shared in core).
- No other change to this app; version moves with the shared number (the Octopus charging plan is its own card; Boost removed from the charger card).

## 0.87.0

No app changes. The Home Assistant integration now removes a phone's old duplicate Church Drive app registrations, locates people from this app only and sends notices only to this app.

## 0.86.0

- No change to this app; version moves with the shared number (Which car is plugged in: Primary / Additional; the ID.5 on the Car card). A `core` change: the notification buttons Primary and Additional.

## 0.85.0

- Version moves with the shared number. No other change.

## 0.84.0

- No change to this app; version kept equal to the others (the assistant's feature log has a new entry about the shorter pause).

## 0.83.0

- Version moves with the shared number. No other change.

## 0.82.0

- Same trusted-apps list as the phone app (includes the Satellites app). No other change.

## 0.81.0

- Version moves with the shared number. No other change.

## 0.80.0

- One version number for every Church Drive app and the Home Assistant integration from here (`node tools/versions.mjs`, docs/VERSIONING.md). To-Do moves from 0.54.4 to 0.80.0 with no other change.

## 0.54.5

- No change to this app; version kept equal to the phone app.

## 0.54.4

- No change to this app; version kept equal to the phone app.

## 0.54.3

- No change to this app; version kept equal to the phone app (Activity log: devices changed outside Home Assistant).

## 0.54.2

- Shared code now shows times in both the device's and the home's time zone when they differ (no change in the To-Do app itself).
- Asking Clive about tomorrow's weather (or the day after, up to five days) now shows that day's card, with its high, low and hours, instead of only speaking. Today's weather card also shows today's high and low (after midnight it was showing yesterday's). Listening: the phone now asks its own noise suppression to quieten a television or a fan behind your voice, and Clive decides you have finished speaking after 0.9 seconds of quiet instead of 1.2, so he moves from listening to thinking sooner.
- Time zones: the phone now tells the house which time zone it is in. When it is not the home's, Clive gives the time where you are as well as the home time ("It's 14:05 here, which is 12:05 at home"), says which times are home times, and treats "here" as where you are. Between midnight and 03:30 (your time) when you say tomorrow, he first asks whether you mean today or tomorrow, naming both days, in case you have not been to bed yet.

## 0.54.1

- No change to this app; version kept equal to the phone app (Activity log filters).

## 0.54.0

- No change to this app; version kept equal to the phone app (the new Activity log for administrators).

## 0.53.1

- No change to this app; version kept equal to the phone app (a camera left in landscape no longer locks the screen).

## 0.53.0

- Shared code changed (the assistant's feature log has a new entry about the heating and the alarm). Nothing else changes in this app.

## 0.52.9

- No change to this app; version kept equal to the phone app (the watch swipe is smoother).

## 0.52.8

- Each thermostat's card now has a line at the bottom saying who looks after it ("Clive controlled", "Clive controlled · paused until 12:24" or "Manual"). Tapping it opens that thermostat's settings: Clive controlled or Manual, the comfortable range (a half degree at a time, with what he waits for before acting), the pause with a button to end it now, and the last thing he did. The two thermostat switches are gone from Settings.

## 0.52.7

- Clive's cards now show the right crest for Europe's big clubs (Barcelona, Paris Saint-Germain, Bayern, Inter, Real Madrid and the like): they come from a fixed list instead of a name search that missed some and found another sport's club for others (Bayern's basketball team, "Intercity" for Inter).

## 0.52.6

- Clive's league fixtures card could come up with dates and times but no teams or competition logo when he sent the games in a different shape: the house now accepts either shape, and the card also takes team names given as plain text and finds the competition's logo from its title. Clive no longer leaves a gap between himself and the keyboard (the page showed through above the keys): he now measures where the screen really ends instead of guessing.

## 0.52.5

- Clive's automatic heating is slower to act and aims 1°C cooler: downstairs 18 to 21°C and upstairs 15 to 19°C, with the heating target only raised once a room is more than 1.5°C below the bottom of its range, and lowered once it is 1°C above the top. Each thermostat now has its own switch in Settings (Downstairs heating, Upstairs heating): Controlled by Clive, or Manual so he leaves it alone. This replaces the single house-wide switch.

## 0.52.4

- Version kept in step with the phone app (the Security page's alarm colour). No change to this app.

## 0.52.3

- Clive's automatic heating now only adjusts the target temperature of a zone that is already heating, and never turns the heating on, off or to eco by himself. A new switch in Settings ("Clive adjusts the heating") turns his automatic adjusting off for the whole house.

## 0.52.2

- Clive's cards (fixtures, scores and the rest) were lost after the phone's line to the house had dropped and come back, because the house forgets what the app is listening for; the app now starts listening again at every question. The keyboard now folds away as soon as a question is sent and again when the answer arrives.

## 0.52.1

- Version kept in step with the phone app (the Cleaning page's settings and part bars). No change to this app.

## 0.52.0

- Version kept in step with the phone app (a new Cleaning page, Clive's show more). Shared code changed. No change to this app.

## 0.51.4

- Version kept in step with the phone app (watch smoothness and fit). Shared code changed. No change to this app.

## 0.51.3

- Version kept in step with the phone app (league fixtures card). Shared code changed. No change to this app.

## 0.51.2

- Version kept in step with the phone app (house icons, Clive fixes). Shared code changed. No change to this app.

## 0.51.1

- Version kept in step with the phone app (Gregg's mode and dock icons). Shared code changed. No change to this app.

## 0.51.0

- Version kept in step with the phone app (Gregg's level icons). Shared code changed. No change to this app.

## 0.50.1

- Version kept in step with the phone app (card logos). Shared code changed. No change to this app.

## 0.50.0

- Version kept in step with the phone app (Clive's card icons and new card layouts). Shared code changed. No change to this app.

## 0.49.0

- Version kept in step with the phone app (Clive's cards, Gregg's icon). Shared code changed. No change to this app.

## 0.48.3

- Version kept in step with the phone app (Gregg's new icons). No change to this app.

## 0.48.2

- Version kept in step with the phone app (a rebuild to test the automatic Google Play upload). No change to this app.

## 0.48.1

- Version kept in step with the phone app. Shared code changed (a new Clive card kind and two entries in his log). No change to this app.

## 0.48.0

- Version kept in step with the phone app. Shared code changed (a notification button for Clive). No change to this app.

## 0.47.2

- Version kept in step with the phone app. Shared code changed (Clive). No change to this app.

## 0.47.1

- Version kept in step with the phone app. No change to this app.

## 0.47.0

- Version kept in step with the phone app. Shared code changed (the Clive cards). No change to this app.

## 0.46.9

- Version kept in step with the phone app. No change to this app.

## 0.46.8

- Shared code changed (the Scores card). No change to this app.

## 0.46.7

- The To-Do app from Google Play no longer shows the "newer version ready" banner that pointed at GitHub. About says Google Play keeps it up to date and opens its Play page. Test builds from GitHub update as before.

## 0.46.6

- Shared code changed (club crests). No change to this app.

## 0.46.5

- Version kept in step with the phone app. No change to this app.

## 0.46.4

- Version kept in step with the phone app. No change to this app.

## 0.46.3

- Swiping left anywhere that doesn't scroll sideways opens the account panel, as in the main app. The signing certificate is no longer shown in About (it is in the main app's About, for administrators).

## 0.46.2

- Shared code changed for the watch and the phone's Clive cards (club badges found from the team's name). No change to this app.

## 0.46.1

- Signing in is now shared with the Google Play phone app: both Play signing certificates are in the allowed list (`TrustedApps`).

## 0.46.0

- Shared code changed for the watch (scene looks and Clive's answer cards moved into `core`). No change to this app.

## 0.45.0

- Signing in no longer asks for the Home Assistant address (the house's cloud address is built in; press and hold the title to change it).
- The phone app's sign-in is taken only from a Church Drive app whose signing certificate is allowed (see the phone app's changelog); About shows this app's certificate.

## 0.44.2

- Fixes "Can't install" from Google Play: To-Do no longer declares the phone app's `SHARE_SESSION` permission (Play signs each app with its own key, and two apps declaring the same permission under different keys can't both be installed). Signing in from the phone app now works only when both apps share a key (GitHub builds); from Play, sign in here directly.

## 0.44.1

- Version bumped to match the phone app (0.44.1) for the Google Play upload. No change to the app itself.

## 0.44.0

- Ready for Google Play: CI now also builds the signed app bundle (`church-drive-todo.aab`), attached to each version's release. Built for Android 16 (target API 36).

## 0.43.0

- Named Church Drive To Do (package `com.churchdrive.todo`, unchanged); it now finds the phone app by its new package name, `com.churchdrive.manager`.

## 0.42.0

- New icon colours: a soft three-point glow of indigo, purple and green on white.
- New start-up screen: the clipboard mark, "To Do" and "Powered by Home Assistant" with the Home Assistant logo (white on the app's dark colour in dark mode, colour and dark text in light mode). Tap to skip.

## 0.41.0

- Clive To Do takes the assistant's name from the house (Assistant name setting), so it follows a rename.

## 0.40.0

- Shared code change only; nothing new in this app.

## 0.39.2

- Shared code change only; nothing new in this app.

## 0.39.1

- Shared code change only; nothing new in this app.

## 0.39.0

- **Clive To Do**: a round Clive button on every page opens a small sheet where you type or say a sentence. Clive can only add a task ("add milk", "add bread, milk and eggs", "put bin bags on the shared list") or tick one off ("tick off the bins", "mark hoovering as done"). He works on your own, the shared and the cleaning lists, asks "which one?" if more than one task fits, and turns down anything else. Speaking uses the phone's own speech input.
- New icon colours: the indigo, purple and green gradient on white.

## 0.38.2

- Shared code change: the voice assistant's name is now Clive. Nothing visible in this app.

## 0.38.1

- New app icon: a clipboard with ticked rows, a second clipboard behind it cut out where they overlap, in white on indigo. It is also the themed icon on Android 13 and later.

## 0.38.0

- A task tapped on the Church Drive app's Home page opens here, on that task (its list, then the task's edit page).
- A job in the House page goes to the part of the house it is about when tapped: the device's page in the Church Drive app (or its Cleaning or Security page), or Home Assistant's device list if that app isn't on the phone. A job only Home Assistant can do, such as an update waiting, opens Home Assistant at Settings > Updates (its app if on the phone, else the browser). "Open Church Drive" in the side panel now works on every Android version (the app declares that it looks for it).

## 0.37.0

- A side panel, like the main app's: tap your initial and it slides in from the right with your name, Open Church Drive, Settings, About and Sign out (Sign out is there only when the app has its own sign-in; with the Church Drive app's sign-in, you sign out there).
- Settings: "Show finished tasks" keeps each list's Done section open, and "Open on the page I left" brings you back to the page you were on. Notifications points at the Church Drive app, which delivers the house's alerts and task reminders (and Google push) to the phone once, so this app never sends a second copy.
- About: version, build and commit, and Check for updates with a download button. A banner on the lists says when a newer version is ready.

## 0.36.1

- The House page is coral instead of purple, so the house's jobs stand apart from your own tasks.

## 0.36.0

- Tap a task to edit it: its name, day, repeat, time, who is reminded and notes, or delete it. The box on its left still ticks it.
- "Pick a date" opens a calendar for any day. For a repeating task the heading is "Next due": use it to move the next date by hand; the repeat carries on from the day you pick.

## 0.35.2

- Looks like the main Church Drive app: the same Material You colours, the large collapsing title with your initial (tap it for your name and Sign out), and your tasks on a coloured card with the same tick boxes, "Add a task" box and Done section.
- Pages along the bottom, as in the main app: My to-do, Shared, Cleaning and House (the jobs the house has spotted for you or everyone), each with a count of what is open. A shopping or steps list shows with its cart or tick-list icon and is worked through in the main app.
- My to-do is only ever your own list. The app no longer lists every to-do list in the house, other people's included.

## 0.35.1

- Signs in by itself when the Church Drive app is on the phone and signed in. It follows the main app (signing out or in as someone else there does the same here, and there is no Sign out button while it uses that sign-in). Both apps must be signed with the same key; otherwise To-Do shows its normal sign-in.
- Its own icon (the main app's purple-blue-green gradient house with a tick).

## 0.35.0

- First version: a phone app with just the to-do lists, with its own install and sign-in.
