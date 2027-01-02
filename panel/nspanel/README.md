# Clive Panel: SONOFF NSPanel (EU)

One firmware for every panel. It has nothing about your home in it: a new panel shows a QR code and six digits, Home Assistant pairs it for a room, and then sends it that room's cards, colour and scenes.

Works: setup screen, idle screen (tap to wake), Home pages of four rows, swiped up and down (or turned with the page buttons beside them) with a counter at the side (light sliders in fives with a power button, the airer with tonight, how long and Start, thermostats, and a line for each device's health), the scenes grid, settings, notifications, quick settings (night dim, do not disturb, heating boost), both buttons (left press: notifications, hold: quick settings; right press: all the room's lights, hold: scenes). The new actions need Church Drive integration 1.58.0; thermostats and device lines need 1.59.0.

## A new panel

1. Back up the Sonoff firmware: `esptool.py --port COM3 read_flash 0x0 0x400000 nspanel-stock.bin` (3.3 V USB-to-serial adapter, **never while the panel is on mains**). Needs an ESP32 of revision 3.0 or newer; the tool prints it.
2. Install `factory.yaml` over serial with ESPHome (or your own device file from `device.example.yaml`, with your Wi-Fi in it).
3. Fit it (an electrician's job if you're not sure).
4. In Clive Satellites, open Panels and scan the code on its screen. Choose its room.

A new panel puts its own screen software on the first time it has Wi-Fi, from Home Assistant's `config/www/terminal-eu.tft` (the Church Drive integration fetches it). If the screen stays on Sonoff's software, run the device's `upload_tft` action.

## Updates

A panel running `factory.yaml` updates itself. A push that changes `panel/nspanel/` makes GitHub build it (`.github/workflows/panel-firmware.yml`) and publish it to the `panel-firmware` release; within six hours each panel offers it in Home Assistant as "Panel software".

`factory.yaml` holds no Wi-Fi details, so give the panel its Wi-Fi after installing it (Clive Satellites over Bluetooth, or its "Clive Panel" hotspot). Wi-Fi compiled in from a device file is not carried over to the published build.

## Before you start

The screen is drawn with [nspanel-terminal](https://github.com/ptaru/nspanel-terminal) (MIT), someone else's experimental firmware for the NSPanel's display. It replaces the Sonoff screen software.

## Files

`factory.yaml` a new panel; `device.example.yaml` your own device file; `nspanel.yaml` the hardware; `ha.yaml` pairing and messages; `ui.yaml` the screens (written by `tools/gen.py`); `scripts.yaml` what they show; `sim.yaml` with `tools/sim_shots.sh` runs them on a computer; `tools/serve_tft.py` serves the screen software from your computer.
