# Release tracks (plan, 2026-12-11)

> **Reference (2026-12-30).** The tracks, versioning and the update list are built and running; the live rules are in `CLAUDE.md` and `docs/VERSIONING.md`. This file is kept as the plan and reasoning because code comments cite its sections.

**Status: plan agreed with Jamie; built in phases (below). Phase 1 (this plan) and phase 2 (the `ha` and `apps` tracks, releases and tooling, both at 1.0.0 on 2026-12-11) are done: see [VERSIONING.md](VERSIONING.md). Phases 3 to 6 are still to do.**

## Why

Today one `x.y.z` and one `v<version>` release cover the Home Assistant integration, every Android app and the website. So an app-only change
makes the Marketplace offer a Home Assistant update (and the update announcements) when nothing in Home Assistant changed, and a Clive feature
that lives in the integration needs an app release it doesn't use. Jamie's rule: **each part has its own version, and updating one must never
break another.**

## The tracks

| Track | What is in it | Version file(s) | Release tag | Updates reach people by |
|---|---|---|---|---|
| **Clive for Home Assistant** | The integration, Clive's logic (conversation agents, panel manager), the dashboard cards bundle, the shared design files | `package.json` (+ manifest) | `v<ver>` | The Marketplace. The only track that needs the update announcements and a restart |
| **Clive Android phone apps** | Church Drive (phone), the watch app (ships with it), To-Do, Admin, Satellites. They compile one shared `core` but each has its own version (2026-12-12) | `companion/android/**/version.properties` | `<app>-v<ver>` (`clive`, `tasks`, `satellites`, `admin`) | Play, GitHub test builds |
| **Clive Satellite Devices** | The voice-satellite hardware and its ESPHome firmware (`satellite/`) | `satellite/version.txt` (new) | `satellite-v<ver>` | Flashed by hand or over the air |
| **Clive Smart Panels** | The Android app for the entrance and other wall panels. Own repo (`PanelElevateForClive`) | its own | its own | Installed APK |

All four start from the number they have today and then drift apart. Only a change in the track's own files bumps it.

## Updating one must not break another: the rules

1. **Additive only.** Websocket commands, entity ids, service fields, announcement and panel messages and the design files may gain new
   fields. They are never renamed, re-typed or removed. A removal needs a new name beside the old one, kept until every track's minimum version has moved past it.
2. **Each side says what it needs.** An app (or panel, or device) carries `min_integration=x.y.z` in its version file: the oldest Home Assistant
   release it works with. The integration carries `min_apps`, `min_panels` and `min_devices`: the oldest of each it still talks to.
3. **Say it, don't break.** Below its minimum, an app shows the existing "update needed" notice with a plain reason; the integration tells an
   old app, panel or device to update rather than failing in odd ways. Anything unreadable fails *open*: it keeps working as before.
4. **A contract test.** CI keeps a snapshot of every websocket reply and panel message. A change that removes or changes a field fails; adding
   a field is fine. This is what stops a Clive change from silently breaking an older app.

## The update list in Home Assistant

The integration serves `church_drive/tracks` (websocket, and the same JSON over HTTP for panels and devices that have no websocket):

```json
{"format": 1, "tracks": {"apps": {"latest": "0.226.0", "min": "0.225.0", "url": "..."}, "panels": {...}, "devices": {...}}}
```

- `min` comes from the integration's own `compat.json` (rule 2).
- `latest` and `url` come from each track's GitHub release, refreshed by Home Assistant about every 6 hours and cached, so the list can't fall behind.
- `format` is frozen; fields are only ever added (rule 1). If the list can't be read, nothing is locked out (rule 3).
- The apps' existing update notice reads this list instead of guessing from GitHub.

## Shared designs from Home Assistant

The design files (`design/clive`: icons, colours, tones, layout) stay one source in the repo, published by the integration (`church_drive/design`, with an
`etag`/revision). Apps, the Manager website and panels fetch it, keep the last copy they got, and carry a bundled copy for first start and for when
Home Assistant is down. So a new icon or colour needs an integration release only. A CI check builds the bundled copy from the same source, so the two can't differ.
Native icons are drawn from the path data (`panel-icons.json` is the start of that), not loaded as Android icon files.

## Phases

1. **Done:** the plan and the CLAUDE.md pointer. No code.
2. **Done (1.0.0):** tooling and releases. `tools/versions.mjs` checks and sets per track (`set ha|apps|satellite <x.y.z>`); CI filters by track so an app-only change doesn't build or release Home Assistant; `release.yml` publishes `v<ver>` only when the integration's version changes; the Companion Android workflow publishes `apps-v<ver>`; changelogs per track. **Must be checked first:** the Marketplace takes the repository's *latest* release, so `apps-v...` releases are created as pre-releases (or not "latest") or the Marketplace would offer apps as updates; and `play-upload.yml` and the apps' update checks (which read `companion-android-latest` and `todo-latest`) are repointed.
3. **Done (1.1.0, then 1.2.0 / apps 1.2.0):** compatibility. `custom_components/church_drive/compat.json` holds `min_apps` (and each app's `version.properties` holds `min_integration`, checked by `tools/versions.mjs`; `Compat.MIN_INTEGRATION` must equal it, tested); `church_drive/compat` (any signed-in user) replies `{format, integration, min_apps}`, anything unreadable being null. Each app holds `Compat.MIN_INTEGRATION` (core `Compat.kt`) and shows a *dismissible* "Versions don't match" notice (`CompatNotice`) when it is older than `min_apps` or the integration is older than it needs: it keeps working, and an unreadable or missing answer says nothing. The contract (`contract/ws_commands.json`, checked by `tools/ws_contract.py` and `test/ws_contract_test.py`) lists every websocket command's request fields; CI fails if a command or field is removed, made optional or a new field is required. Run `python3 tools/ws_contract.py --write` after adding commands. Limits: it covers request fields only, not reply fields; `min_panels` and `min_devices` come with phase 6.
4. **Done (HA 1.3.0):** the update list. `church_drive/tracks` (websocket, any signed-in user) and `GET /api/church_drive/tracks` (needs a Home Assistant token) return `{format: 1, tracks: {apps: {latest, min, url}}}`. `latest` is the higher of tracks.json and the newest `apps-v` GitHub release (read every 6 hours, 15 minutes after a failure, never lower than tracks.json), `min` is compat.json's `min_apps`. The "update your app" nudges and `church_drive/people`'s `apps` field now use it, so an app release reaches phones without an integration release. **Still to do:** the apps' own update notice reading the list (they still check GitHub's rolling releases themselves), and the `panels` and `devices` entries (phase 6).
5. **Done (HA 1.4.0), apart from the rows below:** designs from Home Assistant. Most of this already existed: `design/clive` is built into `/church_drive/clive/icons.json` and `cards.json` (served by the integration), CI checks they are current (`node tools/export-clive-assets.mjs --check`), and the Manager website and the phone app already carry a bundled copy and prefer the house's. New: `church_drive/design` (any signed-in user) returns `{format: 1, revision, files: {icons|cards: {url, bytes, sha256}}}`; `revision` changes only when the design bytes do, and is null if a file can't be read. The Android apps need nothing more for now: they carry icons and colours compiled in (generated from `design/clive`) and already keep the house's last answer with a bundled fallback for the assistant's data (`AssistantData`), so there is no downloaded design for `revision` to guard. It is for the panel app and the Manager when they load the files. **Not done:** native icons drawn from path data (`panel-icons.json` is the start).
6. **Done in part (HA 1.5.0):** the house side. The update list has `panels` and `devices` entries (`min` from `compat.json`'s optional `min_panels` / `min_devices`, null when not set; `latest` and `url` stay null until the house reads their releases), and `tools/versions.mjs` checks those keys are x.y.z when present. **For the panel app (its own repo and branch, not changed here):** read `GET /api/church_drive/tracks` (Home Assistant token) or `church_drive/tracks`; if the house is older than the panel needs (its own `min_integration`) or the panel is older than `tracks.panels.min`, say so on the panel and keep working; anything unreadable fails open. Draw the pairing QR (`docs/ENTRANCE-PANEL.md`). **Still to do:** the panel app doing the above, and the same for the satellite devices' firmware.

Phases 2 to 6 are separate PRs, each releasable on its own.

## Open questions (asked one at a time when each phase starts)

- Starting numbers for the new tracks: simplest is to continue each from `0.225.0`.
- Where the satellite firmware's version is kept, and when it first gets a release.
- Whether Play's internal-testing upload should keep waiting for a green `main` (it does now) or run per apps release only.

## Update later for Tasks, Satellites and Admin (decided 2026-12-12, Jamie)

An app update no longer has to be taken at once (a forced update on Hayley's phone interrupted her shopping). Clive Tasks, Clive Satellites and
Clive Admin show "Update available" with **Update** and **Later**; Later puts an "Update available" card at the top of the app (tap it to update)
and holds the pop-up back until the next day. The phone app (Clive) is unchanged: its pop-up still has no Later.

The pop-up has no Later only when the house says so: `custom_components/church_drive/compat.json` has `min_by_app` (`todo`, `satellites`, `admin`),
and `church_drive/compat` returns it. An app below its own entry shows "Update needed" with no Later. **Raise an entry only when an integration
change really needs that app's update** (a changed or new websocket field the old app can't handle); never because a new version came out.
`tools/versions.mjs` checks each entry is x.y.z and not above the apps version. Rules: `Compat.updateRequired` (core `Compat.kt`), `UpdateNotice`.

## Separate app versions (decided 2026-12-12, Jamie)

Each Android app has its own version and its own release (`clive-v`, `tasks-v`, `satellites-v`, `admin-v`), bumped only when that app changed; a change in the shared `core` bumps all four. `tracks.json` has `apps` (the phone app's, as before) and `by_app`; `church_drive/tracks` lists `apps` plus `clive`, `tasks`, `satellites` and `admin` (each `{latest, min, url}`). The Manager's Versions card shows one row per app. Old `apps-v` releases count as the newest of any app with no release of its own. Not yet done: Tasks, Satellites and Admin report their own installed version to the house (only the phone app does, so the Manager lists phones for Clive only).


## The Manager website has its own version (decided 2026-12-13)

The Manager website (`web/manager`) is its own track, `manager`, in `web/manager/version.json`. It is not compared with the integration and has no release: it deploys when `web/manager` is merged. The V2 Manager starts at **2.0.0 Alpha 1** (`2.0.0-alpha.1`), live from the start because only one person uses the site; the Alpha label says it is the second design with parts still to make and tune. Change it with `node tools/versions.mjs set manager <x.y.z[-alpha.n]>`.
