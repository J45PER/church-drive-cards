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
| Number of unavailable entities steady for 30 s (3 minute cap) | none |
| House down, nothing announced | No connection (as before) |

`sensor.church_drive_update` also carries `restarted` (true once the restart has started or happened). An app that was asleep and missed the drop reads it and says restarting until everything has loaded, so the pill follows what the house says and not only what the app saw.

The wait is for the count of unavailable entities to stop changing, not to reach zero: a device that is switched off stays unavailable
(`SettleTracker` in `LinkStatus.kt`). The same rule now ends an unplanned restart's pill.

## About page

`church_drive/compat` gains `core` (Home Assistant Core) and `supervisor` beside `os`; the About page shows them as "Home Assistant Core version"
and "Supervisor version", "Not available" when the house does not say.

## One call to update (HA 1.12.0, decided 2026-12-12, Jamie)

`church_drive.update_now` does a whole update in one service call, so there is one permission prompt instead of four (planned, Marketplace
refresh, download, restart). It checks the guard, refreshes the Marketplace entry, refreshes `update.church_drive_cards_update`, plans the
update (the announcements above follow), installs it and restarts Home Assistant. It answers `{updated, version}`; if nothing newer is waiting
it answers `{updated: false}` and changes nothing. Fields: `minutes` (plan length), `force` (skip the guard) and `not_before` ("HH:MM" local:
refuse earlier than that). The guard refuses in quiet hours (23:30 to 08:00) while the heated airer is on or due to run, unless `force` is set.
The call that installs the first release containing it still needs the old four steps.

## The announcements (decided 2026-12-12, Jamie)

`church_drive.update_planned` is also the only call needed to announce an update. The integration sends three notifications itself, to
everyone, title "Clive update", tag `ha-update`:

1. when planned: "Home Assistant is updating the Clive Integration"
2. when a Home Assistant restart is asked for (the `homeassistant.restart` service call, or Home Assistant stopping): "Home Assistant is restarting, back soon"
3. 15 seconds after Home Assistant is back: "Home Assistant back online, Clive Integration version x" (x is the running version)

Quiet hours are 23:30 to 08:00 (local time) and, since 1.38.0 (Jamie, 2026-12-19), all of the weekend from 18:00 Friday to 08:00 Monday: nothing is sent (the airer guard still only applies at night). If the update finished in quiet hours, one summary goes at 08:00: "Clive Integration in
Home Assistant updated to x overnight." (the held versions are kept in the store, so they survive a restart). So the chat no longer calls
`church_drive.notify` for updates. Rules: `update_plan_logic.py`; the sending: `update_plan.py`.


## Silent updates in one call (2026-12-19)

`church_drive.update_now` takes `silent: true`: the plan is still made (the apps say "Home Assistant updating"), but no notice is sent
(not "updating", not "restarting", not "back online", and no summary afterwards). Use it for weekend and quiet-hour updates, so it is
still one approval, not the manual update-entity route.
