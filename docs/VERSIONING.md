# Versions: one per release track

Two tracks have a version here (the plan for all four is `docs/RELEASE-TRACKS.md`). Each has its **own x.y.z**, bumped only when something in that track changes. **From 2026-12-12 each Android app also has its own version** (Jamie): Clive (phone and watch), Clive Tasks, Clive Satellites and Clive Admin. Both reached **1.0.0** on 2026-12-11 (before that everything shared one number, from **0.80.0** on 2026-10-31).

| Track | What is in it | Version file(s) | Release |
|---|---|---|---|
| **Clive for Home Assistant** (`ha`) | The integration and its cards bundle | `package.json` (`build.mjs` copies it into `custom_components/church_drive/manifest.json` and both bundles) | `v<version>` |
| **Clive Manager website** (`manager`) | The website in `web/manager` | `web/manager/version.json`, which may be a pre-release (`2.0.0-alpha.1.3`, shown as `2.0.0` with an "Alpha 1.3" pill); **every merged change to the site bumps the last number** (checked by `versions.mjs --base`); set with `node tools/versions.mjs set manager <v>` | none: it deploys when `web/manager` is merged |
| **Clive Android phone apps** (`apps`), one version **per app** | Phone app and watch app (`clive`), Tasks (`tasks`), Satellites (`satellites`), Clive Admin (`admin`) | each app's `companion/android/**/version.properties`, and `custom_components/church_drive/tracks.json` (`apps` is the phone app's, `by_app` has all four) | `clive-v<version>`, `tasks-v<version>`, `satellites-v<version>`, `admin-v<version>` (pre-releases) |

The satellite devices and the panel app are not versioned here yet (the satellite firmware is flashed by hand or over the air from ESPHome; the panel app is its own repo).

## Changing a version

```bash
node tools/versions.mjs                 # shows every version and fails if a track disagrees with itself (CI runs this)
node tools/versions.mjs set ha 1.1.0    # Home Assistant track, then rebuilds the bundles so the manifest and cards bundle follow
node tools/versions.mjs set tasks 1.14.0  # one app: clive | tasks | satellites | admin (and tracks.json)
node tools/versions.mjs set apps 1.14.0   # every app, for a change in the shared `core`
node tools/versions.mjs set brain 0.2.0 beta   # Clive himself: his own version and stage (alpha, beta, release), kept in tracks.json and served as `clive` by church_drive/tracks
```

Then add a line to `CHANGELOG.md` (say which track and app) and a `## 1.1.0` section to the changelog of each app you set (`companion/android/CHANGELOG.md`, `todo/CHANGELOG.md`, `satellites/CHANGELOG.md`, `admin/CHANGELOG.md`). **Bump only the apps that changed.** Bump the apps `node tools/changed-apps.mjs origin/main` lists (a change in `core` or `link` bumps only the apps that use what changed; the build files bump all four, `set apps`); a change in one app's own folder bumps just that app. The release notes of each app come from its own section, and fall back to "Version 1.1.0." if it is missing. Bump a track only when its own files changed: a Clive feature in the integration is an `ha` release and needs no app release.

`tracks.json` is the newest version of each app the house knows. The integration reads it (and each app's newest GitHub release) for the "update your app" nudges, so a phone is nudged when its app is older than that app's version, not older than the integration or the other apps. It moves with each integration release (phase 4 of the plan has Home Assistant read the apps' releases itself).

## When an app needs a new version (decided 2026-12-13)

An app is released for a change in the app: new screens or behaviour. A change that is only data (the design files, the device-icon and Device health rules, the entities the apps look for, the integration) is a **Home Assistant release** and the apps need no update, because they read that data from Home Assistant, keep the last copy on the phone and carry a built-in copy as the fallback (`docs/DATA-DRIVEN-APPS.md`). `tools/release-rules.mjs` holds the rule and CI enforces it on every pull request (`node tools/versions.mjs --base origin/main`):

- a change in an app's own folder is a change in that app (the watch ships with the phone app); a change in a shared Kotlin file (`core`, `link`, `cd-ui-kit`) is a change in **the apps that use what changed** (decided 2026-12-13: `tools/app-usage.mjs` cuts each shared file into its top-level declarations, follows which ones each app mentions by name, and compares the changed declarations with the base); a change in the build files, or in a shared file that is not Kotlin (a drawable, an asset), is a change in all four. It goes by names, so it can only over-count, never miss something an app calls by name; a changed private helper, or a new or deleted file, counts as the whole file changed. `node tools/changed-apps.mjs <from> [<to>]` shows the result for any two commits, and the release workflow uses the same rule to decide what to publish;
- tests, notes, version files and the generated built-in copies of the served data (`core/src/main/assets/clive-*.json`) are not changes in an app;
- a changed app must have a new version, and an app with a new version must have a change.

## Compatibility minimums

`custom_components/church_drive/compat.json` holds `min_apps`, the oldest apps version the house still talks to (1.0.0 from 2026-12-11). Each app's `version.properties` holds `min_integration`, the oldest Home Assistant release it works with. `node tools/versions.mjs` (and CI) checks that every minimum is a real x.y.z and not above the version it constrains. Raise a minimum only when something really needs the newer side; it is never raised just because a new version came out. The integration answers `apps: {newest, min}` in `church_drive/people`, and the Manager marks a phone below `min` "Update needed". Anything unreadable fails open.

## Releases

- **Home Assistant:** `release.yml` makes `v<version>` when `main` carries a `package.json` version that has no release yet (the cards bundle `church-drive-cards.js` is attached). The Marketplace installs the repository's *latest* release, so this is the one that matters to Home Assistant.
- **Apps:** the Companion Android workflow adds each app's files to **that app's own pre-release, `<app>-v<version>`** (`RELEASE_PREFIX` in `tools/publish-release-assets.sh`; the phone app's APK and its watch app's go on `clive-v<version>`; a version already on the old shared `apps-v<version>` is not released again): the APK and Play bundle, named `church-drive-<app>-<version>-b<build>.apk` / `.aab` (the phone app is `church-drive-manager`, the watch bundle `church-drive-manager-wear`, then `church-drive-todo`, `church-drive-satellites` and `church-drive-admin`). It is created as a pre-release and never "latest", so the Marketplace never offers it. Each app's files are added once, the first time a build has that version, and that is also when its bundle goes to Google Play's internal testing. The manual "Upload to Google Play" workflow reads the bundles from the same release.
- Four rolling **test-build** prereleases are replaced on every push that touches the app: `companion-android-latest`, `todo-latest`, `satellites-latest` and `admin-latest`. The apps' update check reads them, so they stay.

Releases up to `v0.225.0` hold the apps' files too (that was one release for everything); the earlier per-app ones (`android-v...`, `todo-v...`) are left as they are.

## Build numbers are separate

Every CI build has GitHub's run number. Android and Google Play compare that (the `versionCode`), not the version, so a new build never needs a version bump, and the version going from 0.225.0 to 1.0.0 changes nothing for Play. A version is bumped when there is something to say in a changelog.

Before 2026-12-12 the apps shared one version and one release, `apps-v<version>` (up to `apps-v1.13.4`). Those releases stay; the house and the Manager count an old `apps-v` release as the newest of an app that has no release of its own yet.
