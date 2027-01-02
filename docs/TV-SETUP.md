# TV setup (decided 2026-12-27)

Each TV is set up in the **Clive Admin app** (Devices, TVs & speakers). Admin only *manages* TVs; power, volume and the remote are on the Media page of the Clive app.

- **Where it is kept:** the house (`tv_setup.py`, store `church_drive.tv_setup`), keyed by the TV's `media_player` entity. Commands `church_drive/tv_setup/get` (any signed-in person: the Media card and remote read it) and `church_drive/tv_setup/set` (administrators: `entity_id` and any of `streamer`, `inputs`, `apps`). Fields only ever get added; a field left out of a set keeps its value; inputs merge one by one.
- **What a setup holds** (`tv_setup_logic.py`, `TvSetup` in `core/.../TvSetup.kt`): `streamer` (blank = join by the same name, `none` = no streamer, else a media player), `inputs` by the TV's own name for it (`name`, `icon`, `device`, `hidden`), and `apps` (up to four keys from the app list).
- **How the apps use it** (`TvLogic.kt`): a name and icon replace the TV's own label; a hidden input leaves the Sources tiles; the **device** on the current input decides the remote (a streamer on screen shows the streamer's keys, an Xbox the Xbox keys, anything else the TV's); the quick apps are the four chosen; a chosen streamer beats joining by name. An older house, or a TV with nothing set, works as before.
- **Devices and apps lists** (`TvSetup.kt`): `TV_DEVICES` and `TV_APP_CATALOGUE`. Logos are Simple Icons (`si:`) where the set has one, our own (`ol:`, `cd:`) otherwise; a device or app with no logo yet shows a television or HDMI icon until one is drawn. An app's Android package may need correcting if it does not open from its tile.


## Update (2026-12-27)

The setup opens inside the TV's card in the Admin app (tap the card; Cancel and Save at the bottom). The quick-app list is what the TV reports in its `source_list` (inputs and its own menus left out); a TV that lists no apps gets the built-in catalogue. An app the catalogue does not know is saved as `src:<the TV's name for it>` and opened by that name (an LG).


## Update (2027-01-02)

An off TV lists its linked inputs on the card itself (no need to open it). The tapped tile, and the Xbox card's power button, show "Turning on…" with a soft glow (`WaitingGlow.kt`, half the size first mocked up) until the device reports on. When the Xbox is on and the TV still says plain "TV" (a Hisense never reports the HDMI switch), the card shows the Xbox as the source (`withXboxSource` in `TvLogic.kt`).


## Update (2027-01-02): Music Assistant copies

Music Assistant adds a player for every device it sees (`platform music_assistant`). `tidyPlayers` (`MediaMerge.kt`) leaves out a player with no room (unless the Media card's settings name it), and folds a copy into the real device in the same room of the same kind (Xbox, or a TV told by name, model such as "Renderer", or icon); the real device's card shows "Playing · Music Assistant" while the copy plays. Leftovers are the Speakers card, with unavailable players in one folded row. Nothing in Home Assistant is changed.


## Update (2027-01-02): the house remembers each TV's sources

`tv_setup.py` listens for a TV (a media player with `device_class: tv`) that is on and keeps its `source_list` and `custom_labels` as `seen` in that TV's setup (saved after 30 s of quiet; never sent back by `set`, so a setup sheet cannot wipe it). `tvOffTiles` builds an off TV's tiles from `seen` (inputs only, apps left out) plus anything set up by a person: the label is the person's name, else the TV's own name; an Xbox or a streamer is told by the device a person linked, else by the name ("xbox", "google tv"); any other input turns the TV on and picks it. Fields only gain.
