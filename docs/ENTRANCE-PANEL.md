# Entrance panel: what the house gives the card

For the native `custom:church-entrance-card` on the Entrance Shelly Wall Display XL (800 x 1280, the PanelElevate fork). Added in 0.222.0.

## Entities and config keys (dashboard `entrance-panel`)

Add the panel once, in the **Satellites app > Add** tab (anyone signed in can add and pair): scan the QR code the panel shows, like any other Clive device, and it is added and paired in one go. The **Panels** tab then manages panels that exist (status, pair by code, reset, remove). Or, as an administrator, in Developer tools > Actions:

```yaml
action: church_drive.panel_add
data: { panel: entrance, name: Entrance panel }
```

| Card config key | Value | What it is |
|---|---|---|
| `clive` | `assist_satellite.entrance_panel` | The panel's Assist satellite: `idle`, `listening`, `processing`, `responding`. Attributes `paired`, `connected`. |
| `clive_agent` | `conversation.entrance_panel_clive` | Clive for this panel. The suggestion pills send their text to `conversation.process` with this agent. It answers as Clive does, then **speaks** the answer through the panel's satellite (`assist_satellite.announce`). Nothing he says is written anywhere. |
| `pairing_code_entity` | `sensor.entrance_panel_pairing_code` | Six digits for the "Pair or reset" sheet. Changes every 10 minutes, after a reset and after a successful pairing. Attributes `paired`, `expires`. |
| `reset_action` | `action: perform-action`, `perform_action: script.turn_on`, `target: { entity_id: script.entrance_panel_reset }` | Runs `church_drive.panel_reset` for the panel (`ha/entrance-panel-reset.yaml`). |
| night mode | `input_boolean.night_mode` | On 23:30 to 06:00 (`automation.clive_night_mode`, `ha/clive-night-mode.yaml`). |
| house PIN | `input_text.house_pin_hash` | The PIN's hash. See below. |
| PIN reminder | `input_text.house_pin_reminder` | The PIN encrypted by Clive Admin (AES-256-GCM), `aesgcm$<iv b64>$<ciphertext b64>`. Key: `church_drive/pin/key` (admins only), kept in `.storage/church_drive.pin_key`. Admins' phones show it for 15 s. |

The ids follow from the panel id `entrance` and name "Entrance panel". Home Assistant makes them from the device name: if the panel is added under another id or name, read the real ones in Settings > Devices.

## How the panel talks to the house

- **Pairing.** The panel shows the code from the sensor, and **the same code as a QR code** for the Satellites app to scan: `clive://pair?kind=panel&d=<panel id>&t=<code>`, where the code is `P` and five digits (e.g. `clive://pair?kind=panel&d=entrance&t=P48291`). The app's add button adds the panel if it isn't there yet (`church_drive/panel/add`) and pairs it (`church_drive/panel/pair`); it sends no Wi-Fi, since the panel is already on the network. The panel app (its own repository) must draw this QR; the code can also be typed instead (add button, "Can't scan?"). Anyone signed in can pair it with the websocket command `church_drive/panel/pair`, or an administrator or automation with `church_drive.panel_pair` (`panel`, `code`). Five wrong codes lock it for 5 minutes. Until paired, nothing is spoken and state reports are refused. Reset (`church_drive.panel_reset`, anyone) unpairs and shows a new code.
- **State.** The panel listens on its own microphone, so it reports what it is doing: `church_drive/panel/state` (`panel`, `state`). While Clive answers a pill or announces, the house sets `processing` and `responding` itself, and it returns to `idle` when the audio has played.
- **Hearing him.** The panel keeps `church_drive/panel/subscribe` (`panel`) open. When Clive speaks it receives `{type: announce, announce_id, url, preannounce_url}`: the address of audio to play (relative to the house's URL), **never the words**. When it has finished it sends `church_drive/panel/spoken` (`panel`, `announce_id`). If it never does, the house stops waiting after 90 seconds.
- **Administration.** `church_drive/panel/list|add|pair` (anyone signed in: setting up) and `panel/remove|reset` (administrators), and the services `church_drive.panel_add|panel_pair|panel_remove` (administrators or automations) and `panel_reset` (anyone).

Pair with the add button in the Satellites app: scan the panel's QR code, or tap "Can't scan?" and type the code, or use `church_drive.panel_pair`.

## House PIN

Clive Admin > account panel > **House PIN** (administrators only). Six digits, typed twice. It writes only `pbkdf2-sha256$<iterations>$<salt hex>$<hash hex>` to `input_text.house_pin_hash`: PBKDF2-HMAC-SHA256 of the PIN as UTF-8, a fresh 16 byte salt, 250000 iterations, 32 bytes, lower case hex. The PIN is never stored, sent or shown. `HousePin.kt` (Admin app) and `panel_logic.py` (`hash_pin`, `verify_pin`) make and check the same string; both are tested against the same vectors (password / salt / 1 iteration = `120fb6cf...e17b`; PIN `123456`, salt `00..0f`, 1000 iterations = `6e384911...a7eaf`).

The helper is not exposed to Assist, Alexa or Google. Be clear about the limit: any signed-in Home Assistant user can read a helper's state, and a six digit PIN has only a million values, so the hash protects against a casual look, not against someone who can read it and run a program. The panel should also limit wrong attempts.

## Icons

`python3 tools/export_android_icons.py` writes `design/clive/android/`: a VectorDrawable per icon (200 x 200 viewport, white, tint in code), `icons.json` (Compose path strings) and `panel-icons.json` by role:

| Role | Icon | File |
|---|---|---|
| live view | `cd:video` | `cd_video.xml` |
| mic | `cd:mic` | `cd_mic.xml` |
| speaker | `cd:speaker` | `cd_speaker.xml` |
| lock / lock open | `cd:lock` / `cd:lock-open` | `cd_lock.xml` / `cd_lock_open.xml` |
| Clive bubble | `cd_clive_chat` | `cd_clive_chat.xml` |
| alarm shield | `cd:shield` (states: `cd:shield-check`, `cd:shield-home`, `cd:shield-off`, `cd:shield-alert`) | `cd_shield*.xml` |
| motion sensor | `cd:motion-sensor` | `cd_motion_sensor.xml` |
| night | `cd:moon` | `cd_moon.xml` |
| settings | `cd_cog_solid` | `cd_cog_solid.xml` |
| doorbell | `panel:doorbell` (new, drawn for this; the house's `cd:doorbell` is still a placeholder) | `panel_doorbell.xml` |

76 icons that use strokes, rects or circles (mostly brand icons) are listed under `skipped` in `icons.json`, not converted.

## Not done

- Audio from the panel's microphone into Home Assistant's Assist pipeline through the satellite: the panel does its own listening and reports state.
