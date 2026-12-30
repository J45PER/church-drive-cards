# Master index: which file to read for which job

`CLAUDE.md` (read first, every chat) holds the working rules and points here. This page says which other file to open for the job in hand. Open only what the job needs. If a file below disagrees with the code, the code wins: fix the file.

## Rules that always apply

| Job | Read |
|---|---|
| Asking Jamie, mock-ups, releasing, Home Assistant updates, quiet hours, what is a house change and what is an app change | `CLAUDE.md` |
| Changing anything in the Android apps | `companion/android/CLAUDE.md`, then `companion/android/UI-STANDARDS.md` before touching `app/.../ui/` |
| Bumping a version or choosing which track or app to release | `docs/VERSIONING.md`, `docs/RELEASE-TRACKS.md` |
| Updating Home Assistant (planning, status pill, notices) | `CLAUDE.md` (Releasing), `docs/UPDATE-PLAN.md` |
| The plan behind the tracks and data-driven apps (reference only) | `docs/RELEASE-TRACKS.md`, `docs/DATA-DRIVEN-APPS.md` |

## How it looks

| Job | Read |
|---|---|
| Any screen, card, page or website look (the apps are the reference) | `docs/STYLE.md` |
| Clive's own screens: chat, orb, watch, satellite (the second half of `docs/STYLE.md`; two files because code comments cite both) | `docs/CLIVE-STYLE.md` |
| Colour names (generated, never edit by hand) | `docs/CLIVE-COLOURS.md` |
| Icons and cards served by Home Assistant | `docs/CLIVE-ASSETS.md`, `docs/DATA-DRIVEN-APPS.md` |
| Per-person page backgrounds | `docs/BACKGROUNDS.md` |

## Features (each file is the decision record and what is built)

| Feature | Read |
|---|---|
| Calendar (Google and Outlook in Tasks) | `docs/CALENDAR.md` |
| Shopping days, reminders, Shopping mode | `docs/SHOPPING-DAYS.md` |
| Snap to Shop (barcode and photo) | `docs/SNAP-TO-SHOP.md` |
| Reminders on steps lists and saved places | `docs/STEP-REMINDERS.md` |
| TV setup and the Media card | `docs/TV-SETUP.md` |
| Timers and alarms | `custom_components/church_drive/clock_logic.py` and `clock.py` (house side), `ComingUp.kt` and `ClockRinger.kt` (phone ringing and display) |
| Satellite pairing and the round satellite | `docs/SATELLITE-PAIRING.md`, `satellite/README.md` |
| Entrance wall panel | `docs/ENTRANCE-PANEL.md`, `companion/android/cd-ui-kit/README.md` |
| Clive Manager website and Clive Admin | `docs/MANAGER.md`, `docs/MANAGER-SETUP.md` (laptop setup steps for Jamie) |

## The house and Clive himself

| Job | Read |
|---|---|
| How the house is put together, conventions, open items, live Home Assistant notes | `HANDOFF.md` |
| What the integration does and its cards, services and options | `README.md` |
| Clive on the Home Assistant side (pipeline, exposure) | `ha/clive.md` |
| Clive's live prompts (copies of what is in Home Assistant) | `ha/clive-prompt.md`, `ha/clive-prompt-fast.md` |
| Zappi and Intelligent Octopus Go | `ha/zappi-octopus-intelligent.md` |
| Ring cameras add-on | `go2rtc-ring/DOCS.md` |

## History (look only when asked "why did we...")

| Job | Read |
|---|---|
| One line per release | `CHANGELOG.md` (house and apps), `companion/android/CHANGELOG.md` and the `todo/`, `satellites/`, `admin/` ones inside it |
| Old release notes | `docs/HISTORY.md` |
