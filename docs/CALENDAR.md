# Calendar (Clive Tasks)

People's Google and Outlook calendars appear in their own Tasks app, on a Calendar page. The house signs each person in once and keeps the
tokens (`.storage/church_drive.calendar`); the apps only ever ask the house. Decisions: Jamie, 2026-12-18.

## What it does

- **One view:** a month grid with a slide-up agenda (design: the signed-off mock-up; Calendar's colour is lime `#B5DB63`).
- **Several calendars per account**, each shown or hidden and given a colour (ten swatches), on a Calendars sheet.
- **Tasks in calendars.** Clive starts with only the clear to-dos ("Pay…", "Book…", "Deadline…") and learns per person from every *Not a task* and
  *Task* mark (the first word of the title). Press and hold an event's circle to choose Task / Not a task; tap a task to tick it off.
  A task takes the event's date and time as its due time and the calendar's own reminder where it has one. Tasks show on the Tasks Home card.
- **Writing back:** adding an event in the app writes it to the real calendar; ticking a task off puts `✅ ` in front of its title in the real
  calendar (calendars have no done flag). A read-only calendar keeps the tick in Clive only.
- **Notifications:** every event in a calendar the person shows (and, for an event that is not a task, whose calendar has its notifications switch on: the third switch in the Calendars sheet, `notify` in `pref`, on by default) gets a push notification (kind `calendar_event`, calendar-clock icon),
  at the calendar's own reminder, or **30 minutes before** (all-day: **08:00** that day) when it has none. Only to the calendar's owner.
  A ticked (done) event is not reminded. A task always reminds, whatever its calendar's notifications switch says.

## The Clive calendar (primary account; Jamie, 2026-12-19)

- A person picks one account as **primary** on its header in the Calendars sheet ("Make primary", with a confirm when another is primary). That
  account gets a calendar named **Clive**: always on, no colour or switches, shown first with Clive's logo as its dot and a divider below it.
  Moving the primary empties and removes the old Clive calendar.
- Clive writes an event for each **task with a set date/time and a reminder**, and for each **step** (steps/project list item with its own time).
  Never shopping lists, house jobs or anything without a date. The task's reminder is copied onto the event.
- **In step both ways:** editing, moving, ticking off (`✅ ` prefix) or deleting a task updates its event. Deleting the event by hand does not
  delete the task (it stays gone until the task changes). Logic: `clive_calendar_logic.py`; sync: `calendar_service.py` (`_sync_clive`).
- **Cleaning and bins too (Jamie, 2026-12-19).** Dated cleaning tasks (`todo.cleaning`) go on the calendar of the person they are for, or everyone's
  ("for everyone", or no "for"), reminded when they start (not at all when "no reminders"). Each bin day is an all-day event "Bins: General Waste, …"
  reminded at the bin reminder hour (7pm) the evening before; the app draws a round chip per bin in its council colour on the right.
- **Past and repeating (Jamie, 2026-12-19).** Finished tasks stay on the calendar for 12 weeks (ticked, with "✓ "). A repeating task (its words, e.g.
  "Every 2 weeks: Sun 10:00") is written for every time in the next 12 weeks, counted from its current due, so moving or changing the next one moves them
  all. The times that pass stay, ticked, for 12 weeks after the task moves on (`kept_past`). "Once" and "after done" repeats have no dates ahead, so only
  their next time is written.
- In the app agenda these events keep Clive's logo as the dot, in the colour of the task's list (indigo mine/steps, cyan shared).
- Swatches: eight clear look-alikes of those colours were swapped in the picker (`SWATCHES`); calendars already wearing a retired one keep it.
- Websocket: `church_drive/calendar/primary` {account}.
- **Order and default (Jamie, 2026-12-23):** the **Reorder** pill on the Calendars sheet shows a grip on each account heading; drag to put the accounts in the
  order you want (`church_drive/calendar/order` {accounts: [ids]}, stored per person; the sheet and the + form list them so, the house calendar first until
  you arrange them). **Default Tasks Calendar** (a drop-down at the foot of the sheet, `church_drive/calendar/default` {calendar}) is the calendar the + form
  starts on; it must be one you can write to, and it wears a soft Tasks-blue pill across its row. `church_drive/calendar/setup` answers `default` ("" until chosen).

## Setting the house up (once)

The keys live in `church_drive_calendar.json` in the Home Assistant config folder (never in chat):

```json
{
  "google":    {"client_id": "….apps.googleusercontent.com", "client_secret": "…"},
  "microsoft": {"client_id": "…"}
}
```

A provider with no keys is simply not offered in the app. Reload the Clive integration (or restart) after changing the file.

### Google

1. Google Cloud console: create a project, enable the **Google Calendar API**.
2. OAuth consent screen: **External**, then publish it (**In production**). Left in *Testing*, sign-ins expire after 7 days. Each person
   sees an "unverified app" warning once; that is expected for a private app.
3. Credentials: **OAuth client ID**, type **Web application**, with the authorised redirect URI
   `https://<your Home Assistant address>/api/church_drive/calendar/google/callback` (the Calendar page shows the exact address to an administrator).
4. Put the client ID and secret in the file above.
5. Each person taps *Add Google account* in the app, signs in and allows calendar access.

### Outlook (work or school and personal accounts)

Registering an app needs a Microsoft directory (tenant). A personal account has none: create one by signing up for a free Azure account (azure.microsoft.com/free; it asks for a card to verify you and charges nothing), then sign in at entra.microsoft.com.

1. Microsoft Entra: **App registrations → New registration**, supported account types **Accounts in any organizational directory and personal Microsoft accounts**, no redirect address yet. Under **Authentication → Advanced settings** turn on *Allow public client flows*. Then **Authentication → Add a platform → Mobile and desktop applications → Custom redirect URIs**: add the house's web address followed by `/api/church_drive/calendar/microsoft/callback` (the admin's `church_drive/calendar/setup` answer shows it as `microsoft_redirect`). This lets Microsoft send people straight back to the app (HA 1.42.0, Tasks 2.8.0); without it Microsoft shows an error and an older house or app still uses the code below.
2. API permissions (delegated, Microsoft Graph): `Calendars.ReadWrite`, `offline_access`, `User.Read`. Personal accounts need no admin consent. A work or school account may: some organisations only let their IT admin approve apps, and some block the device-code sign-in; if so the sign-in says why and that account cannot be added.
3. Put the Application (client) ID in the file above. There is no secret (the sign-in uses PKCE).
4. Each person taps *Outlook* in the Calendars sheet and signs in on Microsoft's page, which sends them back to the app (`microsoft_link`; the house's callback page opens `clivetasks://calendar`). The older code sign-in (`microsoft_start` and `microsoft_poll`, type the short code at microsoft.com/devicelogin) stays for older apps and as the fallback when the house has no web address.

## How it is built

| Piece | Where |
| --- | --- |
| Rules: reading events, finding tasks, learning, reminders, the tick | `calendar_logic.py` (`test/calendar_logic_test.py`) |
| Web calls: sign-in, calendars, events, tick, add | `calendar_providers.py` (`test/calendar_providers_test.py`) |
| The service, websocket commands, Google callback page | `calendar_service.py` (`test/calendar_service_test.py`) |

Websocket commands (any signed-in person with a linked person entity; each sees only their own): `church_drive/calendar/setup`, `events`, `refresh`,
`pref`, `mark`, `add`, `google_start`, `microsoft_start`, `microsoft_poll`, `remove_account`. They only ever gain fields.
The house syncs every 10 minutes (window: 14 days back, 180 ahead) and when a calendar is shown, and checks reminders every minute.
An account Google or Microsoft signs out shows as *Sign in again* in the Calendars sheet.

## Renaming and hiding calendars (Tasks 2.9.0)

Press and hold a calendar in the Calendars sheet: **Rename** gives it a name of your own (shown everywhere in the app) and **Hide** takes it out of the sheet and the New event form. Both are kept on the phone only (`CalendarLocal`, preferences `church_drive_calendar_local`), never sent to the house or to Google or Outlook, so another phone shows the original names. The "Hidden calendars · N" row at the foot of the sheet lists the hidden ones with a tick each to show again. Hiding does not turn the calendar off: its events still follow its two switches.

## The house calendar and Manage event (HA 1.43.0, Tasks 2.10.0, Admin 2.4.0)

One shared **Church Drive** calendar for the whole house, kept in an Outlook account the house owns (church-drive-63@outlook.com). An administrator signs it in once in Clive Admin → **House calendar** (it opens Microsoft's page and uses the same Entra redirect as everyone's Outlook sign-in; commands `church_drive/calendar/house`, `house_link`, `house_remove`, administrators only). The service keeps the account as `_house` (Store key `house`); every person's accounts include it, only a calendar named "Church Drive" in it is used (made once if missing), and its events are in every person's agenda. Writing to it updates everyone's cached events. It cannot be removed or made primary by a person.

**Manage event** (press and hold an event card; Clive's own tasks say to change the task instead): `church_drive/calendar/update` (calendar, title, start, end, all day, reminder or `no_remind`, `people`) and `delete`. Moving an event to another calendar adds it there and removes the old one. **People** are the event's attendees (their emails); `church_drive/calendar/people` lists the house people with a calendar account for the picker, and any email can be typed. New event takes the same fields (`add` accepts `people` and `no_remind`). The reminder code in the app is Default (the calendar's own), No reminder, or minutes before.

## Categories for items that are not tasks (HA 1.49.0, Tasks 2.11.0)

An item that is not a task (marked "Not a task", or on a calendar with tasks off) wears a **category** in its right-hand circle: an icon of the house's own set, in the calendar's colour. There are 26 (24 at HA 1.49.0; Garden and Catch-up were added at HA 1.50.0; `calendar_categories.py`, the list the house sends as `categories` in `setup`: key, name, icon; the apps carry the same list for an older house). Clive guesses from the title (keywords, the more specific category winning: "Vet appointment" is Pet and vet); a title he cannot place is an **Event**. Tap the circle for the list (his guess is marked), or use the **Category** row straight under Calendar in Manage event and New event.

`church_drive/calendar/category` (`event`, `category` or null to let Clive guess again) answers with the event. Events gain `cat`, `cat_by` (`you`, `clive`, `none`) and `cat_why`. A person's choice is kept per event; what Clive learns from it is shared by the whole house (`cat_model`: titles set before, and words no category already claims; one lesson fills a gap, two overrule a keyword). Fields and commands only ever gain; an old app ignores them and an old house gives the app Event.

**Repeating events (HA 1.49.1).** Each date of a repeating event has its own id, so a choice used to apply to one date only. Events now carry `series` (Google `recurringEventId`, Microsoft `seriesMasterId`). "Not a task" and a category are saved under the series, so every date follows; a mark on one date (task, done) still beats the series for that date. Clearing a mark clears both.
