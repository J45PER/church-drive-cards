# Church Drive: working rules for every chat

Read this first. **`docs/INDEX.md` is the master index: it says which other file to read for each kind of job** (the house in `HANDOFF.md`, the Manager website in `docs/MANAGER.md`, how everything looks in `docs/STYLE.md`, and so on). Open only the files the job needs, and tell Jamie when a file is out of date.

## Asking Jamie about features

**Ask every question about a feature one at a time, as multiple choice.** Use the question tool (`AskUserQuestion`) with two to four distinct options, put the one you recommend first and mark it "(Recommended)", and give each option a one-line consequence. Never send a list of open questions in one message, and never ask a feature question in plain prose when a choice will do. Wait for the answer before asking the next one. Jamie can always pick "Other" to answer in their own words.

This applies to: what a page or feature should do, where it lives (website, Clive Admin, phone app, Home Assistant), what to keep or remove, privacy and recording choices, and wording or layout choices. It does not apply to routine steps already agreed (bumping a version, running tests, following the release process).

## Releasing (decided 2026-11-17)

**When a pull request's CI is green, merge it and let the release go out without asking.** Jamie has said to always merge and push updates once green. Watch the PR, fix anything CI flags, and merge as soon as every check passes; merging to `main` publishes the release of each track and app you changed (`v<version>` for Home Assistant, `<app>-v<version>` for an app). Restart Home Assistant after installing a release whenever its integration code changed, without asking (Jamie, 2026-11-21); an app-only release needs no restart. Still never merge with a red or unfinished check, and never skip or weaken a test to get green.

**One approval per Home Assistant update, no step-by-step chat** (Jamie, 2026-12-12). Whenever you update Home Assistant:
- **Do the whole update with one call, `church_drive.update_now`** (optional `not_before` "HH:MM", `force`): it plans the update (the apps say "Home Assistant updating"), refreshes the Marketplace, installs and restarts, so Jamie approves once. Do **not** also call `update_planned`, `ha_manage_hacs` or `ha_restart` first or after, and do not narrate steps ("Step 2 of 4") in the chat. Say one line when you start and one when it is back (check `update.church_drive_cards_update` once, later, with `send_later`).
- If `update_now` answers `updated: false` or fails, say why in one line and ask before using the old four-call route (`update_planned`, `ha_manage_hacs update_information`, `download`, `ha_restart`): that is four approvals.
- **The integration sends the three notifications itself (from v1.9.0, decided 2026-12-12).** `church_drive.update_planned` makes it send "Home Assistant is updating the Clive Integration", then "Home Assistant is restarting, back soon" when the restart is asked for, then "Home Assistant back online, Clive Integration version x", and it holds them in quiet hours (one summary at 08:00). Do **not** call `church_drive.notify` for updates any more (that was the repeated permission prompt). The update that installs v1.9.0 is the exception: the running integration is still the old one, so send the three by hand for it (`church_drive.notify`, title "Clive update", tag `ha-update`, no `kind`, no `people`). Details: `docs/UPDATE-PLAN.md`.
This applies in every chat.

**Quiet hours and the airer** (Jamie, 2026-12-11):
- Between 23:30 and 08:00 send no notifications about app or Home Assistant updates. Send one summary afterwards of any updates that happened overnight. Do this without asking each time. The integration does this itself from v1.9.0.
- **Weekend (Jamie, 2026-12-19):** every update from 18:00 Friday to 08:00 Monday is silent too, unless Jamie says an alert needs to go out (then send it by hand with `church_drive.notify`). **Do a silent update with one call: `church_drive.update_now` with `silent: true`** (Jamie, 2026-12-19; from HA 1.40.0), never the manual four-step route. One summary goes at 08:00 Monday. The integration holds the notices itself (from 1.38.0); say nothing about the update in chat either beyond one line when it is back.
- Do not update or restart Home Assistant overnight while the heated airer is on or due to run (if it is off, this does not apply), unless Jamie has said to update now.

## Release tracks (decided 2026-12-11, being built)

Jamie's rule: **each part has its own version, and updating one must never break another.** The tracks are Clive for Home Assistant (integration, Clive's logic, cards, Manager website, shared designs), the Clive Android phone apps (phone and watch, Tasks, Satellites, Admin: **each has its own version** since 2026-12-12, bumped only when that app changed; a change in the shared `core` or `link` is a change in the apps that use what changed, found by `tools/app-usage.mjs`; see `docs/VERSIONING.md`), Clive Satellite Devices (the voice-satellite hardware and firmware) and Clive Smart Panels (the panel Android app, its own repo). A new Clive feature that lives in the integration must not need an app release. Websocket commands, entity ids, services, panel messages and design files only ever gain fields (never renamed or removed), and each side declares the oldest version of the other it works with. The plan, the order of the phases and the open questions are in `docs/RELEASE-TRACKS.md`. **Phase 2 is done (both tracks are at 1.0.0): bump only the track and app you changed (`node tools/versions.mjs set ha|clive|tasks|satellites|admin|apps <x.y.z>`, `docs/VERSIONING.md`).** Home Assistant releases are `v<version>`; each app's are `clive-v`, `tasks-v`, `satellites-v` or `admin-v<version>` pre-releases (older ones are `apps-v<version>`).

**Clive is not bound to an app** (Jamie, 2026-12-30). Clive's logic, wording and answers (what he understands, what he does, how he replies) live in the integration and never need an app update; fix them house side. A request that comes from an app carries who sent it: the house works out the sender and that it came from a phone (`_origin` in `conversation.py`), does the work, and sends the result back to that person's phone (a timer is made for their phone, which mirrors it). Do not copy Clive's wording or rules into an app to fix a bug; an app only shows what the house sends and does what only a phone can do (ring, notify).

## Designing

- **Mock-up and questions come before any build** (Jamie, 2026-12-11): any update that touches menus, cards, layouts, pages, pills, tiles, new icons or anything else people see needs a mock-up (a published Artifact, see below) and the feature questions asked one at a time first. Do not write the code, bump a version or open a PR for it until Jamie has signed the mock-up off. If Jamie says to hold off, change nothing.

- Design proposals are built as a tweakable example page first (a published Artifact, tweak panel hidden by default), page by page, and ported to the live site only once signed off. Keep the example site 1:1 with the live site.
- **A mock-up must look like it will in the app** (decided 2026-11-22): use the real Church Drive icons (`custom_components/church_drive/frontend/clive/icons.json`, drawn at their real sizes), the app's real sizes and shapes (tiles 48 px, choice tiles 72 px, scene tiles 64 px, corners 18 px, the 10% wash, selected tiles in the strong colour with the dark ink), the tone palettes (`design/clive/cards.json`, `docs/STYLE.md`) and the app's own components in place of plain HTML ones (scene and theme tiles with their colours, the clock-picker time tile, the status pill). Generate the page from those files rather than drawing icons or colours from memory, and look at a render before publishing.
- The apps are the style reference (`docs/STYLE.md`). The website adapts layout only. No outlines or borders unless the app has them. No figure repeated on a page. A missing figure reads "Data not available".
- Read-only access to the house is available for checking real entities; check a page against the real entity names, not only a mock.

## Where things live (decided 2026-11-14)

- **Clive Admin app:** windows into the house for administrators (Energy, Devices, Device health, Activity, and a read-only view of Manager): things hidden or hard to reach in the main app.
- **Website:** the control panel for how the apps look and behave, and for Clive himself: Design (colours, icons, layout), Clive (animations, chats, activity, his devices), Settings, Edits. Activity stays on both. Energy, Devices and Device health are not on the website.
- **Home Assistant:** keeps its own dashboards. The website does not copy them.
