# Reminders on a steps list (HA 1.12.0, apps 1.13.0; decided with Jamie 2026-12-12)

Mock-up: the "Where a steps list reminds you" Artifact (signed off 2026-12-12).

- **Saved places drop-down.** On a new (or edited) steps list the place is chosen from the house's zones that are saved places. A zone whose name starts
  "Shopping:" is a shop (only used to detect a supermarket) and is left out. The house zone is shown as "Home". "Other: search Google Maps" opens the search.
- **One place or a place per step.** `per_step` on a steps list (default false). Off: the list has one place in `places`. On: each step may carry
  `place` ({name, address, lat, lon}) and `at` ("YYYY-MM-DD HH:MM"). Set at creation (`church_drive/shopping/create` items may be `{text, place, at}`) or later with
  `church_drive/shopping/step_reminder` (`list`, `item`, optional `place`, `at`; an empty one clears it). Only ever gains fields.
- **When it fires.** On an In order list only the current step (the first open one) reminds, by place (phone near it, 150 m) or by time (that minute). On an Any order
  list every open step does. The notification names the step.
- **Overdue.** On an In order list with a place or time per step, if a later step's time has passed while an earlier one is not done, the house sends one notification
  and the list gets `overdue` (step ids). The app shows "A step is overdue" with Change the reminders (opens the edit form) and Leave as they are
  (`church_drive/shopping/overdue_ok`). Changing a step's reminder asks again.
- **Shopping mode** is only brought up by a shopping list near its place, never by a steps list, and clears when you move away.
- **The map** in the Google Maps search carries Leaflet inside the app (`core/src/main/assets/leaflet.*`), because it was blank when the phone could not fetch it.
