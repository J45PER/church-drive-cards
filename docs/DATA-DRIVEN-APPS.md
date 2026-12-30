# Data-driven apps (plan, started 2026-12-13)

> **Reference (2026-12-30).** A plan record: the phase list below says what was done. Code and tests cite its phases, so the file stays; when you finish or change a phase, update it here.

Jamie's aim: icons, colours, entity rules and the Device health rules are data Home Assistant serves, so changing them is an integration release and the apps need no update. The apps then move to **2.0.0** (a significant change). Order: the integration serves a file first, then the apps that read it. Served files only ever gain fields; each app keeps a built-in copy as the fallback and declares the oldest integration it works with (`docs/RELEASE-TRACKS.md`).

## Phase 1 audit: what is served and what is compiled in (2026-12-13)

| Thing | Today | Compiled in? |
|---|---|---|
| Colour palettes | `church_drive/colours`, applied by `LiveColours` (keeps the last answer) | Built-in palette in `CliveColours.kt` (generated from `design/clive/cards.json`) is the fallback |
| Clive's wording, done-card motions, misheard names | `church_drive/assist/info`, kept on the phone | `clive-assistant.json` in the app assets is the fallback |
| `phu:` brand icons | HACS pack served by Home Assistant, read by `IconPack` | No |
| `cd:` icon drawings | **The apps do not read the served `icons.json`.** They draw from `CdIcons.kt` and `CdVectors.kt` (path data in code) | Yes, all of them |
| Which icon a device or entity gets | Code: `DeviceIcons.kt` (model, `phu:`, filter, kind by device class), `AdminHomeData.kt`, and `cd:` names written in about 25 other files (`CdCommon.kt` 240, `SensorActionsCard.kt` 29, `LayoutUi.kt` 25, `Approvals.kt` 17, `HybridUi.kt` 17, ...) | Yes |
| Device health rules (off, stale, fault, labels) | Code: `DeviceHealthData.kt`, `HealthRamp.kt`, `confirmed_off` label | Yes |
| Card kinds, tones, animations (`cards.json`) | Served as a file; only partly read by the apps (to be checked in the next step) | Partly |
| Entity names, areas, models | Registry read live from Home Assistant | No |

### Second check (2026-12-13)

* **Icon rules in code** (a `when` mapping a device class, domain, state or kind to an icon name; these are the ones to serve as data): `AssistData.kt` (34 lines), `ClimateData.kt` (11), `GreggIcon.kt` (11), `UpcomingData.kt` (10), `AdminHomeData.kt` (5), `BlindScheduleCard.kt` (3), `DevicesKit.kt` (3), `ManagerKit.kt` (3), `HybridData.kt` (1), plus `DeviceIcons.kt`. The other ~15 files with `cd:` names use a fixed icon on a fixed button or row and stay in code.
* **`cards.json`** has `palettes`, `tones`, `morph`, `kinds`, `icons` (animations), `gregg`, `icon_sources`, `entity_colours`, `kind_palettes`, `done_motions` and `heard`. The apps read the palettes (live), `done_motions` and `heard` (via `assist/info`); `entity_colours` is compiled into `CliveColours.kt` by a generator. The card kinds, icon animations, Gregg's states and the morph are not read by the apps from the served file.

## Phases

1. **Audit** (this file, then the two checks above).
2. **Rules file:** device-icon rules and Device health rules as one served file, built-in copy as fallback, a test that the two agree. Needs one app release to read it.
3. **Icon drawings:** `cd:` icons read from the served `icons.json`, the compiled set as fallback. Needs one app release.
4. **Entities:** look for hard-coded entity or device names; move what changes into served data.
5. **Versions:** apps 2.0.0 after phases 2 and 3; afterwards an app release only for new screens or behaviour, and `tools/versions.mjs` checks it.

No phase changes how a screen looks, so none needs a mock-up. Anything that does (a new look for an icon, a new card) still gets one first.

## Decisions (Jamie, 2026-12-13)

- **Rules file shape:** one plain-data file, `design/clive/rules.json` (ordered icon rules, Device health numbers and labels), served with the other design files at `/church_drive/clive/rules.json` and listed in `church_drive/design` as `rules` (so it has a revision; no new websocket command). Built-in copy in the apps: `clive-rules.json`. `test/rules_agree_test.py` fails if the Kotlin and the file disagree. Shipped in HA 1.17.0.
- **Offline cache:** the apps keep icons (`icons.json`), colours and rules on the phone and draw from that copy first, so nothing goes missing offline or while Home Assistant restarts. On connecting, an app compares the design `revision` and downloads only a file whose bytes changed. The built-in copy stays as the fallback before anything has ever been downloaded. To build in phases 2 (rules) and 3 (icons); colours already keep their last answer.
- **Tooling:** the Android SDK (35, 36), JDK 21 and Gradle are installed in the session; app builds can run here.
- **Icon drawings (phase 3):** the served `cd:` drawings are the truth (Jamie, 2026-12-13, after a side-by-side of the 12 that differed: only `fan-off` and `battery-charging` look different). The apps (1.19.0) read `icons.json` into `LiveIcons`, kept as `served-icons.json` with the design sha256, and draw served icons first, the compiled ones for any name the house does not serve. Still compiled only (not in `house-icons.json`): battery-10/20/30/40/60/70/80/90, chat, chevron-right, chevron-up, cog, gregg, message-alert, todo, todo-clock and eight weather icons; to move into the house file next.
- **Entities (phase 4):** `design/clive/entities.json` lists 32 roles (Gregg, Zappi, to-do lists, climate, overnight heating, away lights, house PIN) with the entity each is today; served by HA 1.19.0 (also inline in `church_drive/design` as `inline.entities`). The apps (2.0.0) use `LiveEntities.id(role, builtInId)` in place of the old `const val`s; the watch loads it too. `test/entities_agree_test.py` fails if a role is used with two different built-in ids, or the file and the code disagree. Left in code on purpose: the integration's own `sensor.church_drive_*` ids and its alarm panel. Still scattered as plain literals (about 25 uses of ids such as `todo.cleaning`, `light.*` in the Manager's preview rooms, `switch.heated_airer_plug`, backup sensors): the list is in the audit above; move one into the file by giving it a role when it next changes.
- **Versions (phase 5):** apps are at 2.0.0 (phases 2 to 4). From now an app release is only for new screens or behaviour; `tools/release-rules.mjs` and `node tools/versions.mjs --base origin/main` (run by CI on every pull request) fail a pull request that changes an app without a new version, or bumps an app when nothing in it changed (docs/VERSIONING.md).
