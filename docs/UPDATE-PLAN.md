# Planned updates and the status pill

Decided 2026-12-12 (Jamie). While Home Assistant is down for an update the apps say **Home Assistant updating** (blue pill, `cd:system-update`)
instead of **No connection**, then **Home Assistant restarting** (amber) until the house has settled, then nothing.

## The flag

- `church_drive.update_planned` (optional `version`, optional `minutes`, default 20, 1 to 60) sets it; `church_drive.update_done` clears it.
- It is kept in the store (`church_drive.update_plan`) so it survives the restart. It clears itself 60 seconds after Home Assistant has started, or
  when it lapses.
- The apps read it from `sensor.church_drive_update` (state `planned` or `none`; attributes `version` and `until`, seconds since 1970) while the
  house is up, and remember it when the line drops (`LinkStatus.updatePlanned`, `updateDropped`).
- Rules: `custom_components/church_drive/update_plan_logic.py`. Only ever gains: the service names and the entity id do not change.

## What the pill says

| Moment | Pill |
| --- | --- |
| Announced, house still up | Home Assistant updating |
| House down, announced | Home Assistant updating |
| House answers again | Home Assistant restarting |
| Number of unavailable entities steady for 10 s (3 minute cap) | none |
| House down, nothing announced | No connection (as before) |

The wait is for the count of unavailable entities to stop changing, not to reach zero: a device that is switched off stays unavailable
(`SettleTracker` in `LinkStatus.kt`). The same rule now ends an unplanned restart's pill.

## About page

`church_drive/compat` gains `core` (Home Assistant Core) and `supervisor` beside `os`; the About page shows them as "Home Assistant Core version"
and "Supervisor version", "Not available" when the house does not say.
