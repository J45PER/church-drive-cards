# Church Drive companion apps

The Android apps that sit alongside the Church Drive integration. All of them are native (Kotlin and Jetpack Compose) and talk to Home Assistant over its websocket API; none wraps the Home Assistant web page. Source is in `android/`. The original plan (kiosk app, user app, Windows manager) is archived in `docs/HISTORY.md`.

| App | Module | What it is |
|---|---|---|
| Clive (phone) | `android/app` | The house app for residents, with Clive the assistant |
| Clive (watch) | `android/wear` | Wear OS app, same listing as the phone app |
| Clive Tasks | `android/todo` | To-dos, shopping lists, calendar |
| Clive Satellites | `android/satellites` | Sets up and manages the voice satellites and smart panels |
| Clive Admin | `android/admin` | Windows into the house for administrators |
| shared | `android/core`, `android/link` | `core`: screens, design, data. `link`: the Home Assistant connection, sign-in, icon pack |
| shared UI for a second app | `android/cd-ui-kit` | The bars and wording the Entrance wall panel shares |

Each app has its own version and changelog (`docs/VERSIONING.md`). Clive's logic and wording live in the integration, not in an app (`CLAUDE.md`). Rules for changing an app: `android/CLAUDE.md` and `android/UI-STANDARDS.md`. Which file to read for which job: `docs/INDEX.md`.
